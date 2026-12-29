package com.cinematv.vue;

import com.cinematv.block.ClubDeviceBlock;
import com.cinematv.block.ClubDeviceBlockEntity;
import com.cinematv.client.CameraUtil;
import com.minephone.server.PhoneData;
import com.minephone.immo.Logements;
import com.minephone.immo.Sonnettes;
import com.minephone.justice.ServerJustice;
import com.minephone.network.Net;
import com.minephone.server.ServerBusiness;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Ce que voient les caméras, pour ceux qui les regardent de loin. Le client n'a pas les chunks autour d'une caméra éloignée : le
 * serveur relève les blocs que l'air relie à l'objectif et les personnes devant lui, et le client en fait l'image. Il n'envoie
 * les blocs que s'ils ont changé, et seulement tant que quelqu'un regarde.
 */
public final class Vues {
    private Vues() {}

    /** Portée d'un moniteur, distance d'où on peut le lire, et le régler. */
    public static final int PORTEE = 64, LIRE = 24, REGLER = 8;
    /** Ce que voit une caméra : blocs, et demi-angle autour du regard (l'image en montre 57 au plus). */
    private static final int LOIN = 32, COTE = 2 * LOIN + 1, MAX_BLOCS = 40_000;
    private static final double CONE = Math.cos(Math.toRadians(72));
    private static final int GENS = 40, ECRANS = 40, PAR_JOUEUR = 12;
    private static final TicketType<BlockPos> TICKET = TicketType.create("multimedia_camera", Vec3i::compareTo, 100);

    private record Cle(ResourceKey<net.minecraft.world.level.Level> dim, BlockPos pos) {}

    private static final class Spectateur {
        long fin, version = -1;
        boolean vif;
    }

    private static final class Camera {
        final Map<UUID, Spectateur> gens = new HashMap<>();
        long version, releve = -1000;
        float yaw, pitch;
        byte[] blocs = {};
        int[] etats = {};
    }

    private static final Map<Cle, Camera> CAMERAS = new HashMap<>();

    public static void vide() {
        CAMERAS.clear();
    }

    // ------------------------------------------------ droits

    private static boolean moniteur(ServerLevel w, BlockPos p) {
        return w.isLoaded(p) && w.getBlockEntity(p) instanceof ClubDeviceBlockEntity b && b.kind() == ClubDeviceBlock.Kind.MONITOR;
    }

    /** Régler un moniteur : à côté, et pas chez quelqu'un d'autre. */
    public static boolean regle(ServerPlayer p, BlockPos m) {
        return moniteur(p.serverLevel(), m) && p.distanceToSqr(m.getCenter()) <= REGLER * REGLER && (p.hasPermissions(2) || !Logements.visiteur(p, m));
    }

    /** Source d'un joueur : un moniteur près de lui (« e »), ou un écran relié à la police (« r »). Monde et place du moniteur, ou null. */
    private static Cle source(ServerPlayer p, CompoundTag t) {
        if (t.contains("r")) {
            CompoundTag r = ServerJustice.police(p) ? dossier(p.server, t.getLong("r")) : null;
            return r == null ? null : new Cle(dim(r.getString("dim")), BlockPos.of(r.getLong("m")));
        }
        BlockPos m = BlockPos.of(t.getLong("e"));
        return p.distanceToSqr(m.getCenter()) <= LIRE * LIRE && moniteur(p.serverLevel(), m) ? new Cle(p.level().dimension(), m) : null;
    }

    private static boolean voit(ServerPlayer p, CompoundTag t, Cle source, BlockPos cam) {
        if (cam.distSqr(source.pos) > PORTEE * PORTEE) return false;
        if (!t.contains("r")) return true;
        ServerLevel w = p.server.getLevel(source.dim);
        return w != null && (!w.isLoaded(source.pos) || moniteur(w, source.pos));
    }

    private static ResourceKey<net.minecraft.world.level.Level> dim(String s) {
        ResourceLocation id = ResourceLocation.tryParse(s);
        return ResourceKey.create(Registries.DIMENSION, id == null ? new ResourceLocation("overworld") : id);
    }

    // ------------------------------------------------ écrans reliés à la police

    /** {id, dim, m : moniteur, par : qui l'a relié, cams : [{p, n}]}, gardés avec le reste de la justice. */
    private static ListTag dossiers(MinecraftServer s) {
        CompoundTag e = PhoneData.get(s).eco;
        if (!e.contains("justice")) e.put("justice", new CompoundTag());
        CompoundTag j = e.getCompound("justice");
        if (!j.contains("ecrans")) j.put("ecrans", new ListTag());
        ListTag l = j.getList("ecrans", Tag.TAG_COMPOUND);
        j.put("ecrans", l);
        return l;
    }

    private static CompoundTag dossier(MinecraftServer s, long id) {
        for (Tag t : dossiers(s)) if (((CompoundTag) t).getLong("id") == id) return (CompoundTag) t;
        return null;
    }

    private static CompoundTag dossier(ServerLevel w, BlockPos m) {
        String d = w.dimension().location().toString();
        for (Tag t : dossiers(w.getServer())) if (((CompoundTag) t).getLong("m") == m.asLong() && ((CompoundTag) t).getString("dim").equals(d)) return (CompoundTag) t;
        return null;
    }

    /** Pour l'appli Police : numéro, nom et nombre de caméras de chaque écran relié. */
    public static ListTag resume(MinecraftServer s) {
        ListTag l = new ListTag();
        for (Tag t : dossiers(s)) {
            CompoundTag d = (CompoundTag) t, c = new CompoundTag();
            c.putLong("id", d.getLong("id"));
            c.putString("nom", nom(s, d));
            c.putInt("n", d.getList("cams", Tag.TAG_COMPOUND).size());
            l.add(c);
        }
        return l;
    }

    private static String nom(MinecraftServer s, CompoundTag d) {
        BlockPos m = BlockPos.of(d.getLong("m"));
        ServerLevel w = s.getLevel(dim(d.getString("dim")));
        if (w != null && w.isLoaded(m) && w.getBlockEntity(m) instanceof ClubDeviceBlockEntity b) {
            if (!d.getString("nom").equals(b.getDeviceName())) {
                d.putString("nom", b.getDeviceName());
                PhoneData.get(s).setDirty();
            }
        }
        return d.getString("nom").isEmpty() ? "Écran " + m.getX() + ", " + m.getZ() : d.getString("nom");
    }

    /** Caméras autour d'un moniteur, la plus proche d'abord ; {@code avant} : celles des chunks pas chargés, déjà connues. */
    private static ListTag cameras(ServerLevel w, BlockPos m, ListTag avant) {
        List<CompoundTag> out = new ArrayList<>();
        int r = PORTEE / 16 + 1;
        for (int x = -r; x <= r; x++)
            for (int z = -r; z <= r; z++) {
                LevelChunk c = w.getChunkSource().getChunkNow((m.getX() >> 4) + x, (m.getZ() >> 4) + z);
                if (c == null) continue;
                for (BlockEntity be : c.getBlockEntities().values())
                    if (be instanceof ClubDeviceBlockEntity b && b.kind() == ClubDeviceBlock.Kind.CAMERA && be.getBlockPos().distSqr(m) <= PORTEE * PORTEE) {
                        CompoundTag t = new CompoundTag();
                        t.putLong("p", be.getBlockPos().asLong());
                        t.putString("n", b.getDeviceName());
                        out.add(t);
                    }
            }
        for (Tag t : avant) {
            BlockPos p = BlockPos.of(((CompoundTag) t).getLong("p"));
            if (w.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4) == null) out.add((CompoundTag) t.copy());
        }
        out.sort(Comparator.comparingDouble(t -> BlockPos.of(t.getLong("p")).distSqr(m)));
        ListTag l = new ListTag();
        l.addAll(out);
        return l;
    }

    // ------------------------------------------------ demandes « vue_* »

    public static void handle(ServerPlayer p, CompoundTag t) {
        if (t.contains("s")) { // sonnette de chez soi : regarder, rien d'autre
            ServerLevel w = t.getString("a").equals("vue_voir") ? Sonnettes.monde(p, t.getLong("s")) : null;
            if (w != null) for (long c : t.getLongArray("cams")) if (Sonnettes.voit(p, t.getLong("s"), BlockPos.of(c))) regarde(p, t, new Cle(w.dimension(), BlockPos.of(c)));
            return;
        }
        Cle s = source(p, t);
        if (s == null) return;
        ServerLevel w = p.server.getLevel(s.dim);
        if (w == null) return;
        switch (t.getString("a")) {
            case "vue_liste" -> liste(p, t, w, s.pos);
            case "vue_voir" -> {
                long[] l = t.getLongArray("cams");
                for (int i = 0; i < l.length && i < PAR_JOUEUR; i++) {
                    BlockPos c = BlockPos.of(l[i]);
                    if (voit(p, t, s, c)) regarde(p, t, new Cle(s.dim, c));
                }
            }
            case "vue_vise" -> {
                BlockPos c = BlockPos.of(t.getLong("cam"));
                float yaw = t.getFloat("yaw"), pitch = t.getFloat("pitch");
                if (Float.isFinite(yaw) && Float.isFinite(pitch) && voit(p, t, s, c) && w.isLoaded(c) && w.getBlockEntity(c) instanceof ClubDeviceBlockEntity b
                        && b.kind() == ClubDeviceBlock.Kind.CAMERA) b.setAim(yaw, pitch);
            }
            case "vue_police" -> police(p, t, w, s.pos);
            default -> {}
        }
    }

    private static void liste(ServerPlayer p, CompoundTag t, ServerLevel w, BlockPos m) {
        CompoundTag d = dossier(w, m), r = new CompoundTag();
        ListTag cams = cameras(w, m, d == null ? new ListTag() : d.getList("cams", Tag.TAG_COMPOUND));
        if (d != null && !cams.equals(d.getList("cams", Tag.TAG_COMPOUND))) {
            d.put("cams", cams.copy());
            PhoneData.get(p.server).setDirty();
        }
        r.putString("a", "vue_liste");
        r.putString("dim", w.dimension().location().toString());
        r.put("cams", cams);
        r.putBoolean("police", d != null);
        r.putBoolean("regle", !t.contains("r") && regle(p, m));
        if (d != null) r.putString("nom", nom(p.server, d));
        Net.toPlayer(p, r);
    }

    /** Relier l'écran à la police : qui peut le régler. Le délier : la police, la mairie, ou celui qui l'a relié. */
    private static void police(ServerPlayer p, CompoundTag t, ServerLevel w, BlockPos m) {
        CompoundTag d = dossier(w, m);
        boolean on = t.getBoolean("on");
        if (on == (d != null)) return;
        if (on) {
            if (!regle(p, m) || dossiers(p.server).size() >= ECRANS) return;
            d = new CompoundTag();
            d.putLong("id", PhoneData.get(p.server).id());
            d.putString("dim", w.dimension().location().toString());
            d.putLong("m", m.asLong());
            d.putUUID("par", p.getUUID());
            d.put("cams", cameras(w, m, new ListTag()));
            dossiers(p.server).add(d);
        } else {
            if (!ServerJustice.police(p) && !ServerBusiness.canModerate(p) && !p.getUUID().equals(d.getUUID("par"))) return;
            long id = d.getLong("id");
            dossiers(p.server).removeIf(x -> ((CompoundTag) x).getLong("id") == id);
        }
        PhoneData.get(p.server).setDirty();
        ServerJustice.actualise(p.server);
        if (!t.contains("r")) liste(p, t, w, m);
    }

    private static void regarde(ServerPlayer p, CompoundTag t, Cle c) {
        Spectateur v = CAMERAS.computeIfAbsent(c, k -> new Camera()).gens.computeIfAbsent(p.getUUID(), k -> new Spectateur());
        v.fin = p.server.getTickCount() + 50;
        v.vif = t.getBoolean("vif");
        if (t.getBoolean("neuf")) v.version = -1;
    }

    /** Charge ce coin du monde quelques secondes, pour agir de loin (une porte doit finir de s'ouvrir). */
    public static void charge(ServerLevel w, BlockPos p) {
        w.getChunkSource().addRegionTicket(TICKET, new ChunkPos(p), 3, p);
        w.getChunk(p);
    }

    // ------------------------------------------------ images

    /** Place et direction de l'objectif {x, y, z, lacet, tangage} ; null si rien ne filme ici. */
    private static double[] oeil(ServerLevel w, BlockPos pos) {
        BlockState s = w.getBlockState(pos);
        if (Sonnettes.sonnette(s)) {
            Direction f = s.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING);
            return new double[]{pos.getX() + .5 - f.getStepX() * .3, pos.getY() + .62, pos.getZ() + .5 - f.getStepZ() * .3, f.toYRot(), 0};
        }
        if (!(w.getBlockEntity(pos) instanceof ClubDeviceBlockEntity b) || b.kind() != ClubDeviceBlock.Kind.CAMERA) return null;
        return b.getBlockState().getValue(ClubDeviceBlock.POWERED) ? CameraUtil.eye(b) : null;
    }

    public static void tick(MinecraftServer s) {
        if (CAMERAS.isEmpty()) return;
        long now = s.getTickCount();
        boolean releve = false;
        for (var it = CAMERAS.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            Cle k = e.getKey();
            Camera c = e.getValue();
            c.gens.entrySet().removeIf(g -> g.getValue().fin < now || s.getPlayerList().getPlayer(g.getKey()) == null);
            ServerLevel w = s.getLevel(k.dim);
            if (c.gens.isEmpty() || w == null) {
                it.remove();
                continue;
            }
            if (now % 20 == 0 || c.releve < 0) w.getChunkSource().addRegionTicket(TICKET, new ChunkPos(k.pos), 3, k.pos);
            if (!w.isLoaded(k.pos)) continue;
            boolean vif = now % 2 == 0, lent = Math.floorMod(now + k.pos.hashCode(), 10) == 0;
            if (!vif && !lent) continue;
            double[] o = oeil(w, k.pos);
            boolean tourne = o != null && (Math.abs(Mth.degreesDifference(c.yaw, (float) o[3])) > 10 || Math.abs(c.pitch - o[4]) > 10);
            if (o != null && !releve && now - c.releve >= (tourne ? 6 : 40)) { // un relevé par tick au plus, toutes caméras comprises
                releve = true;
                c.releve = now;
                releve(w, c, k.pos, o);
            }
            ListTag gens = null;
            for (var g : c.gens.entrySet()) {
                Spectateur v = g.getValue();
                if (!lent && !v.vif) continue;
                CompoundTag t = new CompoundTag();
                t.putString("a", "vue");
                t.putString("dim", k.dim.location().toString());
                t.putLong("cam", k.pos.asLong());
                if (o != null && c.version > 0) {
                    if (gens == null) gens = gens(w, o);
                    ListTag oe = new ListTag();
                    for (double x : o) oe.add(net.minecraft.nbt.DoubleTag.valueOf(x));
                    t.put("oeil", oe);
                    t.put("gens", gens);
                    t.putInt("lum", lumiere(w, o));
                    if (w.getBlockEntity(k.pos) instanceof ClubDeviceBlockEntity b) {
                        t.putFloat("yaw", b.camYaw);
                        t.putFloat("pitch", b.camPitch);
                    }
                    if (v.version != c.version) {
                        v.version = c.version;
                        t.putByteArray("blocs", c.blocs);
                        t.putIntArray("etats", c.etats);
                    }
                } else if (o != null) continue;
                Net.toPlayer(s.getPlayerList().getPlayer(g.getKey()), t);
            }
        }
    }

    private static int lumiere(ServerLevel w, double[] o) {
        BlockPos p = BlockPos.containing(o[0], o[1], o[2]);
        Vec3 d = Vec3.directionFromRotation((float) o[4], (float) o[3]).scale(5);
        BlockPos q = p.offset((int) d.x, (int) d.y, (int) d.z);
        return Math.max(w.getMaxLocalRawBrightness(p), w.isLoaded(q) ? w.getMaxLocalRawBrightness(q) : 0);
    }

    /** Avance dans tout ce qui laisse voir, depuis l'objectif, et note les blocs rencontrés : trois octets de place et deux de numéro. */
    private static void releve(ServerLevel w, Camera c, BlockPos cam, double[] o) {
        BlockPos z0 = BlockPos.containing(o[0], o[1], o[2]);
        Vec3 dir = Vec3.directionFromRotation((float) o[4], (float) o[3]);
        BitSet vu = new BitSet(COTE * COTE * COTE);
        IntArrayFIFOQueue file = new IntArrayFIFOQueue();
        Object2IntOpenHashMap<BlockState> pal = new Object2IntOpenHashMap<>();
        List<BlockState> etats = new ArrayList<>();
        FriendlyByteBuf out = new FriendlyByteBuf(Unpooled.buffer());
        LevelChunk[] chunks = new LevelChunk[36];
        int cx = (z0.getX() - LOIN) >> 4, cz = (z0.getZ() - LOIN) >> 4, n = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int depart = (LOIN * COTE + LOIN) * COTE + LOIN;
        file.enqueue(depart);
        vu.set(depart);
        while (!file.isEmpty() && n < MAX_BLOCS) {
            int i = file.dequeueInt(), x = i % COTE, z = i / COTE % COTE, y = i / COTE / COTE;
            p.set(z0.getX() + x - LOIN, z0.getY() + y - LOIN, z0.getZ() + z - LOIN);
            int ci = ((p.getX() >> 4) - cx) * 6 + (p.getZ() >> 4) - cz;
            LevelChunk ch = chunks[ci] != null ? chunks[ci] : (chunks[ci] = w.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4));
            if (ch == null || w.isOutsideBuildHeight(p)) continue;
            BlockState s = ch.getBlockState(p);
            if (!s.isAir() && !p.equals(cam)) {
                int k = pal.getOrDefault(s, -1);
                if (k < 0) {
                    pal.put(s, k = etats.size());
                    etats.add(s);
                }
                out.writeByte(x).writeByte(y).writeByte(z).writeShort(k);
                n++;
                if (s.isSolidRender(w, p)) continue;
            }
            for (Direction d : Direction.values()) {
                int a = x + d.getStepX(), b = y + d.getStepY(), e = z + d.getStepZ();
                if (a < 0 || b < 0 || e < 0 || a >= COTE || b >= COTE || e >= COTE) continue;
                int j = (b * COTE + e) * COTE + a;
                if (vu.get(j)) continue;
                double dx = a - LOIN, dy = b - LOIN, dz = e - LOIN, l = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (l > LOIN || l > 2.5 && dx * dir.x + dy * dir.y + dz * dir.z < CONE * l) continue;
                vu.set(j);
                file.enqueue(j);
            }
        }
        byte[] blocs = new byte[out.readableBytes()];
        out.readBytes(blocs);
        int[] ids = etats.stream().mapToInt(Block::getId).toArray();
        boolean pareil = c.version > 0 && java.util.Arrays.equals(blocs, c.blocs) && java.util.Arrays.equals(ids, c.etats) && c.yaw == (float) o[3] && c.pitch == (float) o[4];
        c.yaw = (float) o[3];
        c.pitch = (float) o[4];
        if (pareil) return;
        c.blocs = blocs;
        c.etats = ids;
        c.version++;
    }

    private static ListTag gens(ServerLevel w, double[] o) {
        Vec3 oeil = new Vec3(o[0], o[1], o[2]), dir = Vec3.directionFromRotation((float) o[4], (float) o[3]);
        ListTag l = new ListTag();
        for (Entity e : w.getEntities((Entity) null, new AABB(oeil, oeil).inflate(LOIN), x -> !x.isSpectator() && !x.isInvisible() && !(x instanceof Projectile || x instanceof ItemEntity))) {
            Vec3 v = e.position().add(0, e.getBbHeight() / 2, 0).subtract(oeil);
            if (v.length() > LOIN || v.length() > 4 && v.normalize().dot(dir) < CONE || l.size() >= GENS) continue;
            CompoundTag t = new CompoundTag();
            t.putInt("i", e.getId());
            t.putFloat("x", (float) (e.getX() - o[0]));
            t.putFloat("y", (float) (e.getY() - o[1]));
            t.putFloat("z", (float) (e.getZ() - o[2]));
            t.putFloat("r", e.getYRot());
            if (e instanceof LivingEntity v2) {
                t.putString("t", BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString());
                t.putFloat("c", v2.yBodyRot);
                t.putFloat("h", v2.getYHeadRot());
                t.putFloat("p", v2.getXRot());
                if (e instanceof Player j) {
                    t.putUUID("u", j.getUUID());
                    t.putString("n", j.getGameProfile().getName());
                }
                ListTag eq = new ListTag();
                for (EquipmentSlot s : EquipmentSlot.values()) {
                    ItemStack i = v2.getItemBySlot(s);
                    if (i.isEmpty()) continue;
                    CompoundTag q = new CompoundTag();
                    q.putInt("s", s.ordinal());
                    q.putString("id", BuiltInRegistries.ITEM.getKey(i.getItem()).toString()); // sans son contenu : les poches d'un autre ne regardent personne
                    eq.add(q);
                }
                t.put("eq", eq);
                var data = e.getEntityData().getNonDefaultValues();
                if (data != null) {
                    FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.buffer());
                    for (var d : data) d.write(b);
                    b.writeByte(255);
                    byte[] a = new byte[b.readableBytes()];
                    b.readBytes(a);
                    t.putByteArray("d", a);
                }
            } else {
                t.putFloat("w", e.getBbWidth());
                t.putFloat("H", e.getBbHeight());
            }
            l.add(t);
        }
        return l;
    }
}

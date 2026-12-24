package fr.lapapeterie.vehicules.pompiers;

import fr.lapapeterie.vehicules.mts.MtsBridge;
import fr.lapapeterie.vehicules.network.ModNetwork;
import fr.lapapeterie.vehicules.network.TuyauxPacket;
import minecrafttransportsimulator.baseclasses.Point3D;
import minecrafttransportsimulator.entities.components.AEntityE_Interactable;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Camions-citernes, tuyaux de remplissage, lances et canon : tout est décidé par le serveur. */
public final class Pompiers {
    /** Longueur d'un tuyau, en blocs. */
    public static final double LONG = 32;
    /** Débits en millibuckets par tick : remplissage à la borne, dans une cuve ; lance, canon. */
    private static final int BORNE = 120, CUVE = 60, LANCE = 25, CANON = 40;
    /** Vitesse des jets, blocs par seconde. */
    public static final float V_LANCE = 19, V_CANON = 27;

    /** Tuyaux posés entre une source et un camion. Pas sauvegardés : le tuyau reste dans l'inventaire, on ne perd rien à les défaire. */
    private static final Map<UUID, Lien> LIENS = new HashMap<>();

    private record Lien(ServerLevel monde, Source source) {}

    private Pompiers() {}

    static void dit(ServerPlayer j, String s) {
        j.displayClientMessage(Component.literal(s), true);
    }

    public static void arret() {
        LIENS.clear();
        Reseau.arret();
    }

    // ------------------------------------------------------------ Branchements

    /** Clic sur un bloc avec un tuyau ou une lance. */
    static boolean branche(ServerPlayer j, ItemStack s, BlockPos p, Direction face) {
        ServerLevel l = j.serverLevel();
        BlockState b = l.getBlockState(p);
        if (!(b.getBlock() instanceof BorneBlock) && !estEau(l, p)) {
            if (!estEau(l, p.relative(face))) return false;
            p = p.relative(face);
        }
        if (!l.mayInteract(j, p)) return false;
        pose(j, s, new Source(null, p.immutable()));
        j.getCooldowns().addCooldown(s.getItem(), 5); // le même clic arrive une deuxième fois, en l'air
        dit(j, (b.getBlock() instanceof BorneBlock ? "Branché à la borne" : "Tuyau plongé dans l'eau") + (((TuyauItem) s.getItem()).lance ? " : garde le clic pour arroser" : " : clique sur le camion à remplir"));
        return true;
    }

    /** Tuyau plongé dans de l'eau que seul le joueur voit. */
    public static void plonge(ServerPlayer j, BlockPos p) {
        ItemStack s = j.getMainHandItem();
        if (s.getItem() instanceof TuyauItem && j.distanceToSqr(Vec3.atCenterOf(p)) < 64) branche(j, s, p, Direction.UP);
    }

    private static boolean estEau(ServerLevel l, BlockPos p) {
        if (l.getFluidState(p).is(FluidTags.WATER) || Reseau.vue(l, p)) return true;
        for (Direction d : Direction.values()) {
            var c = net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage.SIDED.find(l, p, d);
            if (c != null && c.supportsExtraction()) return true;
        }
        return false;
    }

    private static void pose(ServerPlayer j, ItemStack s, Source o) {
        s.addTagElement("source", o.ecrit());
        j.level().playSound(null, j.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, .8f, .8f);
    }

    static void debranche(ServerPlayer j, ItemStack s) {
        s.removeTagKey("source");
        s.removeTagKey("coule");
        dit(j, "Débranché");
        j.level().playSound(null, j.blockPosition(), SoundEvents.ARMOR_EQUIP_CHAIN, SoundSource.PLAYERS, .8f, .8f);
    }

    /** Objets dont le clic sur une citerne est pour nous. */
    public static boolean concerne(ItemStack s) {
        return s.getItem() instanceof TuyauItem || s.is(Items.WATER_BUCKET) || s.is(Items.BUCKET);
    }

    /** Citerne visée par ce joueur, plus proche que le bloc derrière, ou null. */
    public static EntityVehicleF_Physics vise(net.minecraft.world.entity.player.Player j) {
        Vec3 a = j.getEyePosition(), b = a.add(j.getLookAngle().scale(5));
        var r = mcinterface1201.WrapperWorld.getWrapperFor(j.level()).getMultipartEntityIntersect(new Point3D(a.x, a.y, a.z), new Point3D(b.x, b.y, b.z));
        return r == null ? null : Citerne.de(r.entity);
    }

    /** Un seau vidé dans la citerne ne doit pas aussi se vider par terre, derrière elle. */
    public static void enregistre() {
        net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((j, l, h) -> {
            ItemStack s = j.getItemInHand(h);
            boolean pris = concerne(s) && !j.isUsingItem() && !(s.getItem() instanceof TuyauItem t && t.lance && TuyauItem.source(s) != null) && vise(j) != null;
            return pris ? net.minecraft.world.InteractionResultHolder.fail(s) : net.minecraft.world.InteractionResultHolder.pass(s);
        });
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((j, l, h, hit) ->
                concerne(j.getItemInHand(h)) && vise(j) != null ? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
        Citerne.retireFumee();
    }

    /** Clic droit sur un véhicule, avant MTS. Vrai si le clic était pour la citerne. */
    public static boolean clic(AEntityE_Interactable<?> e, ServerPlayer j) {
        EntityVehicleF_Physics v = Citerne.de(e);
        if (v == null) return false;
        ItemStack s = j.getMainHandItem();
        ServerLevel l = j.serverLevel();
        if (s.is(Items.WATER_BUCKET)) {
            if (Citerne.capacite(v) - Citerne.eau(v) < Citerne.SEAU) dit(j, "Citerne pleine");
            else {
                Citerne.bouge(v, Citerne.SEAU);
                j.setItemInHand(InteractionHand.MAIN_HAND, ItemUtils.createFilledResult(s, j, new ItemStack(Items.BUCKET)));
                l.playSound(null, j.blockPosition(), SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 1, 1);
                dit(j, Citerne.jauge(v));
            }
            return true;
        }
        if (s.is(Items.BUCKET)) {
            if (Citerne.eau(v) < Citerne.SEAU) dit(j, "Il n'y a plus un seau d'eau dans la citerne");
            else {
                Citerne.bouge(v, -Citerne.SEAU);
                j.setItemInHand(InteractionHand.MAIN_HAND, ItemUtils.createFilledResult(s, j, new ItemStack(Items.WATER_BUCKET)));
                l.playSound(null, j.blockPosition(), SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 1, 1);
                dit(j, Citerne.jauge(v));
            }
            return true;
        }
        if (!(s.getItem() instanceof TuyauItem t)) return false;
        Source o = TuyauItem.source(s);
        if (t.lance) {
            if (o != null && v.uniqueUUID.equals(o.vehicule())) return true; // déjà branchée ici : on arrose par-dessus le camion
            pose(j, s, new Source(v.uniqueUUID, null));
            dit(j, "Lance branchée au camion. " + Citerne.jauge(v));
        } else if (LIENS.remove(v.uniqueUUID) != null) {
            dit(j, "Remplissage arrêté. " + Citerne.jauge(v));
            envoie(l);
        } else if (o == null) {
            pose(j, s, new Source(v.uniqueUUID, null));
            dit(j, "Branché sur ce camion : clique sur celui à remplir");
        } else if (v.uniqueUUID.equals(o.vehicule())) {
            debranche(j, s);
        } else {
            LIENS.put(v.uniqueUUID, new Lien(l, o));
            s.removeTagKey("source");
            dit(j, "Remplissage en cours. Reclique sur le camion avec le tuyau pour arrêter");
            j.level().playSound(null, j.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, .8f, .8f);
            envoie(l);
        }
        return true;
    }

    // ------------------------------------------------------------- Chaque tick

    public static void tick(MinecraftServer s) {
        int t = s.getTickCount();
        for (Iterator<Map.Entry<UUID, Lien>> i = LIENS.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<UUID, Lien> e = i.next();
            ServerLevel l = e.getValue().monde;
            Source o = e.getValue().source;
            EntityVehicleF_Physics v = Citerne.trouve(l, e.getKey());
            Vec3 a = v == null ? null : Citerne.raccord(v, new Vec3(v.position.x, v.position.y, v.position.z), 0), b = a == null ? null : o.point(l, a, 0);
            String fin = null;
            if (b == null) fin = "Tuyau débranché";
            else if (a.distanceTo(b) > LONG) fin = "Le tuyau s'est décroché : le camion est parti trop loin";
            else {
                int place = Citerne.capacite(v) - Citerne.eau(v);
                if (place <= 0) fin = "Citerne pleine";
                else {
                    int debit = o.vehicule() != null || l.getBlockState(o.pos()).getBlock() instanceof BorneBlock ? BORNE : CUVE;
                    int n = o.prend(l, Math.min(place, debit));
                    if (n > 0) Citerne.bouge(v, n);
                    if (t % 20 == 0) {
                        for (ServerPlayer j : l.getPlayers(p -> p.distanceToSqr(a) < 12 * 12)) dit(j, n > 0 ? "Remplissage. " + Citerne.jauge(v) : "Pas d'eau au bout du tuyau");
                        if (n > 0) l.playSound(null, a.x, a.y, a.z, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, .5f, 1.3f);
                    }
                }
            }
            if (fin != null) {
                i.remove();
                for (ServerPlayer j : l.getPlayers(p -> a == null || p.distanceToSqr(a) < 24 * 24)) dit(j, fin);
                envoie(l);
            }
        }
        if (t % 40 == 0) for (ServerLevel l : s.getAllLevels()) if (LIENS.values().stream().anyMatch(x -> x.monde == l)) envoie(l);

        for (ServerLevel l : s.getAllLevels()) for (EntityVehicleF_Physics v : MtsBridge.vehicles(l)) {
            if (Citerne.capacite(v) == 0) continue;
            Point3D[] c = Citerne.canon(v, true);
            boolean coule = c != null && Citerne.bouge(v, -CANON) < 0;
            var k = v.getOrCreateVariable("canon_coule");
            if (k.isActive != coule) k.setTo(coule ? 1 : 0, true);
            if (coule) arrose(l, new Vec3(c[0].x, c[0].y, c[0].z), new Vec3(c[1].x, c[1].y, c[1].z), V_CANON, 2.2);
        }
    }

    /** Envoie les tuyaux posés de ce monde ; un joueur qui arrive les reçoit au plus tard deux secondes après. */
    private static void envoie(ServerLevel l) {
        List<TuyauxPacket.Tuyau> q = new ArrayList<>();
        LIENS.forEach((id, x) -> {
            if (x.monde == l) q.add(new TuyauxPacket.Tuyau(id, x.source));
        });
        for (ServerPlayer j : PlayerLookup.world(l)) ModNetwork.sendTo(j, new TuyauxPacket(q));
    }

    // ------------------------------------------------------------------ Lance

    static void coule(ItemStack s, boolean oui) {
        if (oui != (s.hasTag() && s.getTag().getBoolean("coule"))) s.getOrCreateTag().putBoolean("coule", oui);
    }

    /** Un tick de lance ouverte. */
    static void lance(ServerPlayer j, ItemStack s) {
        ServerLevel l = j.serverLevel();
        Source o = TuyauItem.source(s);
        Vec3 a = o == null ? null : o.point(l, j.position(), 0);
        if (a == null || a.distanceTo(j.position()) > LONG) {
            coule(s, false);
            if (o != null) {
                debranche(j, s);
                dit(j, a == null ? "La lance n'est plus branchée" : "Tuyau trop court : " + (int) LONG + " blocs au plus");
            }
            j.stopUsingItem();
            return;
        }
        boolean eau = o.prend(l, LANCE) > 0;
        coule(s, eau);
        if (!eau) {
            if (j.tickCount % 20 == 0) dit(j, "Pas d'eau");
            return;
        }
        if (o.vehicule() != null && j.tickCount % 10 == 0) {
            EntityVehicleF_Physics v = Citerne.trouve(l, o.vehicule());
            if (v != null) dit(j, Citerne.jauge(v));
        }
        arrose(l, buse(j, 1), j.getLookAngle(), V_LANCE, 1.6);
    }

    /** Bout de la lance, devant l'épaule droite. */
    public static Vec3 buse(net.minecraft.world.entity.player.Player j, float p) {
        Vec3 r = j.getViewVector(p), cote = r.cross(new Vec3(0, 1, 0));
        cote = cote.lengthSqr() < 1e-4 ? Vec3.ZERO : cote.normalize().scale(j.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? .32 : -.32);
        return j.getEyePosition(p).add(r.scale(.95)).add(cote).add(0, -.32, 0);
    }

    /**
     * Suit le jet comme le dessin de Flowcraft (même départ, même vitesse, même gravité), éteint ce qu'il traverse et ce qu'il touche.
     * C'est le serveur qui éteint : le résultat est le même pour tout le monde.
     */
    private static void arrose(ServerLevel l, Vec3 p, Vec3 d, float v, double rayon) {
        d = d.normalize().scale(v);
        Vec3 q = p;
        for (double t = .02; t < 3; t += .5 / v) {
            Vec3 n = new Vec3(p.x + d.x * t, p.y + d.y * t - 4.905 * t * t, p.z + d.z * t);
            BlockPos c = BlockPos.containing(n);
            if (!l.isLoaded(c)) return;
            BlockState s = l.getBlockState(c);
            q = n;
            if (feu(s)) eteint(l, c, s);
            if (!s.getFluidState().isEmpty()) break;
            boolean touche = false;
            for (AABB b : s.getCollisionShape(l, c).toAabbs()) touche |= b.contains(n.x - c.getX(), n.y - c.getY(), n.z - c.getZ());
            if (touche) break;
        }
        int r = (int) Math.ceil(rayon);
        BlockPos c = BlockPos.containing(q);
        for (BlockPos b : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
            BlockState s = l.getBlockState(b);
            // Les flammes tombent en quelques passages, pas toutes d'un coup.
            if (feu(s) && b.distToCenterSqr(q) <= (rayon + .5) * (rayon + .5) && l.random.nextInt(3) == 0) eteint(l, b.immutable(), s);
        }
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new AABB(p, q).inflate(.6).minmax(AABB.ofSize(q, 3, 3, 3)), LivingEntity::isOnFire))
            if (e.getBoundingBox().inflate(1).distanceToSqr(q) < 4) e.clearFire();
    }

    private static boolean feu(BlockState s) {
        return s.is(BlockTags.FIRE) || s.getBlock() instanceof CampfireBlock && s.getValue(CampfireBlock.LIT);
    }

    private static void eteint(ServerLevel l, BlockPos p, BlockState s) {
        if (s.getBlock() instanceof CampfireBlock) l.setBlock(p, s.setValue(CampfireBlock.LIT, false), 3);
        else l.removeBlock(p, false);
        l.sendParticles(ParticleTypes.CLOUD, p.getX() + .5, p.getY() + .4, p.getZ() + .5, 5, .25, .2, .25, .02);
        if (l.random.nextInt(3) == 0) l.playSound(null, p, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .4f, 2.2f + l.random.nextFloat() * .5f);
    }

}

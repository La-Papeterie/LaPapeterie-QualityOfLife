package com.minephone.immo.client;

import com.minephone.client.ClientPhone;
import com.minephone.immo.Logements.Zone;
import com.minephone.immo.MetreItem;
import com.minephone.item.PhoneItem;
import com.minephone.network.Net;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Logements connus du client, ouverture de l'appli Immobilier et zones montrées avec le mètre laser. */
public final class ClientImmo {
    private ClientImmo() {}

    public static final List<CompoundTag> logements = new ArrayList<>(), agences = new ArrayList<>();
    public static boolean mairie;
    /** Page à montrer à la prochaine ouverture du téléphone, demandée par un clic sur un panneau ou avec le mètre. */
    private static String[] demande;
    private static long depuis;

    public static void init() {
        MetreItem.ouvre = () -> ouvre("immobilier", "nouveau");
        com.minephone.services.Auto.diagnostic = () -> ouvre("auto", "diag");
        com.minephone.immo.PanneauBlock.ouvre = id -> {
            if (id == 0) Minecraft.getInstance().player.displayClientMessage(Component.literal("Aucun logement à côté : mesure-le avec le mètre laser"), true);
            else ouvre("immobilier", String.valueOf(id));
        };
        com.minephone.immo.Logements.visiteurClient = p -> {
            CompoundTag l = autour(p);
            return l != null && l.getBoolean("occupe") && !l.getBoolean("habite");
        };
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((p, w, h, hit) -> {
            if (w.isClientSide && h == net.minecraft.world.InteractionHand.MAIN_HAND
                    && BuiltInRegistries.BLOCK.getKey(w.getBlockState(hit.getBlockPos()).getBlock()).toString().equals("malisisdoors:doorbell")) envoie("immo_sonne", hit.getBlockPos());
            return InteractionResult.PASS;
        });
    }

    public static void reset() {
        logements.clear();
        agences.clear();
        demande = null;
    }

    public static void update(CompoundTag t) {
        logements.clear();
        agences.clear();
        for (Tag x : t.getList("l", Tag.TAG_COMPOUND)) logements.add((CompoundTag) x);
        for (Tag x : t.getList("agences", Tag.TAG_COMPOUND)) agences.add((CompoundTag) x);
        mairie = t.getBoolean("mairie");
    }

    public static CompoundTag get(long id) {
        for (CompoundTag l : logements) if (l.getLong("id") == id) return l;
        return null;
    }

    private static boolean ici(CompoundTag l) {
        var w = Minecraft.getInstance().level;
        return w != null && w.dimension().location().toString().equals(l.getString("dim"));
    }

    /** Même règle que le serveur : dedans, sinon le plus proche à moins de 2 blocs. */
    private static CompoundTag autour(BlockPos p) {
        CompoundTag r = null;
        double min = com.minephone.immo.Logements.BOITE + 1;
        for (CompoundTag l : logements) {
            double d = ici(l) ? com.minephone.immo.Logements.zone(l).distance(p) : 1e9;
            if (d < min) {
                min = d;
                r = l;
            }
        }
        return r;
    }

    private static void envoie(String a, BlockPos p) {
        CompoundTag t = ClientPhone.action(a);
        t.putLong("pos", p.asLong());
        Net.toServer(t);
    }

    public static void poste(BlockPos p) {
        envoie("immo_poste", p);
    }

    static void action(String a, long id) {
        CompoundTag t = ClientPhone.action(a);
        t.putLong("id", id);
        Net.toServer(t);
    }

    /** Demande au serveur d'ouvrir le téléphone, qui s'ouvrira sur cette page de cette appli. */
    private static void ouvre(String appli, String page) {
        var p = Minecraft.getInstance().player;
        if (!p.getInventory().hasAnyMatching(s -> s.getItem() instanceof PhoneItem)) {
            p.displayClientMessage(Component.literal("Prends ton téléphone : tout se passe dans l'appli"), true);
            return;
        }
        demande = new String[]{appli, page};
        depuis = System.currentTimeMillis();
        Net.toServer(ClientPhone.action("open"));
    }

    /** Appli et page demandées il y a moins de 3 secondes, ou null. */
    public static String[] demande() {
        String[] d = demande;
        demande = null;
        return d == null || System.currentTimeMillis() - depuis > 3000 ? null : d;
    }

    static String distance(CompoundTag l) {
        var p = Minecraft.getInstance().player;
        return !ici(l) ? "autre monde" : com.minephone.client.Gps.distanceText((int) Math.hypot(l.getInt("px") - p.getX(), l.getInt("pz") - p.getZ()));
    }

    static void itineraire(CompoundTag l) {
        if (ici(l)) com.minephone.client.Gps.start(l.getInt("px"), l.getInt("py"), l.getInt("pz"), l.getString("nom"));
        else ClientPhone.notify("immobilier", "Immobilier", "Ce logement est dans un autre monde");
    }

    /** Mètre laser en main : la zone mesurée en jaune, les logements déjà enregistrés en bleu. */
    public static void zones(WorldRenderContext e) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getMainHandItem().getItem() instanceof MetreItem || mc.player.getOffhandItem().getItem() instanceof MetreItem)) return;
        Vec3 cam = e.camera().getPosition();
        PoseStack ps = e.matrixStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        var buf = mc.renderBuffers().bufferSource();
        var vc = buf.getBuffer(RenderType.lines());
        for (CompoundTag l : logements) {
            Zone z = com.minephone.immo.Logements.zone(l);
            if (ici(l) && z.distance(mc.player.blockPosition()) < 96 * 96) LevelRenderer.renderLineBox(ps, vc, boite(z.a(), z.b()), .3f, .65f, 1, .9f);
        }
        BlockPos[] m = MetreItem.mesure(mc.player);
        if (m != null) {
            BlockPos b = m[1] != null ? m[1] : mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult h ? h.getBlockPos() : m[0];
            Zone z = Zone.de(m[0], b);
            LevelRenderer.renderLineBox(ps, vc, boite(z.a(), z.b()), 1, .82f, .15f, 1);
        }
        buf.endBatch(RenderType.lines());
        ps.popPose();
    }

    private static AABB boite(BlockPos a, BlockPos b) {
        return new AABB(a.getX(), a.getY(), a.getZ(), b.getX() + 1, b.getY() + 1, b.getZ() + 1).inflate(.01);
    }
}

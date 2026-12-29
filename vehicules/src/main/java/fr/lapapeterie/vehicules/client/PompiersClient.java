package fr.lapapeterie.vehicules.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import fr.lapapeterie.vehicules.network.EauVuePacket;
import fr.lapapeterie.vehicules.network.ModNetwork;
import fr.lapapeterie.vehicules.network.TuyauxPacket;
import fr.lapapeterie.vehicules.pompiers.Citerne;
import fr.lapapeterie.vehicules.pompiers.Pompiers;
import fr.lapapeterie.vehicules.pompiers.Source;
import fr.lapapeterie.vehicules.pompiers.TuyauItem;
import minecrafttransportsimulator.baseclasses.Point3D;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Tuyaux et jets des pompiers, côté joueur. Ce que contient l'eau simulée de Flowcraft n'est connu qu'ici : on le dit au serveur. */
public final class PompiersClient {
    private static final boolean FLOWCRAFT = FabricLoader.getInstance().isModLoaded("flowcraft");
    private static final ResourceLocation TOILE = new ResourceLocation(LaPapeterieVehicules.MODID, "textures/entity/tuyau_pompier.png");
    private static List<TuyauxPacket.Tuyau> tuyaux = List.of();
    /** Eau prise dans la simulation, en millibuckets, pour chaque case d'où elle sort. */
    private static final Map<BlockPos, Integer> PRISE = new HashMap<>();
    private static int t;

    private PompiersClient() {}

    public static void recoit(List<TuyauxPacket.Tuyau> l) {
        tuyaux = l;
    }

    public static void oublie() {
        tuyaux = List.of();
        PRISE.clear();
    }

    private static ItemStack tenu(Player j) {
        return j.getMainHandItem().getItem() instanceof TuyauItem ? j.getMainHandItem() : j.getOffhandItem().getItem() instanceof TuyauItem ? j.getOffhandItem() : ItemStack.EMPTY;
    }

    private static boolean coule(ItemStack s) {
        return s.getItem() instanceof TuyauItem x && x.lance && s.hasTag() && s.getTag().getBoolean("coule");
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        t++;
        if (!FLOWCRAFT) return;
        ItemStack s = tenu(mc.player);
        Source o = TuyauItem.source(s);
        if (o != null && o.pos() != null) regarde(mc, o.pos(), coule(s) && mc.player.isUsingItem() ? 25 : 0);
        for (TuyauxPacket.Tuyau x : tuyaux) if (x.source().pos() != null) {
            EntityVehicleF_Physics v = Citerne.trouve(mc.level, x.camion());
            boolean borne = mc.level.getBlockState(x.source().pos()).getBlock() instanceof fr.lapapeterie.vehicules.pompiers.BorneBlock;
            // Un seul joueur vide l'eau : le plus proche.
            if (v != null && mc.level.getNearestPlayer(v.position.x, v.position.y, v.position.z, 48, false) == mc.player) regarde(mc, x.source().pos(), borne ? 120 : 60);
        }
    }

    /** Première case d'eau simulée sur la ligne de visée, avant le premier bloc plein. */
    public static void cherche(Player j) {
        if (!FLOWCRAFT) return;
        Vec3 a = j.getEyePosition(), d = j.getLookAngle();
        for (double k = 0; k < 5; k += .1) {
            BlockPos p = BlockPos.containing(a.add(d.scale(k)));
            if (j.level().getBlockState(p).getBlock() instanceof fr.lapapeterie.vehicules.pompiers.BorneBlock) return;
            if (fr.lapapeterie.vehicules.pompiers.compat.BorneEau.simulee(j.level(), p, false)) {
                ModNetwork.sendToServer(new EauVuePacket(p, true));
                return;
            }
            if (j.level().getBlockState(p).isSolidRender(j.level(), p)) return;
        }
    }

    private static void regarde(Minecraft mc, BlockPos p, int debit) {
        int n = PRISE.merge(p, debit, Integer::sum);
        boolean prise = n >= 900;
        if (prise) PRISE.put(p, n - 900);
        if (t % 10 != 0 && !prise) return;
        if (fr.lapapeterie.vehicules.pompiers.compat.BorneEau.simulee(mc.level, p, prise)) ModNetwork.sendToServer(new EauVuePacket(p, false));
    }

    // ---------------------------------------------------------------- Dessin

    public static void dessine(WorldRenderContext c) {
        Level l = c.world();
        if (l == null || c.consumers() == null) return;
        float p = c.tickDelta();
        for (Player j : l.players()) {
            ItemStack s = tenu(j);
            Source o = TuyauItem.source(s);
            if (o == null) continue;
            boolean jet = coule(s) && j.isUsingItem();
            Vec3 main = jet || ((TuyauItem) s.getItem()).lance ? Pompiers.buse(j, p).subtract(j.getViewVector(p).scale(.6)).add(0, -.1, 0)
                    : j.getPosition(p).add(0, j.getBbHeight() * .55, 0).add(j.getViewVector(p).multiply(.4, 0, .4));
            Vec3 a = o.point(l, main, p);
            if (a != null && a.distanceTo(main) < Pompiers.LONG + 4) tuyau(c, l, a, main);
            if (jet && FLOWCRAFT) fr.lapapeterie.vehicules.pompiers.compat.BorneEau.jet(l, j.getUUID(), Pompiers.buse(j, p), j.getViewVector(p), Pompiers.V_LANCE, 420);
        }
        for (TuyauxPacket.Tuyau x : tuyaux) {
            EntityVehicleF_Physics v = Citerne.trouve(l, x.camion());
            if (v == null) continue;
            Vec3 b = x.source().point(l, new Vec3(v.position.x, v.position.y, v.position.z), p);
            if (b != null) tuyau(c, l, b, Citerne.raccord(v, b, p));
        }
        if (FLOWCRAFT) for (EntityVehicleF_Physics v : MtsBridge.vehiclesClient(l)) {
            if (Citerne.capacite(v) == 0 || !v.getOrCreateVariable("canon_coule").isActive) continue;
            Point3D[] k = Citerne.canon(v, false);
            if (k != null) fr.lapapeterie.vehicules.pompiers.compat.BorneEau.jet(l, v.uniqueUUID, new Vec3(k[0].x, k[0].y, k[0].z), new Vec3(k[1].x, k[1].y, k[1].z), Pompiers.V_CANON, 750);
        }
    }

    /** Tuyau posé au sol entre deux points : il descend vite, suit le terrain et remonte à l'autre bout. */
    private static void tuyau(WorldRenderContext c, Level l, Vec3 a, Vec3 b) {
        trace(c.matrixStack().last(), c.consumers().getBuffer(RenderType.entitySolid(TOILE)), l, c.camera().getPosition(), a, b, .055, -1);
    }

    /** @param cam origine du repère de {@code m}, dans le monde */
    public static void trace(PoseStack.Pose m, VertexConsumer v, Level l, Vec3 cam, Vec3 a, Vec3 b, double rayon, int argb) {
        double d = a.distanceTo(b);
        int n = Math.max(6, Math.min(72, (int) (d * 2.5)));
        Vec3[] q = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            double k = (double) i / n, bord = Math.min(k, 1 - k) * d;
            Vec3 e = a.lerp(b, k);
            double y = e.y - Math.min(bord * 1.6, 3) * Math.min(1, d / 3);
            // Un léger serpentin, nul aux bouts : un tuyau plein n'est jamais tout droit.
            double w = Math.sin(k * d * .8) * Math.min(.35, bord * .12);
            Vec3 cote = new Vec3(b.z - a.z, 0, a.x - b.x).normalize().scale(w);
            q[i] = new Vec3(e.x + cote.x, Math.max(y, Math.min(sol(l, e.x + cote.x, e.y, e.z + cote.z) + rayon + .005, e.y + bord)), e.z + cote.z); // jamais soulevé à ses bouts
        }
        for (int r = 0; r < 2; r++) for (int i = 1; i < n; i++) q[i] = new Vec3(q[i].x, (q[i - 1].y + 2 * q[i].y + q[i + 1].y) / 4, q[i].z);
        float dv = 0;
        for (int i = 0; i < n; i++) {
            Vec3 dir = q[Math.min(i + 1, n)].subtract(q[Math.max(i - 1, 0)]).normalize(), dir2 = q[Math.min(i + 2, n)].subtract(q[i]).normalize();
            Vec3 u1 = cote(dir), w1 = dir.cross(u1), u2 = cote(dir2), w2 = dir2.cross(u2);
            int lum1 = lumiere(l, q[i]), lum2 = lumiere(l, q[i + 1]);
            float dn = dv + (float) q[i].distanceTo(q[i + 1]) * 2;
            for (int k = 0; k < 6; k++) {
                double t0 = k * Math.PI / 3, t1 = (k + 1) * Math.PI / 3;
                sommet(v, m, q[i], u1, w1, t0, cam, k / 6f, dv, lum1, rayon, argb);
                sommet(v, m, q[i], u1, w1, t1, cam, (k + 1) / 6f, dv, lum1, rayon, argb);
                sommet(v, m, q[i + 1], u2, w2, t1, cam, (k + 1) / 6f, dn, lum2, rayon, argb);
                sommet(v, m, q[i + 1], u2, w2, t0, cam, k / 6f, dn, lum2, rayon, argb);
            }
            dv = dn;
        }
    }

    private static Vec3 cote(Vec3 d) {
        Vec3 u = d.cross(new Vec3(0, 1, 0));
        return u.lengthSqr() < 1e-5 ? new Vec3(1, 0, 0) : u.normalize();
    }

    private static void sommet(VertexConsumer v, PoseStack.Pose m, Vec3 p, Vec3 u, Vec3 w, double t, Vec3 cam, float tu, float tv, int lum, double rayon, int argb) {
        Vec3 n = u.scale(Math.cos(t)).add(w.scale(Math.sin(t)));
        v.vertex(m.pose(), (float) (p.x + n.x * rayon - cam.x), (float) (p.y + n.y * rayon - cam.y), (float) (p.z + n.z * rayon - cam.z)).color(argb).uv(tu, tv)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(lum).normal(m.normal(), (float) n.x, (float) n.y, (float) n.z).endVertex();
    }

    private static int lumiere(Level l, Vec3 p) {
        return LevelRenderer.getLightColor(l, BlockPos.containing(p.x, p.y + .3, p.z));
    }

    /** Dessus du sol sous ce point, à trois blocs au plus. */
    private static double sol(Level l, double x, double y, double z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int h = (int) Math.floor(y + .2);
        for (int i = h; i >= h - 4; i--) {
            VoxelShape s = l.getBlockState(p.set((int) Math.floor(x), i, (int) Math.floor(z))).getCollisionShape(l, p);
            if (!s.isEmpty()) return Math.min(i + s.max(Direction.Axis.Y), y + .4);
        }
        return -1e9;
    }

    /** Jauge de la citerne visée avec un seau, un tuyau ou une lance, ou de celle qu'on conduit. */
    public static void jauge(GuiGraphics g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;
        EntityVehicleF_Physics v = null;
        for (EntityVehicleF_Physics x : MtsBridge.vehiclesClient(mc.level)) if (Citerne.capacite(x) > 0 && mc.player.getUUID().equals(MtsBridge.driver(x))) v = x;
        if (v == null && Pompiers.concerne(mc.player.getMainHandItem())) v = Pompiers.vise(mc.player);
        if (v == null) return;
        String s = Citerne.jauge(v);
        int lw = Math.max(90, mc.font.width(s)), x = (w - lw) / 2, y = h - 96;
        g.fill(x - 5, y - 4, x + lw + 5, y + 16, 0xB0101418);
        g.drawString(mc.font, s, (w - mc.font.width(s)) / 2, y, 0xFFFFFFFF, false);
        g.fill(x, y + 11, x + lw, y + 13, 0xFF2A2F36);
        g.fill(x, y + 11, x + (int) ((long) lw * Citerne.eau(v) / Citerne.capacite(v)), y + 13, 0xFF3A9BE8);
    }
}

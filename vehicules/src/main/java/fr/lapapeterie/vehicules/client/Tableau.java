package fr.lapapeterie.vehicules.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import fr.lapapeterie.qualityoflife.client.Champ;
import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.mts.Habitacle;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.entities.instances.PartSeat;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Le compteur de chaque voiture sur son tableau de bord, à la place des instruments du pack (cachés par {@code InstrumentTableauMixin}).
 * Seules les voitures les plus proches ont une image vivante ; les autres montrent un écran éteint.
 */
public final class Tableau {
    private static final int PX = 3, L = CompteurArt.L * PX, H = CompteurArt.H * PX, NOIR = 0xFF08090B, PLEIN = 0xF000F0;
    private static final double LOIN = 40, PRES = 16;
    private static final float FORME = (float) CompteurArt.L / CompteurArt.H;

    /** Une image hors écran, prêtée à une voiture tant qu'elle est parmi les plus proches. */
    private static final class Place {
        final ResourceLocation id;
        final Cadran cadran = new Cadran();
        TextureTarget cible;
        EntityVehicleF_Physics voiture;
        boolean prete;
        long vue, image;
        double loin;

        Place(int n) {
            id = new ResourceLocation("lapapeterie_vehicules", "dynamic/tableau_" + n);
        }

        /** Distance de sa voiture ; libre : infinie. */
        double reste(long t) {
            return voiture == null || t - vue > 500 ? Double.MAX_VALUE : loin;
        }
    }

    private record Vu(EntityVehicleF_Physics v, Habitacle.Compteur c, Vec3[] q, Vec3 n, Habitacle.Pose p, double loin) {}

    private static final Place[] PLACES = new Place[6];
    private static boolean panne;

    static {
        for (int i = 0; i < PLACES.length; i++) PLACES[i] = new Place(i);
    }

    private Tableau() {}

    /** Cet instrument du pack est remplacé par notre compteur. */
    public static boolean cache(Object entite, int instrument) {
        if (!(entite instanceof EntityVehicleF_Physics v)) return false;
        Habitacle h = Habitacle.de(v);
        if (h == null || h.compteur == null) return false;
        for (int i : h.compteur.caches()) if (i == instrument) return true;
        return false;
    }

    static void oublie() {
        for (Place p : PLACES) {
            p.voiture = null;
            p.prete = false;
        }
    }

    static void tick() {
        long t = System.currentTimeMillis();
        for (Place p : PLACES) {
            if (p.voiture == null) continue;
            if (!p.voiture.isValid || t - p.vue > 2000) {
                p.voiture = null;
                p.prete = false;
            } else p.cadran.lit(p.voiture, conduite(p.voiture));
        }
    }

    private static boolean conduite(EntityVehicleF_Physics v) {
        return v == CarPlayVue.voiture() && CarPlayVue.siege() instanceof PartSeat s && Compteur.remplace(v, s);
    }

    // ---------------------------------------------------------------- dans le monde

    public static void dessine(WorldRenderContext c) {
        if (Champ.ombre() || c.consumers() == null || c.world() == null) return;
        Vec3 cam = c.camera().getPosition();
        List<Vu> vus = new ArrayList<>();
        for (EntityVehicleF_Physics v : MtsBridge.vehiclesClient(c.world())) {
            double loin = MtsBridge.position(v).distanceTo(cam);
            if (loin > LOIN) continue;
            Habitacle h = Habitacle.de(v);
            if (h == null || h.compteur == null || !visible(v)) continue;
            Habitacle.Pose p = Habitacle.Pose.de(v, c.tickDelta());
            Vec3[] q = CarPlayVue.coins(h.compteur.ecran(), p, cam);
            Vec3 n = CarPlayVue.normale(q);
            if (n.dot(q[0]) > 0 && !h.compteur.ecran().pose() || !Champ.voit(new AABB(q[0].add(cam), q[2].add(cam)).inflate(.2))) continue;
            vus.add(new Vu(v, h.compteur, q, n, p, v == CarPlayVue.voiture() ? 0 : loin));
        }
        vus.sort(Comparator.comparingDouble(Vu::loin));
        places(vus);
        PoseStack.Pose m = c.matrixStack().last();
        for (Vu u : vus) {
            int lum = LevelRenderer.getLightColor(c.world(), BlockPos.containing(u.q[0].add(cam)));
            if (u.c.ecran().pose()) CarPlayVue.coque(c, m, u.q, u.n, lum);
            if (u.n.dot(u.q[0]) > 0) continue;
            Vec3[] fond = u.c.fond() == null ? u.q : CarPlayVue.coins(u.c.fond(), u.p, cam);
            CarPlayVue.quad(c.consumers().getBuffer(RenderType.entitySolid(CarPlayVue.BLANC)), m, fond, u.n, NOIR, lum);
            Place p = place(u.v);
            if (p == null || !p.prete) continue;
            // l'image garde ses proportions au milieu de l'emplacement, à peine devant le fond
            double large = u.q[1].distanceTo(u.q[0]), haut = u.q[3].distanceTo(u.q[0]), k = Math.min(1, haut * FORME / large), l = Math.min(1, large / FORME / haut);
            Vec3 o = u.q[0].add(u.q[2]).scale(.5).add(u.n.scale(.0012)), x = u.q[1].subtract(u.q[0]).scale(k / 2), y = u.q[0].subtract(u.q[3]).scale(l / 2);
            Vec3[] i = {o.subtract(x).add(y), o.add(x).add(y), o.add(x).subtract(y), o.subtract(x).subtract(y)};
            CarPlayVue.quad(c.consumers().getBuffer(RenderType.entityCutoutNoCull(p.id)), m, i, u.n, 0xFFFFFFFF, PLEIN);
        }
    }

    /** Tri grossier, avant tout calcul de position : le véhicule entier, remorques longues comprises. */
    static boolean visible(EntityVehicleF_Physics v) {
        Vec3 o = MtsBridge.position(v);
        return Champ.voit(new AABB(o, o).inflate(16));
    }

    private static Place place(EntityVehicleF_Physics v) {
        for (Place p : PLACES) if (p.voiture == v) return p;
        return null;
    }

    /** Prête une image aux voitures les plus proches. Les glaces des rétroviseurs montrent d'autres voitures dans la même image : une place vue à l'instant ne se reprend que pour une voiture nettement plus proche. */
    private static void places(List<Vu> vus) {
        long t = System.currentTimeMillis();
        for (Vu u : vus) {
            if (u.loin > PRES) return;
            Place p = place(u.v);
            if (p == null) {
                for (Place q : PLACES) if (p == null || q.reste(t) > p.reste(t)) p = q;
                if (p.reste(t) < u.loin + 3) continue;
                p.voiture = u.v;
                p.prete = false;
                p.cadran.lit(u.v, conduite(u.v));
            }
            p.vue = t;
            p.loin = u.loin;
        }
    }

    // ---------------------------------------------------------------- hors écran

    /** En fin d'image, comme l'écran CarPlay. Les images changent au plus une à la fois, sauf celle de notre voiture. */
    static void images() {
        long t = System.currentTimeMillis();
        boolean fait = false;
        for (Place p : PLACES) {
            if (p.voiture == null || t - p.vue > 300) continue;
            boolean mienne = p.voiture == CarPlayVue.voiture();
            if (!mienne && p.prete && t - p.image < 100) continue;
            // l'écriture du texte coûte bien plus que les aiguilles : dix fois par seconde suffisent
            boolean ecrit = !p.prete || p.cadran.perime(PX) && t - p.image >= 100;
            if (!ecrit && p.prete && p.cadran.immobile()) continue; // voiture garée : rien ne bouge
            if (ecrit && !p.cadran.grave(PX)) continue;
            if (ecrit && !mienne) {
                if (fait) continue;
                fait = true;
            }
            if (ecrit) {
                p.cadran.prepare(PX);
                p.image = t;
            } else if (!mienne) p.image = t;
            image(p);
        }
    }

    private static void image(Place p) {
        Minecraft mc = Minecraft.getInstance();
        if (p.cible == null) {
            TextureTarget cible = p.cible = new TextureTarget(L, H, true, Minecraft.ON_OSX);
            mc.getTextureManager().register(p.id, new AbstractTexture() {
                @Override public void load(ResourceManager rm) {}
                @Override public int getId() { return cible.getColorTextureId(); }
                @Override public void releaseId() {}
                // le rendu des entités remettrait un filtrage au plus proche : illisible de loin
                @Override public void setFilter(boolean blur, boolean mip) {}
            });
        }
        p.cible.setClearColor((NOIR >> 16 & 255) / 255f, (NOIR >> 8 & 255) / 255f, (NOIR & 255) / 255f, 1);
        p.cible.clear(Minecraft.ON_OSX);
        p.cible.bindWrite(true);
        Matrix4f proj = RenderSystem.getProjectionMatrix();
        VertexSorting tri = RenderSystem.getVertexSorting();
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, L, H, 0, 1000, 3000), VertexSorting.ORTHOGRAPHIC_Z);
        PoseStack mv = RenderSystem.getModelViewStack();
        mv.pushPose();
        mv.setIdentity();
        mv.translate(0, 0, -2000);
        RenderSystem.applyModelViewMatrix();
        try {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            GuiGraphics g = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
            p.cadran.dessine(g, PX);
            g.flush();
            p.prete = true;
        } catch (RuntimeException e) {
            if (!panne) LaPapeterieVehicules.LOGGER.warn("Compteur du tableau de bord : dessin impossible", e);
            panne = true;
        } finally {
            RenderSystem.disableBlend();
            // image opaque : posée dans le monde, une transparence laisserait voir l'instrument d'origine
            RenderSystem.colorMask(false, false, false, true);
            RenderSystem.clearColor(0, 0, 0, 1);
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.colorMask(true, true, true, true);
            mv.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(proj, tri);
            RenderSystem.bindTexture(p.cible.getColorTextureId());
            GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 5);
            GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_LOD_BIAS, -.7f);
            mc.getMainRenderTarget().bindWrite(true);
        }
    }
}

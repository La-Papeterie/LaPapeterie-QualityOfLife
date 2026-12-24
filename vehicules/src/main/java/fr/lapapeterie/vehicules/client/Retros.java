package fr.lapapeterie.vehicules.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import fr.lapapeterie.qualityoflife.client.Champ;
import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.mts.Habitacle;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import mcinterface1201.InterfaceRender;
import fr.lapapeterie.qualityoflife.mixin.RenduMtsAccess;
import mcinterface1201.WrapperWorld;
import minecrafttransportsimulator.baseclasses.Point3D;
import minecrafttransportsimulator.entities.components.AEntityC_Renderable;
import minecrafttransportsimulator.entities.instances.APart;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/**
 * Rétroviseurs de la voiture où est le joueur. Le jeu n'est pas dessiné une deuxième fois (images par seconde divisées, shaders perturbés) :
 * un petit rendu à part garde ses propres morceaux de terrain derrière la voiture, et y ajoute les véhicules et les êtres vivants.
 */
public final class Retros {
    private static final int PORTEE = 64, HAUT = 176, IMAGE_MS = 90, GARDE_S = 40, REPOS_MS = 200;
    /** Temps de préparation du terrain par image, en nanosecondes. */
    private static final long BUDGET = 1_500_000;

    private static final class Morceau {
        VertexBuffer tampon;
        int x, y, z;
        long fait;
    }

    private static final class Vue {
        TextureTarget cible;
        ResourceLocation tex;
        long dessinee, vue;
    }

    private static final Long2ObjectOpenHashMap<Morceau> TERRAIN = new Long2ObjectOpenHashMap<>();
    private static final Vue[] VUES = {new Vue(), new Vue(), new Vue()};
    private static final BufferBuilder FABRIQUE = new BufferBuilder(1 << 18);
    private static ClientLevel monde;
    /** Rien à préparer jusqu'à cette heure : inutile de tout reparcourir à chaque image. */
    private static long repos;
    private static boolean panne;
    public static boolean actifs = true;

    private Retros() {}

    private static int rang(char c) {
        return c == 'g' ? 0 : c == 'c' ? 1 : 2;
    }

    public static void vide() {
        for (Morceau m : TERRAIN.values()) if (m.tampon != null) m.tampon.close();
        TERRAIN.clear();
        monde = null;
    }

    // ---------------------------------------------------------------- pose de l'image sur la glace

    public static void dessine(WorldRenderContext c) {
        Minecraft mc = Minecraft.getInstance();
        EntityVehicleF_Physics v = CarPlayVue.voiture();
        if (!actifs || panne || v == null || Champ.ombre() || c.consumers() == null || !mc.options.getCameraType().isFirstPerson()) return;
        Habitacle h = Habitacle.de(v);
        if (h == null) return;
        Vec3 cam = c.camera().getPosition();
        Habitacle.Pose p = Habitacle.Pose.de(v, c.tickDelta());
        PoseStack.Pose m = c.matrixStack().last();
        for (Habitacle.Glace fixe : h.glaces) {
            Habitacle.Glace g = fixe.guidon() == null ? fixe : fixe.braque(DeuxRoues.braquage(v, c.tickDelta()));
            Vec3 o = p.monde(g.centre()).subtract(cam);
            if (!Champ.voit(AABB.ofSize(o.add(cam), .6, .6, .6))) continue;
            Vec3 r = p.monde(g.centre().copy().add(g.droite())).subtract(cam).subtract(o), u = p.monde(g.centre().copy().add(g.haut())).subtract(cam).subtract(o), n = r.cross(u).normalize();
            if (g.toit() > 0) coque(c, m, g, p, cam, o, r, u, n);
            Vue w = VUES[rang(g.cote())];
            w.vue = System.currentTimeMillis();
            if (w.dessinee == 0) continue;
            VertexConsumer b = c.consumers().getBuffer(RenderType.entityCutoutNoCull(w.tex));
            float[] f = g.forme();
            int k = f.length / 2;
            // éventail de quadrilatères ; l'image est retournée de gauche à droite, comme dans une vraie glace
            for (int i = 1; i + 1 < k; i += 2) for (int j : new int[]{0, i, i + 1, Math.min(i + 2, k - 1)}) {
                float x = f[j * 2], y = f[j * 2 + 1];
                CarPlayVue.sommet(b, m, o.add(r.scale(x)).add(u.scale(y)).add(n.scale(.003)), n, 1 - (x - g.x0()) / (g.x1() - g.x0()), (y - g.y0()) / (g.y1() - g.y0()), 0xFFFFFFFF, 0xF000F0);
            }
        }
    }

    /** Rétroviseur ajouté aux voitures qui n'en ont pas : dos arrondi et tige jusqu'au toit. */
    private static void coque(WorldRenderContext c, PoseStack.Pose m, Habitacle.Glace g, Habitacle.Pose p, Vec3 cam, Vec3 o, Vec3 r, Vec3 u, Vec3 n) {
        VertexConsumer b = c.consumers().getBuffer(RenderType.entitySolid(CarPlayVue.BLANC));
        int lum = net.minecraft.client.renderer.LevelRenderer.getLightColor(c.world(), BlockPos.containing(o.add(cam)));
        float[] f = g.forme();
        int k = f.length / 2;
        Vec3[] a = new Vec3[k], d = new Vec3[k];
        for (int i = 0; i < k; i++) {
            float x = f[i * 2], y = f[i * 2 + 1];
            a[i] = o.add(r.scale(x + Math.signum(x) * .006)).add(u.scale(y + Math.signum(y) * .006)).add(n.scale(-.001));
            d[i] = o.add(r.scale(x * .82)).add(u.scale(y * .7)).add(n.scale(-.032));
        }
        for (int i = 0; i < k; i++) {
            int j = (i + 1) % k;
            Vec3 bord = a[i].add(a[j]).scale(.5).subtract(o).normalize();
            CarPlayVue.face(b, m, new Vec3[]{a[i], a[j], d[j], d[i]}, bord, 0xFF1A1B1E, lum);
        }
        for (int i = 1; i + 1 < k; i += 2) {
            CarPlayVue.face(b, m, new Vec3[]{a[0], a[i], a[i + 1], a[Math.min(i + 2, k - 1)]}, n, 0xFF141518, lum);
            CarPlayVue.face(b, m, new Vec3[]{d[Math.min(i + 2, k - 1)], d[i + 1], d[i], d[0]}, n.scale(-1), 0xFF1A1B1E, lum);
        }
        Vec3 bas = o.add(n.scale(-.025)), haut = p.monde(new Point3D(g.centre().x, g.toit() + .01, g.centre().z + .03)).subtract(cam), e = r.normalize().scale(.009), t = n.scale(.009);
        for (Vec3[] q : new Vec3[][]{{e, t}, {t, e.scale(-1)}, {e.scale(-1), t.scale(-1)}, {t.scale(-1), e}})
            CarPlayVue.face(b, m, new Vec3[]{bas.add(q[0]), bas.add(q[1]), haut.add(q[1]), haut.add(q[0])}, q[0].add(q[1]).normalize(), 0xFF1E1F23, lum);
    }

    // ---------------------------------------------------------------- image

    /** En fin d'image : prépare un peu de terrain, puis redessine la glace la plus en retard. */
    public static void refresh(float pt) {
        Minecraft mc = Minecraft.getInstance();
        EntityVehicleF_Physics v = CarPlayVue.voiture();
        long now = System.currentTimeMillis();
        if (panne) return;
        if (!actifs || v == null || mc.level == null || mc.player == null) {
            if (!TERRAIN.isEmpty()) vide();
            return;
        }
        Habitacle h = Habitacle.de(v);
        if (h == null || h.glaces.isEmpty()) return;
        if (monde != mc.level) {
            vide();
            monde = mc.level;
        }
        try {
            Habitacle.Pose p = Habitacle.Pose.de(v, pt);
            Vec3 arriere = p.direction(0, 0, -1), centre = p.monde(new Point3D(0, 1, h.arriere));
            prepare(mc, centre, arriere, now);
            Habitacle.Glace g = null;
            for (Habitacle.Glace x : h.glaces) {
                Vue w = VUES[rang(x.cote())];
                if (now - w.vue < 200 && now - w.dessinee >= IMAGE_MS && (g == null || w.dessinee < VUES[rang(g.cote())].dessinee)) g = x;
            }
            if (g != null) image(mc, v, h, p, g, pt, now);
        } catch (RuntimeException e) {
            panne = true;
            mc.getMainRenderTarget().bindWrite(true);
            LaPapeterieVehicules.LOGGER.warn("Rétroviseurs arrêtés", e);
        }
    }

    private static void image(Minecraft mc, EntityVehicleF_Physics v, Habitacle h, Habitacle.Pose p, Habitacle.Glace g, float pt, long now) {
        Vue w = VUES[rang(g.cote())];
        int large = Mth.clamp(Math.round(HAUT * g.proportion()), 64, 640);
        if (w.cible == null) {
            w.cible = new TextureTarget(large, HAUT, true, Minecraft.ON_OSX);
            w.cible.setFilterMode(GL11.GL_LINEAR);
            w.tex = new ResourceLocation(LaPapeterieVehicules.MODID, "dynamic/retro_" + g.cote());
            mc.getTextureManager().register(w.tex, new AbstractTexture() {
                @Override public void load(ResourceManager rm) {}
                @Override public int getId() { return w.cible.getColorTextureId(); }
                @Override public void releaseId() {}
                @Override public void setFilter(boolean blur, boolean mip) {}
            });
        } else if (w.cible.width != large) {
            w.cible.resize(large, HAUT, Minecraft.ON_OSX);
            w.cible.setFilterMode(GL11.GL_LINEAR);
        }
        boolean milieu = g.cote() == 'c';
        // Glaces bien réglées : on ne suit pas l'angle du modèle, qui montrerait souvent le plafond.
        double dehors = milieu ? 0 : Math.signum(g.centre().x) * .37;
        Vec3 oeil = p.monde(milieu ? new Point3D(0, g.centre().y - .1, h.arriere) : g.centre().copy().add(new Point3D(0, 0, -.08)));
        Vec3 d = p.direction(dehors, milieu ? -.05 : -.07, -1).normalize(), haut = p.direction(0, 1, 0);
        float ouverture = milieu ? Math.min(34, 52 / g.proportion()) : g.proportion() < 1 ? 46 : 34;
        Matrix4f vue = new Matrix4f().lookAt(0, 0, 0, (float) d.x, (float) d.y, (float) d.z, (float) haut.x, (float) haut.y, (float) haut.z);
        Matrix4f projection = new Matrix4f().setPerspective(ouverture * Mth.DEG_TO_RAD, (float) large / HAUT, .1f, PORTEE * 2);

        float[] brume = RenderSystem.getShaderFogColor().clone();
        float debut = RenderSystem.getShaderFogStart(), fin = RenderSystem.getShaderFogEnd();
        // couleur de l'horizon laissée par le monde qui vient d'être dessiné ; celle du ciel, plus haut, est trop foncée
        Vec3 ciel = brume[0] + brume[1] + brume[2] > .05f ? new Vec3(brume[0], brume[1], brume[2]) : mc.level.getSkyColor(oeil, pt);
        Matrix4f ancienne = RenderSystem.getProjectionMatrix(), mts = InterfaceRender.projectionMatrix;
        VertexSorting tri = RenderSystem.getVertexSorting();
        PoseStack mv = RenderSystem.getModelViewStack();
        mv.pushPose();
        mv.setIdentity();
        RenderSystem.applyModelViewMatrix();
        PoseStack ps = new PoseStack();
        ps.mulPoseMatrix(vue);
        ps.last().normal().set(vue);
        var gens = mc.getEntityRenderDispatcher();
        var tampons = mc.renderBuffers().bufferSource();
        try {
            w.cible.setClearColor((float) ciel.x, (float) ciel.y, (float) ciel.z, 1);
            w.cible.clear(Minecraft.ON_OSX);
            w.cible.bindWrite(true);
            RenderSystem.setProjectionMatrix(projection, VertexSorting.DISTANCE_TO_ORIGIN);
            InterfaceRender.projectionMatrix = projection;
            RenderSystem.setShaderFogStart(PORTEE * .55f);
            RenderSystem.setShaderFogEnd(PORTEE * .95f);
            RenderSystem.setShaderFogColor((float) ciel.x, (float) ciel.y, (float) ciel.z, 1);
            RenderSystem.enableDepthTest();
            terrain(oeil, vue, projection);
            Lighting.setupLevel(ps.last().pose());
            tampons.endBatch();
            gens.setRenderShadow(false);
            vehicules(mc, v, milieu, oeil, d, ps, tampons, pt);
            for (Entity e : mc.level.entitiesForRendering()) {
                if (!(e instanceof LivingEntity) || e.isInvisible() || e == mc.player || e.distanceToSqr(mc.player) > 48 * 48 || e.position().subtract(oeil).dot(d) < 0) continue;
                if (mcinterface1201.WrapperEntity.getWrapperFor(e).getEntityRiding() instanceof APart a && a.vehicleOn == v) continue;
                gens.render(e, Mth.lerp(pt, e.xOld, e.getX()) - oeil.x, Mth.lerp(pt, e.yOld, e.getY()) - oeil.y, Mth.lerp(pt, e.zOld, e.getZ()) - oeil.z, Mth.lerp(pt, e.yRotO, e.getYRot()), pt, ps, tampons, gens.getPackedLightCoords(e, pt));
            }
            tampons.endBatch();
            RenderSystem.colorMask(false, false, false, true);
            RenderSystem.clearColor(0, 0, 0, 1);
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.colorMask(true, true, true, true);
            w.dessinee = now;
        } finally {
            gens.setRenderShadow(true);
            RenderSystem.setShaderFogStart(debut);
            RenderSystem.setShaderFogEnd(fin);
            RenderSystem.setShaderFogColor(brume[0], brume[1], brume[2], brume[3]);
            InterfaceRender.projectionMatrix = mts;
            mv.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(ancienne, tri);
            Lighting.setupFor3DItems();
            mc.getMainRenderTarget().bindWrite(true);
        }
    }

    /** Seulement les véhicules visibles, et du nôtre la carrosserie dans les glaces extérieures : MTS passe l'essentiel de son temps sur les pièces. */
    private static void vehicules(Minecraft mc, EntityVehicleF_Physics v, boolean milieu, Vec3 oeil, Vec3 d, PoseStack ps, net.minecraft.client.renderer.MultiBufferSource tampons, float pt) {
        PoseStack pile = InterfaceRender.matrixStack;
        var sortie = InterfaceRender.renderBuffer;
        Point3D ecart = InterfaceRender.renderCameraOffset.copy();
        try {
            InterfaceRender.matrixStack = ps;
            InterfaceRender.renderBuffer = tampons;
            InterfaceRender.renderCameraOffset.set(oeil.x, oeil.y, oeil.z);
            for (AEntityC_Renderable e : WrapperWorld.getWrapperFor(mc.level).renderableEntities) {
                if (e == v ? milieu : e instanceof APart a && a.vehicleOn == v) continue;
                double x = e.position.x - oeil.x, y = e.position.y - oeil.y, z = e.position.z - oeil.z;
                if (e != v && (x * d.x + y * d.y + z * d.z < -5 || x * x + y * y + z * z > PORTEE * PORTEE)) continue;
                ps.pushPose();
                ps.translate(x, y, z);
                e.render(false, pt);
                ps.popPose();
            }
            RenduMtsAccess.envoie(pt, false);
        } finally {
            InterfaceRender.matrixStack = pile;
            InterfaceRender.renderBuffer = sortie;
            InterfaceRender.renderCameraOffset.set(ecart);
        }
    }

    // ---------------------------------------------------------------- terrain

    /** Comme le jeu : les réglages du shader une fois, puis seulement la place de chaque morceau. */
    private static void terrain(Vec3 oeil, Matrix4f vue, Matrix4f projection) {
        RenderType t = RenderType.cutoutMipped();
        t.setupRenderState();
        var s = RenderSystem.getShader();
        for (int i = 0; i < 12; i++) s.setSampler("Sampler" + i, RenderSystem.getShaderTexture(i));
        if (s.MODEL_VIEW_MATRIX != null) s.MODEL_VIEW_MATRIX.set(vue);
        if (s.PROJECTION_MATRIX != null) s.PROJECTION_MATRIX.set(projection);
        if (s.COLOR_MODULATOR != null) s.COLOR_MODULATOR.set(RenderSystem.getShaderColor());
        if (s.FOG_START != null) s.FOG_START.set(RenderSystem.getShaderFogStart());
        if (s.FOG_END != null) s.FOG_END.set(RenderSystem.getShaderFogEnd());
        if (s.FOG_COLOR != null) s.FOG_COLOR.set(RenderSystem.getShaderFogColor());
        if (s.FOG_SHAPE != null) s.FOG_SHAPE.set(RenderSystem.getShaderFogShape().getIndex());
        s.apply();
        var champ = new FrustumIntersection(new Matrix4f(projection).mul(vue), false);
        for (Morceau m : TERRAIN.values()) {
            if (m.tampon == null) continue;
            float x = (float) (m.x - oeil.x), y = (float) (m.y - oeil.y), z = (float) (m.z - oeil.z);
            if (!champ.testAab(x, y, z, x + 16, y + 16, z + 16)) continue;
            if (s.CHUNK_OFFSET != null) {
                s.CHUNK_OFFSET.set(x, y, z);
                s.CHUNK_OFFSET.upload();
            }
            m.tampon.bind();
            m.tampon.draw();
        }
        if (s.CHUNK_OFFSET != null) s.CHUNK_OFFSET.set(0f, 0f, 0f);
        s.clear();
        VertexBuffer.unbind();
        t.clearRenderState();
    }

    /** Construit les morceaux manquants, les plus proches d'abord, et jette ceux qu'on a laissés loin. */
    private static void prepare(Minecraft mc, Vec3 c, Vec3 arriere, long now) {
        if (now < repos) return;
        TERRAIN.values().removeIf(m -> {
            boolean loin = Math.abs(m.x + 8 - c.x) > PORTEE + 32 || Math.abs(m.z + 8 - c.z) > PORTEE + 32;
            if (loin && m.tampon != null) m.tampon.close();
            return loin;
        });
        long fin = System.nanoTime() + BUDGET;
        do {
            Morceau mieux = null;
            double note = 1e9;
            int cx = SectionPos.blockToSectionCoord(c.x), cz = SectionPos.blockToSectionCoord(c.z), r = PORTEE / 16;
            for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j++) {
                double dx = (cx + i) * 16 + 8 - c.x, dz = (cz + j) * 16 + 8 - c.z, dist = Math.sqrt(dx * dx + dz * dz), long_ = dx * arriere.x + dz * arriere.z;
                // derrière la voiture, dans un cône un peu plus large que ce que montrent les trois glaces
                if (dist > PORTEE + 8 || long_ < -20 || dist > 28 && long_ < dist * .55 || !mc.level.hasChunk(cx + i, cz + j)) continue;
                int bas = SectionPos.blockToSectionCoord(c.y - 20), sommet = SectionPos.blockToSectionCoord(Math.min(c.y + 34, mc.level.getHeight(Heightmap.Types.WORLD_SURFACE, (cx + i) * 16 + 8, (cz + j) * 16 + 8) + 14));
                for (int k = Math.max(bas, mc.level.getMinSection()); k <= Math.min(sommet, mc.level.getMaxSection() - 1); k++) {
                    double n = dist + Math.abs(k * 16 + 8 - c.y) * .7;
                    Morceau m = TERRAIN.get(SectionPos.asLong(cx + i, k, cz + j));
                    if (m != null) {
                        if (now - m.fait < GARDE_S * 1000L) continue;
                        n += 500; // à rafraîchir, quand tout le reste est prêt
                    }
                    if (n < note) {
                        note = n;
                        if (m == null) {
                            m = new Morceau();
                            m.x = (cx + i) * 16;
                            m.y = k * 16;
                            m.z = (cz + j) * 16;
                        }
                        mieux = m;
                    }
                }
            }
            if (mieux == null) {
                repos = now + REPOS_MS;
                return;
            }
            TERRAIN.put(SectionPos.asLong(mieux.x >> 4, mieux.y >> 4, mieux.z >> 4), mieux);
            construit(mc, mieux);
            mieux.fait = now;
        } while (System.nanoTime() < fin);
    }

    private static void construit(Minecraft mc, Morceau m) {
        if (m.tampon != null) m.tampon.close();
        m.tampon = null;
        var section = mc.level.getChunk(m.x >> 4, m.z >> 4).getSection(mc.level.getSectionIndex(m.y));
        if (section.hasOnlyAir()) return;
        var blocs = mc.getBlockRenderer();
        RandomSource hasard = RandomSource.create();
        PoseStack ps = new PoseStack();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        FABRIQUE.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        BufferBuilder.RenderedBuffer fini;
        try {
            for (int i = 0; i < 4096; i++) {
                int x = i & 15, y = i >> 8, z = i >> 4 & 15;
                BlockState s = section.getBlockState(x, y, z);
                if (s.isAir()) continue;
                p.set(m.x + x, m.y + y, m.z + z);
                if (!s.getFluidState().isEmpty()) blocs.renderLiquid(p, mc.level, FABRIQUE, s, s.getFluidState());
                if (s.getRenderShape() != RenderShape.MODEL) continue;
                ps.pushPose();
                ps.translate(x, y, z);
                blocs.renderBatched(s, p, mc.level, ps, FABRIQUE, true, hasard);
                ps.popPose();
            }
        } finally {
            fini = FABRIQUE.endOrDiscardIfEmpty();
        }
        if (fini == null) return;
        m.tampon = new VertexBuffer(VertexBuffer.Usage.STATIC);
        m.tampon.bind();
        m.tampon.upload(fini);
        VertexBuffer.unbind();
    }
}

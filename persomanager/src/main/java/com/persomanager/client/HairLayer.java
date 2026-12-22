package com.persomanager.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.persomanager.CharacterData;
import com.persomanager.CharacterStore;
import com.persomanager.PersoManager;
import com.persomanager.clothing.ClothingSlot;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Coiffures en relief pour les visages personnalisés : formes de {@link HairMesh}, teintées de la couleur des cheveux.
 * Sous un couvre-chef, ce qu'il recouvre est coupé et le reste sort de sous son bord. Les cheveux longs retombent quand la
 * tête se penche ou tourne : tout vient de la pose du moment, rien n'est gardé d'une image à l'autre.
 */
public class HairLayer<T extends net.minecraft.world.entity.LivingEntity, M extends net.minecraft.client.model.HumanoidModel<T>> extends RenderLayer<T, M> {
    private static final ResourceLocation TEX = new ResourceLocation(PersoManager.MODID, "textures/entity/hair.png");

    /** Valeur de {@code cut} : capuche relevée, seules les mèches de devant (frange, mèches sur les épaules) restent. */
    static final float HOOD = HairMesh.HOOD;
    /** Au-delà (en blocs), forme simplifiée. */
    private static final double FAR = 24;

    private static final java.util.Map<String, Float> HAT_BOTTOM = new java.util.HashMap<>();

    /** Jusqu'où descend un couvre-chef sur la tête : dernière rangée opaque de sa texture (faces avant/côtés/arrière). */
    static float hatBottom(String id) {
        if (id == null || id.isEmpty()) return 0.5f;
        return HAT_BOTTOM.computeIfAbsent(id, k -> {
            try (var in = net.minecraft.client.Minecraft.getInstance().getResourceManager()
                    .open(new ResourceLocation(PersoManager.MODID, "textures/clothing/" + ClothingLayer.fabricFile(k) + ".png"));
                 var img = com.mojang.blaze3d.platform.NativeImage.read(in)) {
                float sc = img.getWidth() / 64f; // 32 px (qualité Très basse) à 512 px
                int last = -1, w = Math.round(32 * sc), rows = Math.max(1, Math.round(sc));
                for (int row = 0; row < 8; row++)
                    for (int x = 0; x < w && last < row; x++)
                        for (int sy = 0; sy < rows; sy++)
                            if ((img.getPixelRGBA(x, (int) ((8 + row) * sc) + sy) >>> 24) > 40) { last = row; break; }
                return last < 0 ? -99f : -8f + last + 1f;
            } catch (Exception e) {
                return 0.5f;
            }
        });
    }

    public HairLayer(RenderLayerParent<T, M> parent) { super(parent); }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, T p, float limbSwing,
                       float limbSwingAmount, float partial, float age, float headYaw, float headPitch) {
        if (p.isInvisible()) return;
        CharacterData d = CharacterStore.of(p);
        if (d == null || d.headMode != 1 || d.hairStyle <= 0 || d.hairStyle >= HairMesh.STYLES) return;
        String hatId = ClothingLayer.wornId(p, d, ClothingSlot.HEAD);
        boolean hat = hatId != null && !hatId.isEmpty() && !com.persomanager.clothing.ClothingItem.stowed(com.persomanager.clothing.Clothes.worn(p, ClothingSlot.HEAD));
        float cut = hat ? hatBottom(hatId) : -99f;
        if (!hat && !p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty()) cut = 0.5f; // casque/armure : toute la tête
        if (ClothingLayer.hoodUp(p)) cut = HOOD;

        M m = getParentModel();
        if (!m.head.visible && !m.head.skipDraw) return;
        boolean far = net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher().distanceToSqr(p) > FAR * FAR;
        float run = Math.min(1f, limbSwingAmount);
        fall(m.head, m.body, d, run * 0.20f + (float) Math.sin(limbSwing * 1.33f) * 0.05f * run + (float) Math.sin(age * 0.06f) * 0.012f);
        draw(ps, buffers, light, LivingEntityRenderer.getOverlayCoords(p, 0f), m.head, d.hairStyle, d.hairColor, cut, far);
    }

    /** Angles des cheveux longs : derrière, queue attachée, devant ; puis rotation autour du cou. */
    private static float back, tail, chest, twist;

    /** Les cheveux longs suivent le buste plutôt que la tête. {@code lift} : soulevés vers l'arrière (course, respiration). */
    private static void fall(ModelPart head, ModelPart body, CharacterData d, float lift) {
        float rel = body.xRot - head.xRot;
        back = Mth.clamp(rel, -0.9f, 0.9f) + lift;
        tail = Mth.clamp(rel * 0.8f, -0.8f, 0.8f) + lift * 1.4f;
        chest = Mth.clamp(rel, -0.7f, 0.7f) - (d.female() ? 0.03f + 0.22f * d.bust : 0.03f); // par-dessus la poitrine
        twist = Mth.clamp((body.yRot - head.yRot) * 0.75f, -0.9f, 0.9f);
    }

    /** Personnage entier hors du monde (écran titre). */
    static void draw(PoseStack ps, MultiBufferSource buffers, int light, int overlay, net.minecraft.client.model.HumanoidModel<?> m, CharacterData d, float cut) {
        fall(m.head, m.body, d, 0);
        draw(ps, buffers, light, overlay, m.head, d.hairStyle, d.hairColor, cut, false);
    }

    /** Tête seule, cheveux au repos (vignettes du menu des coupes). */
    static void draw(PoseStack ps, MultiBufferSource buffers, int light, int overlay, ModelPart head, int style, int color, float cut) {
        back = tail = chest = twist = 0;
        draw(ps, buffers, light, overlay, head, style, color, cut, false);
    }

    /** Articulations : matrice (12) et normale (9) de chacune, réutilisées d'un personnage à l'autre. */
    private static final float[][] JOINT = new float[HairMesh.GROUPS][21];
    private static final Matrix4f POSE = new Matrix4f();
    private static final Matrix3f NORMAL = new Matrix3f();

    private static void draw(PoseStack ps, MultiBufferSource buffers, int light, int overlay, ModelPart head, int style, int color, float cut, boolean far) {
        if (style <= 0 || style >= HairMesh.STYLES) return;
        float[] m = HairMesh.get(style, cut, far);
        if (m.length == 0) return;
        int c = color < 0 ? 0x3B2A20 : color;
        float r = ((c >> 16) & 255) / 255f, g = ((c >> 8) & 255) / 255f, b = (c & 255) / 255f;
        // les cheveux clairs gardent leurs reflets, les noirs un peu de relief
        float max = Math.max(r, Math.max(g, b)), gain = Math.min(1.2f, 0.93f / Math.max(max, 0.01f)), floor = 0.035f * (1 - max);
        r = r * gain + floor; g = g * gain + floor; b = b * gain + floor;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEX));
        // repère de la tête appliqué une fois (comme les calques de visage de Smooth Player Animations) ; rien d'autre ne passe par
        // une pièce de modèle, sinon SPA la prend pour un casque et la redéforme à sa façon
        ps.pushPose();
        head.translateAndRotate(ps);
        joints(ps.last());
        ps.popPose();
        for (int i = 0; i < m.length; i += HairMesh.STRIDE) {
            float x = m[i], y = m[i + 1], z = m[i + 2], k = m[i + 5], nx = m[i + 6], ny = m[i + 7], nz = m[i + 8];
            float[] j = JOINT[(int) m[i + 9]];
            vc.vertex(j[0] * x + j[1] * y + j[2] * z + j[3], j[4] * x + j[5] * y + j[6] * z + j[7], j[8] * x + j[9] * y + j[10] * z + j[11],
                    Math.min(1, r * k), Math.min(1, g * k), Math.min(1, b * k), 1f, m[i + 3], m[i + 4], overlay, light,
                    j[12] * nx + j[13] * ny + j[14] * nz, j[15] * nx + j[16] * ny + j[17] * nz, j[18] * nx + j[19] * ny + j[20] * nz);
        }
    }

    private static void joints(PoseStack.Pose pose) {
        for (int i = 0; i < HairMesh.GROUPS; i++) {
            POSE.set(pose.pose()).scale(1 / 16f);
            NORMAL.set(pose.normal());
            if (i > 0) {
                int p = (i - 1) / 4;
                float w = ((i - 1) % 4 + 1) / 4f, a = (p == 0 ? back : p == 1 ? tail : chest) * w, t = p == 1 ? 0 : twist * w;
                float py = HairMesh.PIVOT[p][0], pz = HairMesh.PIVOT[p][1];
                POSE.rotateY(t).translate(0, py, pz).rotateX(a).translate(0, -py, -pz);
                NORMAL.rotateY(t).rotateX(a);
            }
            float[] j = JOINT[i];
            j[0] = POSE.m00(); j[1] = POSE.m10(); j[2] = POSE.m20(); j[3] = POSE.m30();
            j[4] = POSE.m01(); j[5] = POSE.m11(); j[6] = POSE.m21(); j[7] = POSE.m31();
            j[8] = POSE.m02(); j[9] = POSE.m12(); j[10] = POSE.m22(); j[11] = POSE.m32();
            j[12] = NORMAL.m00(); j[13] = NORMAL.m10(); j[14] = NORMAL.m20();
            j[15] = NORMAL.m01(); j[16] = NORMAL.m11(); j[17] = NORMAL.m21();
            j[18] = NORMAL.m02(); j[19] = NORMAL.m12(); j[20] = NORMAL.m22();
        }
    }
}

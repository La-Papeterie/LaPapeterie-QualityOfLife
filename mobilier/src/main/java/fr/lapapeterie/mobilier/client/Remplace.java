package fr.lapapeterie.mobilier.client;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.lapapeterie.mobilier.Mobilier;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;

/**
 * Modèles Blender des autres modules (tools/modeles). Le fichier JSON d'origine reste chargé : il garde la pose en main, les variantes, les niveaux
 * des verres et l'image des particules. Seule la forme vient de {@code assets/<module>/meshes}, d'après {@code meshes/index.json}.
 */
public final class Remplace {
    /** g : maillages [nom, texture, teinte, hauteur en pixels] ; y : décalage en pixels ; r : rotation en degrés autour de l'axe vertical ; p : notre pose en main. */
    private static final class Entree {
        List<List<String>> g;
        float y, r;
        int p;
    }

    private static final Map<String, Map<String, Entree>> INDEX = new HashMap<>();

    static {
        for (String ns : List.of("minecraft", "multimedia", "persomanager", "lapapeterie_economie", "lapapeterie_vehicules")) {
            var raw = Remplace.class.getResourceAsStream("/assets/" + ns + "/meshes/index.json");
            if (raw == null) continue;
            try (var in = new InputStreamReader(raw, StandardCharsets.UTF_8)) {
                INDEX.put(ns, new Gson().fromJson(in, new TypeToken<Map<String, Entree>>() {}.getType()));
            } catch (Exception e) {
                Mobilier.LOG.error("Modèles de {}", ns, e);
            }
        }
    }

    private Remplace() {}

    static void init(ModelLoadingPlugin.Context ctx) {
        ctx.modifyModelAfterBake().register(net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier.OVERRIDE_PHASE, (m, c) -> { // avant l'enveloppe des téléphones
            ResourceLocation id = c.id();
            Map<String, Entree> t = m == null ? null : INDEX.get(id.getNamespace());
            if (t == null) return m;
            boolean objet = id instanceof ModelResourceLocation;
            Entree e = t.get(id instanceof ModelResourceLocation r ? r.getVariant().equals("inventory") ? "item/" + id.getPath() : "" : id.getPath());
            if (e == null) return m;
            // sans pose à lui, l'ancien modèle se montrait de dos dans l'inventaire
            boolean pose = objet && (e.p == 1 || m.getTransforms().gui.equals(ItemTransform.NO_TRANSFORM));
            Matrix4f x = new Matrix4f(c.settings().getRotation().getMatrix()).translate(0, e.y / 16, 0).rotateY((float) Math.toRadians(e.r));
            if (pose) x = recadre(id.getNamespace(), e);
            List<BakedQuad> q = new ArrayList<>(), v = new ArrayList<>();
            for (List<String> g : e.g) (g.get(0).endsWith("_verre") ? v : q).addAll(Modeles.cuit(Modeles.maille(nom(id.getNamespace(), g.get(0))), c.textureGetter().apply(Modeles.mat(nom(id.getNamespace(), g.get(1)))), Integer.parseInt(g.get(2)), new Matrix4f(x).translate(0, haut(g), 0)));
            return q.isEmpty() ? m : new Habille(m, q, v, pose);
        });
    }

    private static float haut(List<String> g) {
        return g.size() < 4 ? 0 : Float.parseFloat(g.get(3)) / 16;
    }

    /** L'objet entier, ramené dans sa case. */
    private static Matrix4f recadre(String ns, Entree e) {
        float[] b = {9, 9, 9, -9, -9, -9};
        for (List<String> g : e.g) for (float[] q : Modeles.maille(nom(ns, g.get(0)))) for (int i = 0; i < 32; i++) if (i % 8 < 3) {
            float v = q[i] + (i % 8 == 1 ? haut(g) : 0);
            b[i % 8] = Math.min(b[i % 8], v);
            b[i % 8 + 3] = Math.max(b[i % 8 + 3], v);
        }
        float k = 1 / Math.max(.6f, Math.max(b[4] - b[1], Math.max(b[3] - b[0], b[5] - b[2])));
        return new Matrix4f().scale(k).translate(.5f - (b[0] + b[3]) / 2, .5f - (b[1] + b[4]) / 2, .5f - (b[2] + b[5]) / 2);
    }

    private static String nom(String ns, String n) {
        return n.indexOf(':') < 0 ? ns + ":" + n : n;
    }

    /** Pièce mobile {@code <modèle>_<pièce>} dessinée par un moteur ; repère du modèle, avant au nord, en blocs. */
    public static void piece(String ns, String modele, String piece, PoseStack pose, MultiBufferSource buf, int light) {
        piece(ns, modele, piece, pose, buf, light, 0xFFFFFF);
    }

    public static void piece(String ns, String modele, String piece, PoseStack pose, MultiBufferSource buf, int light, int rgb) {
        image(ns, modele, piece, "b3d/" + modele, pose, buf, light, rgb);
    }

    /** Pièce à l'image nette, pas cuite : étiquette, disque. */
    public static void image(String ns, String modele, String piece, String image, PoseStack pose, MultiBufferSource buf, int light, int rgb) {
        VertexConsumer c = buf.getBuffer(RenderType.cutoutMipped());
        MeubleRenderer.met(Modeles.quads(ns + ":" + modele + "_" + piece, ns + ":" + image), pose, c, rgb, light);
    }

    /** Partie vitrée d'un modèle. */
    public static void vitre(String ns, String modele, PoseStack pose, MultiBufferSource buf, int light) {
        MeubleRenderer.met(Modeles.quads(ns + ":" + modele + "_verre", "verre"), pose, buf.getBuffer(RenderType.translucent()), 0xFFFFFF, light);
    }

    /** Même chose, avec la pièce modélisée autour de l'origine (0, 0, 0) et tournée vers +Z comme les moteurs de club. */
    public static void tete(String ns, String modele, String piece, PoseStack pose, MultiBufferSource buf, int light) {
        pose.pushPose();
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180));
        piece(ns, modele, piece, pose, buf, light);
        pose.popPose();
    }

    private record Habille(BakedModel vrai, List<BakedQuad> plein, List<BakedQuad> verre, boolean pose) implements Modeles.Vitre {
        @Override public List<BakedQuad> getQuads(BlockState s, Direction d, RandomSource r) { return d == null ? tout() : List.of(); }
        @Override public boolean useAmbientOcclusion() { return false; }
        @Override public boolean isGui3d() { return pose || vrai.isGui3d(); }
        @Override public boolean usesBlockLight() { return pose || vrai.usesBlockLight(); }
        @Override public boolean isCustomRenderer() { return false; }
        @Override public TextureAtlasSprite getParticleIcon() { return vrai.getParticleIcon(); }
        @Override public ItemTransforms getTransforms() { return pose ? Modeles.POSE : vrai.getTransforms(); }
        @Override public ItemOverrides getOverrides() { return vrai.getOverrides(); }
    }
}

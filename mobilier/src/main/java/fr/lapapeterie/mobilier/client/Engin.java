package fr.lapapeterie.mobilier.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.lapapeterie.mobilier.Mobilier;
import java.io.BufferedReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Véhicule du module Véhicules (modèle OBJ), dessiné hors du monde. Lu en arrière-plan, gardé pour la session. */
final class Engin {
    private static final int S = 8;
    private static final Map<String, CompletableFuture<Engin>> LUS = new HashMap<>();

    /** Triangles : 3 sommets de 8 valeurs (x y z u v nx ny nz) ; les vitres à part, dessinées en dernier. */
    private float[] plein = {}, vitre = {};

    private Engin() {}

    /** @param nom chemin sous {@code objmodels}, sans extension */
    static CompletableFuture<Engin> charge(String nom) {
        return LUS.computeIfAbsent(nom, n -> CompletableFuture.supplyAsync(() -> lis(n), net.minecraft.Util.backgroundExecutor()));
    }

    private static Engin lis(String nom) {
        Engin e = new Engin();
        try (BufferedReader r = Minecraft.getInstance().getResourceManager().openAsReader(new ResourceLocation("lapapeterie_engins", "objmodels/" + nom + ".obj"))) {
            List<float[]> v = new ArrayList<>(), vt = new ArrayList<>(), vn = new ArrayList<>(), a = new ArrayList<>(), b = new ArrayList<>();
            boolean verre = false;
            for (String l; (l = r.readLine()) != null; ) {
                StringTokenizer t = new StringTokenizer(l);
                if (!t.hasMoreTokens()) continue;
                switch (t.nextToken()) {
                    case "o", "g" -> verre = t.hasMoreTokens() && t.nextToken().startsWith("translucent");
                    case "v" -> v.add(trois(t));
                    case "vt" -> vt.add(new float[]{Float.parseFloat(t.nextToken()), Float.parseFloat(t.nextToken())});
                    case "vn" -> vn.add(trois(t));
                    case "f" -> {
                        List<float[]> f = new ArrayList<>();
                        while (t.hasMoreTokens()) {
                            String[] i = t.nextToken().split("/");
                            float[] p = v.get(Integer.parseInt(i[0]) - 1), u = vt.get(Integer.parseInt(i[1]) - 1), n = vn.get(Integer.parseInt(i[2]) - 1);
                            f.add(new float[]{p[0], p[1], p[2], u[0], 1 - u[1], n[0], n[1], n[2]});
                        }
                        for (int i = 2; i < f.size(); i++) (verre ? b : a).addAll(List.of(f.get(0), f.get(i - 1), f.get(i)));
                    }
                    default -> {}
                }
            }
            e.plein = plat(a);
            e.vitre = plat(b);
        } catch (Exception x) {
            Mobilier.LOG.error("Véhicule {}", nom, x);
        }
        return e;
    }

    private static float[] trois(StringTokenizer t) {
        return new float[]{Float.parseFloat(t.nextToken()), Float.parseFloat(t.nextToken()), Float.parseFloat(t.nextToken())};
    }

    private static float[] plat(List<float[]> l) {
        float[] r = new float[l.size() * S];
        for (int i = 0; i < l.size(); i++) System.arraycopy(l.get(i), 0, r, i * S, S);
        return r;
    }

    void dessine(PoseStack pose, MultiBufferSource.BufferSource buf, String texture) {
        ResourceLocation t = new ResourceLocation("lapapeterie_engins", "textures/" + texture + ".png");
        sort(plein, pose, buf.getBuffer(RenderType.entityCutoutNoCull(t)), 1);
        buf.endBatch();
        if (vitre.length == 0) return;
        sort(vitre, pose, buf.getBuffer(RenderType.entityTranslucent(t)), 1);
        buf.endBatch();
    }

    private static void sort(float[] m, PoseStack pose, VertexConsumer c, float a) {
        var p = pose.last();
        for (int i = 0; i < m.length; i += 3 * S) for (int k : new int[]{0, 1, 2, 2}) { // triangle rendu comme un quadrilatère
            int j = i + k * S;
            c.vertex(p.pose(), m[j], m[j + 1], m[j + 2]).color(1, 1, 1, a).uv(m[j + 3], m[j + 4]).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(p.normal(), m[j + 5], m[j + 6], m[j + 7]).endVertex();
        }
    }
}

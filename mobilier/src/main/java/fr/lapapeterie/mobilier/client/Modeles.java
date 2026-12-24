package fr.lapapeterie.mobilier.client;

import fr.lapapeterie.mobilier.Def;
import fr.lapapeterie.mobilier.Mobilier;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

/**
 * Meubles faits dans Blender (tools/blender) : {@code meuble/<modèle>[--on]} pour le bloc posé, sans ses portes ; {@code item/<id>} pour l'objet, complet.
 * Fichier .mesh : nombre de quads, puis 4 sommets de 8 flottants (x y z u v nx ny nz), en blocs, face avant au nord.
 */
public final class Modeles {
    private static final int S = 8;
    private static final Map<String, List<float[]>> MAILLES = new ConcurrentHashMap<>();
    private static final Map<String, List<BakedQuad>> QUADS = new ConcurrentHashMap<>();
    private static final Map<String, float[]> BORNES = new ConcurrentHashMap<>();

    private Modeles() {}

    /** {@code nom}, ou {@code espace:nom} pour un autre module. */
    static List<float[]> maille(String nom) {
        return MAILLES.computeIfAbsent(nom, k -> {
            int sep = k.indexOf(':');
            var raw = Modeles.class.getResourceAsStream("/assets/" + (sep < 0 ? Mobilier.ID : k.substring(0, sep)) + "/meshes/" + k.substring(sep + 1) + ".mesh");
            if (raw == null) return List.of();
            try (var in = new DataInputStream(new BufferedInputStream(raw))) {
                int n = in.readInt();
                List<float[]> l = new ArrayList<>(n);
                for (int q = 0; q < n; q++) {
                    float[] v = new float[4 * S];
                    for (int i = 0; i < v.length; i++) v[i] = in.readFloat();
                    l.add(v);
                }
                return l;
            } catch (IOException e) {
                Mobilier.LOG.error("Maillage {}", k, e);
                return List.of();
            }
        });
    }

    static TextureAtlasSprite image(String nom) {
        return Minecraft.getInstance().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS).getSprite(sprite(nom));
    }

    private static ResourceLocation sprite(String nom) {
        int i = nom.indexOf(':');
        return i < 0 ? Mobilier.id("block/" + nom) : new ResourceLocation(nom.substring(0, i), "block/" + nom.substring(i + 1));
    }

    /** Quads d'une pièce, prêts à dessiner ; vidés à chaque rechargement des ressources. */
    static List<BakedQuad> quads(String maille, String texture) {
        return QUADS.computeIfAbsent(maille + "/" + texture, k -> cuit(maille(maille), image(texture), -1, null));
    }

    /** Boîte du meuble complet, en blocs : x0 y0 z0 x1 y1 z1. */
    static float[] bornes(Def d) {
        if (d.objet != null) return ArticleVue.bornes(d);
        return BORNES.computeIfAbsent(d.modele, k -> {
            float[] b = {9, 9, 9, -9, -9, -9};
            for (String s : pieces(d)) for (float[] q : maille(d.modele + s)) for (int i = 0; i < 32; i++) if (i % 8 < 3) {
                b[i % 8] = Math.min(b[i % 8], q[i]);
                b[i % 8 + 3] = Math.max(b[i % 8 + 3], q[i]);
            }
            return b;
        });
    }

    private static List<String> pieces(Def d) {
        List<String> l = new ArrayList<>(List.of("", "_glow", "_teinte", "_verre", "_terre", "_vie"));
        for (Def.Piece p : d.pieces) {
            l.add("_" + p.g);
            l.add("_" + p.g + "_t");
        }
        return l;
    }

    static void init() {
        ModelLoadingPlugin.register(ctx -> {
            QUADS.clear();
            Remplace.init(ctx);
            ctx.resolveModel().register(c -> {
                ResourceLocation id = c.id();
                if (!id.getNamespace().equals(Mobilier.ID)) return null;
                String p = id.getPath();
                if (p.startsWith("meuble/")) {
                    if (p.endsWith("--plie")) return new Brut(p.substring(7, p.length() - 6), "plie", List.of("", "_glow"), List.of("_teinte"), false);
                    boolean on = p.endsWith("--on");
                    String m = p.substring(7, p.length() - (on ? 4 : 0));
                    return new Brut(m, on ? m + "_on" : m, List.of("", "_glow"), List.of("_teinte"), false);
                }
                boolean fleur = p.startsWith("fleur/");
                if (fleur || p.startsWith("item/")) {
                    String m = p.substring(fleur ? 6 : 5);
                    if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(Mobilier.id(m)) instanceof fr.lapapeterie.mobilier.FleurBlock)
                        return new Brut("fleur_" + m, fleur ? "fleur" : "fleur_" + m, List.of("", "_fleur"), List.of(), true);
                    var b = Mobilier.BLOCS.get(m);
                    if (b == null) return new Brut(m, m, List.of(""), List.of("_teinte"), true);
                    List<String> n = new ArrayList<>(List.of("", "_glow", "_terre", "_vie")), t = new ArrayList<>(List.of("_teinte"));
                    for (Def.Piece x : b.def.pieces) {
                        n.add("_" + x.g);
                        t.add("_" + x.g + "_t");
                    }
                    return new Brut(b.def.modele, b.def.modele, n, t, true);
                }
                return null;
            });
        });
    }

    static Material mat(String nom) {
        return new Material(TextureAtlas.LOCATION_BLOCKS, sprite(nom));
    }

    private record Brut(String modele, String texture, List<String> nus, List<String> teints, boolean objet) implements UnbakedModel {
        @Override public Collection<ResourceLocation> getDependencies() { return List.of(); }
        @Override public void resolveParents(Function<ResourceLocation, UnbakedModel> f) {}

        @Override
        public BakedModel bake(ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ResourceLocation id) {
            if (modele.equals("vide")) return new Cuit(List.of(), List.of(), sprites.apply(mat("peinture")), false, List.of(), List.of());
            boolean fleur = texture.equals("fleur"), plie = texture.equals("plie") || fleur;
            TextureAtlasSprite s = sprites.apply(mat(plie ? modele : texture));
            Matrix4f m = new Matrix4f(state.getRotation().getMatrix());
            if (objet) m = recadre();
            List<BakedQuad> l = new ArrayList<>();
            for (String x : nus) if (objet || !x.equals("_glow") || !texture.endsWith("_on")) l.addAll(cuit(maille(modele + x), s, -1, m));
            // tissu replié : rideau poussé sur le côté, toile du parasol rabattue le long du mât
            Matrix4f pli = !plie ? m : modele.equals("rideau") ? new Matrix4f(m).translate(-.35f, 0, 0).scale(.28f, 1, 1) : new Matrix4f(m).translate(0, .28f, 0).scale(.16f, .92f, .16f);
            for (String x : teints) l.addAll(cuit(maille(modele + x), s, 0, pli));
            List<BakedQuad> portes = new ArrayList<>();
            Def d = objet ? null : Def.TOUS.stream().filter(x -> x.modele.equals(modele)).findFirst().orElse(null);
            if (d != null) for (Def.Piece x : d.pieces) {
                TextureAtlasSprite nue = sprites.apply(mat(modele));
                portes.addAll(cuit(maille(modele + "_" + x.g), nue, -1, m));
                portes.addAll(cuit(maille(modele + "_" + x.g + "_t"), nue, 0, m));
            }
            Cuit c = new Cuit(l, cuit(maille(modele + "_verre"), sprites.apply(mat("verre")), -1, m), s, objet, objet || !texture.endsWith("_on") ? List.of() : cuit(maille(modele + "_glow"), s, -1, m), portes);
            return fleur ? new PlantesVue.Fleur(c) : d != null && d.vivant() ? new PlantesVue.Bac(c, d) : c;
        }

        /** Un grand meuble tient dans sa case. */
        private Matrix4f recadre() {
            float[] b = {9, 9, 9, -9, -9, -9};
            for (List<String> n : List.of(nus, teints)) for (String x : n) for (float[] q : maille(modele + x)) for (int i = 0; i < 32; i++) if (i % 8 < 3) {
                b[i % 8] = Math.min(b[i % 8], q[i]);
                b[i % 8 + 3] = Math.max(b[i % 8 + 3], q[i]);
            }
            float t = Math.max(b[4] - b[1], Math.max(b[3] - b[0], b[5] - b[2])), k = t <= 0 ? 1 : t > 1 ? 1 / t : Math.min(1.5f, 1 / t);
            return new Matrix4f().scale(k).translate(.5f - (b[0] + b[3]) / 2, .5f - (b[1] + b[4]) / 2, .5f - (b[2] + b[5]) / 2);
        }
    }

    /** {@code m} tourne autour du centre du bloc. L'éclairage est déjà dans la texture : pas d'ombrage du jeu. */
    static List<BakedQuad> cuit(List<float[]> l, TextureAtlasSprite s, int teinte, Matrix4fc m) {
        List<BakedQuad> out = new ArrayList<>(l.size());
        Vector3f p = new Vector3f(), n = new Vector3f(), somme = new Vector3f();
        for (float[] q : l) {
            int[] d = new int[32];
            somme.zero();
            for (int i = 0; i < 4; i++) {
                int a = i * S, b = i * 8;
                p.set(q[a] - .5f, q[a + 1] - .5f, q[a + 2] - .5f);
                n.set(q[a + 5], q[a + 6], q[a + 7]);
                if (m != null) {
                    m.transformPosition(p);
                    m.transformDirection(n);
                }
                if (n.lengthSquared() > 0) n.normalize();
                somme.add(n);
                d[b] = Float.floatToRawIntBits(p.x + .5f);
                d[b + 1] = Float.floatToRawIntBits(p.y + .5f);
                d[b + 2] = Float.floatToRawIntBits(p.z + .5f);
                d[b + 3] = -1;
                d[b + 4] = Float.floatToRawIntBits(s.getU(q[a + 3] * 16));
                d[b + 5] = Float.floatToRawIntBits(s.getV(q[a + 4] * 16));
                d[b + 7] = (byte) (n.x * 127) & 255 | ((byte) (n.y * 127) & 255) << 8 | ((byte) (n.z * 127) & 255) << 16;
            }
            out.add(new BakedQuad(d, teinte, Direction.getNearest(somme.x, somme.y, somme.z), s, false));
        }
        return out;
    }

    static final ItemTransforms POSE = new ItemTransforms(t(75, 45, 0, 2.5f, .375f), t(75, 45, 0, 2.5f, .375f), t(0, 225, 0, 0, .4f), t(0, 45, 0, 0, .4f),
            ItemTransform.NO_TRANSFORM, t(28, 215, 0, 0, .66f), t(0, 0, 0, 3, .3f), t(0, 180, 0, 0, .6f));

    private static ItemTransform t(float x, float y, float z, float haut, float k) {
        return new ItemTransform(new Vector3f(x, y, z), new Vector3f(0, haut / 16, 0), new Vector3f(k, k, k));
    }

    /**
     * Vitres : elles passent dans la couche transparente, le reste dans la couche pleine. Tout mettre dans la couche transparente
     * cachait ce qui est derrière le verre (Sodium y dessine les faces par direction, donc parfois la vitre d'abord).
     */
    interface Vitre extends BakedModel {
        List<BakedQuad> plein();

        List<BakedQuad> verre();

        @Override
        default boolean isVanillaAdapter() {
            return verre().isEmpty() || !RendererAccess.INSTANCE.hasRenderer();
        }

        @Override
        default void emitBlockQuads(BlockAndTintGetter l, BlockState s, BlockPos p, Supplier<RandomSource> r, RenderContext x) {
            if (verre().isEmpty() || !RendererAccess.INSTANCE.hasRenderer()) {
                BakedModel.super.emitBlockQuads(l, s, p, r, x);
                return;
            }
            var moteur = RendererAccess.INSTANCE.getRenderer();
            emet(plein(), moteur.materialFinder().blendMode(BlendMode.CUTOUT_MIPPED).ambientOcclusion(TriState.FALSE).find(), x);
            emet(verre(), moteur.materialFinder().blendMode(BlendMode.TRANSLUCENT).ambientOcclusion(TriState.FALSE).find(), x);
        }

        private static void emet(List<BakedQuad> l, RenderMaterial m, RenderContext x) {
            for (BakedQuad q : l) x.getEmitter().fromVanilla(q, m, null).emit();
        }

        default List<BakedQuad> tout() {
            if (verre().isEmpty()) return plein();
            List<BakedQuad> l = new ArrayList<>(plein());
            l.addAll(verre());
            return l;
        }
    }

    /** {@code portes} : portes et tiroirs, là tant qu'ils sont fermés. {@code lueur} : partie qui éclaire, séparée du reste seulement quand la lampe est allumée ; elle prend la couleur de l'ampoule. */
    private record Cuit(List<BakedQuad> plein, List<BakedQuad> verre, TextureAtlasSprite image, boolean objet, List<BakedQuad> lueur, List<BakedQuad> portes) implements Vitre {
        @Override public boolean isVanillaAdapter() { return lueur.isEmpty() && portes.isEmpty() ? Vitre.super.isVanillaAdapter() : !RendererAccess.INSTANCE.hasRenderer(); }

        @Override
        public void emitBlockQuads(BlockAndTintGetter l, BlockState s, BlockPos p, Supplier<RandomSource> r, RenderContext x) {
            Vitre.super.emitBlockQuads(l, s, p, r, x);
            if (isVanillaAdapter()) return;
            Object etat = ((net.fabricmc.fabric.api.blockview.v2.FabricBlockView) l).getBlockEntityRenderData(p);
            if (!portes.isEmpty() && etat == null) {
                RenderMaterial m = RendererAccess.INSTANCE.getRenderer().materialFinder().blendMode(BlendMode.CUTOUT_MIPPED).ambientOcclusion(TriState.FALSE).find();
                for (BakedQuad q : portes) x.getEmitter().fromVanilla(q, m, null).emit();
            }
            if (lueur.isEmpty()) return;
            int c = etat instanceof Integer i ? 0xFF000000 | i : -1;
            RenderMaterial m = RendererAccess.INSTANCE.getRenderer().materialFinder().blendMode(BlendMode.CUTOUT_MIPPED).ambientOcclusion(TriState.FALSE).disableDiffuse(true).emissive(true).find();
            for (BakedQuad q : lueur) x.getEmitter().fromVanilla(q, m, null).color(c, c, c, c).emit();
        }

        @Override
        public List<BakedQuad> tout() {
            if (lueur.isEmpty()) return Vitre.super.tout();
            List<BakedQuad> o = new ArrayList<>(Vitre.super.tout());
            o.addAll(lueur);
            return o;
        }

        @Override public List<BakedQuad> getQuads(BlockState s, Direction d, RandomSource r) { return d == null ? tout() : List.of(); }
        @Override public boolean useAmbientOcclusion() { return false; }
        @Override public boolean isGui3d() { return true; }
        @Override public boolean usesBlockLight() { return true; }
        @Override public boolean isCustomRenderer() { return false; }
        @Override public TextureAtlasSprite getParticleIcon() { return image; }
        @Override public ItemTransforms getTransforms() { return objet ? POSE : ItemTransforms.NO_TRANSFORMS; }
        @Override public ItemOverrides getOverrides() { return ItemOverrides.EMPTY; }
    }
}

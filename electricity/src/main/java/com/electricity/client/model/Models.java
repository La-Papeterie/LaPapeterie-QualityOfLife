package com.electricity.client.model;

import com.electricity.ElectricityMod;
import com.electricity.block.Covered;
import com.electricity.block.LampBlockEntity;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.model.FabricBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Modèles faits dans Blender.
 * <ul>
 *   <li>{@code electricity:mesh/<maillage>[--<texture>]} : maillage fixe ;</li>
 *   <li>{@code electricity:glow/<maillage>--<texture>} : partie lumineuse ; {@code electricity:glass/<maillage>} : vitre ;</li>
 *   <li>{@code electricity:cable/<nom>} : câble, ou bloc qui le cache ;</li>
 *   <li>{@code electricity:pylon} : support de ligne aérienne, par tranches ;</li>
 *   <li>{@code electricity:lamp/<nom>[--<socle>]} : luminaire, dont l'ampoule et le diffuseur prennent la couleur réglée.</li>
 * </ul>
 */
public final class Models {
    private static final Map<String, Mesh> MESHES = new ConcurrentHashMap<>();

    private Models() {}

    static Mesh mesh(String name) { return MESHES.computeIfAbsent(name, Mesh::load); }

    static Mesh optional(String name) { return MESHES.computeIfAbsent(name, Mesh::optional); }

    private static final Map<String, List<BakedQuad>> LARGE = new ConcurrentHashMap<>();

    /** Grand modèle dessiné par un moteur, hors du maillage des chunks. */
    public static List<BakedQuad> quads(String name, String texture) {
        return LARGE.computeIfAbsent(name, k -> mesh(k).bake(Minecraft.getInstance().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS).getSprite(ElectricityMod.id("block/" + texture)), true));
    }

    static Material texture(String name) { return new Material(TextureAtlas.LOCATION_BLOCKS, ElectricityMod.id("block/" + name)); }

    public static void init() {
        ModelLoadingPlugin.register(plugin -> {
            MESHES.clear();
            LARGE.clear();
            // Sodium sans Indium : le chunk ne peut pas montrer le bloc qui cache un câble, on le dessine à part.
            if (!RendererAccess.INSTANCE.hasRenderer()) BlockEntityRenderers.register(ElectricityMod.CABLE_ENTITY, ctx -> new CoverRenderer());
            plugin.resolveModel().register(ctx -> {
                ResourceLocation id = ctx.id();
                if (!id.getNamespace().equals(ElectricityMod.ID)) return null;
                String path = id.getPath();
                if (path.startsWith("mesh/")) {
                    String[] p = path.substring(5).split("--");
                    return new Unbaked(List.of(texture(p[p.length - 1])), (t, state) -> new Fixed(mesh(p[0]).turned(state.getRotation().getMatrix()).bake(t.get(0), false), t.get(0)));
                }
                if (path.startsWith("glow/") || path.startsWith("glass/")) {
                    boolean glow = path.startsWith("glow/");
                    String[] p = path.substring(path.indexOf('/') + 1).split("--");
                    return new Unbaked(List.of(texture(glow ? p[p.length - 1] : "glass")), (t, state) -> new Special(mesh(p[0]).turned(state.getRotation().getMatrix()).bake(t.get(0), false), t.get(0), glow));
                }
                if (path.startsWith("cable/")) {
                    String name = path.substring(6);
                    return new Unbaked(List.of(texture(name), texture("junction")), (t, state) -> new CableModel(t.get(0), t.get(1)));
                }
                if (path.equals("pylon")) return new Unbaked(List.of(texture("pylon")), (t, state) -> new PylonModel(t.get(0)));
                if (path.startsWith("lamp/")) {
                    // <nom>[--1 ou 2] : bande au nez d'une dalle, ou aux deux nez d'un escalier.
                    String[] p = path.substring(5).split("--");
                    return new Unbaked(List.of(texture(p[0]), texture(p[0] + "_on"), texture("glass")), (t, state) -> new LampModel(p[0], p.length > 1 ? Integer.parseInt(p[1]) : 0, state.getRotation().getMatrix(), t));
                }
                return null;
            });
        });
        for (Block b : ElectricityMod.LAMPS.values()) BlockRenderLayerMap.INSTANCE.putBlock(b, RenderType.cutoutMipped());
        Block[] cables = ElectricityMod.CABLES.values().toArray(Block[]::new);
        for (Block b : cables) BlockRenderLayerMap.INSTANCE.putBlock(b, RenderType.cutoutMipped());
        // Teinte (herbe, feuillage) du bloc montré, et couleur des lampes sans l'API de rendu de Fabric.
        ColorProviderRegistry.BLOCK.register((s, view, pos, i) -> view != null && pos != null && view.getBlockEntity(pos) instanceof Covered c && c.getCover() != null
                ? Minecraft.getInstance().getBlockColors().getColor(c.getCover(), view, pos, i) : -1, cables);
        ColorProviderRegistry.BLOCK.register((s, view, pos, i) -> i == 0 && view != null && pos != null && view.getBlockEntity(pos) instanceof LampBlockEntity l && l.lit() ? l.color() : -1, ElectricityMod.LAMPS.values().toArray(Block[]::new));
    }

    private record Unbaked(List<Material> textures, BiFunction<List<TextureAtlasSprite>, ModelState, BakedModel> make) implements UnbakedModel {
        @Override public Collection<ResourceLocation> getDependencies() { return List.of(); }
        @Override public void resolveParents(Function<ResourceLocation, UnbakedModel> models) {}

        @Override
        public BakedModel bake(ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ResourceLocation id) { return make.apply(textures.stream().map(sprites).toList(), state); }
    }

    /** Modèle fixe fait de quads ordinaires ; l'éclairage est déjà cuit dans la texture. */
    static class Fixed implements BakedModel {
        final List<BakedQuad> quads;
        final TextureAtlasSprite sprite;

        Fixed(List<BakedQuad> quads, TextureAtlasSprite sprite) {
            this.quads = quads;
            this.sprite = sprite;
        }

        @Override public List<BakedQuad> getQuads(BlockState s, Direction side, RandomSource r) { return side == null ? quads : List.of(); }
        @Override public boolean useAmbientOcclusion() { return false; }
        @Override public boolean isGui3d() { return true; }
        @Override public boolean usesBlockLight() { return true; }
        @Override public boolean isCustomRenderer() { return false; }
        @Override public TextureAtlasSprite getParticleIcon() { return sprite; }
        @Override public ItemTransforms getTransforms() { return ItemTransforms.NO_TRANSFORMS; }
        @Override public ItemOverrides getOverrides() { return ItemOverrides.EMPTY; }
    }

    /** Voyant lumineux ou vitre : matière que le format du jeu ne sait pas mélanger aux autres dans un même bloc. */
    private static final class Special extends Fixed implements FabricBakedModel {
        private final boolean glow;

        Special(List<BakedQuad> quads, TextureAtlasSprite sprite, boolean glow) {
            super(quads, sprite);
            this.glow = glow;
        }

        // Sans l'API de rendu de Fabric, une vitre serait opaque : on ne la dessine pas.
        @Override public List<BakedQuad> getQuads(BlockState s, Direction side, RandomSource r) { return glow ? super.getQuads(s, side, r) : List.of(); }
        @Override public boolean isVanillaAdapter() { return false; }

        @Override
        public void emitBlockQuads(BlockAndTintGetter view, BlockState s, BlockPos pos, Supplier<RandomSource> random, RenderContext ctx) {
            var f = RendererAccess.INSTANCE.getRenderer().materialFinder().disableDiffuse(true).ambientOcclusion(TriState.FALSE);
            var m = (glow ? f.emissive(true) : f.blendMode(BlendMode.TRANSLUCENT)).find();
            for (BakedQuad q : quads) {
                ctx.getEmitter().fromVanilla(q, m, null);
                ctx.getEmitter().emit();
            }
        }
    }
}

package fr.lapapeterie.mobilier.client;

import fr.lapapeterie.mobilier.Def;
import fr.lapapeterie.mobilier.MeubleBlock;
import fr.lapapeterie.mobilier.MeubleEntity;
import fr.lapapeterie.mobilier.Mobilier;
import fr.lapapeterie.mobilier.Outils;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.core.BlockPos;

public final class MobilierClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Modeles.init();
        PeintureClient.init();
        // modèles vitrés des autres modules
        for (String b : new String[]{"multimedia:popcorn_machine", "multimedia:snack_machine", "lapapeterie_economie:frigo"})
            BlockRenderLayerMap.INSTANCE.putBlock(net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation(b)), RenderType.translucent());
        BlockEntityRenderers.register(Mobilier.MEUBLE_ENTITE, c -> new MeubleRenderer());
        BlockEntityRenderers.register(Mobilier.LAMPE_ENTITE, c -> new MeubleRenderer.Lampe());
        for (MeubleBlock b : Mobilier.BLOCS.values()) {
            BlockRenderLayerMap.INSTANCE.putBlock(b, b.def.verre ? RenderType.translucent() : RenderType.cutoutMipped());
            if (b.def.teinte < 0) continue;
            ColorProviderRegistry.BLOCK.register((s, l, p, i) -> l != null && p != null && l.getBlockEntity(p) instanceof MeubleEntity e ? e.couleur() : b.def.teinte, b);
            ColorProviderRegistry.ITEM.register((s, i) -> {
                var t = net.minecraft.world.item.BlockItem.getBlockEntityData(s);
                return i != 0 ? -1 : t != null && t.contains("Couleur") ? t.getInt("Couleur") : b.def.teinte;
            }, b);
        }
        ColorProviderRegistry.ITEM.register((s, i) -> i == 0 ? Outils.couleur(s) : -1, Mobilier.POT, Mobilier.ROULEAU);
        for (var f : Mobilier.FLEURS) BlockRenderLayerMap.INSTANCE.putBlock(f, RenderType.cutoutMipped());
        fr.lapapeterie.qualityoflife.client.Visee.ajoute(JardinVue::vise);
        net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance().register(Mobilier.GOUTTE, s -> (t, l, x, y, z, dx, dy, dz) -> new Goutte(l, x, y, z, dx, dy, dz, s));
        ArrosoirVue.init();
        AtelierVue.init();
        AccueilVue.init();
        MeubleVue.init();
        if (Mobilier.FLOWCRAFT) EauVue.init();
        if (Mobilier.DIEGESIS) fr.lapapeterie.mobilier.compat.StationVue.init();
    }

    public static void atelier(String genre, BlockPos p) {
        Minecraft.getInstance().setScreen(genre.equals("couleur") ? new CouleurScreen(p) : new CatalogueScreen(p));
    }

    public static void catalogue() {
        Minecraft.getInstance().setScreen(new CatalogueScreen(null));
    }

    /** Photo d'une pièce du catalogue, en pixels d'écran ; {@code sx}, {@code sy} : souris, de -1 à 1. */
    public static void photo(String cat, float x, float y, float w, float h, float sx, float sy) {
        Decor.TOUS.stream().filter(d -> d.cat.equals(cat)).findFirst().ifPresent(d -> d.dessine(x, y, w, h, sx, sy));
    }

    /** Se voir dans la glace : la caméra passe devant soi, et on revient d'un clic. */
    public static void poste(net.minecraft.core.BlockPos p) {
        com.minephone.immo.client.ClientImmo.poste(p);
    }

    public static void miroir() {
        Minecraft.getInstance().setScreen(new MiroirScreen());
    }

    static int teinte(Def d) {
        return d.teinte < 0 ? 0xFFFFFF : d.teinte;
    }
}

package fr.lapapeterie.mobilier.client;

import fr.lapapeterie.mobilier.Def;
import fr.lapapeterie.mobilier.FleurBlock;
import fr.lapapeterie.mobilier.MeubleBlock;
import fr.lapapeterie.mobilier.MeubleEntity;
import fr.lapapeterie.mobilier.Plante;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.blockview.v2.FabricBlockView;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;

/** Dessin de ce qui pousse : terre plus ou moins sombre, plantes à leur taille, fanées ou non. Tout entre dans le maillage du tronçon. */
final class PlantesVue {
    private static final float[] TAILLE = {.34f, .64f, .88f, 1};
    private static final int[] FEUILLES = {0xB99B62, 0xE9E3AE, 0xFFFFFF, 0xFFFFFF}, TERRE = {0xFFFFFF, 0xFFFFFF, 0xA89A90, 0x7D7068};
    private static final int VERT = 0x9DBB5E;

    interface Sortie {
        void met(List<BakedQuad> l, int rgb);
    }

    /** L'image vaut clé : après un rechargement des ressources, les faces sont refaites. */
    private record Cache(TextureAtlasSprite image, List<BakedQuad> faces) {}

    private static final Map<String, Cache> FACES = new ConcurrentHashMap<>();

    private PlantesVue() {}

    private static List<BakedQuad> faces(String cle, String modele, String groupe, Supplier<Matrix4f> m) {
        TextureAtlasSprite s = Modeles.image(modele);
        Cache c = FACES.get(cle);
        if (c == null || c.image != s) FACES.put(cle, c = new Cache(s, Modeles.cuit(Modeles.maille(modele + groupe), s, -1, m.get())));
        return c.faces;
    }

    /** {@code tour} : degrés, comme la rotation « y » d'un état de bloc. */
    private static Matrix4f tourne(int tour) {
        return new Matrix4f().rotateY((float) Math.toRadians(-tour));
    }

    static void pour(Def d, MeubleEntity.Terre t, int tour, Sortie o) {
        for (String g : new String[]{"_terre", "_vie"}) if (!Modeles.maille(d.modele + g).isEmpty())
            o.met(faces(d.modele + g + tour, d.modele, g, () -> tourne(tour)), (g.equals("_terre") ? TERRE : FEUILLES)[t.humide()]);
        for (int i = 0; i < d.trous.length && i < t.plants().size(); i++) {
            Plante p = Plante.de(t.plants().get(i));
            double[] q = d.trous[i];
            int k = i;
            if (p != null) plante(p, t.ages().get(i), t.humide(), d.modele + tour + "." + i, () -> tourne(tour).translate((float) q[0] / 16 - .5f, (float) q[1] / 16 - .5f, (float) q[2] / 16 - .5f).rotateY(k * 2.1f).scale((float) q[3]), o);
        }
    }

    /** {@code pied} : repère du pied de la plante. */
    static void plante(Plante p, int age, int humide, String cle, Supplier<Matrix4f> pied, Sortie o) {
        boolean fane = humide == 0;
        Supplier<Matrix4f> m = () -> pied.get().scale(TAILLE[age], TAILLE[age] * (fane ? .74f : 1), TAILLE[age]).translate(0, .5f, 0);
        String k = p.modele + "/" + age + fane + cle;
        o.met(faces(k, p.modele, "", m), FEUILLES[humide]);
        if (age < 2) return;
        String g = !p.fleur ? "_teinte" : age == 2 ? "_bouton" : "_fleur";
        int c = p.fleur ? 0xFFFFFF : age == 2 ? VERT : p.couleur;
        o.met(faces(k + g, p.modele, g, m), fane ? fois(c, FEUILLES[0]) : c);
    }

    private static int fois(int a, int b) {
        int r = 0;
        for (int s = 0; s <= 16; s += 8) r |= (a >> s & 255) * (b >> s & 255) / 255 << s;
        return r;
    }

    private static Sortie vers(RenderContext x) {
        RenderMaterial m = RendererAccess.INSTANCE.getRenderer().materialFinder().blendMode(BlendMode.CUTOUT_MIPPED).ambientOcclusion(TriState.FALSE).find();
        return (l, rgb) -> {
            int c = 0xFF000000 | rgb;
            for (BakedQuad q : l) x.getEmitter().fromVanilla(q, m, null).color(c, c, c, c).emit();
        };
    }

    private static int tour(BlockState s) {
        return ((int) s.getValue(MeubleBlock.FACING).toYRot() + 180) % 360;
    }

    /** Bac, pot ou plante d'intérieur posé. Sans moteur de rendu Fabric, seule la terre du modèle d'objet se voit. */
    static final class Bac extends ForwardingBakedModel {
        private final Def d;

        Bac(BakedModel m, Def d) {
            wrapped = m;
            this.d = d;
        }

        @Override public boolean isVanillaAdapter() { return !RendererAccess.INSTANCE.hasRenderer(); }

        @Override
        public void emitBlockQuads(BlockAndTintGetter l, BlockState s, BlockPos p, Supplier<RandomSource> r, RenderContext x) {
            super.emitBlockQuads(l, s, p, r, x);
            if (isVanillaAdapter()) return;
            pour(d, ((FabricBlockView) l).getBlockEntityRenderData(p) instanceof MeubleEntity.Terre t ? t : new MeubleEntity.Terre(2, List.of(), List.of()), tour(s), vers(x));
        }
    }

    /** Fleur en pleine terre : quatre orientations, d'après sa place. */
    static final class Fleur extends ForwardingBakedModel {
        Fleur(BakedModel objet) {
            wrapped = objet;
        }

        private static void dessine(BlockState s, int tour, Sortie o) {
            Plante p = Plante.graine(new net.minecraft.world.item.ItemStack(s.getBlock()));
            if (p != null) plante(p, s.getValue(FleurBlock.AGE), s.getValue(FleurBlock.HUMIDE), "sol" + tour, () -> tourne(tour * 90 + 20).translate(0, -.5f, 0), o);
        }

        @Override public boolean isVanillaAdapter() { return !RendererAccess.INSTANCE.hasRenderer(); }
        @Override public boolean useAmbientOcclusion() { return false; }

        @Override
        public void emitBlockQuads(BlockAndTintGetter l, BlockState s, BlockPos p, Supplier<RandomSource> r, RenderContext x) {
            if (!isVanillaAdapter()) dessine(s, (int) (Mth.getSeed(p) >> 4 & 3), vers(x));
        }

        @Override
        public List<BakedQuad> getQuads(BlockState s, Direction d, RandomSource r) {
            if (d != null || s == null || !(s.getBlock() instanceof FleurBlock)) return List.of();
            List<BakedQuad> o = new ArrayList<>();
            dessine(s, 0, (l, c) -> o.addAll(l));
            return o;
        }
    }
}

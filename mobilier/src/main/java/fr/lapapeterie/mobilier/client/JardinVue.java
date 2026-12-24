package fr.lapapeterie.mobilier.client;

import fr.lapapeterie.mobilier.Arrosoir;
import fr.lapapeterie.mobilier.Culture;
import fr.lapapeterie.mobilier.Def;
import fr.lapapeterie.mobilier.FleurBlock;
import fr.lapapeterie.mobilier.MeubleBlock;
import fr.lapapeterie.mobilier.MeubleEntity;
import fr.lapapeterie.mobilier.PartieBlock;
import fr.lapapeterie.mobilier.Plante;
import fr.lapapeterie.qualityoflife.client.Visee.Cible;
import fr.lapapeterie.qualityoflife.client.Visee.Vue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Texte du viseur pour l'arrosoir, les bacs, les pots et les fleurs. */
final class JardinVue {
    private JardinVue() {}

    static Cible vise(Vue v) {
        BlockPos m = PartieBlock.maitre(v.monde(), v.pos()), p = m == null ? v.pos() : m;
        BlockState s = v.monde().getBlockState(p);
        ItemStack main = v.main();
        if (main.getItem() instanceof Arrosoir && !v.joueur().isShiftKeyDown()) {
            int eau = Arrosoir.eau(main);
            if (Arrosoir.prise(v.joueur(), v.monde(), p, v.point().getLocation()) != null) return Cible.de(eau >= Arrosoir.PLEIN ? "Arrosoir plein" : "Remplir l'arrosoir · " + Arrosoir.litres(main));
            if (Culture.arrosable(v.monde(), p)) return Cible.de(eau < Arrosoir.VERSE && !v.joueur().isCreative() ? "Arrosoir vide : à remplir au robinet" : "Arroser · " + Arrosoir.litres(main));
            return null;
        }
        Plante g = Plante.graine(main);
        if (s.is(Blocks.FLOWER_POT) && g != null && g.fleur) return Cible.de("Planter : " + g.nom().getString());
        if (s.getBlock() instanceof FleurBlock && !(main.getItem() instanceof BlockItem)) return Cible.de(etat(Plante.graine(new ItemStack(s.getBlock())), s.getValue(FleurBlock.AGE), s.getValue(FleurBlock.HUMIDE), "Cueillir : "));
        if (!(s.getBlock() instanceof MeubleBlock b) || !b.def.vivant() || !(v.monde().getBlockEntity(p) instanceof MeubleEntity e)) return null;
        Def d = b.def;
        if (d.trous.length == 0) return e.humide >= 2 && "fleurs".equals(d.geste) ? null : main.getItem() instanceof BlockItem ? null : Cible.de(Culture.etat(e.humide));
        if (g == null && main.getItem() instanceof BlockItem) return null;
        int i = Culture.place(d, MeubleBlock.local(s, p, v.point().getLocation()));
        Plante a = Plante.de(e.plants[i]);
        if (a != null) return Cible.de(v.joueur().isShiftKeyDown() && main.isEmpty() ? "Arracher : " + a.nom().getString() : etat(a, e.ages[i], e.humide, "Récolter : "));
        return Cible.de(g == null ? "Place libre : tiens une graine, un légume ou une fleur" : "Planter : " + g.nom().getString());
    }

    private static String etat(Plante a, int age, int humide, String geste) {
        return a == null ? null : age >= Plante.MURE && humide > 0 ? geste + a.nom().getString() : Culture.texte(a, age, humide).getString();
    }
}

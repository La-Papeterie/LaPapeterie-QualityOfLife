package fr.lapapeterie.mobilier.client;

import fr.lapapeterie.mobilier.Def;
import fr.lapapeterie.mobilier.MeubleBlock;
import fr.lapapeterie.mobilier.MeubleEntity;
import fr.lapapeterie.mobilier.Mobilier;
import fr.lapapeterie.mobilier.PartieBlock;
import fr.lapapeterie.qualityoflife.client.Visee;
import fr.lapapeterie.qualityoflife.client.Visee.Cible;
import fr.lapapeterie.qualityoflife.client.Visee.Vue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Texte du viseur pour les meubles : même ordre que {@link MeubleBlock#use}. */
final class MeubleVue {
    private MeubleVue() {}

    static void init() {
        Visee.ajoute(MeubleVue::vise);
    }

    private static Cible vise(Vue v) {
        BlockPos m = PartieBlock.maitre(v.monde(), v.pos()), p = m == null ? v.pos() : m;
        BlockState s = m == null ? v.etat() : v.monde().getBlockState(m);
        if (!(s.getBlock() instanceof MeubleBlock b) || b.def.lampe != null || !(v.monde().getBlockEntity(p) instanceof MeubleEntity e)) return null;
        Def d = b.def;
        boolean haut = v.point().getDirection() == Direction.UP, bloc = v.main().getItem() instanceof BlockItem, eteint = d.courant && !e.alimente();
        Vec3 l = MeubleBlock.local(s, p, v.point().getLocation());
        if (v.main().is(Mobilier.ROULEAU)) return Cible.de(d.bac ? "Tremper le rouleau" : d.teinte >= 0 ? "Peindre le meuble" : null);
        if (v.main().is(Mobilier.POT)) return Cible.de(d.bac ? "Verser la peinture" : null);
        if (v.main().getItem() instanceof DyeItem && d.teinte >= 0 && !d.bac) return Cible.de("Teindre");
        if (d.atelier != null) return Cible.de(d.atelier.equals("couleur") ? "Mélanger une couleur" : "Fabriquer des meubles");
        if (d.geste != null && !(haut && bloc)) return Cible.de(eteint ? "Pas de courant" : geste(d.geste, s.getValue(MeubleBlock.LIT)));
        if (Mobilier.FLOWCRAFT && d.eau) {
            Cible c = EauVue.vise(v, p, s, l);
            if (c != null) return c;
        }
        if (!haut || !bloc) {
            boolean bouton = d.surBouton(l.x, l.y, haut);
            if (d.repare && bouton) return Cible.de("Réparer le véhicule");
            if (d.gonfle && bouton) return Cible.de(eteint ? "Pas de courant" : "Regonfler les pneus");
            if (d.cafe) return Cible.de(eteint ? "Pas de courant" : "Prendre un café");
            if (d.allumable() && bouton) {
                boolean on = s.getValue(MeubleBlock.LIT);
                return Cible.de(eteint ? e.branchement().prise == 0 ? "À brancher sur une prise" : "Pas de courant" : d.laver ? on ? "Arrêter" : "Lancer le lavage" : d.douche ? on ? "Fermer l'eau" : "Ouvrir l'eau" : on ? "Éteindre" : "Allumer");
            }
        }
        if (d.dort) return Cible.de(v.monde().isDay() ? "S'allonger" : "Dormir");
        if (d.couche > 0 && !d.canape && !d.bain) return Cible.de("S'allonger");
        if (d.toilettes || d.assise > 0 && !bloc) return Cible.de("S'asseoir");
        if (d.cases == 0 || haut && bloc) return null;
        for (Def.Piece q : d.pieces) if (l.x > q.c[0] - .3 && l.x < q.c[3] + .3 && l.y > q.c[1] - .3 && l.y < q.c[4] + .3 && l.z < q.c[5] + 1)
            return piece(q, p, s);
        return Cible.de(d.etal ? "Poser ou prendre" : "Ouvrir");
    }

    static Cible piece(Def.Piece q, BlockPos p, BlockState s) {
        return new Cible(q.m.equals("z") ? "Ouvrir le tiroir" : "Ouvrir la porte", p, s.getValue(MeubleBlock.FACING), new double[]{q.c[0], q.c[1], q.c[2], q.c[3], q.c[4], q.c[5]});
    }

    private static String geste(String g, boolean on) {
        return switch (g) {
            case "plante" -> "Arroser";
            case "fleurs" -> "Cueillir ou arroser";
            case "potager" -> "Récolter ou arroser";
            case "heure" -> "Lire l'heure";
            case "globe" -> "Se repérer";
            case "copie" -> "Copier une carte ou un livre";
            case "tableau" -> "Accrocher ou lire la note";
            case "papier" -> "Prendre du papier";
            case "pain" -> "Griller du pain";
            case "the" -> "Se servir un thé";
            case "eteint" -> "Éteindre les feux autour";
            case "arrose" -> "Arroser les cultures";
            case "calin" -> "Faire un câlin";
            case "jeu" -> "Jouer";
            case "fusee" -> "Lancer la fusée";
            case "seche" -> "Prendre une serviette chaude";
            case "cone" -> "Le mettre sur la tête";
            case "rideau" -> on ? "Tirer le rideau" : "Ouvrir le rideau";
            case "parasol" -> on ? "Déplier" : "Replier";
            case "miroir" -> "Se regarder";
            case "tapis", "tipi" -> "S'asseoir";
            default -> null;
        };
    }
}

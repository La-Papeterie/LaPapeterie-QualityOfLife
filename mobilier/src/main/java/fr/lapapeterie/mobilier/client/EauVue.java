package fr.lapapeterie.mobilier.client;

import com.flowcraft.block.BathtubBlock;
import com.flowcraft.block.FaucetBlock;
import com.flowcraft.block.LongTubBlock;
import com.flowcraft.block.PipeBlock;
import com.flowcraft.block.SinkBlock;
import com.flowcraft.block.TallShowerBlock;
import fr.lapapeterie.mobilier.Def;
import fr.lapapeterie.mobilier.MeubleBlock;
import fr.lapapeterie.mobilier.compat.EauBlock;
import fr.lapapeterie.qualityoflife.client.Visee;
import fr.lapapeterie.qualityoflife.client.Visee.Cible;
import fr.lapapeterie.qualityoflife.client.Visee.Vue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Texte du viseur pour nos meubles à eau et pour la plomberie de Flowcraft. À n'appeler qu'avec Flowcraft. */
final class EauVue {
    private EauVue() {}

    static void init() {
        Visee.ajoute(v -> Cible.de(plomberie(v)));
    }

    /** Null : on vise le rangement, dont s'occupe {@link MeubleVue}. */
    static Cible vise(Vue v, BlockPos p, BlockState s, Vec3 l) {
        if (!(s.getBlock() instanceof EauBlock b) || b.def.douche) return null;
        Direction f = s.getValue(MeubleBlock.FACING);
        EauBlock.Vise z = b.vise(l);
        if (z.zone() == EauBlock.Zone.ROBINET) return new Cible(s.getValue(EauBlock.robinet(z.cote())) ? "Fermer le robinet" : "Ouvrir le robinet", p, f, z.boite());
        if (b.def.bain && !b.surBonde(l)) return Cible.de("Prendre un bain");
        if (z.zone() == EauBlock.Zone.BONDE) return new Cible(s.getValue(EauBlock.bonde(z.cote())) ? "Boucher" : "Vider", p, f, z.boite());
        Def.Piece q = null;
        for (Def.Piece o : b.def.pieces) if (q == null || l.x >= o.c[0]) q = o;
        return q == null ? null : MeubleVue.piece(q, p, s);
    }

    /** Tuyau d'arrosage, pompe et enrouleur (Flowcraft 1.11) : lus par leur nom, pour marcher aussi avec une version plus ancienne. */
    private static String arrosage(Vue v, BlockState s) {
        var noms = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        String b = noms.getKey(s.getBlock()).toString();
        boolean tuyau = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(v.main().getItem()).toString().equals("flowcraft:hose"), pompe = b.equals("flowcraft:pressure_pump");
        if (b.equals("flowcraft:hose_reel")) {
            boolean plein = "true".equals(lit(s, "hose"));
            return tuyau ? plein ? "Il y a déjà un tuyau dessus" : "Enrouler le tuyau" : !v.main().isEmpty() ? null : plein ? "Prendre la lance" : "Vide : à garnir d'un tuyau d'arrosage";
        }
        if (tuyau && lit(noms.get(new net.minecraft.resources.ResourceLocation("flowcraft", "hose_reel")).defaultBlockState(), "hose") != null && (pompe || b.equals("flowcraft:faucet") || s.getBlock() instanceof PipeBlock p && !p.isWaste()))
            return v.main().hasTag() && v.main().getTag().contains("Anchor") && v.main().getTag().getLong("Anchor") == v.pos().asLong() ? "Débrancher le tuyau" : "Brancher le tuyau";
        return pompe ? "Pression " + lit(s, "pressure") + "/5 · clic : monter · accroupi : baisser" : null;
    }

    private static String lit(BlockState s, String nom) {
        var p = s.getBlock().getStateDefinition().getProperty(nom);
        return p == null ? null : s.getValue(p).toString();
    }

    private static String plomberie(Vue v) {
        BlockState s = v.etat();
        Block b = s.getBlock();
        String tuyau = arrosage(v, s);
        if (tuyau != null) return tuyau;
        double y = v.point().getLocation().y - v.pos().getY();
        if (b instanceof PipeBlock) return !s.getValue(PipeBlock.COVERED) && v.main().getItem() instanceof BlockItem i && PipeBlock.plain(i.getBlock().defaultBlockState()) ? "Cacher le tuyau" : null;
        if (b instanceof BathtubBlock) return s.getValue(BathtubBlock.PLUG_OUT) ? "Boucher" : "Vider";
        if (!(b instanceof FaucetBlock)) return null;
        String eau = s.getValue(FaucetBlock.OPEN) ? "Fermer l'eau" : "Ouvrir l'eau";
        if (b instanceof SinkBlock) return y < .98 && v.point().getDirection() == Direction.UP ? s.getValue(BathtubBlock.PLUG_OUT) ? "Boucher" : "Vider" : eau;
        if (b instanceof LongTubBlock) {
            double[] c = Def.detourne(v.point().getLocation().x - v.pos().getX() - .5, v.point().getLocation().z - v.pos().getZ() - .5, s.getValue(FaucetBlock.FACING));
            boolean robinet = s.getValue(LongTubBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.FOOT && c[0] > .26 && c[1] > .26;
            return robinet ? eau : s.getValue(BathtubBlock.PLUG_OUT) ? "Boucher" : "Vider";
        }
        if (b instanceof TallShowerBlock t && t.isCabin()) {
            Vec3 c = v.joueur().getBoundingBox().getCenter();
            boolean dedans = Math.hypot(c.x - v.pos().getX() - .5, c.z - v.pos().getZ() - .5) < .5;
            double[] a = Def.detourne(v.point().getLocation().x - v.pos().getX() - .5, v.point().getLocation().z - v.pos().getZ() - .5, s.getValue(FaucetBlock.FACING));
            if (!dedans && !(s.getValue(TallShowerBlock.DOOR) && a[1] > .2 && Math.abs(a[0]) < .42)) return s.getValue(TallShowerBlock.DOOR) ? "Fermer la porte" : "Ouvrir la porte";
        }
        return eau;
    }
}

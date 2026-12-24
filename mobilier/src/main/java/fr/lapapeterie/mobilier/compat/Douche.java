package fr.lapapeterie.mobilier.compat;

import com.flowcraft.block.BathtubBlock;
import com.flowcraft.block.LongTubBlock;
import com.flowcraft.block.Outlet;
import com.flowcraft.block.ShowerHeadBlock;
import com.flowcraft.block.TallShowerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Douches et baignoires de Flowcraft (les nôtres sont dans MeubleEntity). À ne charger qu'avec Flowcraft. */
public final class Douche {
    private Douche() {}

    /**
     * Vrai si l'eau coule sur ce joueur, ou s'il est dans une baignoire raccordée.
     * shortcut: l'eau est simulée chez les clients, le serveur ne voit pas le niveau d'une cuve ; à revoir si Flowcraft le lui donne.
     */
    public static boolean sous(Player p) {
        Level l = p.level();
        BlockPos pied = BlockPos.containing(p.getX(), p.getY() + .1, p.getZ());
        for (int y = 0; y < 4; y++) {
            BlockState s = l.getBlockState(pied.above(y));
            if ((s.getBlock() instanceof ShowerHeadBlock || s.getBlock() instanceof TallShowerBlock) && coule(l, pied.above(y), s)) return true;
        }
        BlockState cuve = l.getBlockState(pied);
        if (cuve.getBlock() instanceof LongTubBlock) {
            for (BlockPos q : BlockPos.betweenClosed(pied.offset(-1, 0, -1), pied.offset(1, 0, 1)))
                if (l.getBlockState(q).getBlock() instanceof LongTubBlock b && RobinetEau.source(l, q, l.getBlockState(q), b) != null) return true;
        } else if (cuve.getBlock() instanceof BathtubBlock) { // sans robinet à elle : il en faut un ouvert juste à côté ou au-dessus
            for (BlockPos q : BlockPos.betweenClosed(pied.offset(-1, 0, -1), pied.offset(1, 2, 1))) if (coule(l, q, l.getBlockState(q))) return true;
        }
        return false;
    }

    private static boolean coule(Level l, BlockPos p, BlockState s) {
        return s.getBlock() instanceof Outlet o && o.isOpen(s) && RobinetEau.source(l, p, s, o) != null;
    }
}

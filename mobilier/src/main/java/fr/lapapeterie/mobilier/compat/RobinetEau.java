package fr.lapapeterie.mobilier.compat;

import com.flowcraft.block.Outlet;
import com.flowcraft.block.PipeBlock;
import com.flowcraft.block.PipeNet;
import fr.lapapeterie.mobilier.Arrosoir;
import fr.lapapeterie.mobilier.MeubleBlock;
import fr.lapapeterie.mobilier.Def;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/** Robinets de Flowcraft et de nos meubles, pour l'arrosoir. À ne charger qu'avec Flowcraft. */
public final class RobinetEau {
    private RobinetEau() {}

    public static Arrosoir.Prise prise(Player j, Level l, BlockPos p, BlockState s, Vec3 v) {
        if (!(s.getBlock() instanceof Outlet o)) return null;
        int cote = 0;
        if (s.getBlock() instanceof EauBlock b) {
            if (!b.def.eau) return null;
            EauBlock.Vise z = b.def.douche ? null : b.vise(MeubleBlock.local(s, p, v));
            if (z != null && z.zone() == EauBlock.Zone.RANGEMENT && !b.def.bain) return null;
            if (z != null) cote = z.cote();
        } else if (!s.hasProperty(BlockStateProperties.OPEN)) return null;
        Vec3 jet = jet(p, s, o, cote);
        if (jet == null) jet = v.add(0, .5, 0);
        var sol = l.clip(new ClipContext(jet.add(0, -.02, 0), jet.add(0, -3, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, j));
        double y = Math.min(sol.getLocation().y, jet.y - .36); // robinet trop bas pour l'arrosoir : il s'enfonce un peu
        return new Arrosoir.Prise(seau -> {
            BlockPos q = source(l, p, s, o);
            return q == null ? EauBlock.ARRIVEE : seau && !PipeNet.draw(l, q) ? "Il n'y a plus d'eau à la source" : null;
        }, new Vec3(jet.x, y, jet.z), (float) (jet.y - y));
    }

    /** D'où tombe l'eau, dans le monde. */
    private static Vec3 jet(BlockPos p, BlockState s, Outlet o, int cote) {
        List<Outlet.Spout> t = o.spouts(s);
        if (s.getBlock() instanceof EauBlock && !s.getValue(EauBlock.robinet(cote))) t = o.spouts(s.setValue(MeubleBlock.LIT, cote == 0).setValue(EauBlock.LIT2, cote == 1));
        if (t.isEmpty()) return null;
        double x = 0, y = 0, z = 0;
        boolean deux = t.size() == 2; // double vasque ouverte des deux côtés
        for (Outlet.Spout q : deux ? List.of(t.get(cote)) : t) {
            x += q.x() / (deux ? 1 : t.size());
            y += q.y() / (deux ? 1 : t.size());
            z += q.z() / (deux ? 1 : t.size());
        }
        double[] d = Def.tourne(x - .5, z - .5, s.getValue(HorizontalDirectionalBlock.FACING));
        return new Vec3(p.getX() + .5 + d[0], p.getY() + y, p.getZ() + .5 + d[1]);
    }

    static BlockPos source(Level l, BlockPos p, BlockState s, Outlet o) {
        for (BlockPos q : o.feeds(s, p)) if (l.getBlockState(q).getBlock() instanceof PipeBlock t && !t.isWaste()) {
            BlockPos r = PipeNet.source(l, q);
            if (r != null) return r;
        }
        return null;
    }
}

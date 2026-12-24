package fr.lapapeterie.vehicules.pompiers.compat;

import com.flowcraft.Flowcraft;
import com.flowcraft.Settings;
import com.flowcraft.block.JetReach;
import com.flowcraft.block.JunctionBoxBlock;
import com.flowcraft.block.Outlet;
import com.flowcraft.block.PipeBlock;
import com.flowcraft.block.PipeNet;
import com.flowcraft.liquid.Liquid;
import fr.lapapeterie.vehicules.pompiers.BorneBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Borne raccordée au réseau de Flowcraft : un tuyau d'arrivée se branche dessous ou sur les côtés. À ne charger qu'avec Flowcraft. */
public final class BorneEau extends BorneBlock implements Outlet {
    public BorneEau(Properties p) {
        super(p);
    }

    /** Toujours fermée pour Flowcraft : elle ne coule que par nos tuyaux. */
    @Override
    public boolean isOpen(BlockState s) {
        return false;
    }

    @Override
    public boolean fedFrom(BlockState s, Direction d) {
        return d != Direction.UP;
    }

    @Override
    public List<BlockPos> feeds(BlockState s, BlockPos p) {
        List<BlockPos> l = new ArrayList<>();
        for (Direction d : Direction.values()) if (d != Direction.UP) l.add(p.relative(d));
        return l;
    }

    @Override
    public List<Spout> spouts(BlockState s) {
        return List.of();
    }

    /** Case d'eau au bout des tuyaux de cette borne, ou null. */
    public static BlockPos source(Level l, BlockPos p, BlockState s) {
        if (!(s.getBlock() instanceof BorneEau b)) return null;
        for (BlockPos q : b.feeds(s, p)) {
            BlockState t = l.getBlockState(q);
            if (t.getBlock() instanceof JunctionBoxBlock && t.getValue(JunctionBoxBlock.WET)) return q;
            if (!(t.getBlock() instanceof PipeBlock o) || o.isWaste()) continue;
            BlockPos r = PipeNet.source(l, q);
            if (r != null) return r;
        }
        return null;
    }

    public static boolean sourceFixe(Level l, BlockPos p) {
        return l.getBlockState(p).is(Flowcraft.SPRING);
    }

    // ------------------------------------------------------------- Client

    /** Eau simulée au bout de cette borne ou dans cette case ? À vide, elle est prise ici, dans la simulation du joueur. */
    public static boolean simulee(Level l, BlockPos p, boolean prise) {
        BlockState s = l.getBlockState(p);
        BlockPos q = s.getBlock() instanceof BorneEau ? source(l, p, s) : p;
        if (q == null || !Liquid.hasRenderer || !PipeNet.drainable(l, q) || l.getBlockState(q).getBlock() instanceof JunctionBoxBlock) return false;
        Liquid.Water w = Liquid.waterAt(q.getX(), q.getY(), q.getZ());
        if (w == null || w.fill() < .1f) return false;
        if (prise) PipeNet.draw(l, q);
        return true;
    }

    /** Jet physique tenu pendant cette image. d normalisé, vitesse en blocs par seconde, débit en litres par seconde. */
    public static void jet(Level l, Object cle, Vec3 p, Vec3 d, float vitesse, float debit) {
        if (!Liquid.hasRenderer || !Settings.WATER.on()) return;
        double[] a = {p.x, p.y, p.z};
        float[] v = {(float) d.x, (float) d.y, (float) d.z};
        Liquid.Tap avant = Liquid.heldTap(cle);
        float portee = avant != null && l.getGameTime() % 3 != 0 ? avant.reach : JetReach.of(l, a, v, vitesse, null, List.of());
        Liquid.holdTap(cle, new Liquid.Tap(a, v, debit, vitesse, portee).thin(.045f, .5f));
    }
}

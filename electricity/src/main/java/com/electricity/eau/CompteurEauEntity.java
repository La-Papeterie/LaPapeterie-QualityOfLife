package com.electricity.eau;

import com.electricity.block.Synced;
import com.flowcraft.Flowcraft;
import com.flowcraft.block.JunctionBoxBlock;
import com.flowcraft.block.Outlet;
import com.flowcraft.block.PipeBlock;
import com.flowcraft.block.SinkBlock;
import com.flowcraft.liquid.Liquid;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Compte ce qui coule derrière lui, une fois par seconde. Les chiffres sont dans {@link ReseauEau} ; ici, seulement ce que montre le cadran. */
public class CompteurEauEntity extends Synced {
    private static final int MAX = 2000;

    /** Côté d'où on lit le cadran d'un compteur vertical. */
    public Direction cadran = Direction.NORTH;
    /** Affichés : litres, débit (L/min) et coupure. */
    public double litres, debit;
    public String raison = "";

    public CompteurEauEntity(BlockPos p, BlockState s) { super(Eau.ENTITE, p, s); }

    /** Ce qu'il y a d'un côté du compteur. */
    private static final class Cote {
        boolean eau;
        double debits;
        int ouverts;
        /** Compteurs rencontrés sans en traverser un autre. */
        final Set<Long> compteurs = new HashSet<>();
    }

    private static boolean watery(Level l, BlockPos p, BlockState s) {
        if (s.getBlock() instanceof JunctionBoxBlock) return s.getValue(JunctionBoxBlock.WET);
        if (l.getFluidState(p).is(FluidTags.WATER) || s.is(Flowcraft.SPRING)) return true;
        if (!Liquid.hasRenderer) return false;
        Liquid.Water w = Liquid.waterAt(p.getX(), p.getY(), p.getZ());
        return w != null && w.fill() > 0.3F;
    }

    private static boolean carries(BlockState s, Direction side) { return s.getBlock() instanceof PipeBlock b ? !b.isWaste() && s.getValue(PipeBlock.prop(side)) : s.getBlock() instanceof SinkBlock && side != Direction.UP; }

    /** Suit les tuyaux à partir de ce côté, sans repasser par le compteur. Les règles sont celles de PipeNet, dans Liquids+. */
    private Cote explore(Direction side) {
        Cote c = new Cote();
        record Pas(BlockPos p, boolean direct) {}
        ArrayDeque<Pas> todo = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        seen.add(worldPosition);
        BlockPos first = worldPosition.relative(side);
        if (!level.isLoaded(first)) return c;
        BlockState fs = level.getBlockState(first);
        seen.add(first);
        if (carries(fs, side.getOpposite())) todo.add(new Pas(first, true));
        else if (!(fs.getBlock() instanceof PipeBlock)) c.eau = watery(level, first, fs);
        outlet(c, fs, side.getOpposite());
        while (!todo.isEmpty() && seen.size() < MAX) {
            Pas x = todo.poll();
            BlockState s = level.getBlockState(x.p);
            boolean direct = x.direct;
            if (s.getBlock() instanceof CompteurEauBlock) {
                if (direct) c.compteurs.add(x.p.asLong());
                direct = false;
            }
            for (Direction d : Direction.values()) {
                BlockPos n = x.p.relative(d);
                if (seen.contains(n) || !level.isLoaded(n)) continue;
                BlockState ns = level.getBlockState(n);
                if (carries(s, d) && carries(ns, d.getOpposite())) {
                    seen.add(n);
                    todo.add(new Pas(n, direct));
                    outlet(c, ns, d.getOpposite());
                } else if (ns.getBlock() instanceof CompteurEauBlock && ns.getValue(CompteurEauBlock.FACING).getAxis() == d.getAxis() && carries(s, d)) {
                    seen.add(n); // compteur fermé : l'eau s'y arrête, mais il est bien derrière nous
                    if (direct) c.compteurs.add(n.asLong());
                } else if (!(ns.getBlock() instanceof PipeBlock)) {
                    if (ns.getBlock() instanceof Outlet o) {
                        if (o.fedFrom(ns, d.getOpposite())) {
                            seen.add(n);
                            outlet(c, ns, d.getOpposite());
                        }
                    } else if (!(s.getBlock() instanceof SinkBlock) && !(ns.getBlock() instanceof com.flowcraft.block.Siphon)) c.eau |= watery(level, n, ns);
                }
            }
        }
        return c;
    }

    private static void outlet(Cote c, BlockState s, Direction from) {
        if (!(s.getBlock() instanceof Outlet o) || !o.isOpen(s) || !o.fedFrom(s, from)) return;
        c.ouverts++;
        for (Outlet.Spout j : o.spouts(s)) c.debits += j.rate();
    }

    void tick(ServerLevel sl) {
        if ((sl.getGameTime() + worldPosition.hashCode()) % 20 != 0) return;
        ReseauEau r = ReseauEau.de(sl);
        Abonne a = r.de(worldPosition);
        Direction f = getBlockState().getValue(CompteurEauBlock.FACING);
        Cote haut = explore(f.getOpposite()), bas = explore(f);
        if (!haut.eau && bas.eau) { // posé à l'envers : il se retourne
            sl.setBlock(worldPosition, CompteurEauBlock.joined(getBlockState().setValue(CompteurEauBlock.FACING, f.getOpposite()), sl, worldPosition), 3);
            Cote t = haut;
            haut = bas;
            bas = t;
        }
        // shortcut: un serveur dédié ne connaît pas l'eau simulée (elle vit chez les joueurs) : sans source visible, il croit l'eau présente. À revoir si Liquids+ la donne un jour.
        boolean arrive = haut.eau || !Liquid.hasRenderer;
        boolean fuyait = a.coule >= Abonne.FUITE;
        if (a.seconde(bas.debits, bas.ouverts, arrive)) r.note(worldPosition.asLong(), a, "limite", "Limite atteinte : " + Math.round(a.limite / 1000) + " m³");
        if (!fuyait && a.coule >= Abonne.FUITE) r.note(worldPosition.asLong(), a, "fuite", "L'eau coule sans arrêt : robinet oublié ou fuite");
        for (long q : bas.compteurs) {
            Abonne b = r.compteurs.get(q);
            if (b != null && b.amont != worldPosition.asLong()) {
                b.amont = worldPosition.asLong();
                r.setDirty();
            }
        }
        if (a.debit > 0) r.setDirty();
        applique();
    }

    /** Met la vanne et le cadran d'accord avec l'abonné. */
    public void applique() {
        if (!(level instanceof ServerLevel sl)) return;
        Abonne a = ReseauEau.de(sl).de(worldPosition);
        BlockState s = getBlockState();
        if (s.getValue(CompteurEauBlock.OPEN) != a.ouvert()) sl.setBlock(worldPosition, CompteurEauBlock.joined(s.setValue(CompteurEauBlock.OPEN, a.ouvert()), sl, worldPosition), 3);
        double d = a.ouvert() ? a.debit : 0;
        if (Math.abs(a.litres - litres) < 0.5 && d == debit && raison.equals(a.raison())) return;
        litres = a.litres;
        debit = d;
        raison = a.raison();
        sync();
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putInt("cadran", cadran.get2DDataValue());
        t.putDouble("litres", litres);
        t.putDouble("debit", debit);
        t.putString("raison", raison);
    }

    @Override
    public void load(CompoundTag t) {
        cadran = Direction.from2DDataValue(t.getInt("cadran"));
        litres = t.getDouble("litres");
        debit = t.getDouble("debit");
        raison = t.getString("raison");
        super.load(t);
    }
}

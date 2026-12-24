package fr.lapapeterie.vehicules.chantier;

import fr.lapapeterie.vehicules.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.function.Predicate;

/** Répartition d'un tas sur le sol : chaque unité va dans la colonne qui garde un cône de pente régulière. */
public final class Tas {
    private static final int RAYON = 8, HAUT = 5;
    /** Couches perdues par bloc de distance au centre : pente du talus. */
    private static final double PENTE = 5.2;

    private Tas() {}

    static boolean est(BlockState s) {
        return s.getBlock() instanceof TasBlock;
    }

    static boolean porte(BlockGetter l, BlockPos p) {
        BlockState s = l.getBlockState(p);
        return est(s) ? s.getValue(TasBlock.COUCHES) == TasBlock.MAX : s.isFaceSturdy(l, p, Direction.UP);
    }

    private static boolean libre(BlockState s) {
        return s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty();
    }

    /** Verse une unité au plus près de (x, z), en tombant depuis p. ok : cases permises. Faux s'il n'y a plus de place. */
    public static boolean verse(ServerLevel l, BlockPos p, double x, double z, Vrac v, Predicate<BlockPos> ok) {
        BlockPos meilleur = null;
        double note = Double.MAX_VALUE;
        for (int dx = -RAYON; dx <= RAYON; dx++) for (int dz = -RAYON; dz <= RAYON; dz++) {
            double d = Math.hypot(p.getX() + dx + .5 - x, p.getZ() + dz + .5 - z);
            if (d > RAYON || d * PENTE >= note) continue;
            // Au centre on tombe jusqu'à 8 blocs ; autour, on reste au niveau du tas, à 2 blocs près.
            BlockPos c = sol(l, p.offset(dx, 0, dz), 8);
            if (c == null) continue;
            int h = hauteur(l, c);
            if (h >= HAUT * TasBlock.MAX) continue;
            double n = h + d * PENTE;
            if (n >= note) continue;
            BlockPos q = est(l.getBlockState(c)) && l.getBlockState(c).getValue(TasBlock.COUCHES) < TasBlock.MAX ? c : est(l.getBlockState(c)) ? c.above() : c;
            if (!est(l.getBlockState(q)) && !libre(l.getBlockState(q)) || !ok.test(q) || occupe(l, q)) continue;
            note = n;
            meilleur = q;
        }
        if (meilleur == null) return false;
        BlockState s = l.getBlockState(meilleur);
        if (!est(s)) {
            if (!s.isAir()) l.destroyBlock(meilleur, true);
            l.setBlock(meilleur, ModBlocks.TAS.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        if (!(l.getBlockEntity(meilleur) instanceof TasBlockEntity t)) return false;
        t.ajoute(v);
        return true;
    }

    /** Première case où poser dans cette colonne : le haut du tas, ou l'air juste au-dessus du sol. */
    private static BlockPos sol(ServerLevel l, BlockPos p, int chute) {
        if (!l.isLoaded(p)) return null;
        BlockPos.MutableBlockPos m = p.mutable();
        // Le point de départ peut être dans le tas déjà monté : on remonte à l'air libre.
        for (int i = 0; i < HAUT && est(l.getBlockState(m)); i++) m.move(Direction.UP);
        if (!est(l.getBlockState(m)) && !libre(l.getBlockState(m))) return null;
        for (int i = 0; i <= chute; i++) {
            if (est(l.getBlockState(m))) return m.immutable();
            BlockPos b = m.below();
            if (est(l.getBlockState(b))) return b;
            if (!libre(l.getBlockState(m))) return null;
            if (porte(l, b)) return m.immutable();
            if (!libre(l.getBlockState(b))) return null;
            m.move(Direction.DOWN);
        }
        return null;
    }

    /** Couches empilées jusqu'à cette case comprise. */
    private static int hauteur(BlockGetter l, BlockPos c) {
        int h = 0;
        for (BlockPos q = c; est(l.getBlockState(q)); q = q.below()) h += l.getBlockState(q).getValue(TasBlock.COUCHES);
        return h;
    }

    private static boolean occupe(ServerLevel l, BlockPos q) {
        return !l.getEntitiesOfClass(LivingEntity.class, new AABB(q), e -> e.isAlive() && !e.isPassenger()).isEmpty();
    }

    /** Prend une unité au sommet du tas dont p fait partie. */
    public static Vrac prend(ServerLevel l, BlockPos p) {
        BlockPos haut = p;
        int max = -1;
        double pres = 0;
        ArrayDeque<BlockPos> file = new ArrayDeque<>();
        HashSet<BlockPos> vus = new HashSet<>();
        file.add(p);
        vus.add(p);
        while (!file.isEmpty() && vus.size() < 600) {
            BlockPos q = file.poll();
            BlockState s = l.getBlockState(q);
            if (!est(s)) continue;
            int h = q.getY() * TasBlock.MAX + s.getValue(TasBlock.COUCHES);
            double d = q.distSqr(p);
            // À hauteur égale, la case la plus proche du clic.
            if (!est(l.getBlockState(q.above())) && (h > max || h == max && d < pres)) {
                max = h;
                pres = d;
                haut = q;
            }
            for (Direction o : Direction.values()) if (vus.add(q.relative(o))) file.add(q.relative(o));
        }
        return l.getBlockEntity(haut) instanceof TasBlockEntity t ? t.retire() : null;
    }

    /** La case p n'est plus portée : son contenu descend. Ce qui ne trouve pas de place tombe en objets. */
    static void tombe(ServerLevel l, BlockPos p) {
        if (!(l.getBlockEntity(p) instanceof TasBlockEntity t)) return;
        int[] q = t.contenu.clone();
        t.vide();
        l.removeBlock(p, false);
        for (Vrac v : Vrac.TOUS) for (int i = 0; i < q[v.ordinal()]; i++)
            if (!verse(l, p, p.getX() + .5, p.getZ() + .5, v, c -> true)) Block.popResource(l, p, new net.minecraft.world.item.ItemStack(v.item()));
    }
}

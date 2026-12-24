package fr.lapapeterie.vehicules.pompiers;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;

/**
 * D'où vient l'eau d'une borne ou d'un tuyau plongé dans une cuve.
 * L'eau versée de Flowcraft n'existe que chez les joueurs : le joueur qui tient le tuyau dit au serveur ce qu'il voit ({@link #vu}),
 * et vide sa propre simulation à mesure. Le serveur borne la distance, le débit et la durée de cette information.
 */
public final class Reseau {
    static final boolean FLOWCRAFT = FabricLoader.getInstance().isModLoaded("flowcraft");
    /** Case regardée par un joueur, et tick jusqu'auquel son eau simulée est tenue pour vraie. */
    private static final Map<BlockPos, Long> VUES = new HashMap<>();

    private Reseau() {}

    static void arret() {
        VUES.clear();
    }

    /** Un joueur annonce de l'eau simulée à cette case (borne ou cuve). */
    public static void vu(ServerPlayer j, BlockPos p) {
        if (!FLOWCRAFT || !j.level().isLoaded(p) || j.distanceToSqr(p.getX() + .5, p.getY() + .5, p.getZ() + .5) > 48 * 48 || !j.mayBuild()) return;
        if (VUES.size() > 500) VUES.clear();
        VUES.put(p.immutable(), j.level().getGameTime() + 40);
    }

    static boolean vue(Level l, BlockPos p) {
        Long t = VUES.get(p);
        return t != null && l.getGameTime() <= t;
    }

    static int prend(ServerLevel l, BlockPos p, BlockState s, int n) {
        if (!FLOWCRAFT) return 0;
        BlockPos src = fr.lapapeterie.vehicules.pompiers.compat.BorneEau.source(l, p, s);
        if (src == null) return vue(l, p) ? n : 0;
        int c = Source.cuve(l, src, n); // boîte de jonction : l'eau vient de Create, elle est comptée
        return c > 0 ? c : l.getFluidState(src).is(FluidTags.WATER) || fr.lapapeterie.vehicules.pompiers.compat.BorneEau.sourceFixe(l, src) ? n : vue(l, p) ? n : 0;
    }

    /** Tuyau plongé dans l'eau : une source se renouvelle, l'eau versée de Flowcraft se vide chez les joueurs. */
    static int eauLibre(ServerLevel l, BlockPos p, int n) {
        return l.getFluidState(p).is(FluidTags.WATER) || vue(l, p) ? n : 0;
    }
}

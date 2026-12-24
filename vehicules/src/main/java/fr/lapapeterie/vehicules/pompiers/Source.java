package fr.lapapeterie.vehicules.pompiers;

import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Bout d'un tuyau de pompier : un véhicule-citerne ({@code vehicule}), sinon une case (borne, cuve ou eau). */
public record Source(UUID vehicule, BlockPos pos) {
    public CompoundTag ecrit() {
        CompoundTag t = new CompoundTag();
        if (vehicule != null) t.putUUID("vehicule", vehicule);
        else t.putLong("pos", pos.asLong());
        return t;
    }

    public static Source lit(CompoundTag t) {
        return t == null ? null : t.hasUUID("vehicule") ? new Source(t.getUUID("vehicule"), null) : t.contains("pos") ? new Source(null, BlockPos.of(t.getLong("pos"))) : null;
    }

    /** Point d'accroche, ou null si ce bout n'existe plus ou n'est pas chargé. */
    public Vec3 point(Level l, Vec3 vers, float partiel) {
        if (vehicule != null) {
            EntityVehicleF_Physics v = Citerne.trouve(l, vehicule);
            return v == null ? null : Citerne.raccord(v, vers, partiel);
        }
        if (!l.isLoaded(pos)) return null;
        BlockState s = l.getBlockState(pos);
        return s.getBlock() instanceof BorneBlock ? BorneBlock.raccord(pos, s) : Vec3.atCenterOf(pos);
    }

    /** Prend jusqu'à n millibuckets d'eau. Serveur. */
    public int prend(ServerLevel l, int n) {
        if (vehicule != null) {
            EntityVehicleF_Physics v = Citerne.trouve(l, vehicule);
            return v == null ? 0 : -Citerne.bouge(v, -n);
        }
        if (!l.isLoaded(pos)) return 0;
        BlockState s = l.getBlockState(pos);
        if (s.getBlock() instanceof BorneBlock) return Reseau.prend(l, pos, s, n);
        int c = cuve(l, pos, n);
        return c > 0 ? c : Reseau.eauLibre(l, pos, n);
    }

    /** Eau d'une cuve de n'importe quel mod (réservoir Create, boîte de jonction...). */
    static int cuve(ServerLevel l, BlockPos p, int n) {
        for (Direction d : Direction.values()) {
            var c = FluidStorage.SIDED.find(l, p, d);
            if (c == null || !c.supportsExtraction()) continue;
            try (Transaction t = Transaction.openOuter()) {
                long q = c.extract(FluidVariant.of(Fluids.WATER), n * (FluidConstants.BUCKET / 1000), t);
                if (q <= 0) continue;
                t.commit();
                return (int) (q / (FluidConstants.BUCKET / 1000));
            }
        }
        return 0;
    }
}

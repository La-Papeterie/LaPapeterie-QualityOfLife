package fr.lapapeterie.vehicules.block;

import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import fr.lapapeterie.vehicules.registry.ModBlockEntities;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Vitesse du véhicule le plus proche devant le panneau (0 : panneau éteint). */
public class PedagoRadarBlockEntity extends OwnedBlockEntity {
    private static final int[] LIMITS = {30, 50, 70, 80, 90, 110, 130};
    private static final int RANGE = 32;

    private int limit = 50;
    private int speed;

    public PedagoRadarBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PEDAGO.get(), pos, state);
    }

    public int getLimit() {
        return limit;
    }

    public int getSpeed() {
        return speed;
    }

    public void nextLimit() {
        int next = LIMITS[0];
        for (int value : LIMITS) {
            if (value > limit) {
                next = value;
                break;
            }
        }
        limit = next;
        sync();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PedagoRadarBlockEntity radar) {
        if (level.getGameTime() % 10 != 0 || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        int measured = 0;
        try {
            Vec3 center = Vec3.atCenterOf(pos);
            Vec3 front = RadarBlock.front(state);
            for (EntityVehicleF_Physics vehicle : MtsBridge.vehiclesNear(serverLevel, center, RANGE)) {
                if (RadarBlockEntity.inFront(center, front, MtsBridge.position(vehicle))) {
                    int kmh = (int) Math.round(MtsBridge.speedKmh(vehicle));
                    if (kmh >= 3) {
                        measured = Math.min(199, kmh);
                        break;
                    }
                }
            }
        } catch (RuntimeException e) {
            LaPapeterieVehicules.LOGGER.debug("Erreur du radar pédagogique en {}", pos, e);
        }
        if (measured != radar.speed) {
            radar.speed = measured;
            radar.sync();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Limite", limit);
        tag.putInt("Vitesse", speed);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        limit = tag.contains("Limite") ? tag.getInt("Limite") : 50;
        speed = tag.getInt("Vitesse");
    }
}

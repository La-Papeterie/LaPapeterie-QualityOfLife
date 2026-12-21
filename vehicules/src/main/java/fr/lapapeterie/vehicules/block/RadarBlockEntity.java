package fr.lapapeterie.vehicules.block;

import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.config.VehiclesConfig;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import fr.lapapeterie.vehicules.registry.ModBlockEntities;
import fr.lapapeterie.vehicules.service.RadarService;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Radar fixe : contrôle les véhicules à portée toutes les 5 ticks. */
public class RadarBlockEntity extends OwnedBlockEntity {
    private int limit = -1;
    private int range = -1;
    private long flashCount;
    /** Dernier flash (gameTime) par véhicule, pour ne pas flasher en boucle. */
    private final Map<UUID, Long> lastFlash = new HashMap<>();

    public RadarBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RADAR.get(), pos, state);
    }

    public int getLimit() {
        return limit > 0 ? limit : VehiclesConfig.RADAR_DEFAULT_LIMIT.get();
    }

    public int getRange() {
        return range > 0 ? range : VehiclesConfig.RADAR_DEFAULT_RANGE.get();
    }

    public long getFlashCount() {
        return flashCount;
    }

    public void configure(int newLimit, int newRange) {
        this.limit = Math.max(10, Math.min(300, newLimit));
        this.range = Math.max(4, Math.min(64, newRange));
        setChanged();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RadarBlockEntity radar) {
        if (level.getGameTime() % 5 != 0 || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        try {
            radar.scan(serverLevel);
        } catch (RuntimeException e) {
            LaPapeterieVehicules.LOGGER.debug("Erreur du radar en {}", pos, e);
        }
    }

    private void scan(ServerLevel level) {
        long now = level.getGameTime();
        long cooldown = VehiclesConfig.RADAR_COOLDOWN_SECONDS.get() * 20L;
        Iterator<Map.Entry<UUID, Long>> it = lastFlash.entrySet().iterator();
        while (it.hasNext()) {
            if (now - it.next().getValue() > cooldown) {
                it.remove();
            }
        }

        int currentLimit = getLimit();
        Vec3 center = Vec3.atCenterOf(worldPosition);
        Vec3 front = RadarBlock.front(getBlockState());
        for (EntityVehicleF_Physics vehicle : MtsBridge.vehiclesNear(level, center, getRange())) {
            UUID id = MtsBridge.id(vehicle);
            if (lastFlash.containsKey(id) || !inFront(center, front, MtsBridge.position(vehicle))) {
                continue;
            }
            double measured = MtsBridge.speedKmh(vehicle);
            int retained = RadarService.retainedSpeed(measured);
            if (retained > currentLimit) {
                lastFlash.put(id, now);
                flashCount++;
                setChanged();
                RadarService.flash(level, worldPosition, front, vehicle,
                        (int) Math.round(measured), retained, currentLimit);
            }
        }
    }

    /** Cosinus de l'angle maximal du faisceau (60° de part et d'autre de l'axe du radar). */
    private static final double BEAM_COS = Math.cos(Math.toRadians(60));

    /** Vrai si le véhicule est devant la face avant du radar, dans son faisceau (pas derrière ni sur le côté). */
    static boolean inFront(Vec3 radar, Vec3 front, Vec3 vehicle) {
        double dx = vehicle.x - radar.x;
        double dz = vehicle.z - radar.z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance < 0.5) {
            return false;
        }
        double dot = (dx * front.x + dz * front.z) / distance;
        return dot >= BEAM_COS;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Limite", limit);
        tag.putInt("Portee", range);
        tag.putLong("Flashs", flashCount);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        limit = tag.contains("Limite") ? tag.getInt("Limite") : -1;
        range = tag.contains("Portee") ? tag.getInt("Portee") : -1;
        flashCount = tag.getLong("Flashs");
    }
}

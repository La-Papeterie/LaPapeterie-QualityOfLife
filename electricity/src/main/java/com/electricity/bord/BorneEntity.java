package com.electricity.bord;

import com.electricity.ElectricityMod;
import com.electricity.block.Synced;
import com.electricity.grid.Grid;
import com.electricity.grid.Node;
import com.electricity.grid.PowerUser;
import com.electricity.grid.Solver;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class BorneEntity extends Synced implements PowerUser {
    /** Longueur du câble, en blocs. */
    public static final double CABLE = 12;
    /** Charge normale (disjoncteur de 16 A) et renforcée (disjoncteur de 32 A et câble de 6 mm²). */
    private static final int NORMALE = 3200, FORTE = 7000;
    /** Batterie branchée (0 : aucune). */
    public long batterie;
    public boolean live, charge, forte;
    private double volts;

    public BorneEntity(BlockPos p, BlockState s) { super(ElectricityMod.BORNE_ENTITY, p, s); }

    @Override
    public void onPower(Node n) {
        volts = n.live ? n.volts : 0;
        if (live == n.live) return;
        live = n.live;
        sync();
    }

    public int puissance() { return forte ? FORTE : NORMALE; }

    private BatterieEntity branchee() {
        BlockPos p = BlockPos.of(batterie);
        return batterie != 0 && level.isLoaded(p) && level.getBlockEntity(p) instanceof BatterieEntity b ? b : null;
    }

    private double distance(BlockPos p) { return Navire.monde(level, p, Vec3.atCenterOf(p)).distanceTo(Navire.monde(level, worldPosition, Vec3.atCenterOf(worldPosition))); }

    void clic(ServerPlayer p) {
        if (p.isShiftKeyDown()) {
            forte = !forte;
            Bord.dit(p, forte ? "Charge renforcée : 7 kW (disjoncteur de 32 A, câble de 6 mm²)" : "Charge normale : 3,2 kW", ChatFormatting.WHITE);
            sync();
            return;
        }
        if (batterie != 0) {
            debranche(1);
            Bord.dit(p, "Bateau débranché", ChatFormatting.WHITE);
            return;
        }
        BatterieEntity b = Flotte.de((ServerLevel) level).proche(this::distance, CABLE);
        if (b == null) {
            Bord.dit(p, "Aucune batterie marine à moins de " + (int) CABLE + " blocs", ChatFormatting.GOLD);
            return;
        }
        batterie = b.getBlockPos().asLong();
        level.playSound(null, worldPosition, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.7F, 1.4F);
        Bord.dit(p, live ? "Bateau branché, charge en cours" : "Bateau branché, mais la borne n'a pas de courant", live ? ChatFormatting.GREEN : ChatFormatting.GOLD);
        sync();
    }

    private void debranche(float ton) {
        batterie = 0;
        charge = false;
        level.playSound(null, worldPosition, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.7F, ton);
        sync();
    }

    void tick() {
        boolean on = false;
        if (batterie != 0) {
            BatterieEntity b = branchee();
            if (b == null && level.isLoaded(BlockPos.of(batterie)) || b != null && distance(b.getBlockPos()) > CABLE + 3) debranche(0.7F);
            else if (b != null) {
                Bord bord = b.lien().bord;
                List<BatterieEntity> vides = (bord == null ? List.of(b) : bord.batteries()).stream().filter(x -> x.wh() < BatterieEntity.CAPACITE - 5).toList();
                on = !vides.isEmpty();
                // Même rythme que le reste du réseau : 1 tick = 1/1 000 h dans le monde.
                if (on && live) for (BatterieEntity x : vides) x.wh(x.wh() + puissance() * Math.pow(volts / Solver.VOLTS, 2) * Solver.BATTERY_YIELD / 1000 / vides.size());
            }
        }
        Grid.of((ServerLevel) level).watts(worldPosition, on ? puissance() : 0);
        if (charge != (on && live)) {
            charge = on && live;
            sync();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putLong("Batterie", batterie);
        t.putBoolean("Live", live);
        t.putBoolean("Charge", charge);
        t.putBoolean("Forte", forte);
        t.putDouble("Volts", volts);
    }

    @Override
    public void load(CompoundTag t) {
        batterie = t.getLong("Batterie");
        live = t.getBoolean("Live");
        charge = t.getBoolean("Charge");
        forte = t.getBoolean("Forte");
        volts = t.getDouble("Volts");
        super.load(t);
    }
}

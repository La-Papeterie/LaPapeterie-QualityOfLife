package com.electricity.create;

import com.electricity.ElectricityMod;
import com.electricity.grid.Grid;
import com.electricity.grid.Node;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Puissance disponible proportionnelle à la vitesse de rotation. */
public class DynamoBlockEntity extends KineticBlockEntity {
    /** Watts par tour/minute : 6 144 W à 256 tr/min. En dessous de MIN_RPM, l'alternateur n'est pas excité. */
    public static final double WATTS_PER_RPM = 24, MIN_RPM = 8;
    /** Contrainte demandée à Create, par tour/minute. */
    public static final double STRESS = 8;
    private double output;

    public DynamoBlockEntity(BlockPos pos, BlockState state) { super(ElectricityMod.DYNAMO_ENTITY, pos, state); }

    public double available() {
        double rpm = Math.abs(getSpeed());
        return rpm < MIN_RPM ? 0 : rpm * WATTS_PER_RPM;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl)) return;
        Grid g = Grid.of(sl);
        g.watts(worldPosition, available());
        Node n = g.get(worldPosition);
        if (n != null && sl.getGameTime() % 10 == 0 && Math.abs(n.output - output) > 5) {
            output = n.output;
            sendData();
        }
    }

    @Override
    protected void write(CompoundTag t, boolean client) {
        super.write(t, client);
        t.putDouble("Output", output);
    }

    @Override
    protected void read(CompoundTag t, boolean client) {
        super.read(t, client);
        output = t.getDouble("Output");
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tip, boolean sneaking) {
        super.addToGoggleTooltip(tip, sneaking);
        tip.add(Component.literal("    ").append(Component.translatable("goggles.electricity.dynamo")).withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("     ").append(Component.translatable("goggles.electricity.output", Math.round(output), Math.round(available()))).withStyle(ChatFormatting.AQUA));
        return true;
    }
}

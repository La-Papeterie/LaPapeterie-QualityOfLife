package com.electricity.compat;

import com.electricity.block.DeviceBlock;
import com.electricity.block.LampBlock;
import com.electricity.block.LampBlockEntity;
import com.electricity.block.LampStyle;
import com.electricity.grid.GridBlock;
import com.electricity.grid.Node;
import com.electricity.grid.Port;
import com.electricity.item.Bulb;
import fr.lapapeterie.mobilier.Def;
import fr.lapapeterie.mobilier.MeubleBlock;
import fr.lapapeterie.mobilier.Mobilier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Luminaire du module Mobilier : un simple support, qui devient une vraie lampe du réseau (ampoule, câble ou prise, interrupteur, téléphone).
 */
public final class MeubleLampe extends MeubleBlock implements GridBlock {
    private final LampStyle style;

    public MeubleLampe(Def d) {
        super(d, props(d).lightLevel(s -> s.getValue(LampBlock.LEVEL)));
        style = LampStyle.valueOf(d.lampe);
        registerDefaultState(defaultBlockState().setValue(LampBlock.LEVEL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(LampBlock.LEVEL);
    }

    // ---------------------------------------------------------------- réseau

    @Override public Node.Kind kind() { return style.strip() ? Node.Kind.STRIP : Node.Kind.LAMP; }

    @Override
    public int faces(BlockState s) {
        return switch (def.pose) {
            case "sol" -> 63 & ~GridBlock.bit(Direction.UP);
            case "plafond" -> 63 & ~GridBlock.bit(Direction.DOWN);
            case "mur" -> 63 & ~GridBlock.bit(s.getValue(FACING));
            default -> 63;
        };
    }

    @Override
    public Port port(BlockState s, Direction face) {
        Direction f = s.getValue(FACING);
        return (switch (def.pose) {
            case "sol" -> face == Direction.DOWN ? Port.at(8, 0, 8, 0.4) : Port.at(8, 0.5, 8, 5.5);
            case "plafond" -> face == Direction.UP ? Port.at(8, 16, 8, 0.3) : Port.at(8, 15.5, 8, 6);
            case "mur" -> DeviceBlock.plate(Port.local(face, f), 8, 1.8, 1.8);
            default -> face == Direction.UP ? Port.at(8, 16, 8, 2) : Port.at(8, 14, 8, 0.4);
        }).turned(f);
    }

    @Override
    public void onPlace(BlockState s, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(s, level, pos, old, moved);
        GridBlock.placed(s, level, pos);
    }

    @Override
    public void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!s.is(now.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof LampBlockEntity lamp) LampBlock.unscrew(level, pos, lamp, null);
        GridBlock.removed(s, now, level, pos);
        super.onRemove(s, level, pos, now, moved);
    }

    // ---------------------------------------------------------------- usage

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState s, LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, s, by, stack);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof LampBlockEntity lamp) LampBlock.placed(level, lamp);
    }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit, BlockPos touched) {
        return level.getBlockEntity(pos) instanceof LampBlockEntity lamp ? LampBlock.click(level, pos, lamp, p, hand) : InteractionResult.PASS;
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new Lamp(pos, s); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
        return level.isClientSide || !style.plugged() ? null : (l, p, st, be) -> { if (l.getGameTime() % 40 == 0) ((LampBlockEntity) be).checkOutlet(); };
    }

    static final class Lamp extends LampBlockEntity {
        Lamp(BlockPos pos, BlockState s) { super(Mobilier.LAMPE_ENTITE, pos, s); }

        private Def def() { return ((MeubleLampe) getBlockState().getBlock()).def; }

        @Override public LampStyle style() { return ((MeubleLampe) getBlockState().getBlock()).style; }
        @Override public int bulbs() { return def().ampoules; }
        @Override protected BlockState shown(BlockState s, int light) { return s.setValue(LampBlock.LEVEL, light).setValue(LIT, light > 0); }

        /** Couleur de la partie lumineuse. La texture allumée est déjà chaude : un blanc ne la teinte qu'un peu. */
        @Override
        public Object getRenderData() {
            if (!lit()) return null;
            int c = color(), out = 0;
            boolean tinted = colored && bulb == Bulb.LED;
            for (int i = 0; i < 24; i += 8) out |= tinted ? c & 255 << i : (int) (255 - (255 - (c >> i & 255)) * 0.35) << i;
            return out;
        }

        @Override
        public Vec3 focus() {
            double[] f = def().foyer, t = Def.tourne(f[0] - 8, f[2] - 8, getBlockState().getValue(FACING));
            double down = getBlockState().getValue(BAISSE) ? descente(level, worldPosition) : 0;
            return new Vec3(worldPosition.getX() + 0.5 + t[0] / 16, worldPosition.getY() + f[1] / 16 + down, worldPosition.getZ() + 0.5 + t[1] / 16);
        }
    }
}

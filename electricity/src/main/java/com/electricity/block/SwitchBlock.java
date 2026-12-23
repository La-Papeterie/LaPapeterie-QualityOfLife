package com.electricity.block;

import com.electricity.ElectricityMod;
import com.electricity.grid.Node;
import com.electricity.grid.Port;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Interrupteur mural, à une ou deux touches. Chaque touche commande les lampes qui lui sont reliées avec la mallette. */
public class SwitchBlock extends DeviceBlock implements EntityBlock {
    /** Touche de gauche (ou unique) et touche de droite. */
    public static final BooleanProperty A = BooleanProperty.create("a"), B = BooleanProperty.create("b");
    public final boolean twin;

    public SwitchBlock(Properties p, boolean twin) {
        super(p, Node.Kind.SWITCH, Mount.WALL, Block.box(5, 5, 14.9, 11, 11, 16));
        this.twin = twin;
        registerDefaultState(defaultBlockState().setValue(A, false).setValue(B, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(A, B);
    }

    @Override protected Port port(Direction face) { return plate(face, 8, 3, 3); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new SwitchBlockEntity(pos, s); }
    @Override public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return Shapes.empty(); }

    /** Touche visée : 0 à gauche, 1 à droite. */
    public int key(BlockState s, BlockPos pos, Vec3 at) {
        if (!twin) return 0;
        Direction right = s.getValue(FACING).getCounterClockWise(); // droite de celui qui regarde l'appareil
        return (at.x - pos.getX() - 0.5) * right.getStepX() + (at.z - pos.getZ() - 0.5) * right.getStepZ() > 0 ? 1 : 0;
    }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.getItemInHand(hand).is(ElectricityMod.TOOL_CASE)) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SwitchBlockEntity be) {
            int k = key(s, pos, hit.getLocation());
            BlockState now = s.cycle(k == 0 ? A : B);
            level.setBlock(pos, now, 3);
            level.playSound(null, pos, ElectricityMod.CLICK, SoundSource.BLOCKS, 0.6F, now.getValue(k == 0 ? A : B) ? 1.05F : 0.92F);
            be.press(k);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

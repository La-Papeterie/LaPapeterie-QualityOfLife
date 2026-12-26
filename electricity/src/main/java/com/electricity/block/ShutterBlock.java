package com.electricity.block;

import com.electricity.ElectricityMod;
import com.electricity.grid.Node;
import com.electricity.grid.Port;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Volet roulant, posé devant le haut d'une fenêtre : le coffre est ici, les cases du dessous ({@link Part}) portent les coulisses.
 * Une case entièrement cachée par les lames arrête la lumière. Dessin : ShutterRenderer.
 */
public class ShutterBlock extends DeviceBlock implements EntityBlock {
    /** Le tablier couvre toute la case. */
    public static final BooleanProperty CLOSED = BooleanProperty.create("closed");
    /** Hauteur la plus grande, coffre compris. */
    public static final int MAX = 8;
    private static final Map<Direction, VoxelShape> CURTAIN = turned(Block.box(0, 0, 13.3, 16, 16, 16)), RAILS = turned(Shapes.or(Block.box(0, 0, 13.3, 1.1, 16, 16), Block.box(14.9, 0, 13.3, 16, 16, 16)));

    private static Map<Direction, VoxelShape> turned(VoxelShape north) {
        Map<Direction, VoxelShape> m = new EnumMap<>(Direction.class);
        VoxelShape s = north;
        for (Direction d : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            m.put(d, s);
            VoxelShape[] t = {Shapes.empty()};
            s.forAllBoxes((x0, y0, z0, x1, y1, z1) -> t[0] = Shapes.or(t[0], Shapes.box(1 - z1, y0, x0, 1 - z0, y1, x1)));
            s = t[0];
        }
        return m;
    }

    public ShutterBlock(Properties p) {
        super(p, Node.Kind.FURNACE, Mount.WALL, Shapes.or(Block.box(0, 10.9, 10.5, 16, 16, 16), Block.box(0, 0, 13.3, 1.1, 11, 16), Block.box(14.9, 0, 13.3, 16, 11, 16)));
        registerDefaultState(defaultBlockState().setValue(CLOSED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(CLOSED);
    }

    @Override
    protected Port port(Direction face) {
        return switch (face) {
            case UP -> Port.box(7, 16, 15.4, 9, 16, 15.4, 0.4);
            case EAST, WEST -> Port.box(8, 13, 15.4, 8, 14, 15.4, 0.4);
            default -> Port.box(7, 13, 16, 9, 14, 16, 0.4);
        };
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new ShutterBlockEntity(pos, s); }
    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.ENTITYBLOCK_ANIMATED; }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        VoxelShape v = super.getShape(s, l, p, c);
        return s.getValue(CLOSED) ? Shapes.or(v, CURTAIN.get(s.getValue(FACING))) : v;
    }

    @Override public VoxelShape getOcclusionShape(BlockState s, BlockGetter l, BlockPos p) { return Shapes.empty(); }
    @Override public int getLightBlock(BlockState s, BlockGetter l, BlockPos p) { return s.getValue(CLOSED) ? 15 : 0; }
    @Override public boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) { return !s.getValue(CLOSED); }
    @Override public float getShadeBrightness(BlockState s, BlockGetter l, BlockPos p) { return 1; }

    @SuppressWarnings("unchecked")
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
        return level.isClientSide || type != ElectricityMod.SHUTTER_ENTITY ? null : (l, p, st, be) -> ((ShutterBlockEntity) be).tick();
    }

    /** La fenêtre va jusqu'au premier obstacle, ou jusqu'à l'allège : le premier bloc plein derrière. Le coffre peut être sur le linteau. */
    static int measure(Level level, BlockPos pos, Direction facing) {
        Direction back = facing.getOpposite();
        int rows = 1;
        while (rows < MAX) {
            BlockPos p = pos.below(rows);
            if (level.isOutsideBuildHeight(p) || !level.getBlockState(p).canBeReplaced() || !level.getFluidState(p).isEmpty()) break;
            BlockPos wall = p.relative(back);
            if (level.getBlockState(wall).isSolidRender(level, wall)) break;
            rows++;
        }
        return rows;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState s, net.minecraft.world.entity.LivingEntity by, ItemStack stack) {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof ShutterBlockEntity be)) return;
        Direction f = s.getValue(FACING);
        be.rows = measure(level, pos, f);
        for (int i = 1; i < be.rows; i++) level.setBlock(pos.below(i), ElectricityMod.SHUTTER_PART.defaultBlockState().setValue(FACING, f), 3);
        be.join();
        be.sync();
    }

    @Override
    public void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!s.is(now.getBlock()) && !level.isClientSide) for (int i = 1; i < MAX && level.getBlockState(pos.below(i)).getBlock() instanceof Part && level.getBlockState(pos.below(i)).getValue(FACING) == s.getValue(FACING); i++)
            level.setBlock(pos.below(i), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        super.onRemove(s, level, pos, now, moved);
    }

    /** Main vide : sans courant, on manœuvre à la manivelle ; sinon c'est le bouton qui commande. */
    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !player.getItemInHand(hand).isEmpty() || !(level.getBlockEntity(pos) instanceof ShutterBlockEntity be) || be.powered()) return InteractionResult.PASS;
        if (!level.isClientSide) be.crank();
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Volet auquel appartient cette case, ou null. */
    public static BlockPos master(BlockGetter level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (s.getBlock() instanceof ShutterBlock) return p;
        if (!(s.getBlock() instanceof Part)) return null;
        for (int i = 1; i < MAX; i++) {
            BlockState up = level.getBlockState(p.above(i));
            if (up.getBlock() instanceof ShutterBlock) return up.getValue(FACING) == s.getValue(FACING) ? p.above(i) : null;
            if (!(up.getBlock() instanceof Part)) return null;
        }
        return null;
    }

    /** Case sous le coffre : coulisses, et tablier quand il est descendu. Sans objet : elle suit son volet. */
    public static class Part extends Block {
        public Part(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(CLOSED, false));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, CLOSED); }
        @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.INVISIBLE; }
        @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return (s.getValue(CLOSED) ? CURTAIN : RAILS).get(s.getValue(FACING)); }
        @Override public VoxelShape getOcclusionShape(BlockState s, BlockGetter l, BlockPos p) { return Shapes.empty(); }
        @Override public int getLightBlock(BlockState s, BlockGetter l, BlockPos p) { return s.getValue(CLOSED) ? 15 : 0; }
        @Override public boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) { return !s.getValue(CLOSED); }
        @Override public float getShadeBrightness(BlockState s, BlockGetter l, BlockPos p) { return 1; }
        @Override public ItemStack getCloneItemStack(BlockGetter l, BlockPos p, BlockState s) { return new ItemStack(ElectricityMod.SHUTTER); }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            BlockPos m = master(level, pos);
            return m == null ? InteractionResult.PASS : level.getBlockState(m).use(level, player, hand, hit.withPosition(m));
        }

        @Override
        public void playerWillDestroy(Level level, BlockPos pos, BlockState s, Player player) {
            BlockPos m = master(level, pos);
            if (m != null && !level.isClientSide) level.destroyBlock(m, !player.getAbilities().instabuild, player);
            super.playerWillDestroy(level, pos, s, player);
        }

        /** Disparue autrement (piston, explosion) : le volet entier part. */
        @Override
        public void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
            if (!s.is(now.getBlock()) && !level.isClientSide) for (int i = 1; i < MAX; i++) {
                BlockState up = level.getBlockState(pos.above(i));
                if (up.getBlock() instanceof ShutterBlock && up.getValue(FACING) == s.getValue(FACING) && level.getBlockEntity(pos.above(i)) instanceof ShutterBlockEntity be && be.rows > i) level.destroyBlock(pos.above(i), true);
                if (!(up.getBlock() instanceof Part)) break;
            }
            super.onRemove(s, level, pos, now, moved);
        }
    }
}

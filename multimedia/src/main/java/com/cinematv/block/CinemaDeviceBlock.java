package com.cinematv.block;

import com.cinematv.cinema.CinemaServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Équipement d'une salle de cinéma, piloté par son ordinateur : lumières à fondu, projecteur et rideau.
 * {@link #LEVEL} est la vraie lumière du bloc (0 à 15) ; le rendu la lisse entre deux paliers.
 */
public class CinemaDeviceBlock extends BaseEntityBlock {
    public enum Kind {
        LED_STEP("cinema_led_step", 7, Shapes.or(Block.box(0, 0, 0, 16, 1, 2))),
        LED_CORNICE("cinema_led_cornice", 11, Block.box(0, 9, 12, 16, 14, 16)),
        SCONCE("cinema_sconce", 12, Block.box(4, 3, 10, 12, 14, 16)),
        DOWNLIGHT("cinema_downlight", 15, Block.box(4, 14.5, 4, 12, 16, 12)),
        PROJECTOR("cinema_projector", 3, Block.box(1, 0, 0, 15, 16, 16)),
        CURTAIN("cinema_curtain", 0, Block.box(0, 0, 5, 16, 2, 11));

        public final String id;
        public final int glow;
        final VoxelShape north;

        Kind(String id, int glow, VoxelShape north) {
            this.id = id;
            this.glow = glow;
            this.north = north;
        }

        public boolean light() {
            return this != PROJECTOR && this != CURTAIN;
        }
    }

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty LEVEL = BlockStateProperties.LEVEL;
    /** Bande de marche : 0 = posée sur le sol, 1 = nez d'une dalle, 2 = nez d'un escalier (deux bandes). */
    public static final IntegerProperty BASE = IntegerProperty.create("base", 0, 2);

    public final Kind kind;

    public CinemaDeviceBlock(Kind kind, Properties props) {
        super(props);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(BASE, 0)
                .setValue(LEVEL, kind.light() ? 15 : 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, LEVEL, BASE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        boolean wall = (kind == Kind.SCONCE || kind == Kind.LED_CORNICE) && face.getAxis().isHorizontal();
        return seat(defaultBlockState().setValue(FACING, wall ? face : ctx.getHorizontalDirection().getOpposite()),
                ctx.getLevel(), ctx.getClickedPos());
    }

    /** La bande de marche épouse ce qu'il y a dessous, et se tourne dans le sens de la descente. */
    private BlockState seat(BlockState st, BlockGetter level, BlockPos pos) {
        if (kind != Kind.LED_STEP) return st;
        BlockState below = level.getBlockState(pos.below());
        if (below.getBlock() instanceof StairBlock && below.getValue(StairBlock.HALF) == Half.BOTTOM)
            return st.setValue(BASE, 2).setValue(FACING, below.getValue(StairBlock.FACING).getOpposite());
        return st.setValue(BASE, below.getBlock() instanceof SlabBlock && below.getValue(SlabBlock.TYPE) == SlabType.BOTTOM ? 1 : 0);
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState st, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        return dir == Direction.DOWN ? seat(st, level, pos) : st;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState st, LivingEntity by, ItemStack stack) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CinemaDeviceBlockEntity d && d.room == null) CinemaServer.join(level, d);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState st, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return ShapeUtil.rotate(st.getValue(BASE) == 0 ? kind.north : LOW, st.getValue(FACING));
    }

    /** Au-dessus d'une dalle ou d'un escalier : une fine zone à viser au bord de la marche. */
    private static final VoxelShape LOW = Block.box(0, 0, 0, 16, 1, 8);

    @Override
    public RenderShape getRenderShape(BlockState st) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState st) {
        return new CinemaDeviceBlockEntity(pos, st);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState st, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !player.getItemInHand(hand).isEmpty()
                || !(level.getBlockEntity(pos) instanceof CinemaDeviceBlockEntity d) || d.room != null) return InteractionResult.PASS;
        // Sans ordinateur : simple interrupteur
        if (!level.isClientSide) level.setBlock(pos, st.setValue(LEVEL, st.getValue(LEVEL) > 0 ? 0 : 15), Block.UPDATE_ALL);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

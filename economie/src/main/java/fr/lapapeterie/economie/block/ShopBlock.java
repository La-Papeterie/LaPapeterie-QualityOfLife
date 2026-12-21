package fr.lapapeterie.economie.block;

import fr.lapapeterie.economie.shop.ShopBlockEntity;
import fr.lapapeterie.economie.shop.ShopKind;
import fr.lapapeterie.economie.shop.ShopService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Caisse, TPE, monnayeur ou portique antivol (même bloc, comportement selon {@link ShopKind}). */
public class ShopBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private final ShopKind kind;

    public ShopBlock(ShopKind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public ShopKind kind() {
        return kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** Forme pour une orientation nord (en pixels). */
    private VoxelShape northShape() {
        return switch (kind) {
            case CAISSE -> Shapes.or(Block.box(2, 0, 3, 14, 4, 13), Block.box(3, 4, 10, 13, 12, 12));
            case CAISSE_TPE -> Shapes.or(Block.box(2, 0, 3, 14, 4, 13), Block.box(3, 4, 10, 13, 12, 12), Block.box(14, 0, 7, 16, 4, 10));
            case CAISSE_AUTO -> Block.box(0, 0, 1, 16, 16, 13);
            case TPE -> Block.box(5, 0, 7, 11, 6, 10);
            case MONNAYEUR -> Block.box(2, 0, 4, 14, 14, 12);
            case PORTIQUE -> Shapes.or(Block.box(0, 0, 6, 2, 16, 10), Block.box(14, 0, 6, 16, 16, 10));
        };
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return rotate(northShape(), state.getValue(FACING));
    }

    /** Fait tourner une forme définie pour le nord. */
    static VoxelShape rotate(VoxelShape north, Direction facing) {
        if (facing == Direction.NORTH) {
            return north;
        }
        VoxelShape[] result = {Shapes.empty()};
        north.forAllBoxes((x1, y1, z1, x2, y2, z2) -> {
            VoxelShape box = switch (facing) {
                case SOUTH -> Shapes.box(1 - x2, y1, 1 - z2, 1 - x1, y2, 1 - z1);
                case WEST -> Shapes.box(z1, y1, 1 - x2, z2, y2, 1 - x1);
                default -> Shapes.box(1 - z2, y1, x1, 1 - z1, y2, x2);
            };
            result[0] = Shapes.or(result[0], box);
        });
        return result[0];
    }

    @Override
    @SuppressWarnings("deprecation")
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ShopBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || kind != ShopKind.PORTIQUE) {
            return null;
        }
        return (l, p, s, be) -> {
            if (be instanceof ShopBlockEntity shop) {
                ShopService.tickGate(shop);
            }
        };
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide && placer instanceof ServerPlayer player && level.getBlockEntity(pos) instanceof ShopBlockEntity shop) {
            ShopService.placed(player, shop);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.getItemInHand(hand).getItem() instanceof fr.lapapeterie.economie.item.EtiqueteuseItem
                || player.getItemInHand(hand).getItem() instanceof fr.lapapeterie.economie.item.CleGerantItem) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof ShopBlockEntity shop) {
            ShopService.use(serverPlayer, shop);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

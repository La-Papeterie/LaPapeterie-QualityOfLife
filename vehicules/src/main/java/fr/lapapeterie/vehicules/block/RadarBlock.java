package fr.lapapeterie.vehicules.block;

import fr.lapapeterie.vehicules.network.ModNetwork;
import fr.lapapeterie.vehicules.network.RadarStatePacket;
import fr.lapapeterie.vehicules.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Radar fixe de contrôle de vitesse. */
public class RadarBlock extends FacingEntityBlock {
    /** Quart de tour affiné : l'orientation est FACING + ANGLE × 22,5° (3 = -22,5°). */
    public static final IntegerProperty ANGLE = IntegerProperty.create("angle", 0, 3);

    public RadarBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(ANGLE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ANGLE);
    }

    /** Oriente la face avant vers le joueur, au pas de 22,5°. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        int step = Math.floorMod(Math.round((context.getRotation() + 180.0F) / 22.5F), 16);
        int quarter = Math.floorMod(Math.floorDiv(step + 1, 4), 4);
        int offset = Math.floorMod(step - quarter * 4, 16);
        return defaultBlockState().setValue(FACING, Direction.from2DDataValue(quarter)).setValue(ANGLE, offset & 3);
    }

    /** Écart en degrés par rapport à FACING (sens horaire vu de dessus). */
    public static float angleOffset(BlockState state) {
        int angle = state.getValue(ANGLE);
        return (angle == 3 ? -1 : angle) * 22.5F;
    }

    /** Vecteur horizontal sortant de la face avant. */
    public static Vec3 front(BlockState state) {
        double yaw = Math.toRadians(state.getValue(FACING).toYRot() + angleOffset(state));
        return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RadarBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.RADAR.get(), RadarBlockEntity::serverTick);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof RadarBlockEntity radar) {
            if (radar.canManage(serverPlayer)) {
                ModNetwork.sendTo(serverPlayer, new RadarStatePacket(pos, radar.getLimit(), radar.getRange(), radar.getFlashCount()));
            } else {
                serverPlayer.displayClientMessage(Component.literal("Radar automatique — vitesse limitée à "
                        + radar.getLimit() + " km/h").withStyle(ChatFormatting.YELLOW), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

package com.cinematv.block;

import com.cinematv.CinemaTV;
import com.cinematv.cinema.CinemaBook;
import com.cinematv.network.CineSignPacket;
import com.cinematv.network.ModNetwork;
import com.cinematv.forge.PacketDistributor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Affiches et panneaux de cinéma, à la taille choisie. Clic droit : réglages. Tout est dessiné par {@code CineSignRenderer}. */
public class CineSignBlock extends BaseEntityBlock {
    public enum Kind {
        /** Affiche d'intérieur, image web. */
        POSTER("cinema_poster"),
        /** Grand caisson lumineux d'extérieur, une ou plusieurs affiches. */
        BILLBOARD("cinema_billboard"),
        /** Numéro de salle, séance en cours ou à venir, programme. */
        BOARD("cinema_board");

        public final String id;

        Kind(String id) {
            this.id = id;
        }
    }

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** Détaché du mur : sur pieds ou recto verso. */
    public static final BooleanProperty STANDING = BooleanProperty.create("standing");
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape WALL = Block.box(0, 0, 14.5, 16, 16, 16), FREE = Block.box(0, 0, 6, 16, 16, 10);

    public final Kind kind;

    public CineSignBlock(Kind kind, Properties p) {
        super(p);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STANDING, false).setValue(LIT, kind != Kind.POSTER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, STANDING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction f = ctx.getClickedFace();
        return defaultBlockState().setValue(FACING, f.getAxis().isHorizontal() ? f : ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState s, LivingEntity by, ItemStack stack) {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof CineSignBlockEntity e)) return;
        if (by instanceof Player p) e.owner = p.getUUID();
        if (kind == Kind.BOARD) {
            e.room = CinemaBook.nearest((ServerLevel) level, pos);
            e.refresh((ServerLevel) level);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return ShapeUtil.rotate(s.getValue(STANDING) ? FREE : WALL, s.getValue(FACING));
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getCollisionShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return s.getValue(STANDING) ? getShape(s, level, pos, ctx) : net.minecraft.world.phys.shapes.Shapes.empty();
    }

    @Override
    public RenderShape getRenderShape(BlockState s) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
        return new CineSignBlockEntity(pos, s);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
        if (level.isClientSide || kind != Kind.BOARD) return null;
        return createTickerHelper(type, CinemaTV.CINE_SIGN_BE.get(), (l, pos, st, e) -> {
            if ((l.getGameTime() + pos.hashCode()) % 40 == 0) e.refresh((ServerLevel) l);
        });
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof CineSignBlockEntity e) {
            if (e.allows(p)) {
                e.refresh(p.serverLevel());
                ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new CineSignPacket(pos, e.config()));
            } else p.displayClientMessage(Component.literal("Seul le propriétaire de ce panneau ou son entreprise de cinéma peut le régler"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

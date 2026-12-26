package com.electricity.eau;

import com.flowcraft.block.JunctionBoxBlock;
import com.flowcraft.block.Outlet;
import com.flowcraft.block.PipeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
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
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Compteur d'eau, dans une conduite de Liquids+. C'est un tuyau : fermé, il lâche ses deux raccords et l'eau ne passe plus, sans rien changer à Liquids+.
 * À ne charger qu'avec Liquids+.
 */
public class CompteurEauBlock extends PipeBlock {
    /** Sens de l'eau : vers le logement. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    private static final VoxelShape X = Shapes.or(Block.box(0, 6, 6, 16, 10, 10), Block.box(4, 4, 4, 12, 12, 12)), Y = Shapes.or(Block.box(6, 0, 6, 10, 16, 10), Block.box(4, 4, 4, 12, 12, 12)), Z = Shapes.or(Block.box(6, 6, 0, 10, 10, 16), Block.box(4, 4, 4, 12, 12, 12));

    public CompteurEauBlock(Properties p) {
        super(p, 3, false);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(OPEN, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(FACING, OPEN);
    }

    private static boolean joins(BlockGetter l, BlockPos p, Direction d) {
        BlockState n = l.getBlockState(p.relative(d));
        return n.getBlock() instanceof PipeBlock b && !b.isWaste() || n.getBlock() instanceof JunctionBoxBlock || n.getBlock() instanceof Outlet o && o.fedFrom(n, d.getOpposite());
    }

    /** Raccords de cet état : les deux bouts s'il est ouvert, aucun sinon. */
    static BlockState joined(BlockState s, BlockGetter l, BlockPos p) {
        for (Direction d : Direction.values()) s = s.setValue(prop(d), s.getValue(OPEN) && d.getAxis() == s.getValue(FACING).getAxis() && joins(l, p, d));
        return s;
    }

    /** Dans l'axe d'un tuyau voisin s'il y en a un, sinon dans l'axe du clic ; l'eau s'éloigne du joueur. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction f = ctx.getNearestLookingDirection();
        int best = joins(ctx.getLevel(), ctx.getClickedPos(), f) || joins(ctx.getLevel(), ctx.getClickedPos(), f.getOpposite()) ? 1 : 0;
        for (Direction d : Direction.values()) {
            int n = (joins(ctx.getLevel(), ctx.getClickedPos(), d) ? 1 : 0) + (joins(ctx.getLevel(), ctx.getClickedPos(), d.getOpposite()) ? 1 : 0);
            if (n > best) {
                best = n;
                f = d;
            }
        }
        return joined(defaultBlockState().setValue(FACING, f), ctx.getLevel(), ctx.getClickedPos());
    }

    @Override public BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor l, BlockPos p, BlockPos q) { return joined(s, l, p); }
    @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return switch (s.getValue(FACING).getAxis()) { case X -> X; case Y -> Y; case Z -> Z; }; }
    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new CompteurEauEntity(p, s); }

    @SuppressWarnings("unchecked")
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide || t != Eau.ENTITE ? null : (w, p, st, be) -> ((CompteurEauEntity) be).tick((ServerLevel) w);
    }

    @Override
    public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity by, ItemStack stack) {
        if (l instanceof ServerLevel sl && l.getBlockEntity(p) instanceof CompteurEauEntity be) {
            be.cadran = by == null ? Direction.NORTH : by.getDirection().getOpposite();
            Abonne a = ReseauEau.de(sl).de(p);
            if (stack.hasCustomHoverName()) a.nom = com.electricity.grid.Reseau.clean(stack.getHoverName().getString());
            ReseauEau.de(sl).setDirty();
            be.sync();
        }
    }

    @Override
    public void onRemove(BlockState s, Level l, BlockPos p, BlockState now, boolean moved) {
        if (!s.is(now.getBlock()) && l instanceof ServerLevel sl) ReseauEau.de(sl).retire(p);
        super.onRemove(s, l, p, now, moved);
    }

    /** Un clic tourne la vanne ; coupé par le gestionnaire, elle ne sert à rien. */
    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player who, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !who.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
        if (l instanceof ServerLevel sl && l.getBlockEntity(p) instanceof CompteurEauEntity be) {
            ReseauEau r = ReseauEau.de(sl);
            Abonne a = r.de(p);
            String why = a.raison();
            if (why.equals("reseau") || why.equals("limite")) who.displayClientMessage(Component.translatable("msg.electricity.water." + (why.equals("reseau") ? "cut" : "quota")), true);
            else {
                a.vanne = !a.vanne;
                r.note(p.asLong(), a, a.vanne ? "vanne" : "ouvert", (a.vanne ? "Vanne fermée par " : "Vanne ouverte par ") + who.getGameProfile().getName());
                l.playSound(null, p, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5F, a.vanne ? 0.6F : 0.8F);
                be.applique();
            }
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}

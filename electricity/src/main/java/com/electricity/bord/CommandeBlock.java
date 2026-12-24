package com.electricity.bord;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Commande de bord à poser où l'on veut. Le geste se passe chez le joueur, qui sait où il regarde ; le serveur reçoit le résultat ({@link Flotte#handle}). */
public class CommandeBlock extends HorizontalDirectionalBlock implements EntityBlock {
    /** Côté joueur : clic sur une commande. */
    public static BiConsumer<BlockPos, Element> geste = (p, e) -> {};

    public final Element element;
    private final Map<Direction, VoxelShape> formes = new EnumMap<>(Direction.class);

    public CommandeBlock(Properties p, Element e) {
        super(p);
        element = e;
        VoxelShape s = e.forme;
        for (Direction d : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            formes.put(d, s);
            VoxelShape[] t = {Shapes.empty()};
            s.forAllBoxes((x0, y0, z0, x1, y1, z1) -> t[0] = Shapes.or(t[0], Shapes.box(1 - z1, y0, x0, 1 - z0, y1, x1)));
            s = t[0];
        }
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()); }
    @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return formes.get(s.getValue(FACING)); }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new CommandeEntity(p, s); }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        // Un bloc en main se pose sur le pupitre ; accroupi, on peut aussi poser contre les autres commandes.
        if (hand == InteractionHand.OFF_HAND || player.isShiftKeyDown() || element == Element.PUPITRE && hit.getDirection() == Direction.UP) return InteractionResult.PASS;
        if (element != Element.PUPITRE) {
            if (l.isClientSide) geste.accept(p, element);
        } else if (player instanceof ServerPlayer && l.getBlockEntity(p) instanceof CommandeEntity e)
            player.openMenu(new SimpleMenuProvider((id, inv, q) -> ChestMenu.threeRows(id, inv, e.coffre), getName()));
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    @Override
    public void onRemove(BlockState s, Level l, BlockPos p, BlockState now, boolean moved) {
        if (!s.is(now.getBlock()) && l.getBlockEntity(p) instanceof CommandeEntity e && e.coffre != null) Containers.dropContents(l, p, e.coffre);
        super.onRemove(s, l, p, now, moved);
    }

    @Override public boolean hasAnalogOutputSignal(BlockState s) { return element == Element.GAZ || element == Element.VOLANT; }

    @Override
    public int getAnalogOutputSignal(BlockState s, Level l, BlockPos p) { return l.getBlockEntity(p) instanceof CommandeEntity e && e.lien().bord != null ? e.lien().bord.signal(element) : 0; }
}

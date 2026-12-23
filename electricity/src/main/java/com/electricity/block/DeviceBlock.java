package com.electricity.block;

import com.electricity.grid.GridBlock;
import com.electricity.grid.Node;
import com.electricity.grid.Port;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Appareil électrique orienté. Modélisé face au nord : au mur, son dos est au sud. */
public abstract class DeviceBlock extends Block implements GridBlock {
    public enum Mount { WALL, CEILING, FLOOR, BOX }

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private final Node.Kind kind;
    protected final Mount mount;
    private final Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);

    protected DeviceBlock(Properties p, Node.Kind kind, Mount mount, VoxelShape north) {
        super(p);
        this.kind = kind;
        this.mount = mount;
        VoxelShape s = north;
        for (Direction d : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            shapes.put(d, s);
            VoxelShape[] t = {Shapes.empty()};
            s.forAllBoxes((x0, y0, z0, x1, y1, z1) -> t[0] = Shapes.or(t[0], Shapes.box(1 - z1, y0, x0, 1 - z0, y1, x1)));
            s = t[0];
        }
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override public Node.Kind kind() { return kind; }

    @Override
    public int faces(BlockState s) {
        Direction f = s.getValue(FACING);
        return switch (mount) {
            // Par le mur, ou par un câble apparent qui arrive de côté.
            case WALL, BOX -> 63 & ~GridBlock.bit(f);
            case CEILING -> 63 & ~GridBlock.bit(Direction.DOWN);
            case FLOOR -> 63 & ~GridBlock.bit(Direction.UP);
        };
    }

    @Override
    public Port port(BlockState s, Direction face) {
        Direction f = s.getValue(FACING);
        return port(Port.local(face, f)).turned(f);
    }

    /** Borne sur une face du modèle, l'appareil étant face au nord. */
    protected abstract Port port(Direction face);

    /** Borne d'un appareil mural : plaque de demi-taille (hx, hy) centrée à la hauteur cy, câble au ras du mur. */
    public static Port plate(Direction face, double cy, double hx, double hy) {
        double a = hx * 0.5, b = hy * 0.5, z = 15.4;
        return switch (face) {
            case EAST, WEST -> Port.box(8, cy - b, z, 8, cy + b, z, 8 - hx + 0.3);
            case UP -> Port.box(8 - a, 16, z, 8 + a, 16, z, 16 - cy - hy + 0.3);
            case DOWN -> Port.box(8 - a, 0, z, 8 + a, 0, z, cy - hy + 0.3);
            default -> Port.box(8 - a, cy - b, 16, 8 + a, cy + b, 16, 0.4);
        };
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace(), look = ctx.getHorizontalDirection().getOpposite();
        if (mount == Mount.WALL && face.getAxis().isVertical()) return null;
        if (mount == Mount.CEILING && ctx.getLevel().getBlockState(ctx.getClickedPos().above()).isAir()) return null;
        return defaultBlockState().setValue(FACING, mount == Mount.WALL ? face : look);
    }

    @Override public BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }
    @Override public BlockState mirror(BlockState s, Mirror m) { return s.rotate(m.getRotation(s.getValue(FACING))); }
    @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return shapes.get(s.getValue(FACING)); }

    @Override
    public void onPlace(BlockState s, Level level, BlockPos pos, BlockState old, boolean moved) {
        GridBlock.placed(s, level, pos);
    }

    @Override
    public void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        GridBlock.removed(s, now, level, pos);
        super.onRemove(s, level, pos, now, moved);
    }
}

package fr.lapapeterie.vehicules.block;

import fr.lapapeterie.vehicules.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Outils pour les blocs « multi-blocs » : un bloc principal (en bas à gauche, vu de face)
 * et des blocs {@link StructurePartBlock} invisibles qui occupent le reste de la structure.
 */
public final class Multiblock {
    private Multiblock() {}

    /** Pendant un redimensionnement, retirer une partie ne doit pas casser le bloc principal. */
    private static boolean resizing;

    /** Taille maximale d'une structure (limites des propriétés de {@link StructurePartBlock}). */
    public static final int MAX_PARTS_X = 4;
    public static final int MAX_PARTS_Y = 16;

    public static boolean isResizing() {
        return resizing;
    }

    private static boolean isPartOf(Level level, BlockPos pos, BlockPos origin) {
        BlockState state = level.getBlockState(pos);
        return state.is(ModBlocks.PARTIE.get()) && StructurePartBlock.masterPos(state, pos).equals(origin);
    }

    /** La zone {@code width x height} peut-elle accueillir la structure (en dehors de ses propres parties) ? */
    public static boolean canResize(Level level, BlockPos origin, Direction facing, int width, int height) {
        for (int dx = 0; dx < width; dx++) {
            for (int dy = 0; dy < height; dy++) {
                if (dx == 0 && dy == 0) {
                    continue;
                }
                BlockPos pos = partPos(origin, facing, dx, dy);
                if (pos.getY() >= level.getMaxBuildHeight()) {
                    return false;
                }
                if (!isPartOf(level, pos, origin) && !level.getBlockState(pos).canBeReplaced()) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Change la taille d'une structure déjà posée (à vérifier avant avec {@link #canResize}). */
    public static void resize(Level level, BlockPos origin, Direction facing, int width, int height) {
        resizing = true;
        try {
            for (int dx = 0; dx < MAX_PARTS_X; dx++) {
                for (int dy = 0; dy < MAX_PARTS_Y; dy++) {
                    BlockPos pos = partPos(origin, facing, dx, dy);
                    if ((dx >= width || dy >= height) && isPartOf(level, pos, origin)) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                    }
                }
            }
            for (int dx = 0; dx < width; dx++) {
                for (int dy = 0; dy < height; dy++) {
                    BlockPos pos = partPos(origin, facing, dx, dy);
                    if ((dx != 0 || dy != 0) && !isPartOf(level, pos, origin)) {
                        level.setBlock(pos, ModBlocks.PARTIE.get().defaultBlockState()
                                .setValue(StructurePartBlock.FACING, facing)
                                .setValue(StructurePartBlock.PX, dx)
                                .setValue(StructurePartBlock.PY, dy), Block.UPDATE_ALL);
                    }
                }
            }
        } finally {
            resizing = false;
        }
    }

    /** Retire toutes les parties qui dépendent de ce bloc principal, quelle que soit la taille. */
    public static void removeAllParts(Level level, BlockPos origin, Direction facing) {
        for (int dx = 0; dx < MAX_PARTS_X; dx++) {
            for (int dy = 0; dy < MAX_PARTS_Y; dy++) {
                BlockPos pos = partPos(origin, facing, dx, dy);
                if ((dx != 0 || dy != 0) && isPartOf(level, pos, origin)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
        }
    }

    /** Bloc principal d'une structure. */
    public interface Master {
        /** Largeur (vers la droite de celui qui regarde la face avant). */
        int structureWidth();

        int structureHeight();

        /** Forme de collision d'une partie, exprimée pour une structure orientée vers le nord. */
        VoxelShape partShapeNorth(int dx, int dy);
    }

    /** Direction « droite » d'une structure, vue par quelqu'un qui regarde sa face avant. */
    public static Direction right(Direction facing) {
        return facing.getCounterClockWise();
    }

    public static BlockPos partPos(BlockPos origin, Direction facing, int dx, int dy) {
        return origin.relative(right(facing), dx).above(dy);
    }

    public static boolean canPlace(BlockPlaceContext context, Direction facing, int width, int height) {
        Level level = context.getLevel();
        BlockPos origin = context.getClickedPos();
        for (int dx = 0; dx < width; dx++) {
            for (int dy = 0; dy < height; dy++) {
                if (dx == 0 && dy == 0) {
                    continue;
                }
                BlockPos pos = partPos(origin, facing, dx, dy);
                if (pos.getY() >= level.getMaxBuildHeight() || !level.getBlockState(pos).canBeReplaced(context)) {
                    return false;
                }
            }
        }
        return true;
    }

    public static void placeParts(Level level, BlockPos origin, Direction facing, int width, int height) {
        for (int dx = 0; dx < width; dx++) {
            for (int dy = 0; dy < height; dy++) {
                if (dx == 0 && dy == 0) {
                    continue;
                }
                level.setBlock(partPos(origin, facing, dx, dy), ModBlocks.PARTIE.get().defaultBlockState()
                        .setValue(StructurePartBlock.FACING, facing)
                        .setValue(StructurePartBlock.PX, dx)
                        .setValue(StructurePartBlock.PY, dy), Block.UPDATE_ALL);
            }
        }
    }

    /** Retire les parties (sans rien faire tomber). */
    public static void removeParts(Level level, BlockPos origin, Direction facing, int width, int height) {
        for (int dx = 0; dx < width; dx++) {
            for (int dy = 0; dy < height; dy++) {
                if (dx == 0 && dy == 0) {
                    continue;
                }
                BlockPos pos = partPos(origin, facing, dx, dy);
                if (level.getBlockState(pos).is(ModBlocks.PARTIE.get())) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
        }
    }

    /** Fait tourner une forme définie pour le nord vers l'orientation voulue. */
    public static VoxelShape rotate(VoxelShape north, Direction facing) {
        if (facing == Direction.NORTH) {
            return north;
        }
        VoxelShape[] result = {Shapes.empty()};
        north.forAllBoxes((x1, y1, z1, x2, y2, z2) -> {
            double nx1;
            double nz1;
            double nx2;
            double nz2;
            switch (facing) {
                case SOUTH -> {
                    nx1 = 1 - x2;
                    nx2 = 1 - x1;
                    nz1 = 1 - z2;
                    nz2 = 1 - z1;
                }
                case WEST -> {
                    nx1 = z1;
                    nx2 = z2;
                    nz1 = 1 - x2;
                    nz2 = 1 - x1;
                }
                default -> { // EAST
                    nx1 = 1 - z2;
                    nx2 = 1 - z1;
                    nz1 = x1;
                    nz2 = x2;
                }
            }
            result[0] = Shapes.or(result[0], Shapes.box(nx1, y1, nz1, nx2, y2, nz2));
        });
        return result[0];
    }
}

package com.electricity.block;

import com.electricity.block.DeviceBlock.Mount;
import com.electricity.grid.Port;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Luminaires : pose, nombre d'ampoules, forme et foyer lumineux (en pixels, face au nord). */
public enum LampStyle {
    CEILING_LIGHT("ceiling_light", Mount.CEILING, 1, Block.box(2.5, 12.4, 2.5, 13.5, 16, 13.5), 8, 11.5, 8),
    CEILING_SPOT("ceiling_spot", Mount.CEILING, 1, Block.box(4.5, 14.6, 4.5, 11.5, 16, 11.5), 8, 13.6, 8),
    TRACK_SPOTS("track_spots", Mount.CEILING, 3, Block.box(0, 8.5, 5.5, 16, 16, 10.5), 8, 9, 8),
    PENDANT_DOME("pendant_dome", Mount.CEILING, 1, Shapes.or(Block.box(2.5, 1, 2.5, 13.5, 8, 13.5), Block.box(6.5, 8, 6.5, 9.5, 16, 9.5)), 8, 2, 8),
    PENDANT_GLOBE("pendant_globe", Mount.CEILING, 1, Shapes.or(Block.box(3.5, 0.5, 3.5, 12.5, 9.5, 12.5), Block.box(6.5, 9.5, 6.5, 9.5, 16, 9.5)), 8, 5, 8),
    CHANDELIER("chandelier", Mount.CEILING, 5, Shapes.or(Block.box(0, 0, 0, 16, 9, 16), Block.box(6, 9, 6, 10, 16, 10)), 8, 6, 8),
    LED_BAR("led_bar", Mount.CEILING, 2, Block.box(0.5, 13.4, 6, 15.5, 16, 10), 8, 12.8, 8),
    WALL_CYLINDER("wall_cylinder", Mount.WALL, 2, Block.box(5.4, 3, 9.6, 10.6, 13, 16), 8, 8, 12),
    WALL_GLOBE("wall_globe", Mount.WALL, 1, Block.box(4.5, 4, 5.5, 11.5, 14, 16), 8, 9.5, 9),
    WALL_LANTERN("wall_lantern", Mount.WALL, 1, Block.box(4, 1.5, 4.5, 12, 14.5, 16), 8, 7, 9),
    FLOOR_LAMP("floor_lamp", Mount.FLOOR, 1, Shapes.or(Block.box(4, 0, 4, 12, 1, 12), Block.box(7, 1, 7, 9, 20, 9), Block.box(3, 20, 3, 13, 29, 13)), 8, 24, 8),
    DESK_LAMP("desk_lamp", Mount.FLOOR, 1, Block.box(3, 0, 1.5, 13, 14, 13), 8, 9.5, 4.2),
    LED_CORNICE("led_cornice", Mount.WALL, 1, Block.box(0, 9.5, 12, 16, 14, 16), 8, 14.6, 12.5),
    LED_STEP("led_step", Mount.FLOOR, 1, Block.box(0, 0, 0, 16, 1.2, 2.4), 8, 2, -1.5);

    public final String id;
    public final Mount mount;
    public final int bulbs;
    public final VoxelShape shape;
    /** Foyer lumineux, en blocs. */
    public final float lx, ly, lz;

    LampStyle(String id, Mount mount, int bulbs, VoxelShape shape, double lx, double ly, double lz) {
        this.id = id;
        this.mount = mount;
        this.bulbs = bulbs;
        this.shape = shape;
        this.lx = (float) lx / 16;
        this.ly = (float) ly / 16;
        this.lz = (float) lz / 16;
    }

    /** Borne du câble, modèle face au nord : au bord de la rosace, de la platine ou du socle. */
    Port port(Direction face) {
        return switch (this) {
            case WALL_CYLINDER -> DeviceBlock.plate(face, 8, 1.7, 2.4);
            case WALL_GLOBE -> DeviceBlock.plate(face, 7.2, 2.2, 2.2);
            case WALL_LANTERN -> DeviceBlock.plate(face, 9, 1.8, 4.4);
            case CEILING_LIGHT -> ceiling(face, 5.4, 5.4);
            case CEILING_SPOT -> ceiling(face, 3.3, 3.3);
            case TRACK_SPOTS -> ceiling(face, 7.9, 0.9);
            case LED_BAR -> ceiling(face, 7.4, 1.4);
            case PENDANT_DOME, PENDANT_GLOBE, CHANDELIER -> ceiling(face, 1.9, 1.9);
            case FLOOR_LAMP -> face == Direction.DOWN ? Port.at(8, 0, 8, 0.4) : Port.at(8, 0.5, 8, 8);
            case DESK_LAMP -> switch (face) {
                case DOWN -> Port.at(8, 0, 9.6, 0.4);
                case NORTH -> Port.at(8, 0.5, 0, 6.6);
                case SOUTH -> Port.at(8, 0.5, 16, 3.4);
                default -> Port.at(8, 0.5, 9.6, 5);
            };
            case LED_CORNICE -> switch (face) {
                case UP -> Port.box(4, 16, 15, 12, 16, 15, 2.5);
                case DOWN -> Port.box(4, 0, 15, 12, 0, 15, 10.2);
                case EAST, WEST -> Port.at(8, 11, 14.8, 0.4);
                default -> Port.box(4, 10.5, 16, 12, 12, 16, 0.4);
            };
            case LED_STEP -> switch (face) {
                case EAST, WEST -> Port.at(8, 0.5, 1.4, 0.4);
                case SOUTH -> Port.at(8, 0.5, 16, 13.6);
                case NORTH -> Port.at(8, 0.5, 0, 0.3);
                default -> Port.at(8, 0, 1.4, 0.4);
            };
        };
    }

    private static Port ceiling(Direction face, double hx, double hz) {
        if (face == Direction.UP) return Port.at(8, 16, 8, 0.3);
        return Port.at(8, 15.5, 8, 8.3 - (face.getAxis() == Direction.Axis.X ? hx : hz));
    }

    /** Lampe à brancher : posée au sol ou sur un meuble. */
    public boolean plugged() { return this == FLOOR_LAMP || this == DESK_LAMP; }

    /** Ruban de LED intégrées : une ligne de blocs qui se touchent s'alimente par un bout et se règle comme une seule lampe. */
    public boolean strip() { return this == LED_CORNICE || this == LED_STEP; }
}

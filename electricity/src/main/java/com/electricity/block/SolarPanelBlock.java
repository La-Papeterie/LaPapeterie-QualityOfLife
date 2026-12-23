package com.electricity.block;

import com.electricity.grid.Node;
import com.electricity.grid.Port;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;

/** Panneau solaire de 220 W, avec micro-onduleur. Les panneaux voisins se raccordent entre eux. */
public class SolarPanelBlock extends DeviceBlock {
    public SolarPanelBlock(Properties p) { super(p, Node.Kind.SOLAR, Mount.FLOOR, Block.box(0, 0, 0, 16, 3.4, 16)); }

    /** Le câble passe sous le cadre jusqu'au micro-onduleur, au milieu. */
    @Override
    protected Port port(Direction face) {
        return face.getAxis().isVertical() ? Port.at(8, 0, 8, 0.6) : Port.box(7, 0.5, 7, 9, 1.1, 9, 6);
    }
}

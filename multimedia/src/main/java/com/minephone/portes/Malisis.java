package com.minephone.portes;

import net.malisis.doors.DoorState;
import net.malisis.doors.block.MDoorBlock;
import net.malisis.doors.blockentity.DoorBlockEntity;
import net.malisis.doors.blockentity.GarageDoorBlockEntity;
import net.malisis.doors.blockentity.PartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/** Portes de La Papeterie - MalisisDoors. Chargée seulement avec ce mod. */
final class Malisis {
    private Malisis() {}

    private static DoorBlockEntity porte(Level l, BlockPos p) {
        if (l.getBlockEntity(p) instanceof PartBlockEntity x && x.getMaster() != null) p = x.getMaster();
        return MDoorBlock.getDoor(l, p);
    }

    /** Bloc qui représente toute la porte, ou null. */
    static BlockPos maitre(Level l, BlockPos p) {
        DoorBlockEntity d = porte(l, p);
        if (!(d instanceof GarageDoorBlockEntity g)) return d == null ? null : d.getBlockPos();
        g = g.getTopDoor(); // des colonnes côte à côte ne font qu'une porte : celle du bout
        Direction cote = g.getDirection().getClockWise();
        for (int i = 0; i < 64 && g.getDoor(cote) != null; i++) g = g.getDoor(cote);
        return g.getBlockPos();
    }

    static boolean garage(Level l, BlockPos p) { return porte(l, p) instanceof GarageDoorBlockEntity; }

    static String serrure(Level l, BlockPos p) {
        DoorBlockEntity d = porte(l, p);
        return d == null ? null : d.getLockId();
    }

    static boolean cle(net.minecraft.world.entity.player.Player j, String serrure) {
        return serrure != null && !net.malisis.doors.DoorLocks.findKey(j, serrure).isEmpty();
    }

    static boolean ouverte(Level l, BlockPos p) {
        DoorBlockEntity d = porte(l, p);
        return d != null && (d.getState() == DoorState.OPENED || d.getState() == DoorState.OPENING);
    }

    /** Ouvre ou ferme. Une porte qui a une serrure se déverrouille en s'ouvrant et se reverrouille en se fermant. */
    static void mets(Level l, BlockPos p, boolean ouvre) {
        DoorBlockEntity d = porte(l, p);
        if (d instanceof GarageDoorBlockEntity g) g.getTopDoor().setPowered(ouvre);
        else if (d != null && ouvre) {
            if (d.isLocked()) d.setLocked(false);
            d.open();
        } else if (d != null) {
            d.close();
            if (d.getLockId() != null) d.setLocked(true);
        }
    }
}

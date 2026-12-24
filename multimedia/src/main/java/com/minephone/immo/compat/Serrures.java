package com.minephone.immo.compat;

import com.minephone.immo.Logements.Zone;
import net.malisis.doors.VanillaDoors;
import net.malisis.doors.block.MDoorBlock;
import net.malisis.doors.blockentity.DoorBlockEntity;
import net.malisis.doors.item.DoorKeyItem;
import net.malisis.doors.registry.MDBlocks;
import net.malisis.doors.registry.MDItems;
import net.malisis.doors.registry.Wood;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.ArrayList;
import java.util.List;

/** Portes et clés de La Papeterie - MalisisDoors : une seule serrure pour toutes les portes du logement. Chargée seulement avec ce mod. */
public final class Serrures {
    private Serrures() {}

    private static List<DoorBlockEntity> portes(ServerLevel l, Zone z) {
        List<DoorBlockEntity> r = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(z.a(), z.b())) {
            BlockState s = l.getBlockState(p);
            if (!(s.getBlock() instanceof DoorBlock) || s.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER) continue;
            for (Wood w : Wood.values()) // une porte de Minecraft n'a pas de serrure
                if (s.is(w.door)) VanillaDoors.convert(l, p.immutable(), s, MDBlocks.WOOD_DOORS.get(w).get());
            DoorBlockEntity d = MDoorBlock.getDoor(l, p.immutable());
            if (MDoorBlock.isHandDoor(d)) r.add(d);
        }
        return r;
    }

    /** Change toutes les serrures ({@code null} : les retire) ; les anciennes clés n'ouvrent plus rien. Rend le nombre de portes. */
    public static int change(ServerLevel l, Zone z, String serrure) {
        List<DoorBlockEntity> d = portes(l, z);
        for (DoorBlockEntity x : d) x.setLocked(false);
        for (DoorBlockEntity x : d) x.setLockId(null);
        if (serrure != null) for (DoorBlockEntity x : d) x.setLockId(serrure);
        return d.size();
    }

    public static void cle(ServerPlayer p, String serrure, BlockPos entree, String nom) {
        ItemStack s = new ItemStack(MDItems.DOOR_KEY.get());
        DoorKeyItem.setLock(s, serrure, entree);
        s.setHoverName(net.minecraft.network.chat.Component.literal("Clé · " + nom).withStyle(x -> x.withItalic(false)));
        p.getInventory().placeItemBackInInventory(s);
    }
}

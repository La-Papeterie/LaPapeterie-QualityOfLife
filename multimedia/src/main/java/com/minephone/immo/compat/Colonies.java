package com.minephone.immo.compat;

import com.minephone.MinePhone;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.lang.reflect.Method;

/** Colonies de MineColonies, par réflexion : son API entraîne trop d'autres mods à la compilation. */
public final class Colonies {
    private Colonies() {}

    /** Vrai si cette position est dans une colonie que le joueur dirige (maire ou officier). */
    public static boolean dirige(ServerPlayer p, BlockPos pos) {
        if (!com.minephone.Plat.loaded("minecolonies")) return false;
        try {
            Class<?> api = Class.forName("com.minecolonies.api.colony.IColonyManager"), droits = Class.forName("com.minecolonies.api.colony.permissions.IPermissions"),
                    action = Class.forName("com.minecolonies.api.colony.permissions.Action");
            Object colonie = api.getMethod("getColonyByPosFromWorld", Level.class, BlockPos.class).invoke(api.getMethod("getInstance").invoke(null), p.level(), pos);
            if (colonie == null) return false;
            Method m = Class.forName("com.minecolonies.api.colony.IColony").getMethod("getPermissions");
            return (boolean) droits.getMethod("hasPermission", Player.class, action).invoke(m.invoke(colonie), p, action.getField("MANAGE_HUTS").get(null));
        } catch (ReflectiveOperationException e) {
            MinePhone.LOGGER.warn("MineColonies présent mais API différente : {}", e.toString());
            return false;
        }
    }
}

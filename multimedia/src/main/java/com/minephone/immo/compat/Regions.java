package com.minephone.immo.compat;

import com.minephone.immo.Logements.Zone;
import fr.lapapeterie.worldguard.region.Protection;
import fr.lapapeterie.worldguard.region.Region;
import fr.lapapeterie.worldguard.region.RegionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.UUID;

/** Une région WorldGuard par logement : seuls ses occupants y construisent et ouvrent les coffres. Chargée seulement avec La Papeterie - WorldGuard. */
public final class Regions {
    private Regions() {}

    private static boolean touche(Region r, BlockPos a, BlockPos b) {
        return r.minX <= b.getX() && r.maxX >= a.getX() && r.minY <= b.getY() && r.maxY >= a.getY() && r.minZ <= b.getZ() && r.maxZ >= a.getZ();
    }

    /** {@code libre} : on visite (portes et boutons), rien d'autre. */
    public static void pose(ServerLevel l, long id, Zone z, Collection<UUID> membres, boolean libre) {
        var regions = RegionManager.dim(l).regions;
        String nom = "logement_" + id;
        int priorite = 0;
        for (Region r : regions.values()) if (!r.id.equals(nom) && !r.id.startsWith("logement_") && touche(r, z.a(), z.b())) priorite = Math.max(priorite, r.priority + 1);
        Region r = regions.computeIfAbsent(nom, k -> new Region(nom, z.a(), z.b()));
        r.priority = priorite;
        r.members.clear();
        r.members.addAll(membres);
        r.flags.put("malisisdoors:interact", new Region.FlagValue("allow", "all")); // ce sont les serrures qui ferment, et un invité doit pouvoir ressortir
        if (libre) r.flags.put("use", new Region.FlagValue("allow", "all"));
        else r.flags.remove("use");
        RegionManager.save();
    }

    public static void retire(ServerLevel l, long id) {
        if (RegionManager.dim(l).regions.remove("logement_" + id) != null) RegionManager.save();
    }

    /** La zone touche la région de quelqu'un d'autre. */
    public static boolean chezAutrui(ServerPlayer p, Zone z) {
        for (Region r : RegionManager.dim(p.serverLevel()).regions.values()) if (touche(r, z.a(), z.b()) && !Protection.isOwner(r, p)) return true;
        return false;
    }

    /** Toute la zone tient dans une région dont le joueur est propriétaire. */
    public static boolean chezLui(ServerPlayer p, Zone z) {
        for (Region r : RegionManager.dim(p.serverLevel()).regions.values()) {
            if (!Protection.isOwner(r, p) || z.a().getY() < r.minY || z.b().getY() > r.maxY) continue;
            boolean dedans = true;
            for (int x = z.a().getX(); x <= z.b().getX() && dedans; x++)
                for (int k = z.a().getZ(); k <= z.b().getZ() && dedans; k++) dedans = r.contains(x, z.a().getY(), k);
            if (dedans) return true;
        }
        return false;
    }
}

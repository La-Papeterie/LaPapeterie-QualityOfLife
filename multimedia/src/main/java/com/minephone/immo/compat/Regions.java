package com.minephone.immo.compat;

import com.minephone.immo.Logements.Zone;
import fr.lapapeterie.worldguard.region.Protection;
import fr.lapapeterie.worldguard.region.Region;
import fr.lapapeterie.worldguard.region.RegionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/** Une région WorldGuard par logement : seuls ses occupants y construisent et ouvrent les coffres. Chargée seulement avec La Papeterie - WorldGuard. */
public final class Regions {
    private Regions() {}

    private static boolean touche(Region r, BlockPos a, BlockPos b) {
        return r.minX <= b.getX() && r.maxX >= a.getX() && r.minY <= b.getY() && r.maxY >= a.getY() && r.minZ <= b.getZ() && r.maxZ >= a.getZ();
    }

    private static final String[] PRIVE = {"build", "block-break", "block-place", "interact", "chest-access", "*:break", "*:place", "*:interact"};

    /**
     * {@code libre} : on visite (portes et boutons), rien d'autre. {@code ville} : libre et à la ville, ses bâtisseurs gardent la main.
     * Sinon, chaque permission est refusée aux étrangers : sans cela, une région de la ville réglée sur « allow » ouvrirait les coffres.
     */
    public static void pose(ServerLevel l, long id, Zone z, Collection<UUID> membres, boolean libre, boolean ville) {
        var dim = RegionManager.dim(l);
        String nom = "logement_" + id;
        Region r = dim.regions.getOrDefault(nom, new Region(nom, z.a(), z.b()));
        int dessous = 0;
        boolean seul = true;
        Set<String> prive = new TreeSet<>(List.of(PRIVE));
        List<Region> autres = new ArrayList<>(dim.regions.values());
        autres.add(dim.global);
        for (Region o : autres) {
            if (o == r || !o.global && !touche(o, z.a(), z.b())) continue;
            if (!o.global) {
                dessous = Math.max(dessous, o.priority);
                seul = false;
            }
            for (String f : o.flags.keySet()) if (f.matches(".+:(interact|break|place)")) prive.add(f); // la règle d'un mod précis passe avant « *: »
        }
        if (ville && seul) { // rien à garder : comme avant l'annonce
            retire(l, id);
            return;
        }
        r.flags.values().removeIf(v -> v.value.equals("deny") && v.group.equals("nonmembers"));
        r.priority = ville || seul ? dessous : dessous + 1;
        r.members.clear();
        r.members.addAll(membres);
        if (!ville) for (String f : prive) if (!libre || !f.equals("*:interact")) r.flags.put(f, new Region.FlagValue("deny", "nonmembers"));
        r.flags.put("malisisdoors:interact", new Region.FlagValue("allow", "all")); // ce sont les serrures qui ferment, et un invité doit pouvoir ressortir
        if (libre) r.flags.put("use", new Region.FlagValue("allow", "all"));
        else r.flags.remove("use");
        dim.regions.put(nom, r);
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

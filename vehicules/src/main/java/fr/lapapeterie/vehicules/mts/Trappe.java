package fr.lapapeterie.vehicules.mts;

import minecrafttransportsimulator.baseclasses.BoundingBox;
import minecrafttransportsimulator.baseclasses.Point3D;
import minecrafttransportsimulator.entities.instances.APart;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.entities.instances.PartGroundDevice;
import net.minecraft.world.phys.Vec3;

/**
 * Où brancher le pistolet d'une pompe : les packs ne disent pas où est la trappe à carburant. On la met sur l'aile arrière, au-dessus de la roue,
 * du côté de la pompe. Même calcul côté serveur et côté joueur.
 */
public final class Trappe {
    /** @param pos point de la carrosserie, @param dehors direction qui s'en éloigne, dans le monde */
    public record Point(Vec3 pos, Vec3 dehors) {}

    private Trappe() {}

    /** @param vers la pompe, @param p avancement entre deux ticks, 1 côté serveur */
    public static Point de(EntityVehicleF_Physics v, Vec3 vers, float p) {
        double x = 0, y = 0, z = Double.MAX_VALUE;
        for (APart a : v.allParts) {
            if (!(a instanceof PartGroundDevice g) || a.isSpareVar.isActive || !(a.entityOn instanceof EntityVehicleF_Physics)) continue;
            if (a.localOffset.z >= z - .05) continue;
            x = Math.abs(a.localOffset.x) < .15 ? .14 : Math.abs(a.localOffset.x) + g.getWidth() / 2; // deux-roues : le long du réservoir
            y = a.localOffset.y + g.getHeight() / 2 + .22;
            z = a.localOffset.z + (x < .15 ? .7 : 0);
        }
        if (z == Double.MAX_VALUE) { // sans roue : milieu du flanc
            x = .5;
            y = .5;
            z = 0;
            for (BoundingBox b : v.allCollisionBoxes) x = Math.max(x, Math.abs(b.globalCenter.copy().subtract(v.position).reOrigin(v.orientation).x) + b.widthRadius);
        }
        Point3D o = p == 1 ? v.position : v.prevPosition.copy().interpolate(v.position, p);
        double cote = new Point3D(vers.x, vers.y, vers.z).subtract(o).reOrigin(v.orientation).x >= 0 ? 1 : -1;
        Point3D q = new Point3D(cote * x, y, z).rotate(v.orientation).add(o), d = new Point3D(cote, 0, 0).rotate(v.orientation);
        return new Point(new Vec3(q.x, q.y, q.z), new Vec3(d.x, d.y, d.z));
    }
}

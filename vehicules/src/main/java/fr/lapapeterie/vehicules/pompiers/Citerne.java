package fr.lapapeterie.vehicules.pompiers;

import fr.lapapeterie.vehicules.mts.MtsBridge;
import minecrafttransportsimulator.baseclasses.ComputedVariable;
import minecrafttransportsimulator.baseclasses.Point3D;
import minecrafttransportsimulator.entities.components.AEntityE_Interactable;
import minecrafttransportsimulator.entities.instances.APart;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.entities.instances.PartGun;
import minecrafttransportsimulator.items.instances.ItemPartGun;
import minecrafttransportsimulator.packloading.PackParser;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Eau embarquée d'un véhicule, en millibuckets. C'est une variable MTS : elle est sauvegardée et envoyée aux joueurs. */
public final class Citerne {
    public static final int SEAU = 1000;
    private static final String VAR = "eau_citerne";
    /** Camion de pompiers du pack Blue Seoul, et notre semi-remorque. */
    private static final String FOURGON = "hyundai_megatruck_119", SEMI = "semi_citerne", LANCE = "water_cannon";

    private Citerne() {}

    /** Capacité en millibuckets, 0 si ce véhicule n'a pas de citerne. */
    public static int capacite(EntityVehicleF_Physics v) {
        String n = v.definition.systemName;
        return FOURGON.equals(n) && "blue_seoul_vehicles".equals(v.definition.packID) ? 32 * SEAU : SEMI.equals(n) && "lapapeterie_engins".equals(v.definition.packID) ? 64 * SEAU : 0;
    }

    public static int eau(EntityVehicleF_Physics v) {
        return (int) Math.round(v.getOrCreateVariable(VAR).currentValue);
    }

    /** Ajoute (ou retire si négatif) au plus n ; renvoie ce qui a vraiment bougé. Serveur. */
    public static int bouge(EntityVehicleF_Physics v, int n) {
        ComputedVariable c = v.getOrCreateVariable(VAR);
        int avant = eau(v), apres = Math.max(0, Math.min(capacite(v), avant + n));
        if (apres != avant) c.setTo(apres, true);
        return apres - avant;
    }

    public static String jauge(EntityVehicleF_Physics v) {
        return "Citerne : " + String.format(java.util.Locale.FRANCE, "%.1f", eau(v) / 1000.) + " / " + capacite(v) / SEAU + " seaux";
    }

    public static EntityVehicleF_Physics trouve(Level l, UUID id) {
        for (EntityVehicleF_Physics v : MtsBridge.vehiclesClient(l)) if (v.uniqueUUID.equals(id)) return v;
        return null;
    }

    public static EntityVehicleF_Physics de(AEntityE_Interactable<?> e) {
        EntityVehicleF_Physics v = e instanceof EntityVehicleF_Physics x ? x : e instanceof APart p ? p.vehicleOn : null;
        return v != null && capacite(v) > 0 ? v : null;
    }

    /** Raccord du côté de ce point, sur le flanc du véhicule. p : avancement dans l'image, 0 pour la position exacte du tick. */
    public static Vec3 raccord(EntityVehicleF_Physics v, Vec3 vers, float p) {
        Point3D pos = p == 0 ? v.position : v.prevPosition.copy().interpolate(v.position, p);
        double x = SEMI.equals(v.definition.systemName) ? 1.16 : 1.2, z = SEMI.equals(v.definition.systemName) ? 2.6 : .9;
        Point3D l = new Point3D(vers.x, vers.y, vers.z).subtract(pos).reOrigin(v.orientation);
        Point3D r = new Point3D(l.x >= 0 ? x : -x, .95, z).multiply(v.scale).rotate(v.orientation).add(pos);
        return new Vec3(r.x, r.y, r.z);
    }

    /** {buse, direction} du canon, ou null s'il n'y en a pas ou, avec tir, si personne n'appuie. */
    public static Point3D[] canon(EntityVehicleF_Physics v, boolean tir) {
        for (APart a : v.allParts) if (a instanceof PartGun g && LANCE.equals(g.definition.systemName) && (!tir || g.getOrCreateVariable("firingRequested").isActive)) {
            Point3D p = new Point3D(), d = new Point3D();
            g.setBulletSpawn(p, d, new minecrafttransportsimulator.baseclasses.RotationMatrix(), g.definition.gun.muzzleGroups.get(0).muzzles.get(0), false);
            d.subtract(v.motion.copy().scale(v.speedFactor)).normalize();
            return new Point3D[]{p, d};
        }
        return null;
    }

    /** Le canon d'origine tire des « balles » de fumée sans fin : on garde sa visée, notre jet remplace ses tirs. */
    public static void retireFumee() {
        Object i = PackParser.getItem("blue_seoul_vehicles", LANCE);
        if (i instanceof ItemPartGun g) {
            g.definition.gun.windupTime = Integer.MAX_VALUE;
            g.definition.gun.preloadedBullet = null;
            if (g.definition.rendering != null) g.definition.rendering.particles = null;
        }
    }
}

package fr.lapapeterie.vehicules.livraison;

import fr.lapapeterie.qualityoflife.mixin.EntiteMtsAccess;
import fr.lapapeterie.vehicules.livraison.Places.Gabarit;
import fr.lapapeterie.vehicules.livraison.Places.Place;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import fr.lapapeterie.vehicules.service.Cles;
import mcinterface1201.BuilderEntityExisting;
import minecrafttransportsimulator.baseclasses.BoundingBox;
import minecrafttransportsimulator.baseclasses.Point3D;
import minecrafttransportsimulator.entities.instances.APart;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.items.instances.ItemVehicle;
import minecrafttransportsimulator.jsondefs.JSONCollisionBox;
import minecrafttransportsimulator.jsondefs.JSONCollisionGroup;
import minecrafttransportsimulator.mcinterface.IWrapperNBT;
import minecrafttransportsimulator.mcinterface.InterfaceManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

/** Place libre et déplacement d'un véhicule MTS, côté serveur. */
public final class Transfert {
    private Transfert() {}

    // ------------------------------------------------ état du véhicule

    /** Pourquoi ce véhicule ne peut pas être déplacé maintenant, ou null. */
    @Nullable
    public static String refus(EntityVehicleF_Physics v) {
        if (v.definition.motorized.isAircraft || v.definition.motorized.isBlimp) return "les aéronefs ne se livrent pas";
        if (v.rider != null) return "le véhicule est occupé";
        for (APart p : v.allParts) if (p.rider != null) return "le véhicule est occupé";
        if (!v.playersInteracting.isEmpty() || v.allParts.stream().anyMatch(p -> !p.playersInteracting.isEmpty())) return "quelqu'un s'en sert";
        if (!v.towingConnections.isEmpty() || v.towedByConnection != null) return "le véhicule est attelé";
        if (MtsBridge.speedKmh(v) > 3) return "le véhicule roule";
        if (v.beingFueled) return "le véhicule fait le plein";
        return null;
    }

    public static Gabarit gabarit(EntityVehicleF_Physics v) {
        double l = 1, w = .5, h = 1, bas = 0;
        for (BoundingBox b : v.allCollisionBoxes) {
            Point3D c = b.globalCenter.copy().subtract(v.position).reOrigin(v.orientation);
            l = Math.max(l, Math.abs(c.z) + b.depthRadius);
            w = Math.max(w, Math.abs(c.x) + b.widthRadius);
            h = Math.max(h, c.y + b.heightRadius);
        }
        // même calcul que MTS quand un joueur pose un véhicule
        for (JSONCollisionGroup g : v.definition.collisionGroups) for (JSONCollisionBox b : g.collisions) bas = Math.min(bas, b.pos.y - b.height / 2);
        for (APart p : v.allParts) bas = Math.min(bas, p.placementDefinition.pos.y - p.getHeight() / 2);
        return new Gabarit(Math.min(l, 12), Math.min(w, 3), Math.min(h, 5), .1 - bas);
    }

    // ------------------------------------------------ place libre

    /** Dessus du sol autour de cette hauteur, NaN s'il n'y en a pas. */
    public static double sol(ServerLevel l, double x, double y, double z, int plus, int moins) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int j = (int) Math.floor(y) + plus; j >= (int) Math.floor(y) - moins; j--) {
            VoxelShape s = l.getBlockState(p.set(Math.floor(x), j, Math.floor(z))).getCollisionShape(l, p);
            if (!s.isEmpty()) return j == (int) Math.floor(y) + plus ? Double.NaN : j + s.max(net.minecraft.core.Direction.Axis.Y);
        }
        return Double.NaN;
    }

    /** La première de ces places où le véhicule tient, posée sur le sol, ou null. */
    @Nullable
    public static Place libre(ServerLevel l, List<Place> places, Gabarit g, int hauteur) {
        int n = 0;
        for (Place p : places) {
            if (++n > 250) break;
            double y = sol(l, p.x(), p.y(), p.z(), hauteur, hauteur);
            if (Double.isNaN(y)) continue;
            Place q = new Place(p.x(), y, p.z(), p.lacet());
            if (tient(l, q, g) && personne(l, q, g)) return q;
        }
        return null;
    }

    private static boolean tient(ServerLevel l, Place p, Gabarit g) {
        double a = Math.toRadians(p.lacet()), ux = Math.sin(a), uz = Math.cos(a), gl = g.l() + .3, gw = g.w() + .2;
        int nl = (int) Math.ceil(gl * 2 / .8), nw = (int) Math.ceil(gw * 2 / .8);
        BlockPos.MutableBlockPos b = new BlockPos.MutableBlockPos();
        for (int i = 0; i <= nl; i++) for (int j = 0; j <= nw; j++) {
            double s = -gl + 2 * gl * i / nl, t = -gw + 2 * gw * j / nw, x = p.x() + ux * s + uz * t, z = p.z() + uz * s - ux * t;
            b.set(Math.floor(x), Math.floor(p.y()), Math.floor(z));
            if (!l.isPositionEntityTicking(b)) return false;
            double y = sol(l, x, p.y(), z, 2, 2);
            if (Double.isNaN(y) || Math.abs(y - p.y()) > .3 + .3 * Math.abs(s)) return false; // pente douce seulement
            for (int k = (int) Math.floor(y + .01); k <= (int) Math.floor(p.y() + g.h() + g.bas()); k++) {
                BlockState e = l.getBlockState(b.setY(k));
                if (!e.getFluidState().isEmpty()) return false;
                VoxelShape f = e.getCollisionShape(l, b);
                if (!f.isEmpty() && k + f.max(net.minecraft.core.Direction.Axis.Y) > y + .01) return false;
            }
        }
        return true;
    }

    private static boolean personne(ServerLevel l, Place p, Gabarit g) {
        for (EntityVehicleF_Physics o : MtsBridge.vehicles(l)) {
            if (Math.abs(o.position.y - p.y()) > 6 || Math.hypot(o.position.x - p.x(), o.position.z - p.z()) > 40) continue;
            Gabarit h = gabarit(o);
            Point3D d = new Point3D(0, 0, 1).rotate(o.orientation);
            if (Places.touche(p.x(), p.z(), p.lacet(), g.l() + .4, g.w() + .2, o.position.x, o.position.z, Math.toDegrees(Math.atan2(d.x, d.z)), h.l(), h.w())) return false;
        }
        double r = Math.hypot(g.l(), g.w()) + 1;
        for (Entity e : l.getEntities((Entity) null, new AABB(p.x() - r, p.y() - .5, p.z() - r, p.x() + r, p.y() + g.h() + 1, p.z() + r),
                e -> !(e instanceof ItemEntity) && !(e instanceof ExperienceOrb) && !e.isSpectator())) {
            if (e instanceof BuilderEntityExisting b && ((EntiteMtsAccess) b).entite() instanceof EntityVehicleF_Physics) continue;
            AABB b = e.getBoundingBox();
            if (Places.touche(p.x(), p.z(), p.lacet(), g.l() + .6, g.w() + .6, b.getCenter().x, b.getCenter().z, 0, b.getZsize() / 2, b.getXsize() / 2)) return false;
        }
        return true;
    }

    // ------------------------------------------------ déplacement

    @Nullable
    private static BuilderEntityExisting corps(ServerLevel l, EntityVehicleF_Physics v) {
        for (Entity e : l.getAllEntities()) if (e instanceof BuilderEntityExisting b && ((EntiteMtsAccess) b).entite() == v) return b;
        return null;
    }

    private static void retire(@Nullable BuilderEntityExisting corps, EntityVehicleF_Physics v) {
        if (corps != null) corps.discard(); // tout de suite : au prochain tick, l'ancien pourrait encore être sauvegardé
        if (v.isValid) v.remove();
    }

    /**
     * Retire le véhicule et repose le même, identifiant, pièces, coffre, carburant et dégâts compris, dans le même tick : il n'existe jamais deux fois.
     * En cas d'erreur il est remis où il était, et l'erreur est relancée.
     */
    public static EntityVehicleF_Physics deplace(ServerLevel l, EntityVehicleF_Physics v, Place p, Gabarit g) {
        BuilderEntityExisting corps = corps(l, v);
        if (corps == null) throw new IllegalStateException("véhicule sans entité");
        if (!l.isPositionEntityTicking(BlockPos.containing(p.x(), p.y(), p.z()))) throw new IllegalStateException("arrivée non chargée");
        Cles.calme(v);
        v.parkingBrakeVar.setTo(1, true);
        IWrapperNBT data = v.save(InterfaceManager.coreInterface.getNewNBTWrapper());
        if (!(data.getPackItem() instanceof ItemVehicle item)) throw new IllegalStateException("modèle inconnu");
        Point3D avant = v.position.copy(), angles = v.orientation.convertToAngles().copy();
        retire(corps, v);
        EntityVehicleF_Physics n;
        try {
            n = pose(l, v, item, data, new Point3D(p.x(), p.y() + g.bas(), p.z()), new Point3D(0, p.lacet(), 0));
        } catch (Throwable e) { // même une erreur grave : il est déjà retiré, il doit revenir
            pose(l, v, item, data, avant, angles);
            throw e;
        } finally {
            l.entityManager.autoSave(); // l'ancien et le nouvel emplacement ensemble : un plantage ne doit ni perdre ni doubler le véhicule
        }
        return n;
    }

    private static EntityVehicleF_Physics pose(ServerLevel l, EntityVehicleF_Physics avant, ItemVehicle item, IWrapperNBT data, Point3D ou, Point3D angles) {
        EntityVehicleF_Physics n = new EntityVehicleF_Physics(avant.world, null, item, data);
        try {
            n.position.set(ou);
            n.prevPosition.set(ou);
            n.orientation.setToAngles(angles);
            n.prevOrientation.set(n.orientation);
            n.motion.set(0, 0, 0);
            n.prevMotion.set(n.motion);
            n.world.spawnEntity(n);
            n.addPartsPostAddition(null, data);
            if (corps(l, n) == null) throw new IllegalStateException("le monde a refusé le véhicule");
            return n;
        } catch (Throwable e) {
            retire(corps(l, n), n);
            throw e;
        }
    }
}

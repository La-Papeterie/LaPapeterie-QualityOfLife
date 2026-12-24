package fr.lapapeterie.vehicules.mts;

import fr.lapapeterie.vehicules.pompiers.Citerne;
import fr.lapapeterie.vehicules.pompiers.TuyauItem;
import mcinterface1201.WrapperPlayer;
import mcinterface1201.WrapperWorld;
import minecrafttransportsimulator.baseclasses.BoundingBox;
import minecrafttransportsimulator.baseclasses.EntityInteractResult;
import minecrafttransportsimulator.baseclasses.Point3D;
import minecrafttransportsimulator.entities.components.AEntityE_Interactable;
import minecrafttransportsimulator.entities.components.AEntityF_Multipart;
import minecrafttransportsimulator.entities.instances.APart;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.entities.instances.PartGun;
import minecrafttransportsimulator.entities.instances.PartInteractable;
import minecrafttransportsimulator.entities.instances.PartSeat;
import minecrafttransportsimulator.items.components.AItemBase;
import minecrafttransportsimulator.items.components.AItemPart;
import minecrafttransportsimulator.items.instances.ItemBullet;
import minecrafttransportsimulator.items.instances.ItemItem;
import minecrafttransportsimulator.jsondefs.JSONCollisionGroup.CollisionType;
import minecrafttransportsimulator.jsondefs.JSONPartDefinition;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Points cliquables des véhicules, et ce que fait le clic droit sur chacun. Lu dans les définitions des packs : marche pour tous les véhicules,
 * sans liste à tenir. Même visée et même portée que MTS (ControlSystem), et même ordre de priorité (PacketEntityInteract).
 */
public final class Points {
    private static final double PORTEE = 3.5;

    /** @param boite zone cliquable, @param distance de l'œil au point visé */
    public record Point(String texte, AABB boite, double distance, EntityVehicleF_Physics vehicule) {}

    private Points() {}

    /** Point visé par ce joueur, ou null si le clic ne ferait rien. */
    public static Point vise(Player j) {
        Vec3 a = j.getEyePosition(), b = a.add(j.getLookAngle().scale(PORTEE));
        EntityInteractResult r = WrapperWorld.getWrapperFor(j.level()).getMultipartEntityIntersect(new Point3D(a.x, a.y, a.z), new Point3D(b.x, b.y, b.z));
        if (r == null) return null;
        String t = texte(j, r.entity, r.box);
        return t == null ? null : new Point(t, boite(r.box), a.distanceTo(new Vec3(r.position.x, r.position.y, r.position.z)), vehicule(r.entity));
    }

    /** Points qu'on toucherait en visant leur centre, à portée de main : ce qui s'ouvre, s'actionne ou s'occupe. Ceux que cache une autre zone n'y sont pas. */
    public static List<AABB> proches(Player j) {
        List<BoundingBox> l = new ArrayList<>();
        Vec3 a = j.getEyePosition();
        for (EntityVehicleF_Physics v : MtsBridge.vehiclesClient(j.level())) {
            if (MtsBridge.position(v).distanceToSqr(a) > 24 * 24 || v.lockedVar.isActive && !dedans(j, v)) continue;
            points(l, j, v, a);
            for (APart p : v.allParts) if (p.canBeClicked()) points(l, j, p, a);
        }
        List<AABB> r = new ArrayList<>();
        WrapperWorld w = WrapperWorld.getWrapperFor(j.level());
        Point3D oeil = new Point3D(a.x, a.y, a.z);
        for (BoundingBox b : l) {
            if (r.size() >= 24) break;
            EntityInteractResult x = w.getMultipartEntityIntersect(oeil, b.globalCenter);
            if (x == null || x.box == b) r.add(boite(b)); // null : l'œil est dans la zone
        }
        return r;
    }

    private static void points(List<BoundingBox> l, Player j, AEntityE_Interactable<?> e, Vec3 a) {
        for (BoundingBox b : e.collisionBoxes) {
            if (!b.collisionTypes.contains(CollisionType.CLICK)) continue;
            double dx = b.globalCenter.x - a.x, dy = b.globalCenter.y - a.y, dz = b.globalCenter.z - a.z;
            if (dx * dx + dy * dy + dz * dz > PORTEE * PORTEE) continue;
            if (action(b) != null || propre(j, e) != null) l.add(b);
        }
    }

    private static AABB boite(BoundingBox b) {
        return new AABB(b.globalCenter.x - b.widthRadius, b.globalCenter.y - b.heightRadius, b.globalCenter.z - b.depthRadius,
                b.globalCenter.x + b.widthRadius, b.globalCenter.y + b.heightRadius, b.globalCenter.z + b.depthRadius);
    }

    private static EntityVehicleF_Physics vehicule(AEntityE_Interactable<?> e) {
        return e instanceof EntityVehicleF_Physics v ? v : e instanceof APart p ? p.vehicleOn : null;
    }

    private static boolean dedans(Player j, EntityVehicleF_Physics v) {
        return WrapperPlayer.getWrapperFor(j).getEntityRiding() instanceof APart p && p.vehicleOn == v;
    }

    private static String action(BoundingBox b) {
        return b.definition != null && b.definition.action != null ? b.definition.action.variable : null;
    }

    private static String texte(Player j, AEntityE_Interactable<?> e, BoundingBox b) {
        EntityVehicleF_Physics v = vehicule(e);
        boolean ferme = v != null && v.lockedVar.isActive;
        ItemStack s = j.getMainHandItem();
        AItemBase tenu = WrapperPlayer.getWrapperFor(j).getHeldStack().getItem();

        if (v != null && Citerne.capacite(v) > 0 && !j.isPassenger()) {
            if (s.is(Items.WATER_BUCKET)) return "Vider le seau dans la citerne";
            if (s.is(Items.BUCKET)) return "Prendre un seau d'eau";
            if (s.getItem() instanceof TuyauItem t) return t.lance ? "Brancher la lance" : "Brancher le tuyau";
        }
        // Emplacement libre : il n'est visé que si la pièce tenue y va.
        if (e instanceof AEntityF_Multipart<?> m) {
            JSONPartDefinition d = m.partSlotBoxes.get(b);
            if (d != null) return ferme ? "Véhicule verrouillé" : tenu instanceof AItemPart p ? "Poser : " + p.getItemName() : null;
        }
        if (tenu instanceof ItemItem o) {
            String t = outil(o, e, v);
            if (t != null) return t;
        }
        String var = action(b);
        if (var != null) return ferme ? "Véhicule verrouillé" : commande(var, e.getOrCreateVariable(var).isActive);
        String t = propre(j, e);
        if (t != null && ferme && !dedans(j, v)) return "Véhicule verrouillé";
        if (e instanceof PartGun && tenu instanceof ItemBullet) return "Recharger";
        return t;
    }

    /** Ce que fait la pièce elle-même. */
    private static String propre(Player j, AEntityE_Interactable<?> e) {
        if (e instanceof PartSeat p) {
            if (p.rider != null) return p.rider.getID().equals(j.getUUID()) ? null : "Place occupée";
            return p.placementDefinition.isController ? "Prendre le volant" : j.isPassenger() ? "Changer de place" : "Monter à bord";
        }
        if (e instanceof PartInteractable p) return switch (p.definition.interactable.interactionType) {
            case CRATE -> "Ouvrir le rangement";
            case BARREL -> "Remplir ou vider";
            case JERRYCAN, BATTERY -> "Reprendre";
            default -> "Utiliser";
        };
        return null;
    }

    private static String outil(ItemItem o, AEntityE_Interactable<?> e, EntityVehicleF_Physics v) {
        if (o.definition.item == null || o.definition.item.type == null || v == null) return null;
        return switch (o.definition.item.type) {
            case KEY -> v.lockedVar.isActive ? "Déverrouiller" : "Verrouiller";
            case PAINT_GUN -> "Peindre";
            case WRENCH, SCREWDRIVER -> "Régler ou démonter";
            case FUEL_HOSE -> "Brancher le tuyau de carburant";
            case JUMPER_CABLES, JUMPER_PACK -> "Brancher les câbles de batterie";
            case REPAIR_PACK -> "Réparer";
            case TICKET -> "Faire monter ou descendre";
            default -> null;
        };
    }

    /** Nom d'une commande d'après sa variable. Les auteurs de packs écrivent door_FL, door_TRUNK, HOOD, STOP... */
    static String commande(String var, boolean actif) {
        String n = var.toLowerCase(Locale.ROOT).replace(' ', '_');
        if (n.contains("stop")) return "Demander l'arrêt";
        if (n.contains("kneel")) return actif ? "Relever le bus" : "Baisser le bus";
        if (n.contains("step") || n.contains("ramp")) return actif ? "Rentrer la marche" : "Sortir la marche";
        if (n.contains("horn")) return "Klaxonner";
        if (n.contains("fan")) return actif ? "Arrêter la ventilation" : "Mettre la ventilation";
        if (n.contains("spoiler")) return actif ? "Rentrer l'aileron" : "Sortir l'aileron";
        if (n.contains("light") || n.startsWith("fog")) return actif ? "Éteindre" : "Allumer";
        String quoi = n.contains("trunk") || n.contains("hatch") || n.contains("boot") || n.contains("frunk") ? "le coffre" : n.contains("hood") || n.contains("bonnet") || n.contains("enginebay") ? "le capot"
                : n.contains("window") ? "la vitre" : n.contains("roof") || n.contains("top") || n.contains("targa") ? "le toit" : n.contains("fuel") ? "la trappe à carburant" : n.contains("glove") ? "la boîte à gants" : n.contains("gate") ? "le hayon"
                : n.contains("door") || n.matches("d\\d|dr[lr]|sld|box[lr]") ? "la porte" : null;
        if (quoi != null) return (actif ? "Fermer " : "Ouvrir ") + quoi;
        if (n.startsWith("cab")) return actif ? "Redresser la cabine" : "Basculer la cabine";
        return "Actionner";
    }
}

package fr.lapapeterie.vehicules.mts;

import minecrafttransportsimulator.baseclasses.BoundingBox;
import minecrafttransportsimulator.entities.components.AEntityA_Base;
import minecrafttransportsimulator.entities.components.AEntityF_Multipart;
import minecrafttransportsimulator.entities.instances.APart;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Véhicules et pièces posées qui touchent une roue. MTS parcourt pour cela tout le monde, jusqu'à douze fois par véhicule et par tick : avec 51 voitures, près de la moitié du temps du serveur.
 * Pendant qu'un véhicule cherche son sol, rien d'autre ne bouge : ses voisins ne sont cherchés qu'une fois. Même résultat, dans le même ordre.
 */
public final class Voisins {
    private static final double PORTEE = 40;

    /** Un par fil : en solo, le client et le serveur calculent en même temps. */
    private static final class Etat {
        EntityVehicleF_Physics v;
        double x, y, z;
        List<AEntityF_Multipart<?>> proches;
    }

    private static final ThreadLocal<Etat> ETAT = ThreadLocal.withInitial(Etat::new);

    private Voisins() {}

    public static void debut(EntityVehicleF_Physics v) {
        Etat e = ETAT.get();
        e.v = v;
        e.x = v.position.x;
        e.y = v.position.y;
        e.z = v.position.z;
        e.proches = null;
    }

    public static void fin() {
        Etat e = ETAT.get();
        e.v = null;
        e.proches = null;
    }

    /** @param tous la recherche d'origine, si cette boîte n'est pas près de son véhicule ou hors de {@link #debut} */
    public static List<AEntityF_Multipart<?>> touchent(EntityVehicleF_Physics v, BoundingBox b, Supplier<List<AEntityF_Multipart<?>>> tous) {
        Etat e = ETAT.get();
        List<AEntityF_Multipart<?>> l;
        if (e.v == v && Math.abs(b.globalCenter.x - e.x) + b.widthRadius < PORTEE && Math.abs(b.globalCenter.y - e.y) + b.heightRadius < PORTEE && Math.abs(b.globalCenter.z - e.z) + b.depthRadius < PORTEE) {
            if (e.proches == null) e.proches = proches(e);
            l = e.proches;
        } else l = tous.get();
        List<AEntityF_Multipart<?>> r = new ArrayList<>();
        for (AEntityF_Multipart<?> m : l) if (m.encompassingBox.intersects(b)) r.add(m);
        return r;
    }

    private static List<AEntityF_Multipart<?>> proches(Etat e) {
        List<AEntityF_Multipart<?>> r = new ArrayList<>();
        for (AEntityA_Base a : e.v.world.allEntities) {
            if (a instanceof APart || !(a instanceof AEntityF_Multipart<?> m)) continue; // un véhicule ne heurte jamais une pièce seule : c'est le véhicule qui la porte qui compte
            BoundingBox b = m.encompassingBox;
            if (Math.abs(b.globalCenter.x - e.x) < PORTEE + b.widthRadius && Math.abs(b.globalCenter.y - e.y) < PORTEE + b.heightRadius && Math.abs(b.globalCenter.z - e.z) < PORTEE + b.depthRadius) r.add(m);
        }
        return r;
    }
}

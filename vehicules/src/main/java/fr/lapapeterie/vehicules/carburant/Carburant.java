package fr.lapapeterie.vehicules.carburant;

import com.google.gson.JsonParser;
import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.config.VehiclesConfig;
import minecrafttransportsimulator.entities.instances.APart;
import minecrafttransportsimulator.entities.instances.AEntityVehicleE_Powered;
import minecrafttransportsimulator.entities.instances.PartEngine;
import minecrafttransportsimulator.jsondefs.JSONPart.EngineType;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/** {@link Regle} des véhicules d'Immersive Vehicles. Tous les remplissages la suivent (voir CarburantMtsMixin). */
public final class Carburant {
    /** Variable MTS sauvegardée avec le véhicule. Ne jamais changer ce nom : les conversions payées en dépendent. */
    private static final String CONVERTI = "carburant_e85";
    private static Set<String> sp98;

    private Carburant() {}

    public static Regle de(AEntityVehicleE_Powered v) {
        for (APart p : v.allParts) {
            if (!(p instanceof PartEngine m) || m.definition.engine == null) continue;
            return new Regle(Regle.famille(m.definition.engine.type == EngineType.ELECTRIC, m.definition.engine.fuelType),
                    v.getOrCreateVariable(CONVERTI).isActive, sportives().contains(v.definition.packID + ":" + v.definition.systemName));
        }
        return new Regle(Regle.Famille.AUCUN_MOTEUR, false, false);
    }

    public static boolean convient(Regle r, VehiclesConfig.FuelProduct p) {
        return r.accepte(p.fluid(), p.name(), VehiclesConfig.fuelProducts().stream().anyMatch(x -> x.fluid().equals("gasoline") && Regle.estSp98(x.name())));
    }

    public static void convertit(AEntityVehicleE_Powered v, boolean e85) {
        v.getOrCreateVariable(CONVERTI).setTo(e85 ? 1 : 0, true);
    }

    private static synchronized Set<String> sportives() {
        if (sp98 == null) {
            Set<String> s = new HashSet<>();
            try (var in = new InputStreamReader(Carburant.class.getResourceAsStream("/assets/lapapeterie_vehicules/carburants.json"), StandardCharsets.UTF_8)) {
                for (var n : JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("sp98")) s.add(n.getAsString());
            } catch (Exception e) {
                LaPapeterieVehicules.LOGGER.warn("Liste des sportives illisible : elles accepteront aussi le SP95", e);
            }
            sp98 = s;
        }
        return sp98;
    }
}

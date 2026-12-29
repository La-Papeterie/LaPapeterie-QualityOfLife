package fr.lapapeterie.vehicules.mts;

import com.google.gson.JsonParser;
import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.items.instances.ItemItem;
import minecrafttransportsimulator.jsondefs.JSONItem.ItemComponentType;
import mcinterface1201.BuilderItem;
import net.minecraft.world.item.ItemStack;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Style de compteur d'une voiture : celui de sa marque, ou celui qu'un joueur lui a posé avec la clé d'Immersive Vehicles. */
public final class CompteurChoix {
    /** Variable MTS sauvegardée avec le véhicule : numéro dans {@link #STYLES}. Ne jamais changer ce nom. */
    private static final String VAR = "compteur_style";
    /** Numéros sauvegardés : en ajouter à la fin, ne jamais les déplacer. 0 : le compteur d'origine. */
    public static final String[] STYLES = {"", "defaut", "audi", "mercedes", "bmw", "porsche", "tesla", "supersport", "ferrari", "lamborghini", "maserati", "mclaren"};
    public static final String[] NOMS = {"D'origine", "Standard", "Audi", "Mercedes", "BMW", "Porsche", "Tesla", "Supersport", "Ferrari", "Lamborghini", "Maserati", "McLaren"};
    /** Véhicule (pack:nom) → style de sa marque. */
    private static Map<String, String> marques;

    private CompteurChoix() {}

    /** Style de la marque ; « defaut » pour celles qui n'en ont pas. */
    public static String marque(EntityVehicleF_Physics v) {
        return marque(v.definition.packID + ":" + v.definition.systemName);
    }

    public static synchronized String marque(String type) {
        if (marques == null) {
            Map<String, String> m = new HashMap<>();
            try (var in = new InputStreamReader(CompteurChoix.class.getResourceAsStream("/assets/lapapeterie_vehicules/compteurs.json"), StandardCharsets.UTF_8)) {
                for (var e : JsonParser.parseReader(in).getAsJsonObject().entrySet()) for (var n : e.getValue().getAsJsonArray()) m.put(n.getAsString(), e.getKey());
            } catch (Exception e) {
                LaPapeterieVehicules.LOGGER.warn("Compteurs par marque illisibles : compteur par défaut partout", e);
            }
            marques = m;
        }
        return marques.getOrDefault(type, "defaut");
    }

    public static int numero(EntityVehicleF_Physics v) {
        int n = (int) Math.round(v.getOrCreateVariable(VAR).currentValue);
        return n > 0 && n < STYLES.length ? n : 0;
    }

    public static String style(EntityVehicleF_Physics v) {
        int n = numero(v);
        return n == 0 ? marque(v) : STYLES[n];
    }

    /** Côté serveur : change le style et l'envoie aux joueurs. */
    public static void pose(EntityVehicleF_Physics v, int n) {
        v.getOrCreateVariable(VAR).setTo(n, true);
    }

    /** Clé ou tournevis d'Immersive Vehicles : les outils qui règlent les instruments. */
    public static boolean outil(ItemStack s) {
        return s.getItem() instanceof BuilderItem b && b.getWrappedItem() instanceof ItemItem i && i.definition.item != null
                && (i.definition.item.type == ItemComponentType.WRENCH || i.definition.item.type == ItemComponentType.SCREWDRIVER);
    }
}

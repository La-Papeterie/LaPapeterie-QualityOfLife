package fr.lapapeterie.vehicules.client;

import com.mojang.blaze3d.platform.InputConstants;
import fr.lapapeterie.vehicules.bord.Trajet;
import fr.lapapeterie.vehicules.mts.SpeedControl;
import fr.lapapeterie.vehicules.network.BordPacket;
import fr.lapapeterie.vehicules.network.ModNetwork;
import fr.lapapeterie.vehicules.network.SpeedActionPacket;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Ordinateur de bord chez le joueur : dernier état reçu, touche (appui court : montrer ou cacher ; long : remise à zéro). */
public final class BordClient {
    public static final KeyMapping TOUCHE = new KeyMapping("key.lapapeterie_vehicules.bord", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, "key.categories.lapapeterie_vehicules");
    private static final int LONG = 25;

    private static BordPacket etat;
    private static long recu;
    private static boolean cache;
    private static int appui;

    private BordClient() {}

    public static void recoit(BordPacket p) {
        etat = p;
        recu = System.currentTimeMillis();
    }

    /** Lignes « libellé, valeur, unité » ; vide si rien n'arrive (pas à bord, ou serveur sans ordinateur de bord). */
    static List<List<String>> lignes() {
        BordPacket p = etat;
        if (p == null || System.currentTimeMillis() - recu > 2000) return List.of();
        return List.of(
                List.of("Instantanée", Trajet.nombre(p.instantanee()), Trajet.unite(p.electrique(), p.heure())),
                List.of("Moyenne", Trajet.nombre(p.moyenne()), Trajet.unite(p.electrique(), false)),
                List.of("Autonomie", Trajet.km(p.autonomie()), ""),
                List.of("Trajet", Trajet.distance(p.metres()), ""),
                List.of("Durée", Trajet.duree(p.secondes()), ""));
    }

    static boolean montre() {
        return !cache;
    }

    static void zero() {
        ModNetwork.sendToServer(new SpeedActionPacket(SpeedControl.ACT_TRIP_ZERO, 0));
    }

    static void tick() {
        boolean clic = false;
        while (TOUCHE.consumeClick()) clic = true;
        if (TOUCHE.isDown()) {
            if (++appui == LONG && Compteur.visible()) zero();
            return;
        }
        // un appui très bref peut commencer et finir entre deux ticks
        if ((appui > 0 ? appui < LONG : clic) && Compteur.visible()) cache = !cache;
        appui = 0;
    }

    static void oublie() {
        etat = null;
        appui = 0;
    }
}

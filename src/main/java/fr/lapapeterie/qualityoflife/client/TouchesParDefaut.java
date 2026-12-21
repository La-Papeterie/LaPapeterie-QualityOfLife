package fr.lapapeterie.qualityoflife.client;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * 2.0.1 : J et K servaient chacune à deux actions. Minecraft garde les touches dans options.txt : sans ceci,
 * les joueurs déjà installés resteraient sur les anciennes. Une seule fois, et seulement si la touche est restée
 * sur l'ancien réglage par défaut : une touche choisie par le joueur n'est jamais changée.
 */
public final class TouchesParDefaut implements ClientModInitializer {
    private static final Map<String, String> ANCIENNES = Map.of(
            "key.multimedia.skills", "key.keyboard.k",
            "key.persomanager.cap", "key.keyboard.j",
            "key.lapapeterie_vehicules.cruise", "key.keyboard.j",
            "key.lapapeterie_vehicules.limit", "key.keyboard.k",
            "key.lapapeterie_vehicules.speed_up", "key.keyboard.page.up",
            "key.lapapeterie_vehicules.speed_down", "key.keyboard.page.down");

    @Override
    public void onInitializeClient() {
        ClientLifecycleEvents.CLIENT_STARTED.register(TouchesParDefaut::migrer);
    }

    private static void migrer(Minecraft mc) {
        Path fait = FabricLoader.getInstance().getConfigDir().resolve("lapapeterie_qualityoflife_touches.txt");
        if (Files.exists(fait)) return;
        try {
            Files.writeString(fait, "Touches par défaut de la 2.0.1 appliquées. Ne pas supprimer ce fichier.\n");
        } catch (java.io.IOException e) {
            return; // sans ce repère, la conversion recommencerait à chaque lancement
        }
        boolean change = false;
        for (KeyMapping k : mc.options.keyMappings) {
            if (k.saveString().equals(ANCIENNES.get(k.getName()))) {
                k.setKey(k.getDefaultKey());
                change = true;
            }
        }
        if (change) {
            KeyMapping.resetMapping();
            mc.options.save();
        }
    }
}

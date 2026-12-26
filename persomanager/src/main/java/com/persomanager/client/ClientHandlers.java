package com.persomanager.client;

import com.persomanager.CharacterData;
import com.persomanager.CharacterStore;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

public final class ClientHandlers {
    private ClientHandlers() {}

    /** Premier personnage enregistré : la suite de l'arrivée se joue dès que le serveur l'a accepté. */
    private static boolean suite;
    /** Tics laissés au serveur pour répondre avant de rouvrir l'éditeur. */
    private static int attente;

    static void premierEnregistre() {
        suite = true;
        attente = 100;
    }

    /** Arrivée d'un joueur, dans l'ordre : son personnage, puis ce qu'un autre module y accroche (la cinématique). */
    static void tick(Minecraft mc) {
        if (mc.player == null) {
            suite = false;
            attente = 0;
            return;
        }
        if (attente > 0) attente--;
        CharacterData d = CharacterStore.getClient(mc.player.getUUID());
        if (d == null || mc.screen != null || mc.getOverlay() != null || !mc.player.isAlive()) return;
        if (!d.created) {
            // Un autre écran (mort, pack de ressources…) a pu remplacer l'éditeur : il revient
            if (attente == 0 && mc.player.tickCount >= 40) openEditor(d, true, false);
        } else if (suite) {
            suite = false;
            PersoClientApi.apresCreation.run();
        }
    }

    /** Le personnage existe et la suite est lancée : rien d'autre ne doit s'ouvrir avant. */
    static boolean arrive() {
        Minecraft mc = Minecraft.getInstance();
        CharacterData d = mc.player == null ? null : CharacterStore.getClient(mc.player.getUUID());
        return d != null && d.created && !suite;
    }

    public static void openEditor(CharacterData data, boolean firstTime, boolean sexAllowed) {
        Minecraft.getInstance().setScreen(new CharacterScreen(data, firstTime, sexAllowed));
    }

    public static void menu(net.minecraft.nbt.CompoundTag state) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof DressingScreen d) d.update(state);
        else if (state.getBoolean("open")) mc.setScreen(new DressingScreen(state));
    }

    public static void sync(UUID id, CharacterData data) {
        CharacterStore.putClient(id, data);
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Player p = mc.level.getPlayerByUUID(id);
        if (p != null) {
            p.refreshDimensions();
        }
    }
}

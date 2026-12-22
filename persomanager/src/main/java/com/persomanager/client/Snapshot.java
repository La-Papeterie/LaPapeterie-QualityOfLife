package com.persomanager.client;

import com.mojang.logging.LogUtils;
import com.persomanager.CharacterData;
import com.persomanager.CharacterStore;
import com.persomanager.clothing.Clothes;
import com.persomanager.clothing.ClothingSlot;
import fr.lapapeterie.qualityoflife.Musculature;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.item.ItemStack;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

/**
 * Dernière apparence connue du joueur sur un serveur, gardée sur son PC pour l'écran titre : un fichier par compte et
 * par adresse de serveur (config/persomanager_menu/). Le solo et le LAN n'écrivent rien.
 * Aucun état civil ni nom : seulement ce qui se voit.
 */
final class Snapshot {
    private Snapshot() {}

    /** Serveur dont le menu montre le personnage. */
    static final String MENU_SERVER = "minecolonies.boxtoplay.com";

    private static int ticks;
    private static boolean broken;
    private static CompoundTag seen, written;

    /** Une fois par seconde en jeu ; écrit quand l'apparence a changé puis n'a plus bougé entre deux contrôles. */
    static void tick(Minecraft mc) {
        if (broken) return;
        try {
            if (mc.player == null) { seen = written = null; ticks = 0; return; }
            if (++ticks % 20 != 0 || ticks < 100) return; // vêtements et muscles arrivent après la connexion
            ServerData server = mc.getCurrentServer();
            if (server == null || server.isLan() || mc.hasSingleplayerServer() || mc.screen instanceof CharacterScreen) return;
            CharacterData d = CharacterStore.getClient(mc.player.getUUID());
            if (d == null) return;
            Path file = file(mc, server.ip);
            if (!d.created) { Files.deleteIfExists(file); seen = written = null; return; } // personnage réinitialisé
            CompoundTag look = d.save();
            for (String k : new String[]{"firstName", "lastName", "birth", "place", "mailPass"}) look.remove(k);
            CompoundTag t = new CompoundTag();
            t.put("look", look);
            for (ClothingSlot s : ClothingSlot.values()) t.put(s.name(), Clothes.worn(mc.player, s).save(new CompoundTag()));
            Musculature.Zone[] zones = Musculature.Zone.values();
            for (Musculature.Zone z : zones) t.putFloat("muscle_" + z.name(), Musculature.client(mc.player.getUUID(), z));
            boolean stable = t.equals(seen);
            seen = t;
            if (!stable || t.equals(written)) return;
            Files.createDirectories(file.getParent());
            File tmp = file.resolveSibling(file.getFileName() + ".tmp").toFile();
            NbtIo.writeCompressed(t, tmp);
            Files.move(tmp.toPath(), file, StandardCopyOption.REPLACE_EXISTING);
            written = t;
        } catch (Throwable e) {
            broken = true;
            LogUtils.getLogger().warn("Personnage du menu non enregistré", e);
        }
    }

    /** Instantané du compte connecté au lanceur pour le serveur du menu, ou null. */
    static CompoundTag read(Minecraft mc) throws java.io.IOException {
        Path file = file(mc, MENU_SERVER);
        return Files.isRegularFile(file) ? NbtIo.readCompressed(file.toFile()) : null;
    }

    static ItemStack stack(CompoundTag t, ClothingSlot s) { return ItemStack.of(t.getCompound(s.name())); }

    private static Path file(Minecraft mc, String address) {
        String a = address.trim().toLowerCase(Locale.ROOT).replaceFirst(":\\d+$", "").replaceFirst("\\.$", "").replaceAll("[^a-z0-9.\\-]", "_");
        String account = mc.getUser().getUuid().replaceAll("[^A-Za-z0-9\\-]", "_");
        return FabricLoader.getInstance().getConfigDir().resolve("persomanager_menu").resolve(account + "_" + a + ".nbt");
    }
}

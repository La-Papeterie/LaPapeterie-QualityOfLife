package com.minephone.server;

import com.persomanager.CharacterStore;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.File;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Apparence PersoManager d'un joueur loin ou déconnecté (cartes, chat) : lue dans sa sauvegarde, sans son état civil. */
public final class ServerLooks {
    private ServerLooks() {}

    private static final java.util.Map<UUID, Long> LAST = new java.util.HashMap<>();

    public static void send(ServerPlayer to, UUID id) {
        long now = System.currentTimeMillis();
        if (now - LAST.getOrDefault(to.getUUID(), 0L) < 100) return; // le client redemande de lui-même
        LAST.put(to.getUUID(), now);
        MinecraftServer s = to.server;
        ServerPlayer on = s.getPlayerList().getPlayer(id);
        if (on != null) {
            reply(to, id, CharacterStore.get(on).save(), true);
            return;
        }
        File f = s.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id + ".dat").toFile();
        CompletableFuture.supplyAsync(() -> {
            try {
                return f.isFile() ? NbtIo.readCompressed(f).getCompound("ForgeData").getCompound("PlayerPersisted").getCompound("persomanager") : new CompoundTag();
            } catch (Exception e) {
                return new CompoundTag();
            }
        }, Util.ioPool()).thenAcceptAsync(look -> {
            if (!to.hasDisconnected()) reply(to, id, look, false);
        }, s);
    }

    private static void reply(ServerPlayer to, UUID id, CompoundTag look, boolean online) {
        for (String k : new String[]{"birth", "place", "mailPass"}) look.remove(k);
        if (!online) for (String k : new String[]{"firstName", "lastName"}) look.remove(k);
        CompoundTag t = new CompoundTag();
        t.putUUID("id", id);
        t.put("look", look);
        ServerPhone.send(to, "look", t);
    }
}

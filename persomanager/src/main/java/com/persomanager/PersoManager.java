package com.persomanager;

import dev.emi.trinkets.api.TrinketsApi;
import dev.onyxstudios.cca.api.v3.component.ComponentProvider;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashSet;
import java.util.Set;

public class PersoManager implements ModInitializer {
    public static final String MODID = "persomanager";

    /** Joueurs qui viennent de se connecter : les vêtements des autres leur sont renvoyés à la fin du tick. */
    private static final Set<ServerPlayer> JOINING = new HashSet<>();

    @Override
    public void onInitialize() {
        Network.register();
        com.persomanager.wardrobe.Furniture.BLOCKS.register();
        com.persomanager.wardrobe.Furniture.ITEMS.register();
        com.persomanager.clothing.Clothes.register();
        CommandRegistrationCallback.EVENT.register((d, ctx, env) -> PersoCommand.register(d));
        ServerPlayConnectionEvents.JOIN.register((h, sender, server) -> {
            ServerPlayer p = h.player;
            JOINING.add(p);
            ServerLogic.refresh(p);
            ServerLogic.checkRevoked(p);
            com.persomanager.wardrobe.Wardrobe.migrate(p);
            com.persomanager.wardrobe.Wardrobe.dress(p);
            if (!CharacterStore.get(p).created) ServerLogic.openEditor(p);
        });
        ServerPlayerEvents.COPY_FROM.register((old, p, alive) -> ((com.persomanager.PersistentData) p).persomanager$data()
                .put("PlayerPersisted", ((com.persomanager.PersistentData) old).persomanager$data().getCompound("PlayerPersisted")));
        ServerPlayerEvents.AFTER_RESPAWN.register((old, p, alive) -> ServerLogic.refresh(p));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) -> ServerLogic.refresh(p));
        EntityTrackingEvents.START_TRACKING.register((target, viewer) -> {
            if (target instanceof ServerPlayer t)
                Network.sendTo(viewer, new Network.SyncCharacter(t.getUUID(), CharacterStore.get(t)));
        });
        // Cardinal Components envoie les vêtements des joueurs proches avant que Trinkets n'ait envoyé la liste
        // des emplacements : le nouveau venu les ignore. À la fin du tick, la liste est partie, on les renvoie.
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer viewer : JOINING)
                for (ServerPlayer other : server.getPlayerList().getPlayers())
                    if (other != viewer && PlayerLookup.tracking(other).contains(viewer))
                        TrinketsApi.TRINKET_COMPONENT.syncWith(viewer, (ComponentProvider) other);
            JOINING.clear();
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> JOINING.remove(h.player));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> JOINING.clear());
        UseEntityCallback.EVENT.register(com.persomanager.clothing.ClothingEvents::onInteract);
    }
}

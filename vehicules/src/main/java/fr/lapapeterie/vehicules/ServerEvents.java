package fr.lapapeterie.vehicules;

import fr.lapapeterie.vehicules.command.FinesCommands;
import fr.lapapeterie.vehicules.command.ImmatCommands;
import fr.lapapeterie.vehicules.fabric.ServerStoppedEvent;
import fr.lapapeterie.vehicules.fabric.TickEvent;
import fr.lapapeterie.vehicules.fines.FineService;
import fr.lapapeterie.vehicules.fines.PhotoStore;
import fr.lapapeterie.vehicules.mts.VehicleTracker;
import fr.lapapeterie.vehicules.block.PompeBlockEntity;
import fr.lapapeterie.vehicules.block.PriceBoardBlockEntity;
import fr.lapapeterie.vehicules.item.StationLinkerItem;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/** Événements serveur (Fabric) : commandes, échéances des amendes, suivi des conducteurs, arrêt. */
public final class ServerEvents {
    private static int ticks;

    private ServerEvents() {}

    static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> {
            ImmatCommands.register(dispatcher);
            FinesCommands.register(dispatcher);
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            // Vérifie les échéances des amendes toutes les minutes.
            if (++ticks % 1200 == 0) {
                FineService.processDeadlines(server);
            }
            fr.lapapeterie.vehicules.chantier.Engins.tick(server);
            fr.lapapeterie.vehicules.pompiers.Pompiers.tick(server);
            VehicleTracker.onServerTick(new TickEvent.ServerTickEvent(TickEvent.Phase.END));
            fr.lapapeterie.vehicules.mts.SpeedControl.onServerTick(new TickEvent.ServerTickEvent(TickEvent.Phase.END));
            fr.lapapeterie.vehicules.bord.Bord.tick(server);
            fr.lapapeterie.vehicules.service.Cles.tick(server);
        });
        // Crochets Forge onLoad / onChunkUnloaded des block entities.
        ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((be, level) -> {
            if (be instanceof PompeBlockEntity pump) {
                pump.onLoad();
            } else if (be instanceof PriceBoardBlockEntity totem) {
                totem.onLoad();
            }
        });
        ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((be, level) -> {
            if (be instanceof PompeBlockEntity pump) {
                pump.onChunkUnloaded();
            } else if (be instanceof PriceBoardBlockEntity totem) {
                totem.onChunkUnloaded();
            }
        });
        // Crochet Forge onItemUseFirst (outil de liaison) : avant l'interaction avec le bloc.
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof StationLinkerItem linker && !player.isSpectator()) {
                return linker.onItemUseFirst(stack, new UseOnContext(player, hand, hit));
            }
            return InteractionResult.PASS;
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            fr.lapapeterie.vehicules.service.PumpService.ferme(server);
            fr.lapapeterie.vehicules.service.Cles.vide();
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            PhotoStore.clear();
            fr.lapapeterie.vehicules.chantier.Engins.arret();
            fr.lapapeterie.vehicules.pompiers.Pompiers.arret();
            fr.lapapeterie.vehicules.station.StationRegistry.clear();
            fr.lapapeterie.vehicules.station.StationNetworks.clear();
            fr.lapapeterie.vehicules.bord.Bord.vide();
            VehicleTracker.onServerStopped(new ServerStoppedEvent());
            fr.lapapeterie.vehicules.mts.SpeedControl.onServerStopped(new ServerStoppedEvent());
        });
    }
}

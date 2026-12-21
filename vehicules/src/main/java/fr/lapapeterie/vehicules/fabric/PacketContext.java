package fr.lapapeterie.vehicules.fabric;

import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/** Remplace {@code NetworkEvent.Context} de Forge pour les méthodes handle() des paquets partagés. */
public record PacketContext(@Nullable ServerPlayer sender) {
    @Nullable
    public ServerPlayer getSender() {
        return sender;
    }
}

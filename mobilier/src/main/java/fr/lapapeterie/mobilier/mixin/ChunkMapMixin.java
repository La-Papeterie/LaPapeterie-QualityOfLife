package fr.lapapeterie.mobilier.mixin;

import fr.lapapeterie.mobilier.Peinture;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import org.apache.commons.lang3.mutable.MutableObject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** La peinture d'un tronçon part juste après lui. */
@Mixin(ChunkMap.class)
public class ChunkMapMixin {
    @Inject(method = "playerLoadedChunk", at = @At("TAIL"))
    private void mobilier$peinture(ServerPlayer p, MutableObject<ClientboundLevelChunkWithLightPacket> cache, LevelChunk c, CallbackInfo ci) {
        Peinture.troncon(p, c.getPos());
    }
}

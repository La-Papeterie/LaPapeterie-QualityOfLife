package com.persomanager.mixin;

import com.persomanager.CharacterData;
import com.persomanager.CharacterStore;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Liste Tab : « Prénom Nom (pseudo) ». */
@Mixin(ServerPlayer.class)
public class ServerPlayerMixin {
    @Inject(method = "getTabListDisplayName", at = @At("RETURN"), cancellable = true)
    private void persomanager$tab(CallbackInfoReturnable<Component> cir) {
        ServerPlayer p = (ServerPlayer) (Object) this;
        CharacterData d = CharacterStore.get(p);
        if (d != null && !d.rpName().isEmpty())
            cir.setReturnValue(Component.literal(d.rpName() + " (" + p.getGameProfile().getName() + ")"));
    }
}

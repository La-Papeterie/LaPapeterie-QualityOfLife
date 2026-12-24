package com.minephone.mixin;

import com.mojang.brigadier.ParseResults;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pas de téléportation par commande pour un joueur inconscient, menotté ou en garde à vue. */
@Mixin(Commands.class)
public class CommandeRefuseeMixin {
    @Inject(method = "performCommand", at = @At("HEAD"), cancellable = true)
    private void multimedia$refuse(ParseResults<CommandSourceStack> r, String commande, CallbackInfoReturnable<Integer> cir) {
        if (r.getContext().getSource().getEntity() instanceof ServerPlayer p && com.minephone.justice.ServerJustice.commandeRefusee(p, commande)) cir.setReturnValue(0);
    }
}

package com.minephone.mixin;

import com.minephone.skills.client.TrinketHome;
import dev.emi.trinkets.SurvivalTrinketSlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Inventaire de survie : cases de Trinkets toujours visibles dans la carte « tenue » (deux noms : développement et jeu). */
@Mixin(value = SurvivalTrinketSlot.class, remap = false)
public class TrinketSlotMixin implements TrinketHome {
    @Unique private int multimedia$x, multimedia$y;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void multimedia$keep(CallbackInfo ci) {
        Slot s = (Slot) (Object) this;
        multimedia$x = s.x;
        multimedia$y = s.y;
    }

    @Override
    public void multimedia$home() {
        Slot s = (Slot) (Object) this;
        s.x = multimedia$x;
        s.y = multimedia$y;
    }

    @Inject(method = {"isActive", "method_7682"}, at = @At("HEAD"), cancellable = true)
    private void multimedia$shown(CallbackInfoReturnable<Boolean> cir) {
        if (Minecraft.getInstance().screen instanceof InventoryScreen) cir.setReturnValue(true);
    }
}

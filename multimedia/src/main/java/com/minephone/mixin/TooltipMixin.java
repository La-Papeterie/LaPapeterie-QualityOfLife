package com.minephone.mixin;

import com.minephone.skills.client.InventorySkin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Infobulles : fond nuit et filet doré, comme les menus. */
@Mixin(TooltipRenderUtil.class)
public class TooltipMixin {
    @Inject(method = "renderTooltipBackground", at = @At("HEAD"), cancellable = true)
    private static void multimedia$tooltip(GuiGraphics g, int x, int y, int w, int h, int z, CallbackInfo ci) {
        g.pose().pushPose();
        g.pose().translate(0, 0, z);
        InventorySkin.tooltip(g, x, y, w, h);
        g.pose().popPose();
        ci.cancel();
    }
}

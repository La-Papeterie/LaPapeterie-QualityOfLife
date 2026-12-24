package fr.lapapeterie.mobilier.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.lapapeterie.mobilier.client.ArrosoirVue;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pendant qu'il se remplit ou qu'il arrose, l'arrosoir n'est pas aussi dans la main (la sienne, ou celle d'un autre joueur). */
@Mixin(ItemInHandRenderer.class)
public class ArrosoirEnMainMixin {
    @Inject(method = "renderItem", at = @At("HEAD"), cancellable = true)
    private void mobilier$absent(LivingEntity e, ItemStack s, ItemDisplayContext c, boolean gauche, PoseStack p, MultiBufferSource b, int light, CallbackInfo ci) {
        if (ArrosoirVue.absent(e, s)) ci.cancel();
    }
}

package com.minephone.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.minephone.client.FaceTime;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** FaceTime avec le téléphone dans l'inventaire : les autres joueurs voient quand même un téléphone dans la main tendue. */
@Mixin(ItemInHandLayer.class)
public class ItemInHandLayerMixin {
    @WrapOperation(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"), require = 0)
    private ItemStack multimedia$phone(LivingEntity e, Operation<ItemStack> op) {
        return FaceTime.hand(e, op.call(e));
    }
}

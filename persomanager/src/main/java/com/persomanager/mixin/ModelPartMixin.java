package com.persomanager.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.persomanager.client.Morph;
import com.persomanager.client.MorphPart;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Map;

/** Forme du corps. Priorité basse = appliqué en premier : Sodium remplace aussi ce rendu et doit passer après nous. */
@Mixin(value = ModelPart.class, priority = 500)
public class ModelPartMixin implements MorphPart {
    @Shadow @Final private List<ModelPart.Cube> cubes;
    @Shadow @Final private Map<String, ModelPart> children;
    @Unique private int persomanager$zone;

    @Override public int persomanager$zone() { return persomanager$zone; }
    @Override public void persomanager$zone(int zone) { persomanager$zone = zone; }
    @Override public List<ModelPart.Cube> persomanager$cubes() { return cubes; }

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V", at = @At("HEAD"), cancellable = true)
    private void persomanager$shape(PoseStack ps, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a, CallbackInfo ci) {
        if (persomanager$zone != 0 && Morph.draw((ModelPart) (Object) this, persomanager$zone, cubes, children.values(), ps, vc, light, overlay, r, g, b, a)) ci.cancel();
    }
}

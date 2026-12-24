package fr.lapapeterie.mobilier.mixin;

import fr.lapapeterie.mobilier.client.AccueilVue;
import fr.lapapeterie.mobilier.client.AtelierVue;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** À l'établi, la caméra se penche sur le plateau ; dans la cinématique d'accueil, elle survole la ville. */
@Mixin(value = Camera.class, priority = 1600)
public abstract class AtelierCameraMixin {
    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "setup", at = @At("TAIL"))
    private void mobilier$atelier(BlockGetter level, Entity e, boolean detached, boolean mirrored, float pt, CallbackInfo ci) {
        double[] l = AtelierVue.camera(e, pt);
        if (l == null) l = AccueilVue.camera(e, pt);
        if (l == null) return;
        setRotation((float) l[3], (float) l[4]);
        setPosition(l[0], l[1], l[2]);
    }
}

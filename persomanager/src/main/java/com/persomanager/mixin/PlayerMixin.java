package com.persomanager.mixin;

import com.persomanager.PlayerSize;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hitbox à la taille du personnage pour TOUTES les vérifications de posture (vanilla les fait avec la
 * hitbox d'un joueur à 100 %), et plus jamais de passage automatique en position « crawl ».
 */
@Mixin(Player.class)
public abstract class PlayerMixin extends LivingEntity implements com.persomanager.PersistentData {
    @org.spongepowered.asm.mixin.Unique
    private net.minecraft.nbt.CompoundTag persomanager$forgeData = new net.minecraft.nbt.CompoundTag();

    @Override
    public net.minecraft.nbt.CompoundTag persomanager$data() { return persomanager$forgeData; }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void persomanager$save(net.minecraft.nbt.CompoundTag tag, CallbackInfo ci) { tag.put("ForgeData", persomanager$forgeData); }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void persomanager$load(net.minecraft.nbt.CompoundTag tag, CallbackInfo ci) { persomanager$forgeData = tag.getCompound("ForgeData"); }

    protected PlayerMixin(EntityType<? extends LivingEntity> type, Level level) {
        super(type, level);
    }

    @Inject(method = "getDimensions", at = @At("RETURN"), cancellable = true)
    private void persomanager$scaleDimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        cir.setReturnValue(PlayerSize.scale((Player) (Object) this, pose, cir.getReturnValue()));
    }

    @Inject(method = "updatePlayerPose", at = @At("TAIL"))
    private void persomanager$noAutoCrawl(CallbackInfo ci) {
        Player self = (Player) (Object) this;
        // SWIMMING sans nager = crawl forcé par un plafond bas : on reste debout ou accroupi
        if (getPose() == Pose.SWIMMING && !isSwimming() && !isSpectator() && !isPassenger()) {
            boolean sneaking = isShiftKeyDown() && !self.getAbilities().flying;
            setPose(!sneaking && canEnterPose(Pose.STANDING) ? Pose.STANDING : Pose.CROUCHING);
        }
    }

    /** Hauteur des yeux proportionnelle à la taille du personnage. */
    @Inject(method = "getStandingEyeHeight", at = @At("RETURN"), cancellable = true)
    private void persomanager(Pose pose, EntityDimensions size, CallbackInfoReturnable<Float> cir) {
        com.persomanager.CharacterData d = PlayerSize.data((Player) (Object) this);
        if (d == null || (d.height == 1f && d.width == 1f)) return;
        cir.setReturnValue(cir.getReturnValue() * PlayerSize.eyeScale(d, pose, size));
    }

    /** Nom RP (prénom nom) affiché au-dessus de la tête et dans le chat. */
    @org.spongepowered.asm.mixin.injection.ModifyArg(method = "getDisplayName", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/scores/PlayerTeam;formatNameForTeam(Lnet/minecraft/world/scores/Team;Lnet/minecraft/network/chat/Component;)Lnet/minecraft/network/chat/MutableComponent;"))
    private net.minecraft.network.chat.Component persomanager(net.minecraft.network.chat.Component name) {
        com.persomanager.CharacterData d = com.persomanager.CharacterStore.get((Player) (Object) this);
        return d != null && !d.rpName().isEmpty() ? net.minecraft.network.chat.Component.literal(d.rpName()) : name;
    }
}

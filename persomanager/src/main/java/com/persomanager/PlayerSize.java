package com.persomanager;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;

/** Hitbox des joueurs selon la taille et la carrure de leur personnage. */
public final class PlayerSize {
    /** Hauteur accroupie des petits personnages : passe sous un bloc. */
    public static final float SNEAK_HEIGHT = 0.95f;
    /** Hauteur d'un joueur accroupi à 100 % (vanilla). */
    private static final float VANILLA_CROUCH = 1.5f;

    private PlayerSize() {}

    /** Personnages de 85 % (≈1,53 m) ou moins : passent accroupis sous un bloc. */
    public static boolean canSneakUnder(CharacterData d) { return d.height <= 0.85f; }

    public static CharacterData data(Player p) {
        try {
            return CharacterStore.get(p);
        } catch (Exception ex) {
            return null; // joueur pas encore construit
        }
    }

    /** Dimensions vanilla d'une posture mises à l'échelle du personnage. */
    public static EntityDimensions scale(Player p, Pose pose, EntityDimensions vanilla) {
        CharacterData d = data(p);
        if (d == null || (d.height == 1f && d.width == 1f)) return vanilla;
        EntityDimensions dims = vanilla.scale(d.width, d.height);
        if (pose == Pose.CROUCHING && canSneakUnder(d) && dims.height > SNEAK_HEIGHT)
            dims = EntityDimensions.scalable(dims.width, SNEAK_HEIGHT);
        return dims;
    }

    /** Hauteur des yeux : celle de vanilla, à l'échelle de la hitbox. */
    public static float eyeScale(CharacterData d, Pose pose, EntityDimensions dims) {
        float s = d.height;
        float crouch = VANILLA_CROUCH * d.height;
        if (pose == Pose.CROUCHING && dims.height < crouch - 1.0E-4f) s *= dims.height / crouch;
        return s;
    }
}

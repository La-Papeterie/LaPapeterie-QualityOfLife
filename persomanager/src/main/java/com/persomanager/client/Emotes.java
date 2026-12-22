package com.persomanager.client;

import dev.kosmx.playerAnim.impl.IAnimatedPlayer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.LivingEntity;

/** Lien facultatif avec Emotecraft et playerAnimator. */
final class Emotes {
    private Emotes() {}

    private static final boolean ANIMATOR = FabricLoader.getInstance().isModLoaded("player-animator") || FabricLoader.getInstance().isModLoaded("playeranimator");

    /** Une emote est en cours : c'est elle qui anime tout le corps. */
    static boolean playing(LivingEntity e) { return ANIMATOR && Animator.active(e); }

    private static final String[] FILES = {"flex_double_biceps", "flex_biceps", "flex_profil", "flex_crabe", "flex_dos", "flex_concours"};
    private static int ticks;

    /** Ajoute nos poses à la liste d'Emotecraft, et les remet quand il recharge la sienne. */
    static void tick() {
        if (ANIMATOR && ticks++ % 100 == 40 && FabricLoader.getInstance().isModLoaded("emotecraft")) Craft.add();
    }

    private static final class Craft {
        private static java.util.List<dev.kosmx.playerAnim.core.data.KeyframeAnimation> list;

        static void add() {
            try {
                if (list == null) {
                    list = new java.util.ArrayList<>();
                    for (String f : FILES)
                        try (var in = Emotes.class.getResourceAsStream("/assets/persomanager/emotes/" + f + ".json")) {
                            list.addAll(io.github.kosmx.emotes.server.serializer.UniversalEmoteSerializer.readData(in, f + ".json"));
                        }
                }
                for (var e : list)
                    if (!io.github.kosmx.emotes.main.EmoteHolder.list.containsKey(e.getUuid())) io.github.kosmx.emotes.main.EmoteHolder.addEmoteToList(e);
            } catch (Throwable t) {
                ticks = Integer.MIN_VALUE; // version d'Emotecraft différente : on n'insiste pas
                com.mojang.logging.LogUtils.getLogger().warn("PersoManager : poses de musculation non ajoutées à Emotecraft ({})", t.toString());
            }
        }
    }

    /** À part : cette classe n'est chargée que si playerAnimator est là. */
    private static final class Animator {
        static boolean active(LivingEntity e) { return e instanceof IAnimatedPlayer p && p.playerAnimator_getAnimation().isActive(); }
    }
}

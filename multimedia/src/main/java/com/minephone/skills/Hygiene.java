package com.minephone.skills;

import com.cinematv.entity.SeatEntity;
import fr.lapapeterie.mobilier.MeubleBlock;
import fr.lapapeterie.mobilier.Mobilier;
import fr.lapapeterie.mobilier.PartieBlock;
import fr.lapapeterie.temps.WorldCalendar;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** Hygiène d'un joueur : baisse avec le temps de jeu, remonte sous une douche ou dans une baignoire. Règles dans {@link Proprete}. */
public final class Hygiene {
    /** Jours de jeu sans se laver (SkillData). Absent : propre. */
    static final String JOURS = "crasse";
    private static final Map<UUID, Proprete> DERNIER = new HashMap<>();

    private Hygiene() {}

    static void register() {
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> DERNIER.remove(h.player.getUUID()));
    }

    private static CompoundTag de(ServerPlayer p) {
        return SkillData.get(p.server).of(p.getUUID());
    }

    public static float valeur(ServerPlayer p) {
        return Proprete.hygiene(de(p).getFloat(JOURS));
    }

    public static Proprete etat(ServerPlayer p) {
        return Proprete.de(valeur(p));
    }

    /** Une seconde d'eau sur le corps. */
    public static void lave(ServerPlayer p) {
        CompoundTag d = de(p);
        float j = d.getFloat(JOURS);
        if (j < .01f) { // déjà propre : pas de message à chaque seconde de douche
            d.putFloat(JOURS, 0);
            return;
        }
        j = Math.max(0, j - Proprete.MAX / Proprete.LAVAGE);
        d.putFloat(JOURS, j);
        dit(p, j == 0 ? "Te voilà tout propre !" : "Tu te laves…", Proprete.PROPRE);
    }

    private static void dit(ServerPlayer p, String s, Proprete e) {
        p.displayClientMessage(Component.literal(s).withStyle(x -> x.withColor(e.couleur & 0xFFFFFF)), true);
    }

    /** Une fois par seconde, en survie. */
    static void tick(ServerPlayer p, long t) {
        CompoundTag d = de(p);
        if (bain(p) || Mobilier.FLOWCRAFT && fr.lapapeterie.mobilier.compat.Douche.sous(p)) lave(p);
        else if (!WorldCalendar.cfg.paused) d.putFloat(JOURS, Math.min(Proprete.MAX, d.getFloat(JOURS) + (float) (1 / (WorldCalendar.cfg.dayLengthMinutes * 60))));
        Proprete e = etat(p), avant = DERNIER.put(p.getUUID(), e);
        if (avant != null && e.compareTo(avant) > 0) dit(p, "Hygiène : " + e.nom + ". " + e.conseil, e);
        if (!e.sale()) return;
        Mental.change(p, -.03f);
        if (e != Proprete.CRASSEUX) return;
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false));
        if (t % 600 == 0 && p.getHealth() > 6) p.hurt(p.damageSources().magic(), 1); // malade, jamais au point d'en mourir
    }

    /** Allongé dans une de nos baignoires, raccordée à l'eau. */
    private static boolean bain(ServerPlayer p) {
        if (!(p.getVehicle() instanceof SeatEntity s) || s.style() != SeatEntity.BATH) return false;
        BlockPos at = s.blockPosition(), m = p.level().getBlockState(at).getBlock() instanceof PartieBlock ? PartieBlock.maitre(p.level(), at) : at;
        if (m == null) return false;
        var st = p.level().getBlockState(m);
        return !(st.getBlock() instanceof MeubleBlock b) || !fr.lapapeterie.mobilier.compat.EauBlock.ARRIVEE.equals(b.manque(p.level(), m, st));
    }
}

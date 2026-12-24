package com.minephone.skills;

import com.cinematv.cinema.CinemaServer;
import com.cinematv.entity.SeatEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;

/**
 * État psychologique : le moral (0 à 100) suit les endroits où l'on vit ; la violence et les délits (0 à 100) suivent ce que l'on fait,
 * retombent lentement, et l'emportent sur le moral dans l'état affiché.
 */
public final class Mental {
    public static final float DEPART = 60;

    /** État affiché : nom, couleur, explication. */
    public enum Etat {
        PSYCHOPATHE("Psychopathe", 0xFFD2362B, "Trop de sang. Reste loin des ennuis pour redescendre."),
        CRIMINEL("Criminel", 0xFFB4472E, "Vols à répétition. Tiens-toi tranquille un moment."),
        VIOLENT("Violent", 0xFFE06A3A, "Tu frappes trop souvent."),
        VOYOU("Voyou", 0xFFC98A3A, "Un vol, ça se remarque."),
        EPANOUI("Épanoui", 0xFF5CCB7A, "Tout va bien. Tu récupères plus vite."),
        SEREIN("Serein", 0xFF8BCF7E, "Belle vie : soleil, amis, sorties."),
        NEUTRE("Stable", 0xFF9DB7D6, "Sors, vois du monde, va au cinéma ou à la plage."),
        STRESSE("Stressé", 0xFFE8C25A, "Trop de temps dans le noir. Prends l'air."),
        DEPRIME("Déprimé", 0xFF8E86C9, "Tu travailles moins vite. Dors, sors, repose-toi."),
        BOUT("À bout", 0xFF7466A8, "Quitte les grottes et va te reposer.");

        public final String nom, conseil;
        public final int couleur;

        Etat(String nom, int couleur, String conseil) {
            this.nom = nom;
            this.couleur = couleur;
            this.conseil = conseil;
        }
    }

    public static Etat etat(float moral, float violence, float delits) {
        if (violence >= 60) return Etat.PSYCHOPATHE;
        if (delits >= 40) return Etat.CRIMINEL;
        if (violence >= 25) return Etat.VIOLENT;
        if (delits >= 12) return Etat.VOYOU;
        return moral >= 85 ? Etat.EPANOUI : moral >= 65 ? Etat.SEREIN : moral >= 45 ? Etat.NEUTRE : moral >= 25 ? Etat.STRESSE : moral >= 10 ? Etat.DEPRIME : Etat.BOUT;
    }

    private static final Map<UUID, Etat> DERNIER = new HashMap<>();
    private static final Map<UUID, Integer> COUCHE = new HashMap<>();
    private static final Map<UUID, Long> COUP = new HashMap<>();

    private Mental() {}

    static void register() {
        AttackEntityCallback.EVENT.register((p, l, hand, e, hit) -> {
            if (!(p instanceof ServerPlayer s) || s.isCreative() || s.isSpectator()) return InteractionResult.PASS;
            long t = l.getGameTime();
            float v = e instanceof Player ? 1.2f : e instanceof AbstractVillager || e instanceof TamableAnimal a && a.isTame() ? 1 : 0;
            if (v > 0 && t - COUP.getOrDefault(s.getUUID(), -100L) >= 8) {
                COUP.put(s.getUUID(), t);
                ajoute(s, "violence", v);
            }
            return InteractionResult.PASS;
        });
        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((l, tueur, mort) -> {
            if (!(tueur instanceof ServerPlayer s) || s == mort || s.isCreative()) return;
            float v = gravite(mort);
            if (v == 0) return;
            ajoute(s, "violence", v);
            change(s, -v / 2);
        });
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
            DERNIER.remove(h.player.getUUID());
            COUCHE.remove(h.player.getUUID());
            COUP.remove(h.player.getUUID());
        });
    }

    /** Se défendre contre un monstre ne compte pas ; l'élevage compte à peine. */
    private static float gravite(Entity e) {
        if (e instanceof Player) return 18;
        if (e instanceof AbstractVillager) return 12;
        if (e instanceof TamableAnimal a && a.isTame()) return 10;
        return e instanceof Enemy ? 0 : e instanceof Animal ? 0.5f : 0;
    }

    private static CompoundTag de(ServerPlayer p) {
        CompoundTag d = SkillData.get(p.server).of(p.getUUID());
        if (!d.contains("moral")) d.putFloat("moral", DEPART);
        return d;
    }

    private static void ajoute(ServerPlayer p, String k, float v) {
        CompoundTag d = de(p);
        d.putFloat(k, Math.max(0, Math.min(100, d.getFloat(k) + v)));
    }

    /** Moral en plus ou en moins. */
    public static void change(ServerPlayer p, float v) {
        ajoute(p, "moral", v);
    }

    /** Vol constaté (portique d'un magasin). */
    public static void vol(ServerPlayer p) {
        ajoute(p, "delits", 9);
        change(p, -2);
    }

    /** Une fois par seconde, en survie. */
    static void tick(ServerPlayer p, long t) {
        CompoundTag d = de(p);
        Level l = p.level();
        BlockPos b = BlockPos.containing(p.getEyePosition());
        int ciel = l.getBrightness(LightLayer.SKY, b);
        boolean dehors = l.canSeeSky(b), jour = l.isDay();
        float v = 0;
        if (l.dimension() == Level.NETHER) v -= .05f;
        else if (dehors) v += jour ? .035f : .01f;
        else if (ciel == 0 && b.getY() < l.getSeaLevel() - 6) v -= .03f; // grotte
        if (l.getMaxLocalRawBrightness(b) < 5 && !p.isSleeping()) v -= .03f;
        if (dehors) {
            var bio = l.getBiome(b);
            if (bio.is(BiomeTags.IS_BEACH)) v += .06f;
            else if (bio.is(BiomeTags.IS_FOREST) || bio.is(BiomeTags.IS_MOUNTAIN)) v += .01f;
            if (l.isRainingAt(b)) v -= .025f;
        }
        if (CinemaServer.roomAt(l, b, false) != null) v += .09f;
        if (p.serverLevel().players().stream().anyMatch(o -> o != p && !o.isSpectator() && o.distanceToSqr(p) < 100)) v += .02f;
        if (p.getFoodData().getFoodLevel() < 6 || d.getFloat("thirst") < 20) v -= .04f;
        if (p.getHealth() < p.getMaxHealth() * .3f) v -= .04f;
        if (p.isSleeping()) v += .3f;
        boolean couche = p.getVehicle() instanceof SeatEntity s && (s.lying() && s.style() != SeatEntity.INCONSCIENT || s.style() == SeatEntity.BATH);
        if (couche) {
            v += .12f;
            int n = COUCHE.merge(p.getUUID(), 1, Integer::sum);
            if (n % 10 == 0) p.heal(1);
            if (n == 60) p.displayClientMessage(Component.literal("Bonne sieste : tu te sens reposé"), true);
        } else {
            COUCHE.remove(p.getUUID());
            if (p.getVehicle() instanceof SeatEntity) v += .02f;
        }
        d.putFloat("moral", Math.max(0, Math.min(100, d.getFloat("moral") + v)));
        // violence et délits s'oublient : 100 points en 1 h 20 environ
        d.putFloat("violence", Math.max(0, d.getFloat("violence") - .02f));
        d.putFloat("delits", Math.max(0, d.getFloat("delits") - .02f));
        Etat e = etat(d.getFloat("moral"), d.getFloat("violence"), d.getFloat("delits")), avant = DERNIER.put(p.getUUID(), e);
        if (avant != null && avant != e) p.displayClientMessage(Component.literal("État psychologique : " + e.nom).withStyle(x -> x.withColor(e.couleur & 0xFFFFFF)), true);
        effets(p, e, t);
    }

    private static void effets(ServerPlayer p, Etat e, long t) {
        switch (e) {
            case EPANOUI -> {
                if (t % 200 == 0 && p.getFoodData().getFoodLevel() > 6) p.heal(1);
            }
            case DEPRIME -> p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 60, 0, true, false));
            case BOUT -> {
                p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 60, 0, true, false));
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, true, false));
                if (t % 600 == 0) p.playNotifySound(SoundEvents.AMBIENT_CAVE.value(), SoundSource.AMBIENT, .7f, .8f);
            }
            case PSYCHOPATHE -> { // les villageois s'enfuient, le cœur bat
                if (t % 40 == 0) p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.AMBIENT, .5f, 1);
                for (var a : p.level().getEntitiesOfClass(AbstractVillager.class, p.getBoundingBox().inflate(8))) {
                    var fuite = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(a, 12, 5, p.position());
                    if (fuite != null) a.getNavigation().moveTo(fuite.x, fuite.y, fuite.z, .8);
                }
            }
            default -> {}
        }
    }

    static void ecrit(ServerPlayer p, CompoundTag t) {
        CompoundTag d = de(p);
        for (String k : new String[]{"moral", "violence", "delits"}) t.putFloat(k, d.getFloat(k));
    }
}

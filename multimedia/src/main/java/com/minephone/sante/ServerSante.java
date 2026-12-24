package com.minephone.sante;

import com.cinematv.entity.SeatEntity;
import com.minephone.compat.Names;
import com.minephone.network.Net;
import com.minephone.sante.Blessure.Cause;
import com.minephone.server.ServerUrgences;
import com.minephone.skills.ServerSkills;
import com.minephone.skills.Hygiene;
import com.minephone.skills.SkillData;
import fr.lapapeterie.mobilier.MeubleBlock;
import fr.lapapeterie.mobilier.PartieBlock;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Santé : un coup mortel rend inconscient au lieu de tuer, un coup violent blesse. On ranime au défibrillateur ou sur un lit
 * d'hôpital, on soigne avec le bon objet. L'état est gardé dans SkillData (« sante ») : se déconnecter n'y change rien.
 */
public final class ServerSante {
    /** Ticks : inconscience au plus, attente avant de pouvoir abandonner, temps rendu par un massage, réveil sur un lit d'hôpital. */
    private static final int KO = 6000, ABANDON = 600, MASSAGE = 1200, LIT = 400;
    private static final double PORTEE = 5;

    /** Geste en cours : {@code quoi} est une blessure, « massage » ou « choc ». */
    private static final class Acte {
        final UUID patient;
        final String quoi, label;
        final int duree;
        int reste;

        Acte(UUID patient, String quoi, String label, int duree) {
            this.patient = patient;
            this.quoi = quoi;
            this.label = label;
            this.duree = this.reste = duree;
        }
    }

    private static final Map<UUID, Acte> ACTES = new HashMap<>();
    private static final Map<UUID, Float> VIE = new HashMap<>(), FEU = new HashMap<>();
    private static final Map<UUID, DamageSource> COUPS = new HashMap<>();
    private static final Map<UUID, Integer> AU_LIT = new HashMap<>();
    private static final Set<UUID> ENVOYES = new HashSet<>();

    private ServerSante() {}

    public static void vide() {
        ACTES.clear();
        VIE.clear();
        FEU.clear();
        COUPS.clear();
        AU_LIT.clear();
        ENVOYES.clear();
    }

    // ------------------------------------------------ état

    private static CompoundTag etat(ServerPlayer p) {
        CompoundTag d = SkillData.get(p.server).of(p.getUUID());
        if (!d.contains("sante")) d.put("sante", new CompoundTag());
        return d.getCompound("sante");
    }

    private static CompoundTag blessures(ServerPlayer p) {
        CompoundTag e = etat(p);
        if (!e.contains("b")) e.put("b", new CompoundTag());
        return e.getCompound("b");
    }

    public static boolean inconscient(ServerPlayer p) {
        return etat(p).getInt("ko") > 0;
    }

    private static void dit(ServerPlayer p, String s) {
        p.displayClientMessage(Component.literal(s), true);
    }

    private static void son(ServerPlayer p, SoundEvent s, float v, float ton) {
        p.level().playSound(null, p.blockPosition(), s, SoundSource.PLAYERS, v, ton);
    }

    public static void register() {
        ServerLivingEntityEvents.ALLOW_DEATH.register((e, src, montant) -> {
            if (!(e instanceof ServerPlayer p) || p.isCreative() || p.isSpectator() || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                    || p.getMainHandItem().is(Items.TOTEM_OF_UNDYING) || p.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) return true;
            p.setHealth(1);
            if (!inconscient(p)) tombe(p, src);
            return false;
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, montant) ->
                !(e instanceof ServerPlayer p) || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !inconscient(p));
        ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
            if (e instanceof ServerPlayer p) fini(p, "Le blessé est décédé");
        });
        UseBlockCallback.EVENT.register((p, l, h, hit) -> refuse(p));
        UseEntityCallback.EVENT.register((p, l, h, e, hit) -> refuse(p));
        AttackBlockCallback.EVENT.register((p, l, h, b, d) -> refuse(p));
        AttackEntityCallback.EVENT.register((p, l, h, e, hit) -> refuse(p));
        UseItemCallback.EVENT.register((p, l, h) -> new InteractionResultHolder<>(refuse(p), p.getItemInHand(h)));
        // La posture s'arrête avant la sauvegarde : elle garderait sinon une place sous le sol
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
            ServerPlayer p = h.player;
            depose(p);
            if (p.getVehicle() instanceof SeatEntity v && v.style() == SeatEntity.INCONSCIENT) p.stopRiding();
            ACTES.remove(p.getUUID());
            VIE.remove(p.getUUID());
            FEU.remove(p.getUUID());
            ENVOYES.remove(p.getUUID());
        });
    }

    private static InteractionResult refuse(net.minecraft.world.entity.player.Player p) {
        return p instanceof ServerPlayer s && inconscient(s) ? InteractionResult.FAIL : InteractionResult.PASS;
    }

    // ------------------------------------------------ tomber, se réveiller, mourir

    private static void tombe(ServerPlayer p, DamageSource src) {
        note(p, src, VIE.getOrDefault(p.getUUID(), p.getMaxHealth()));
        etat(p).putInt("ko", KO);
        etat(p).putInt("depuis", 0);
        COUPS.put(p.getUUID(), src);
        ACTES.remove(p.getUUID());
        depose(p);
        ServerSkills.stopGym(p, false);
        p.closeContainer();
        p.stopUsingItem();
        p.server.execute(() -> { // pas pendant le coup lui-même : un véhicule peut être en train de le donner
            if (!inconscient(p)) return;
            if (p.isSleeping()) p.stopSleeping();
            MtsBridge.descend(p);
            envoie(p);
        });
        for (ServerPlayer o : p.server.getPlayerList().getPlayers())
            if (o != p && o.level() == p.level() && o.distanceToSqr(p) < 32 * 32) dit(o, Names.of(p) + " est inconscient !");
    }

    private static void reveille(ServerPlayer p, float vie, String texte) {
        fini(p, "Le blessé est réveillé");
        p.setHealth(Math.max(p.getHealth(), Math.min(vie, p.getMaxHealth())));
        // sans cela, la faim, la soif ou le feu le referaient tomber aussitôt
        p.getFoodData().setFoodLevel(Math.max(6, p.getFoodData().getFoodLevel()));
        CompoundTag d = SkillData.get(p.server).of(p.getUUID());
        d.putFloat("thirst", Math.max(30, d.getFloat("thirst")));
        p.setAirSupply(p.getMaxAirSupply());
        p.clearFire();
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 4, true, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0, true, false, false));
        VIE.put(p.getUUID(), p.getHealth());
        dit(p, texte);
    }

    /** Fin de l'inconscience, réveil ou décès ; un mort perd aussi ses blessures. */
    private static void fini(ServerPlayer p, String pourLesSecours) {
        CompoundTag e = etat(p);
        boolean ko = e.getInt("ko") > 0;
        e.remove("ko");
        e.remove("depuis");
        if (!p.isAlive()) e.remove("b");
        FEU.remove(p.getUUID());
        COUPS.remove(p.getUUID());
        AU_LIT.remove(p.getUUID());
        if (!ko) return;
        if (p.getVehicle() instanceof SeatEntity s && s.style() == SeatEntity.INCONSCIENT) p.stopRiding();
        ServerUrgences.clot(p, pourLesSecours);
        envoie(p);
    }

    private static void meurt(ServerPlayer p) {
        DamageSource src = COUPS.getOrDefault(p.getUUID(), p.damageSources().generic());
        if (p.getVehicle() instanceof SeatEntity s && s.style() == SeatEntity.INCONSCIENT) p.stopRiding(); // couché, il est sous le sol : ses affaires y tomberaient
        p.setHealth(0);
        p.die(src);
    }

    /** Commande d'administrateur : tout guérir. */
    public static void soigne(ServerPlayer p) {
        etat(p).remove("b");
        if (inconscient(p)) reveille(p, p.getMaxHealth(), "Tu es guéri");
        p.setHealth(p.getMaxHealth());
        envoie(p);
    }

    // ------------------------------------------------ boucle

    public static void tick(MinecraftServer s) {
        int t = s.getTickCount();
        for (ServerPlayer p : java.util.List.copyOf(s.getPlayerList().getPlayers())) {
            if (!p.isAlive()) continue;
            UUID id = p.getUUID();
            boolean ko = inconscient(p);
            if (ko && (p.isCreative() || p.isSpectator())) {
                reveille(p, p.getMaxHealth(), "");
                ko = false;
            }
            if (!ko) blesse(p);
            acte(p);
            ko = inconscient(p);
            if (ko) {
                CompoundTag e = etat(p);
                if (!p.isPassenger()) SeatEntity.tombe(p);
                e.putInt("depuis", e.getInt("depuis") + 1); // compte aussi pendant un massage : on peut toujours abandonner
                p.setHealth(1);
                p.setAirSupply(p.getMaxAirSupply());
                boolean masse = ACTES.values().stream().anyMatch(a -> a.patient.equals(id) && a.quoi.equals("massage"));
                if (!masse) e.putInt("ko", e.getInt("ko") - 1);
                if (e.getInt("ko") <= 0) {
                    e.putInt("ko", 1);
                    meurt(p);
                    continue;
                }
                if (p.getVehicle() instanceof SeatEntity v && v.porteur() instanceof ServerPlayer o) {
                    if (!o.isAlive() || o.isPassenger() || inconscient(o) || o.level() != p.level()) v.porteur(null);
                    else if (t % 20 == 0) o.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 0, true, false, false));
                }
            }
            if (t % 20 == 0) seconde(p, t / 20);
        }
    }

    /** Compare la vie d'un tick à l'autre : la perte réelle, armure comprise. */
    private static void blesse(ServerPlayer p) {
        UUID id = p.getUUID();
        float vie = p.getHealth(), perte = VIE.getOrDefault(id, vie) - vie;
        VIE.put(id, vie);
        DamageSource src = perte > 0 && !p.isCreative() ? p.getLastDamageSource() : null;
        if (src != null) note(p, src, perte);
    }

    private static void note(ServerPlayer p, DamageSource src, float perte) {
        UUID id = p.getUUID();
        Cause c = cause(src);
        if (c == Cause.FEU) perte = FEU.merge(id, perte, Float::sum);
        for (Blessure b : Blessure.de(c, perte)) {
            if (!blessures(p).contains(b.name())) dit(p, b.nom + " ! Il te faut : " + Sante.objet(b).getDescription().getString().toLowerCase(java.util.Locale.ROOT));
            blessures(p).putInt(b.name(), b.duree);
            if (c == Cause.FEU) FEU.remove(id);
        }
    }

    private static Cause cause(DamageSource s) {
        if (s.is(DamageTypeTags.IS_FIRE)) return Cause.FEU;
        if (s.is(DamageTypeTags.IS_FALL)) return Cause.CHUTE;
        // Immersive Vehicles : accidents et balles arrivent en « generic »
        if (s.is(DamageTypeTags.IS_EXPLOSION) || s.is(DamageTypes.GENERIC) || s.is(DamageTypes.FLY_INTO_WALL) || s.is(DamageTypeTags.DAMAGES_HELMET)) return Cause.CHOC;
        if (s.is(DamageTypeTags.IS_PROJECTILE) || s.is(DamageTypes.PLAYER_ATTACK) || s.is(DamageTypes.MOB_ATTACK) || s.is(DamageTypes.MOB_ATTACK_NO_AGGRO)
                || s.is(DamageTypes.STALAGMITE)) return Cause.ARME;
        return Cause.AUTRE;
    }

    private static void seconde(ServerPlayer p, int t) {
        UUID id = p.getUUID();
        CompoundTag b = blessures(p);
        FEU.computeIfPresent(id, (k, v) -> v > .3f ? v - .3f : null);
        boolean ko = inconscient(p), lit = surLit(p);
        if (!ko) {
            if (b.contains("FRACTURE")) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, true, false, false));
            if (b.contains("BRULURE")) p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0, true, false, false));
            if (b.contains("SAIGNEMENT") && !lit) {
                p.serverLevel().sendParticles(new DustParticleOptions(new org.joml.Vector3f(.5f, .02f, .02f), 1), p.getX(), p.getY() + .9, p.getZ(), 3, .15, .2, .15, 0);
                if (t % 10 == 0 && !p.isCreative()) p.hurt(p.damageSources().magic(), 1);
            }
        }
        for (Blessure x : Blessure.values()) {
            if (!b.contains(x.name())) continue;
            int r = b.getInt(x.name()) - (t % 2 == 0 && Hygiene.etat(p).sale() ? 0 : 1); // plaie sale : deux fois plus longue
            if (r > 0) b.putInt(x.name(), r);
            else b.remove(x.name());
        }
        // Lit d'hôpital : réveille sans personnel, puis soigne une blessure toutes les 15 secondes
        if (lit) {
            int n = AU_LIT.merge(id, 1, Integer::sum);
            if (ko && n >= LIT / 20) {
                etat(p).remove("b");
                reveille(p, 10, "Tu te réveilles à l'hôpital");
            } else if (!ko) {
                if (n % 2 == 0) p.heal(1);
                if (n % 15 == 0 && !b.isEmpty()) b.remove(b.getAllKeys().iterator().next());
            }
        } else AU_LIT.remove(id);
        envoie(p);
    }

    private static boolean surLit(ServerPlayer p) {
        if (p.isSleeping()) return p.getSleepingPos().map(x -> hopital(p, x)).orElse(false);
        return p.getVehicle() instanceof SeatEntity s && s.lying() && s.porteur() == null && hopital(p, s.blockPosition());
    }

    private static boolean hopital(ServerPlayer p, BlockPos at) {
        BlockPos m = p.level().getBlockState(at).getBlock() instanceof PartieBlock ? PartieBlock.maitre(p.level(), at) : at;
        return m != null && p.level().getBlockState(m).getBlock() instanceof MeubleBlock b && b.def.soin;
    }

    // ------------------------------------------------ gestes

    /** Pompiers et SAMU savent ranimer ; s'il n'y en a aucun en service, tout le monde peut. */
    private static boolean peutRanimer(ServerPlayer p) {
        Set<String> s = ServerUrgences.services(p);
        return s.contains("15") || s.contains("18") || !ServerUrgences.enService(p.server, "15") && !ServerUrgences.enService(p.server, "18");
    }

    private static boolean pres(ServerPlayer a, ServerPlayer b) {
        return a == b || a.level() == b.level() && a.distanceToSqr(b) <= PORTEE * PORTEE;
    }

    public static void commence(ServerPlayer p, ServerPlayer o, String quoi) {
        if (inconscient(p) || !p.isAlive() || p.isSpectator() || !pres(p, o) || ACTES.containsKey(p.getUUID())) return;
        boolean ko = inconscient(o), soignant = ServerUrgences.services(p).contains("15");
        Acte a;
        if (quoi.equals("massage")) {
            if (!ko) return;
            a = new Acte(o.getUUID(), quoi, "Massage cardiaque", 200);
        } else if (quoi.equals("choc")) {
            if (!ko) return;
            if (cherche(p, Sante.DEFIBRILLATEUR.get()).isEmpty()) {
                dit(p, "Il te faut un défibrillateur");
                return;
            }
            if (!peutRanimer(p)) {
                dit(p, "Des secours sont en service : appelle le 15, et masse en attendant");
                return;
            }
            a = new Acte(o.getUUID(), quoi, "Défibrillateur", soignant ? 60 : 120);
            son(p, SoundEvents.BEACON_POWER_SELECT, .6f, 1.7f);
        } else {
            Blessure b;
            try {
                b = Blessure.valueOf(quoi);
            } catch (IllegalArgumentException x) {
                return;
            }
            if (!blessures(o).contains(b.name())) {
                dit(p, p == o ? "Tu n'as pas de " + b.nom.toLowerCase(java.util.Locale.ROOT) : "Rien à soigner");
                return;
            }
            if (cherche(p, Sante.objet(b)).isEmpty()) {
                dit(p, "Il te faut : " + Sante.objet(b).getDescription().getString().toLowerCase(java.util.Locale.ROOT));
                return;
            }
            a = new Acte(o.getUUID(), quoi, Sante.objet(b).getDescription().getString(), soignant ? 30 : 60);
        }
        ACTES.put(p.getUUID(), a);
        envoieActe(p, a);
    }

    private static ItemStack cherche(ServerPlayer p, net.minecraft.world.item.Item i) {
        for (int k = 0; k < p.getInventory().getContainerSize(); k++) if (p.getInventory().getItem(k).is(i)) return p.getInventory().getItem(k);
        return ItemStack.EMPTY;
    }

    private static void arrete(ServerPlayer p) {
        if (ACTES.remove(p.getUUID()) != null) envoieActe(p, null);
    }

    private static void acte(ServerPlayer p) {
        Acte a = ACTES.get(p.getUUID());
        if (a == null) return;
        ServerPlayer o = p.server.getPlayerList().getPlayer(a.patient);
        boolean ranime = a.quoi.equals("massage") || a.quoi.equals("choc");
        if (o == null || !o.isAlive() || !pres(p, o) || inconscient(p) || ranime && !inconscient(o)) {
            arrete(p);
            return;
        }
        a.reste--;
        if (a.quoi.equals("massage") && a.reste % 11 == 0) { // environ 110 pressions par minute
            p.swing(InteractionHand.MAIN_HAND, true);
            son(o, SoundEvents.WOOL_HIT, .5f, .7f);
        } else if (!ranime && a.reste % 12 == 0) {
            p.swing(InteractionHand.MAIN_HAND, true);
            son(o, SoundEvents.WOOL_PLACE, .4f, 1.4f);
        }
        if (a.reste > 0) return;
        arrete(p);
        if (a.quoi.equals("massage")) {
            etat(o).putInt("ko", Math.min(KO, etat(o).getInt("ko") + MASSAGE));
            dit(p, "Il tient encore : une minute de gagnée");
        } else if (a.quoi.equals("choc")) {
            ItemStack d = cherche(p, Sante.DEFIBRILLATEUR.get());
            if (d.isEmpty()) return;
            d.hurtAndBreak(1, p, x -> {});
            son(o, SoundEvents.FIREWORK_ROCKET_BLAST, .7f, .6f);
            o.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, o.getX(), o.getEyeY(), o.getZ(), 12, .3, .2, .3, .1);
            reveille(o, 6, Names.of(p) + " t'a ranimé");
            dit(p, Names.of(o) + " reprend connaissance");
        } else {
            Blessure b = Blessure.valueOf(a.quoi);
            ItemStack i = cherche(p, Sante.objet(b));
            if (i.isEmpty() || !blessures(o).contains(b.name())) return;
            if (!p.getAbilities().instabuild) i.shrink(1);
            blessures(o).remove(b.name());
            if (!inconscient(o)) {
                o.heal(2);
                if (b == Blessure.FRACTURE) o.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            }
            son(o, SoundEvents.ARMOR_EQUIP_LEATHER, .8f, 1.2f);
            if (o != p) dit(o, Names.of(p) + " a soigné : " + b.nom.toLowerCase(java.util.Locale.ROOT));
            dit(p, b.nom + " : soigné");
        }
        envoie(o);
        if (o != p) vue(p, o);
    }

    // ------------------------------------------------ porter, poser, installer

    private static ServerPlayer porte(ServerPlayer p) {
        for (ServerPlayer o : p.serverLevel().players()) if (o.getVehicle() instanceof SeatEntity s && s.porteur() == p) return o;
        return null;
    }

    private static void depose(ServerPlayer p) {
        ServerPlayer o = porte(p);
        if (o != null) ((SeatEntity) o.getVehicle()).porteur(null);
    }

    private static void souleve(ServerPlayer p, ServerPlayer o) {
        if (porte(p) != null || p.isPassenger()) {
            dit(p, p.isPassenger() ? "Descends d'abord du véhicule" : "Tu portes déjà quelqu'un");
            return;
        }
        if (!(o.getVehicle() instanceof SeatEntity s) || s.style() != SeatEntity.INCONSCIENT) { // dans un véhicule
            MtsBridge.descend(o);
            SeatEntity.tombe(o);
        }
        if (o.getVehicle() instanceof SeatEntity s) {
            if (s.porteur() != null) dit(p, "Quelqu'un le porte déjà");
            else s.porteur(p);
        }
    }

    /** Lit libre le plus proche, lit d'hôpital d'abord. */
    private static BlockPos litProche(ServerPlayer p, ServerPlayer o) {
        BlockPos r = null;
        double min = 1e9;
        for (BlockPos q : BlockPos.betweenClosed(p.blockPosition().offset(-3, -1, -3), p.blockPosition().offset(3, 1, 3))) {
            if (!(p.level().getBlockState(q).getBlock() instanceof MeubleBlock b) || b.def.couche <= 0 || b.def.canape || b.def.bain) continue;
            double d = q.distSqr(p.blockPosition()) + (b.def.soin ? 0 : 1000);
            if (d >= min || !p.level().getEntitiesOfClass(SeatEntity.class, new net.minecraft.world.phys.AABB(q).inflate(.4), x -> x != o.getVehicle()).isEmpty()) continue;
            min = d;
            r = q.immutable();
        }
        return r;
    }

    private static void allonge(ServerPlayer p, ServerPlayer o) {
        BlockPos q = litProche(p, o);
        if (q == null) {
            dit(p, "Aucun lit libre à côté");
            return;
        }
        net.minecraft.world.entity.Entity avant = o.getVehicle();
        MtsBridge.descend(o);
        if (avant instanceof SeatEntity) avant.discard(); // sinon elle prendrait encore la place
        if (MeubleBlock.allonge(p.level().getBlockState(q), p.level(), q, o, q) && o.getVehicle() instanceof SeatEntity s) {
            s.style(SeatEntity.INCONSCIENT);
            s.hint(null);
        }
    }

    // ------------------------------------------------ réseau

    /** Actions refusées à un joueur inconscient : tout le téléphone, sauf l'appel au secours. */
    public static boolean bloque(ServerPlayer p, String a) {
        return !a.startsWith("sante_") && !a.equals("urg_sync") && !a.equals("sync") && !a.equals("look_get") && inconscient(p);
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        String a = t.getString("a");
        if (a.equals("sante_appel")) {
            if (inconscient(p)) ServerUrgences.malaise(p);
            return;
        }
        if (a.equals("sante_abandon")) {
            if (inconscient(p) && etat(p).getInt("depuis") >= ABANDON) meurt(p);
            return;
        }
        if (a.equals("sante_stop")) {
            arrete(p);
            return;
        }
        ServerPlayer o = t.hasUUID("id") ? p.server.getPlayerList().getPlayer(t.getUUID("id")) : null;
        if (o == null || inconscient(p) || !p.isAlive() || p.isSpectator() || !pres(p, o)) return;
        switch (a) {
            case "sante_acte" -> commence(p, o, t.getString("quoi"));
            case "sante_porte" -> {
                if (porte(p) == o) depose(p);
                else if (inconscient(o)) souleve(p, o);
            }
            case "sante_lit" -> {
                if (inconscient(o)) allonge(p, o);
            }
            case "sante_vehicule" -> {
                if (inconscient(o) && !MtsBridge.installe(o, p.position(), PORTEE)) dit(p, "Aucune place libre dans un véhicule ouvert à côté");
            }
            default -> {}
        }
        vue(p, o);
    }

    private static CompoundTag tag(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        int ko = etat(p).getInt("ko");
        t.putInt("ko", ko);
        t.putInt("abandon", ko == 0 ? 0 : Math.max(0, ABANDON - etat(p).getInt("depuis")));
        t.put("b", blessures(p).copy());
        return t;
    }

    /** Une fois par seconde à l'intéressé, tant qu'il a quelque chose, puis une dernière fois. */
    private static void envoie(ServerPlayer p) {
        CompoundTag t = tag(p);
        boolean rien = t.getInt("ko") == 0 && t.getCompound("b").isEmpty();
        if (rien && !ENVOYES.remove(p.getUUID())) return;
        if (!rien) ENVOYES.add(p.getUUID());
        t.putString("a", "sante");
        t.putBoolean("secours", ServerUrgences.enService(p.server, "15"));
        t.putBoolean("appel", ServerUrgences.appele(p));
        Net.toPlayer(p, t);
    }

    private static void vue(ServerPlayer p, ServerPlayer o) {
        CompoundTag t = tag(o);
        t.putString("a", "sante_vue");
        t.putUUID("id", o.getUUID());
        t.putString("nom", Names.of(o));
        t.putFloat("vie", o.getHealth() / o.getMaxHealth());
        t.putBoolean("porte", porte(p) == o);
        t.putBoolean("lit", inconscient(o) && litProche(p, o) != null);
        t.putBoolean("aulit", surLit(o));
        t.putBoolean("vehicule", inconscient(o) && MtsBridge.place(p.serverLevel(), p.position(), PORTEE) != null);
        t.putBoolean("ranime", peutRanimer(p));
        Net.toPlayer(p, t);
    }

    private static void envoieActe(ServerPlayer p, Acte a) {
        CompoundTag t = new CompoundTag();
        t.putString("a", "sante_acte");
        if (a != null) {
            t.putString("label", a.label);
            t.putInt("duree", a.duree);
        }
        Net.toPlayer(p, t);
    }
}

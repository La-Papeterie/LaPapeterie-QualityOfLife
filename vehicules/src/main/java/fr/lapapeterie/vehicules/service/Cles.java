package fr.lapapeterie.vehicules.service;

import fr.lapapeterie.vehicules.config.VehiclesConfig;
import fr.lapapeterie.vehicules.mts.CompteurChoix;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import fr.lapapeterie.vehicules.registration.RegistrationData;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.mcinterface.InterfaceManager;
import minecrafttransportsimulator.packets.instances.PacketEntityKeyChange;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Clés des véhicules immatriculés, côté serveur : elles commandent le verrou de MTS. La préfecture les délivre ({@link PrefectureService}). */
public final class Cles {
    /** Clignotants allumés par un verrouillage : leur état d'avant revient à la fin. */
    private record Clin(ServerLevel l, EntityVehicleF_Physics v, boolean gauche, boolean droite, int fin, int bip) {}

    /** Marques au compteur commun « supersport », mais qui ont chacune leur clé. */
    private static final String[] SPORTIVES = {"ferrari", "lamborghini", "maserati", "mclaren"};
    private static final Map<UUID, Clin> CLINS = new HashMap<>();
    /** Bip aigu : il porte plus loin qu'un son ordinaire (16 blocs). */
    private static final float VOLUME = 1.6f;

    private Cles() {}

    /** Style de la clé d'après le véhicule (pack:nom), vide si on ne l'a pas encore vu. */
    public static String style(String type) {
        String n = type.substring(type.indexOf(':') + 1).toLowerCase(java.util.Locale.ROOT);
        if (n.startsWith("clio") || n.startsWith("renault")) return "renault";
        if (n.startsWith("moto") || n.startsWith("scooter") || n.startsWith("kawasaki") || n.startsWith("atv")) return "moto";
        for (String s : SPORTIVES) if (n.startsWith(s)) return s;
        return CompteurChoix.marque(type);
    }

    public static String type(EntityVehicleF_Physics v) {
        return v.definition.packID + ":" + v.definition.systemName;
    }

    /** Arrêt du serveur : les clignotants sont sauvegardés avec le véhicule, ils ne doivent pas rester allumés. */
    public static void vide() {
        CLINS.values().forEach(Cles::finit);
        CLINS.clear();
    }

    /** Avant de copier ce véhicule. */
    public static void calme(EntityVehicleF_Physics v) {
        Clin c = CLINS.remove(MtsBridge.id(v));
        if (c != null) finit(c);
    }

    private static void finit(Clin c) {
        c.v.leftTurnLightVar.setTo(c.gauche ? 1 : 0, true);
        c.v.rightTurnLightVar.setTo(c.droite ? 1 : 0, true);
    }

    // ------------------------------------------------ commande à distance

    public static void actionne(ServerPlayer p, ItemStack s) {
        if (p.isSpectator() || p.getCooldowns().isOnCooldown(s.getItem())) return;
        p.getCooldowns().addCooldown(s.getItem(), 12);
        CompoundTag t = s.getTag();
        if (t == null || !t.hasUUID("Vehicule")) {
            dit(p, "Clé vierge : demandez la vôtre à la préfecture", ChatFormatting.GRAY);
            return;
        }
        RegistrationData.Registration r = RegistrationData.get(p.server).byVehicle(t.getUUID("Vehicule"));
        if (r == null || r.cle == 0 || r.cle != t.getInt("Cle")) {
            dit(p, "Cette clé a été annulée", ChatFormatting.RED);
            return;
        }
        EntityVehicleF_Physics v = MtsBridge.find(p.serverLevel(), r.vehicle);
        double portee = VehiclesConfig.CLE_PORTEE.get();
        if (v == null || MtsBridge.position(v).distanceToSqr(p.position()) > portee * portee) {
            dit(p, "Véhicule trop loin", ChatFormatting.GRAY);
            return;
        }
        if (MtsBridge.speedKmh(v) > 3) {
            dit(p, "Le véhicule roule", ChatFormatting.GRAY);
            return;
        }
        v.toggleLock();
        boolean ferme = v.lockedVar.isActive;
        clin(p.serverLevel(), v, ferme, p.server.getTickCount());
        dit(p, (ferme ? "Verrouillé" : "Déverrouillé") + " · " + r.plate, ferme ? ChatFormatting.GOLD : ChatFormatting.GREEN);
    }

    private static void dit(ServerPlayer p, String texte, ChatFormatting c) {
        p.displayClientMessage(Component.literal(texte).withStyle(c), true);
    }

    /** Verrouiller : un éclat et un bip. Déverrouiller : deux de chaque. */
    private static void clin(ServerLevel l, EntityVehicleF_Physics v, boolean ferme, int tick) {
        UUID id = MtsBridge.id(v);
        Clin avant = CLINS.get(id);
        boolean g = avant == null ? v.leftTurnLightVar.isActive : avant.gauche, d = avant == null ? v.rightTurnLightVar.isActive : avant.droite;
        CLINS.put(id, new Clin(l, v, g, d, tick + (ferme ? 20 : 40), ferme ? -1 : tick + 5));
        v.leftTurnLightVar.setTo(1, true);
        v.rightTurnLightVar.setTo(1, true);
        son(l, v, SoundEvents.NOTE_BLOCK_BIT.value(), VOLUME, 1.9f);
        son(l, v, ferme ? SoundEvents.IRON_DOOR_CLOSE : SoundEvents.IRON_DOOR_OPEN, .5f, 1.7f);
    }

    private static void son(ServerLevel l, EntityVehicleF_Physics v, net.minecraft.sounds.SoundEvent s, float volume, float ton) {
        Vec3 o = MtsBridge.position(v);
        l.playSound(null, o.x, o.y + 1, o.z, s, SoundSource.PLAYERS, volume, ton);
    }

    // ------------------------------------------------ à chaque tick

    public static void tick(MinecraftServer s) {
        int t = s.getTickCount();
        for (Iterator<Clin> i = CLINS.values().iterator(); i.hasNext(); ) {
            Clin c = i.next();
            if (!c.v.isValid) {
                i.remove();
                continue;
            }
            if (t == c.bip) son(c.l, c.v, SoundEvents.NOTE_BLOCK_BIT.value(), VOLUME, 1.9f);
            if (t < c.fin) continue;
            finit(c);
            i.remove();
        }
        if (t % 20 == 7) serrures(s);
    }

    /** Position de chaque véhicule pour le GPS de son titulaire ; une serrure changée à la préfecture se pose dès qu'il est chargé. */
    private static void serrures(MinecraftServer s) {
        RegistrationData d = RegistrationData.get(s);
        if (d.all().isEmpty()) return;
        java.util.Set<UUID> vus = new java.util.HashSet<>();
        for (ServerLevel l : s.getAllLevels()) for (EntityVehicleF_Physics v : MtsBridge.vehicles(l)) {
            RegistrationData.Registration r = d.byVehicle(MtsBridge.id(v));
            if (r == null) continue;
            vus.add(r.vehicle);
            r.absent = 0;
            String monde = l.dimension().location().toString();
            Vec3 ou = MtsBridge.position(v);
            if (!r.monde.equals(monde) || ou.distanceToSqr(r.x, r.y, r.z) > 1) {
                r.monde = monde;
                r.x = ou.x;
                r.y = ou.y;
                r.z = ou.z;
                d.setDirty();
            }
            if (r.type.isEmpty()) {
                r.type = type(v);
                d.setDirty();
            }
            if (r.serrure != null) {
                change(v, r.serrure);
                r.serrure = null;
                d.setDirty();
            } else if (r.cle > 0 && v.keyUUID == null) change(v, UUID.randomUUID()); // sans elle, la première clé MTS vierge venue s'y lierait
        }
        for (RegistrationData.Registration r : d.all()) { // rangé dans un inventaire ou détruit : la zone est chargée, il n'y est plus
            if (r.monde.isEmpty() || vus.contains(r.vehicle)) continue;
            net.minecraft.core.BlockPos p = net.minecraft.core.BlockPos.containing(r.x, r.y, r.z);
            for (ServerLevel l : s.getAllLevels()) if (l.dimension().location().toString().equals(r.monde) && l.isPositionEntityTicking(p)) r.absent++;
        }
    }

    private static void change(EntityVehicleF_Physics v, UUID serrure) {
        v.keyUUID = serrure;
        InterfaceManager.packetInterface.sendToAllClients(new PacketEntityKeyChange(v, serrure));
    }
}

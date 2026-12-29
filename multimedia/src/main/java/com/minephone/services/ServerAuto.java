package com.minephone.services;

import com.minephone.api.Economy;
import com.minephone.compat.Names;
import com.minephone.network.Net;
import com.minephone.server.PhoneData;
import com.minephone.server.ServerEco;
import com.minephone.server.ServerUrgences;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import fr.lapapeterie.vehicules.registration.RegistrationData;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * La voiture au quotidien : assurance, constat, contrôle technique, usure et entretien. Un véhicule compte dès qu'il a une carte grise ;
 * tout est rangé par plaque dans PhoneData.eco.auto. La réparation gratuite après un constat se fait aux outils du garage (module Mobilier).
 */
public final class ServerAuto {
    private ServerAuto() {}

    private static final double PORTEE = 7;
    private static final Map<UUID, Vec3> POS = new HashMap<>();

    public static void vide() {
        POS.clear();
        Livraison.vide();
        Stations.vide();
    }

    static long jour(MinecraftServer s) {
        return fr.lapapeterie.temps.WorldCalendar.today(s.overworld()).index();
    }

    static CompoundTag fiche(MinecraftServer s, String plaque) {
        CompoundTag r = Services.root(s, "auto");
        if (!r.contains("v")) r.put("v", new CompoundTag());
        CompoundTag v = r.getCompound("v");
        if (!v.contains(plaque)) v.put(plaque, new CompoundTag());
        CompoundTag f = v.getCompound(plaque);
        if (!f.contains("total")) f.putDouble("total", f.getDouble("metres")); // fiche d'avant le carnet
        return f;
    }

    private static ListTag constats(MinecraftServer s) {
        return Services.liste(Services.root(s, "auto"), "constats");
    }

    private static boolean valable(MinecraftServer s, CompoundTag f, String k) {
        return f.contains(k) && f.getLong(k) >= jour(s);
    }

    // ------------------------------------------------ usure

    /** Une fois par seconde : mètres roulés ; un moteur jamais entretenu cale de temps en temps. */
    public static void tick(MinecraftServer s) {
        Livraison.tick(s);
        Stations.tick(s);
        Carnet.tick(s);
        if (s.getTickCount() % 20 != 13) return;
        RegistrationData cg = RegistrationData.get(s);
        if (cg.all().isEmpty()) return;
        Map<UUID, Vec3> vus = new HashMap<>();
        for (ServerLevel l : s.getAllLevels()) for (EntityVehicleF_Physics v : MtsBridge.vehicles(l)) {
            var r = cg.byVehicle(MtsBridge.id(v));
            if (r == null || MtsBridge.velo(v) || v.definition.motorized.isAircraft) continue; // jamais de panne en vol
            Vec3 ici = MtsBridge.position(v), avant = POS.get(MtsBridge.id(v));
            vus.put(MtsBridge.id(v), ici);
            double d = avant == null ? 0 : ici.distanceTo(avant);
            if (d < 1 || d > 150 || MtsBridge.driver(v) == null) continue; // poussé, ou téléporté
            CompoundTag f = fiche(s, r.plate);
            f.putDouble("metres", f.getDouble("metres") + d);
            f.putDouble("total", f.getDouble("total") + d);
            if (s.getTickCount() % 1200 < 20) PhoneData.get(s).setDirty();
            if (f.getDouble("metres") < Tarifs.ENTRETIEN || MtsBridge.speedKmh(v) < 20 || l.random.nextInt(240) != 0) continue;
            for (var m : v.engines) m.magnetoVar.setTo(0, true);
            ServerPlayer p = s.getPlayerList().getPlayer(MtsBridge.driver(v));
            if (p != null) Services.dit(p, "auto", "Le moteur a calé : l'entretien est à faire. Redémarre, ou appelle un dépanneur");
        }
        POS.clear();
        POS.putAll(vus);
    }

    // ------------------------------------------------ garage

    /** Véhicule assuré avec un constat signé récent : la réparation est offerte, une fois par constat. */
    public static boolean priseEnCharge(MinecraftServer s, UUID vehicule) {
        var r = RegistrationData.get(s).byVehicle(vehicule);
        if (r == null || !valable(s, fiche(s, r.plate), "assurance")) return false;
        for (Tag x : constats(s)) {
            CompoundTag c = (CompoundTag) x;
            if (!c.getBoolean("signe") || c.getBoolean("use" + r.plate) || jour(s) - c.getLong("jour") > Tarifs.SINISTRE_JOURS) continue;
            if (!c.getString("plaque").equals(r.plate) && !c.getString("plaqueB").equals(r.plate)) continue;
            c.putBoolean("use" + r.plate, true);
            Carnet.note(s, fiche(s, r.plate), "Réparation prise en charge", "assurance");
            PhoneData.get(s).setDirty();
            return true;
        }
        return false;
    }

    private static EntityVehicleF_Physics proche(ServerPlayer p) {
        var l = MtsBridge.vehiclesNear(p.serverLevel(), p.position(), PORTEE);
        return l.isEmpty() ? null : l.get(0);
    }

    private static CompoundTag diagnostic(MinecraftServer s, EntityVehicleF_Physics v) {
        CompoundTag t = new CompoundTag();
        var r = RegistrationData.get(s).byVehicle(MtsBridge.id(v));
        double max = v.definition.general.health;
        int plats = 0;
        for (var a : v.allParts) if (a instanceof minecrafttransportsimulator.entities.instances.PartGroundDevice g && g.flatVar.isActive) plats++;
        t.putString("modele", MtsBridge.modelName(v));
        t.putString("plaque", r == null ? "" : r.plate);
        t.putInt("carrosserie", (int) Math.round(max <= 0 ? 100 : 100 - 100 * Math.min(max, v.damageVar.currentValue) / max));
        t.putInt("pneus", plats);
        t.putInt("carburant", (int) Math.round(100 * MtsBridge.fuelLevel(v) / Math.max(1, MtsBridge.fuelCapacity(v))));
        if (r != null) {
            CompoundTag f = fiche(s, r.plate);
            t.putInt("usure", Tarifs.usure(f.getDouble("metres")));
            etat(s, f, t);
        }
        t.putString("refus", r == null ? "pas de carte grise" : Tarifs.refus(t.getInt("carrosserie"), t.getInt("usure"), plats));
        return t;
    }

    /** Jours restants d'assurance et de contrôle technique ; -1 si expiré ou absent. */
    private static void etat(MinecraftServer s, CompoundTag f, CompoundTag t) {
        for (String k : new String[]{"assurance", "controle"}) t.putInt(k, valable(s, f, k) ? (int) (f.getLong(k) - jour(s)) : -1);
    }

    /** Véhicules d'une personne, pour elle et pour la police. */
    public static ListTag vehicules(MinecraftServer s, UUID u) {
        ListTag l = new ListTag();
        for (var r : RegistrationData.get(s).byOwner(u)) l.add(vehicule(s, r));
        return l;
    }

    private static CompoundTag vehicule(MinecraftServer s, RegistrationData.Registration r) {
        CompoundTag c = new CompoundTag(), f = fiche(s, r.plate);
        c.putString("plaque", r.plate);
        c.putString("modele", r.model);
        c.putInt("usure", Tarifs.usure(f.getDouble("metres")));
        c.putInt("km", (int) (f.getDouble("metres") / 1000));
        etat(s, f, c);
        return c;
    }

    /** Contrôle d'une plaque par la police : une phrase. */
    public static String plaque(MinecraftServer s, String plaque) {
        var r = RegistrationData.get(s).byPlate(plaque);
        if (r == null) return "Plaque inconnue";
        CompoundTag c = vehicule(s, r);
        return r.plate + " · " + r.model + " · " + ServerEco.name(s, r.owner) + " · " + (c.getInt("assurance") < 0 ? "PAS ASSURÉ" : "assuré") + " · contrôle technique " + (c.getInt("controle") < 0 ? "ABSENT" : "à jour");
    }

    // ------------------------------------------------ actions « auto_* »

    public static void handle(ServerPlayer p, CompoundTag t) {
        MinecraftServer s = p.server;
        String plaque = t.getString("plaque");
        var r = plaque.isEmpty() ? null : RegistrationData.get(s).byPlate(plaque);
        boolean mienne = r != null && r.owner.equals(p.getUUID());
        switch (t.getString("a")) {
            case "auto_assure" -> {
                if (!mienne) break;
                CompoundTag f = fiche(s, r.plate);
                long fin = Tarifs.assure(jour(s), f.getLong("assurance"));
                if (fin < 0) Services.dit(p, "auto", "Déjà assuré pour longtemps");
                else if (!Economy.withdraw(s, p.getUUID(), Tarifs.ASSURANCE, "Assurance - " + r.plate)) Services.dit(p, "auto", "Solde insuffisant : " + ServerEco.money(Tarifs.ASSURANCE));
                else {
                    f.putLong("assurance", fin);
                    Carnet.note(s, f, "Assurance, " + ServerEco.money(Tarifs.ASSURANCE), "");
                    Services.dit(p, "auto", r.plate + " est assuré pour " + (fin - jour(s)) + " jours");
                }
            }
            case "auto_sync" -> {
                envoie(p);
                return;
            }
            case "auto_carnet" -> {
                if (mienne) Net.toPlayer(p, Carnet.page(s, r));
                return;
            }
            case "auto_livre" -> {
                if (mienne) Livraison.demande(p, r);
            }
            case "auto_constat" -> {
                if (!mienne) break;
                ServerPlayer o = t.hasUUID("id") ? s.getPlayerList().getPlayer(t.getUUID("id")) : null;
                if (o == null || o == p || o.level() != p.level() || o.distanceToSqr(p) > 400) {
                    Services.dit(p, "auto", "L'autre conducteur doit être à côté de toi");
                    break;
                }
                String texte = Services.clip(t.getString("texte"), 200);
                if (texte.length() < 5) {
                    Services.dit(p, "auto", "Raconte l'accident en quelques mots");
                    break;
                }
                ListTag l = constats(s);
                if (l.stream().anyMatch(x -> ((CompoundTag) x).getUUID("de").equals(p.getUUID()) && jour(s) - ((CompoundTag) x).getLong("jour") < Tarifs.SINISTRE_JOURS)) {
                    Services.dit(p, "auto", "Un constat tous les " + Tarifs.SINISTRE_JOURS + " jours au plus");
                    break;
                }
                CompoundTag c = new CompoundTag();
                c.putLong("id", PhoneData.get(s).id());
                c.putLong("jour", jour(s));
                c.putUUID("de", p.getUUID());
                c.putString("deNom", Names.of(p));
                c.putString("plaque", r.plate);
                c.putUUID("b", o.getUUID());
                c.putString("bNom", Names.of(o));
                // le véhicule de l'autre conducteur, s'il est là : il profitera aussi de son assurance
                String b = "";
                for (EntityVehicleF_Physics v : MtsBridge.vehiclesNear(p.serverLevel(), o.position(), 20)) {
                    var q = RegistrationData.get(s).byVehicle(MtsBridge.id(v));
                    if (b.isEmpty() && q != null && q.owner.equals(o.getUUID())) b = q.plate;
                }
                c.putString("plaqueB", b);
                c.putString("texte", texte);
                l.add(c);
                while (l.size() > 100) l.remove(0);
                Services.dit(o, "auto", Names.of(p) + " te demande de signer un constat dans l'appli Voiture");
                Services.dit(p, "auto", "Constat envoyé à " + Names.of(o));
                envoie(o);
            }
            case "auto_signe" -> {
                for (Tag x : java.util.List.copyOf(constats(s))) {
                    CompoundTag c = (CompoundTag) x;
                    if (c.getLong("id") != t.getLong("constat") || !c.getUUID("b").equals(p.getUUID()) || c.getBoolean("signe")) continue;
                    if (t.getBoolean("non")) constats(s).remove(c);
                    else c.putBoolean("signe", true);
                    ServerPlayer o = s.getPlayerList().getPlayer(c.getUUID("de"));
                    Services.dit(o, "auto", t.getBoolean("non") ? "Constat refusé" : "Constat signé : réparation offerte au garage si tu es assuré");
                    if (o != null) envoie(o);
                }
            }
            case "auto_diag" -> {
                EntityVehicleF_Physics v = proche(p);
                CompoundTag d = v == null ? new CompoundTag() : diagnostic(s, v);
                d.putString("a", "auto_diag");
                d.putBoolean("garagiste", ServerUrgences.services(p).contains("depannage"));
                Net.toPlayer(p, d);
                return;
            }
            case "auto_controle", "auto_entretien" -> {
                EntityVehicleF_Physics v = proche(p);
                if (v == null || !diagnostic(s, v).getString("plaque").equals(plaque) || r == null) break;
                CompoundTag f = fiche(s, r.plate);
                if (t.getString("a").equals("auto_controle")) {
                    if (!ServerUrgences.services(p).contains("depannage")) break;
                    String non = diagnostic(s, v).getString("refus");
                    if (!non.isEmpty()) {
                        Services.dit(p, "auto", "Contrôle refusé : " + non);
                        break;
                    }
                    f.putLong("controle", jour(s) + Tarifs.CONTROLE_JOURS);
                    Carnet.note(s, f, "Contrôle technique", Names.of(p));
                    Services.dit(p, "auto", "Contrôle technique accordé : " + r.plate);
                    if (!r.owner.equals(p.getUUID())) Services.dit(s, r.owner, "auto", "Contrôle technique accordé : " + r.plate);
                } else {
                    ItemStack kit = ItemStack.EMPTY;
                    for (ItemStack i : p.getInventory().items) if (i.is(Auto.KIT.get())) kit = i;
                    if (kit.isEmpty()) {
                        Services.dit(p, "auto", "Il te faut un kit d'entretien");
                        break;
                    }
                    if (!p.getAbilities().instabuild) kit.shrink(1);
                    f.putDouble("metres", 0);
                    Carnet.note(s, f, "Entretien", Names.of(p));
                    p.level().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.SMITHING_TABLE_USE, net.minecraft.sounds.SoundSource.PLAYERS, .7f, 1.2f);
                    p.displayClientMessage(Component.literal("Entretien fait : " + r.plate), true);
                }
                PhoneData.get(s).setDirty();
                CompoundTag d = diagnostic(s, v);
                d.putString("a", "auto_diag");
                d.putBoolean("garagiste", ServerUrgences.services(p).contains("depannage"));
                Net.toPlayer(p, d);
            }
            default -> {}
        }
        PhoneData.get(s).setDirty();
        envoie(p);
    }

    static void envoie(ServerPlayer p) {
        MinecraftServer s = p.server;
        CompoundTag t = new CompoundTag();
        t.putString("a", "auto");
        ListTag miens = new ListTag();
        for (var r : RegistrationData.get(s).byOwner(p.getUUID())) { // la position ne va qu'au titulaire
            CompoundTag v = vehicule(s, r);
            if (!r.monde.isEmpty()) {
                v.putString("dim", r.monde);
                v.putInt("x", (int) Math.floor(r.x));
                v.putInt("y", (int) Math.floor(r.y));
                v.putInt("z", (int) Math.floor(r.z));
                v.putBoolean("absent", r.absent > 3);
            }
            v.putInt("arrive", Livraison.attente(s, p.getUUID(), r.plate));
            miens.add(v);
        }
        t.put("v", miens);
        t.putLong("livraison", Livraison.prix());
        t.put("stations", Stations.liste(s));
        ListTag l = new ListTag();
        for (Tag x : constats(s)) {
            CompoundTag c = (CompoundTag) x;
            boolean de = c.getUUID("de").equals(p.getUUID()), b = c.getUUID("b").equals(p.getUUID());
            if (!de && !b) continue;
            CompoundTag o = new CompoundTag();
            o.putLong("id", c.getLong("id"));
            o.putString("avec", c.getString(de ? "bNom" : "deNom"));
            o.putString("texte", c.getString("texte"));
            o.putBoolean("signe", c.getBoolean("signe"));
            o.putBoolean("asigner", b && !c.getBoolean("signe"));
            l.add(o);
        }
        t.put("constats", l);
        Net.toPlayer(p, t);
    }
}

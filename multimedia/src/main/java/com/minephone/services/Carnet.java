package com.minephone.services;

import com.minephone.server.PhoneData;
import fr.lapapeterie.temps.WorldCalendar;
import fr.lapapeterie.vehicules.config.VehiclesConfig;
import fr.lapapeterie.vehicules.registration.RegistrationData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/** Carnet d'entretien d'un véhicule : ce qui a été fait, rangé avec sa fiche (il suit la plaque), et rappels au titulaire. */
final class Carnet {
    private static final int LIGNES = 30;

    private Carnet() {}

    /** @param par qui l'a fait, ou "" */
    static void note(MinecraftServer s, CompoundTag f, String quoi, String par) {
        CompoundTag c = new CompoundTag();
        c.putLong("jour", ServerAuto.jour(s));
        c.putString("quoi", quoi);
        c.putString("par", par);
        c.putInt("km", (int) (f.getDouble("total") / 1000));
        ListTag l = Services.liste(f, "carnet");
        l.add(0, c);
        while (l.size() > LIGNES) l.remove(l.size() - 1);
        PhoneData.get(s).setDirty();
    }

    /** Pour l'appli Voiture du titulaire. */
    static CompoundTag page(MinecraftServer s, RegistrationData.Registration r) {
        CompoundTag f = ServerAuto.fiche(s, r.plate), t = new CompoundTag();
        t.putString("a", "auto_carnet");
        t.putString("plaque", r.plate);
        t.putString("modele", r.model);
        t.putInt("total", (int) (f.getDouble("total") / 1000));
        t.putInt("reste", (int) Math.ceil((Tarifs.ENTRETIEN - f.getDouble("metres")) / 1000));
        t.putInt("usure", Tarifs.usure(f.getDouble("metres")));
        for (String k : new String[]{"assurance", "controle"}) if (f.contains(k)) {
            t.putString(k, date(f.getLong(k)));
            t.putLong(k + "Reste", f.getLong(k) - ServerAuto.jour(s));
        }
        ListTag l = new ListTag();
        for (Tag x : f.getList("carnet", Tag.TAG_COMPOUND)) {
            CompoundTag c = ((CompoundTag) x).copy();
            c.putString("date", date(c.getLong("jour")));
            l.add(c);
        }
        t.put("l", l);
        return t;
    }

    private static String date(long jour) {
        return WorldCalendar.of(jour - WorldCalendar.cfg.offsetDays).numeric();
    }

    /** Toutes les 30 secondes : un message par palier franchi, au titulaire connecté. Celui qui était absent l'a à son retour. */
    static void tick(MinecraftServer s) {
        if (s.getTickCount() % 600 != 217) return;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            List<String> l = new ArrayList<>();
            for (var r : RegistrationData.get(s).byOwner(p.getUUID())) {
                String q = rappel(s, ServerAuto.fiche(s, r.plate));
                if (!q.isEmpty()) l.add(r.plate + " · " + q);
            }
            if (l.size() > 3) Services.dit(p, "auto", l.size() + " véhicules ont une échéance proche ou dépassée : regarde leurs carnets");
            else for (String q : l) Services.dit(p, "auto", q);
        }
    }

    private static String rappel(MinecraftServer s, CompoundTag f) {
        List<String> l = new ArrayList<>();
        for (String k : new String[]{"assurance", "controle"}) {
            if (!f.contains(k)) continue; // jamais fait : rien n'expire
            long reste = f.getLong(k) - ServerAuto.jour(s);
            if (palier(s, f, k, Rappels.echeance(reste, VehiclesConfig.RAPPEL_JOURS.get(), VehiclesConfig.RAPPEL_DERNIER.get()))) l.add(Rappels.texte(k.equals("assurance") ? "Assurance" : "Contrôle technique", reste));
        }
        int usure = Tarifs.usure(f.getDouble("metres"));
        if (palier(s, f, "entretien", Rappels.entretien(usure))) l.add(usure >= 100 ? "Entretien à faire : le moteur peut caler" : "Entretien bientôt à faire");
        return String.join(" · ", l);
    }

    private static boolean palier(MinecraftServer s, CompoundTag f, String k, int niveau) {
        int dit = f.getInt("rappel_" + k);
        if (niveau != dit) {
            f.putInt("rappel_" + k, niveau);
            PhoneData.get(s).setDirty();
        }
        return Rappels.dire(niveau, dit);
    }
}

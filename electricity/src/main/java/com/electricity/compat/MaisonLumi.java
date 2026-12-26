package com.electricity.compat;

import com.electricity.maison.Ordre;
import com.electricity.maison.Programme;
import com.minephone.client.ClientPhone;
import com.minephone.client.Lumi;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** Lumi commande la maison : lumières, volets, prises et horaires. */
final class MaisonLumi {
    private static final List<String> PHRASES = List.of("allume la lumière", "éteins la lumière", "allume les lumières", "éteins les lumières", "allume tout", "éteins tout", "baisse la lumière", "augmente la lumière", "tamise la lumière", "ferme les volets", "ouvre les volets", "ferme le volet", "ouvre le volet",
            "arrête les volets", "à moitié", "pour cent", "allume la prise", "éteins la prise", "coupe la prise", "les prises", "au coucher du soleil", "au lever du soleil", "tous les jours", "tous les soirs", "tous les matins", "toute la maison", "du salon", "de la chambre", "de la cuisine", "de la salle de bain", "du bureau",
            "de l'entrée", "du garage", "du jardin", "en rouge", "en bleu", "en vert", "en rose", "en violet", "en orange", "en jaune", "en blanc", "blanc chaud", "blanc froid");

    private MaisonLumi() {}

    static void init() {
        Lumi.module(MaisonLumi::ordre, () -> {
            List<String> l = new ArrayList<>(PHRASES);
            for (CompoundTag g : MaisonApp.GROUPES) l.add(g.getString("n"));
            for (CompoundTag a : MaisonApp.LAMPS) if (!a.getString("name").isEmpty()) l.add(a.getString("name"));
            return l;
        });
    }

    private static List<String> noms(boolean groupes) {
        List<String> l = new ArrayList<>();
        if (groupes) for (CompoundTag g : MaisonApp.GROUPES) l.add(Lumi.simple(g.getString("n")));
        for (CompoundTag a : MaisonApp.LAMPS) {
            String n = Lumi.simple(a.getString(groupes ? "room" : "name"));
            if (!n.isEmpty()) l.add(n);
        }
        if (groupes) l.addAll(List.of("salon", "chambre", "cuisine", "salle de bain", "bureau", "entree", "garage", "jardin"));
        return l;
    }

    /** Vrai si la phrase parle de la maison. */
    private static boolean ordre(String c) {
        if (Ordre.lit(c, noms(true), noms(false)) == null) return false;
        if (!ClientPhone.wifiConnected()) {
            Lumi.dis("Connecte d'abord ton téléphone au Wi-Fi de la maison.");
            return true;
        }
        // L'état peut dater : on le redemande, puis on relit la phrase avec les vrais noms.
        MaisonApp.demande(err -> {
            if (err.isEmpty()) agit(Ordre.lit(c, noms(true), noms(false)));
            else Lumi.dis(err.equals("auth") ? "La box ne reconnaît plus ton téléphone." : "Tu es trop loin de la box de la maison.");
        });
        return true;
    }

    private static final String[] GENRE = {"lamp", "shutter", "outlet"}, RIEN = {"Je ne trouve aucune lampe connectée", "Je ne trouve aucun volet connecté", "Je ne trouve aucune prise connectée"};

    private static void agit(Ordre o) {
        if (o == null) return;
        List<CompoundTag> l = new ArrayList<>(MaisonApp.genre(MaisonApp.LAMPS, o.genre));
        String groupe = "";
        boolean nomme = l.removeIf(x -> !o.appareil.isEmpty() && !Lumi.simple(x.getString("name")).equals(o.appareil)) || !o.appareil.isEmpty() && !l.isEmpty();
        if (!nomme || l.isEmpty()) {
            if (l.isEmpty()) l = new ArrayList<>(MaisonApp.genre(MaisonApp.LAMPS, o.genre));
            if (!o.groupe.isEmpty()) l.removeIf(x -> !Lumi.simple(x.getString("room")).equals(o.groupe));
            else if (!o.partout && !l.isEmpty()) { // rien de précisé : la pièce où l'on se trouve
                BlockPos ici = Minecraft.getInstance().player.blockPosition();
                String room = l.stream().min(Comparator.comparingDouble(x -> BlockPos.of(x.getLong("p")).distSqr(ici))).get().getString("room");
                l.removeIf(x -> !x.getString("room").equals(room));
            }
            if (!o.groupe.isEmpty() || !o.partout) groupe = l.isEmpty() ? "" : l.get(0).getString("room");
        }
        int k = java.util.Arrays.asList(GENRE).indexOf(o.genre);
        String ou = nomme || groupe.isEmpty() ? "" : " (" + groupe + ")";
        if (l.isEmpty()) {
            Lumi.dis(RIEN[k] + (o.groupe.isEmpty() ? "." : " dans ce groupe."));
            return;
        }
        CompoundTag a = new CompoundTag();
        if (o.on != null) a.putBoolean("on", o.on);
        if (o.bri != null) a.putInt("bri", o.bri);
        if (o.rgb != null) a.putInt("rgb", o.rgb);
        if (o.kelvin != null) a.putInt("k", o.kelvin);
        if (o.open != null) a.putInt("open", o.open);
        if (o.heure != Ordre.SANS_HEURE) {
            horaire(o, a, groupe, nomme);
            return;
        }
        if (l.stream().noneMatch(x -> x.getBoolean("live"))) {
            Lumi.dis("Il n'y a pas de courant" + ou + ".");
            return;
        }
        if (o.stop) {
            MaisonApp.set(l, MaisonApp.flag("stop", true));
            Lumi.dis("Volets arrêtés.");
        } else if (o.genre.equals("shutter")) {
            MaisonApp.ouvre(l, o.open);
            Lumi.dis(o.open == 0 ? "Je ferme les volets" + ou + "." : o.open == 100 ? "J'ouvre les volets" + ou + "." : "Volets ouverts à " + o.open + " pour cent" + ou + ".");
        } else if (o.delta != null) {
            for (CompoundTag x : l) if (MaisonApp.lit(x)) MaisonApp.set(new ArrayList<>(List.of(x)), MaisonApp.number("bri", Math.max(5, Math.min(100, x.getInt("bri") + o.delta))));
            Lumi.dis(o.delta < 0 ? "Je baisse la lumière." : "J'augmente la lumière.");
        } else {
            MaisonApp.set(l, a);
            String quoi = o.genre.equals("outlet") ? l.size() > 1 ? "Prises" : "Prise" : l.size() > 1 ? "Lumières" : "Lumière", s = l.size() > 1 ? "s" : "";
            Lumi.dis(quoi + (o.genre.equals("outlet") ? o.on ? " en marche" : " coupée" + s : o.on ? " allumée" + s + (o.bri != null ? " à " + o.bri + " pour cent" : "") : " éteinte" + s) + ou + ".");
        }
    }

    private static void horaire(Ordre o, CompoundTag a, String groupe, boolean nomme) {
        if (nomme || a.isEmpty()) {
            Lumi.dis("Je sais programmer un groupe ou toute la maison, pas un seul appareil.");
            return;
        }
        CompoundTag p = new CompoundTag();
        p.putInt("m", o.heure);
        p.putString("k", o.genre);
        p.putString("room", groupe);
        p.putBoolean("once", o.once);
        p.put("a", a);
        MaisonApp.envoie(p);
        String quand = o.heure == Programme.LEVER ? "au lever du soleil" : o.heure == Programme.COUCHER ? "au coucher du soleil" : "à " + o.heure / 60 + " heures" + (o.heure % 60 == 0 ? "" : " " + o.heure % 60);
        Lumi.dis("C'est programmé " + quand + (o.once ? ", une fois" : ", tous les jours") + (groupe.isEmpty() ? ", pour toute la maison." : ", pour le groupe " + groupe + "."));
    }
}

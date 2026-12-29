package com.minephone.services.client;

import com.minephone.client.ClientPhone;
import com.minephone.network.Net;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Derniers états reçus du serveur pour les applis Taxi, Livraison, Voiture et Journal. */
public final class ClientServices {
    private ClientServices() {}

    /** « taxi », « livraison », « auto », « auto_diag », « presse » : tels qu'envoyés par le serveur. */
    private static final java.util.Map<String, CompoundTag> ETATS = new java.util.HashMap<>();

    public static void receive(String a, CompoundTag t) {
        ETATS.put(a, t);
        if (a.equals("auto_reserve")) {
            reserveVue = System.currentTimeMillis();
            com.minephone.client.ClientPhone.notify("auto", "En réserve, " + t.getInt("plein") + " %", stationProche(t));
        }
    }

    public static void reset() {
        ETATS.clear();
        reserveVue = 0;
    }

    static CompoundTag etat(String k) {
        return ETATS.getOrDefault(k, new CompoundTag());
    }

    static void oublie(String k) {
        ETATS.remove(k);
    }

    static ListTag liste(String etat, String k) {
        return etat(etat).getList(k, Tag.TAG_COMPOUND);
    }

    private static long demande, reserveVue;

    /** Station proposée au conducteur en réserve, pendant deux minutes ; null sinon, ou une fois l'itinéraire choisi. */
    public static CompoundTag reserve() {
        CompoundTag t = etat("auto_reserve");
        return System.currentTimeMillis() - reserveVue > 120_000 || !ici(t) ? null : t;
    }

    public static void reserveFermee() {
        reserveVue = 0;
    }

    /** « TOTAL OUEST à 420 m · SP98 1,93 €/L » */
    public static String stationProche(CompoundTag t) {
        return t.getString("nom") + " à " + distance(t) + " · " + t.getString("produit") + " " + euros(t.getLong("cents")) + "/" + t.getString("unite");
    }

    public static void vaStation(CompoundTag t) {
        reserveFermee();
        itineraire(t, "Station " + t.getString("nom"));
    }

    /** Stations-service de ce monde. */
    public static java.util.List<CompoundTag> stations() {
        java.util.List<CompoundTag> l = new java.util.ArrayList<>();
        for (Tag x : liste("auto", "stations")) if (ici((CompoundTag) x)) l.add((CompoundTag) x);
        return l;
    }

    /** « SP95-E10 1,82 € · SP98 1,93 € » */
    public static String prix(CompoundTag station) {
        StringBuilder b = new StringBuilder();
        for (Tag x : station.getList("prix", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            b.append(b.isEmpty() ? "" : " · ").append(c.getString("n")).append(' ').append(euros(c.getLong("c")));
        }
        return b.toString();
    }

    /** Mes véhicules immatriculés et leur dernière position, redemandés toutes les 3 secondes tant qu'une carte est affichée. */
    public static java.util.List<CompoundTag> vehicules() {
        long t = System.currentTimeMillis();
        if (t - demande > 3000) {
            demande = t;
            envoie("auto_sync");
        }
        java.util.List<CompoundTag> l = new java.util.ArrayList<>();
        for (Tag x : liste("auto", "v")) if (ici((CompoundTag) x)) l.add((CompoundTag) x);
        return l;
    }

    /** « AB-123-CD · dernière position connue » */
    public static String detail(CompoundTag v) {
        return v.getString("plaque") + (v.getBoolean("absent") ? " · dernière position connue" : "");
    }

    static void envoie(String a) {
        Net.toServer(ClientPhone.action(a));
    }

    static void envoie(String a, String k, long v) {
        CompoundTag t = ClientPhone.action(a);
        t.putLong(k, v);
        Net.toServer(t);
    }

    static boolean ici(CompoundTag t) {
        var l = net.minecraft.client.Minecraft.getInstance().level;
        return l != null && l.dimension().location().toString().equals(t.getString("dim"));
    }

    static String distance(CompoundTag t) {
        var p = net.minecraft.client.Minecraft.getInstance().player;
        return ici(t) ? com.minephone.client.Gps.distanceText((int) Math.hypot(t.getInt("x") - p.getX(), t.getInt("z") - p.getZ())) : "autre monde";
    }

    static void itineraire(CompoundTag t, String nom) {
        if (ici(t)) com.minephone.client.Gps.start(t.getInt("x"), t.getInt("y"), t.getInt("z"), nom);
    }

    static String euros(long c) {
        return fr.lapapeterie.economie.bank.EconomyAPI.format(c);
    }
}

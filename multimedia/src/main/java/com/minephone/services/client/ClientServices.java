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
    }

    public static void reset() {
        ETATS.clear();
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

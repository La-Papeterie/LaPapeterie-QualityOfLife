package com.minephone.client;

/** Pour l'aperçu. */
public final class VehClient {
    public static boolean present() { return true; }
    public static void pay(long id, String pin) { com.minephone.network.Net.ENVOIS.add("paye " + id + " " + pin); }
    public static void designate(long id, String p) { com.minephone.network.Net.ENVOIS.add("designe " + id + " " + p); }
    public static String lastMessage() { return ""; }
    public static void install() {}
}

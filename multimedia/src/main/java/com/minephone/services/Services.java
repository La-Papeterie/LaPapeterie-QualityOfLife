package com.minephone.services;

import com.minephone.api.BusinessApi;
import com.minephone.api.Economy;
import com.minephone.network.Net;
import com.minephone.server.PhoneData;
import com.minephone.server.ServerJobs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/** Outils communs aux petits services : taxi, livraison, voiture, journal. */
public final class Services {
    private Services() {}

    static void dit(ServerPlayer p, String app, String s) {
        if (p == null) return;
        CompoundTag t = new CompoundTag();
        t.putString("a", "eco_msg");
        t.putString("app", app);
        t.putString("text", s);
        Net.toPlayer(p, t);
    }

    static void dit(MinecraftServer s, UUID u, String app, String texte) {
        dit(s.getPlayerList().getPlayer(u), app, texte);
    }

    static String clip(String s, int n) {
        s = s.replaceAll("[\\p{Cntrl}§&&[^\n]]", " ").trim();
        return s.length() > n ? s.substring(0, n) : s;
    }

    static CompoundTag root(MinecraftServer s, String k) {
        CompoundTag e = PhoneData.get(s).eco;
        if (!e.contains(k)) e.put(k, new CompoundTag());
        return e.getCompound(k);
    }

    static ListTag liste(CompoundTag r, String k) {
        ListTag l = r.getList(k, Tag.TAG_COMPOUND);
        r.put(k, l);
        return l;
    }

    /** Paie un prestataire : l'entreprise qui l'emploie s'il en a une, sinon lui. */
    static void paie(MinecraftServer s, UUID u, long cents, String source, String label) {
        String biz = ServerJobs.entreprise(s, u);
        if (cents > 0 && (biz.isEmpty() || !BusinessApi.recordSale(s, biz, source, cents, label))) Economy.deposit(s, u, cents, label);
    }

    static boolean ici(ServerPlayer p, CompoundTag t, double r) {
        return t.getString("dim").equals(p.level().dimension().location().toString()) && p.distanceToSqr(t.getInt("x") + .5, t.getInt("y"), t.getInt("z") + .5) <= r * r;
    }

    static void place(CompoundTag t, ServerPlayer p) {
        t.putString("dim", p.level().dimension().location().toString());
        t.putInt("x", p.getBlockX());
        t.putInt("y", p.getBlockY());
        t.putInt("z", p.getBlockZ());
    }
}

package com.electricity.eau;

import com.electricity.ElectricityMod;
import com.electricity.grid.Reseau;
import com.electricity.net.Net;
import com.minephone.api.BusinessApi;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/** Compteurs d'eau d'une dimension, gardés à part des blocs : le logiciel les voit et les coupe même loin de tout joueur. */
public final class ReseauEau extends SavedData {
    /** Type d'entreprise qui gère l'eau, avec les administrateurs. */
    public static final String METIER = "eau";
    private static final int HISTORIQUE = 60;

    public final Map<Long, Abonne> compteurs = new HashMap<>();
    private final ListTag histoire = new ListTag();

    private ServerLevel monde;

    public static ReseauEau de(ServerLevel l) {
        ReseauEau r = l.getDataStorage().computeIfAbsent(ReseauEau::lit, ReseauEau::new, "electricity_eau");
        r.monde = l;
        return r;
    }

    private static ReseauEau lit(CompoundTag t) {
        ReseauEau r = new ReseauEau();
        for (Tag x : t.getList("compteurs", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            Abonne a = new Abonne();
            a.nom = c.getString("nom");
            a.litres = c.getDouble("litres");
            a.index = c.getDouble("index");
            a.prix = c.getInt("prix");
            a.limite = c.getDouble("limite");
            a.vanne = c.getBoolean("vanne");
            a.coupe = c.getBoolean("coupe");
            a.arrive = c.getBoolean("arrive");
            if (c.contains("amont")) a.amont = c.getLong("amont");
            r.compteurs.put(c.getLong("p"), a);
        }
        r.histoire.addAll(t.getList("histoire", Tag.TAG_COMPOUND));
        return r;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        ListTag l = new ListTag();
        compteurs.forEach((p, a) -> {
            CompoundTag c = new CompoundTag();
            c.putLong("p", p);
            c.putString("nom", a.nom);
            c.putDouble("litres", a.litres);
            c.putDouble("index", a.index);
            c.putInt("prix", a.prix);
            c.putDouble("limite", a.limite);
            c.putBoolean("vanne", a.vanne);
            c.putBoolean("coupe", a.coupe);
            c.putBoolean("arrive", a.arrive);
            if (a.amont != Long.MIN_VALUE) c.putLong("amont", a.amont);
            l.add(c);
        });
        t.put("compteurs", l);
        t.put("histoire", histoire.copy());
        return t;
    }

    public Abonne de(BlockPos p) { return compteurs.computeIfAbsent(p.asLong(), k -> new Abonne()); }

    /** Dernières coupures et fuites, la plus récente d'abord. */
    public java.util.List<CompoundTag> histoire() { return histoire.stream().map(x -> (CompoundTag) x).toList(); }

    public void retire(BlockPos p) {
        if (compteurs.remove(p.asLong()) != null) setDirty();
    }

    static String nom(long pos, Abonne a) { return a.nom.isEmpty() ? "Compteur d'eau " + BlockPos.getX(pos) + ", " + BlockPos.getZ(pos) : a.nom; }

    /** @param genre reseau, vanne, limite, fuite ou ouvert */
    void note(long pos, Abonne a, String genre, String texte) {
        CompoundTag t = new CompoundTag();
        t.putLong("ts", System.currentTimeMillis());
        t.putLong("p", pos);
        t.putString("k", genre);
        t.putString("n", nom(pos, a));
        t.putString("t", texte);
        histoire.add(0, t);
        while (histoire.size() > HISTORIQUE) histoire.remove(histoire.size() - 1);
        setDirty();
        if (monde != null) com.minephone.immo.Conso.eau(monde, pos, genre, texte);
    }

    private static boolean gere(ServerPlayer p) {
        return p.hasPermissions(2) || p.server.isSingleplayerOwner(p.getGameProfile()) || BusinessApi.businessesOf(p.server, p.getUUID()).stream().anyMatch(b -> b.type().equals(METIER));
    }

    /** Demande du logiciel : l'état, ou un réglage sur le compteur {@code p}. */
    public static void handle(ServerPlayer p, CompoundTag t) {
        CompoundTag out = new CompoundTag();
        if (!gere(p)) {
            out.putBoolean("refused", true);
            Net.toPlayer(p, "eau", out);
            return;
        }
        ReseauEau r = de(p.serverLevel());
        long pos = t.getLong("p");
        Abonne a = r.compteurs.get(pos);
        if (a != null) r.regle(p, pos, a, t);
        ListTag l = new ListTag();
        r.compteurs.forEach((q, c) -> {
            CompoundTag e = new CompoundTag();
            boolean charge = p.serverLevel().isLoaded(BlockPos.of(q));
            e.putLong("p", q);
            e.putString("n", nom(q, c));
            e.putDouble("d", charge ? c.debit : 0);
            e.putInt("o", charge ? c.ouverts : 0);
            e.putDouble("l", c.litres);
            e.putDouble("u", c.depuis());
            e.putInt("prix", c.prix);
            e.putDouble("max", c.limite);
            e.putString("cut", c.raison());
            e.putBoolean("ok", c.arrive);
            e.putBoolean("fuite", charge && c.coule >= Abonne.FUITE);
            if (r.compteurs.containsKey(c.amont)) e.putLong("up", c.amont);
            l.add(e);
        });
        out.put("list", l);
        out.put("log", r.histoire.copy());
        Net.toPlayer(p, "eau", out);
    }

    /** Facture impayée, puis payée : coupe ou remet l'eau d'un compteur. Faux si elle l'était déjà. */
    public boolean impaye(long pos, boolean coupe) {
        Abonne a = compteurs.get(pos);
        if (a == null || a.coupe == coupe) return false;
        a.coupe = coupe;
        note(pos, a, coupe ? "reseau" : "ouvert", coupe ? "Eau coupée : facture impayée" : "Eau remise : facture payée");
        if (monde.isLoaded(BlockPos.of(pos)) && monde.getBlockEntity(BlockPos.of(pos)) instanceof CompteurEauEntity be) be.applique();
        return true;
    }

    private void regle(ServerPlayer p, long pos, Abonne a, CompoundTag t) {
        double v = t.getDouble("v");
        String qui = p.getGameProfile().getName();
        switch (t.getString("op")) {
            case "cut" -> {
                boolean on = v > 0;
                if (a.coupe == !on && !(on && a.vanne)) return;
                a.coupe = !on;
                if (on) a.vanne = false; // le gestionnaire rouvre aussi la vanne du compteur
                note(pos, a, on ? "ouvert" : "reseau", (on ? "Eau remise par " : "Eau coupée à distance par ") + qui);
                ElectricityMod.LOGGER.info("Eau : {} {} par {}", nom(pos, a), on ? "remise" : "coupée", qui);
            }
            case "nom" -> a.nom = Reseau.clean(t.getString("n"));
            case "prix" -> a.prix = (int) Math.max(0, Math.min(100_000, v));
            case "limite" -> a.limite = Math.max(0, Math.min(1e9, v)) * 1000;
            case "releve" -> a.index = a.litres;
            default -> { return; }
        }
        setDirty();
        // Tout de suite si le compteur est chargé, sinon à son prochain chargement.
        if (p.serverLevel().isLoaded(BlockPos.of(pos)) && p.serverLevel().getBlockEntity(BlockPos.of(pos)) instanceof CompteurEauEntity be) be.applique();
    }
}

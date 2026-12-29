package com.minephone.client;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/** Données MineTravail reçues du serveur (offres, mes candidatures, mon poste, mes entreprises ; tout pour les agents de la ville). */
public final class ClientJobs {
    public static final List<CompoundTag> offers = new ArrayList<>(), myApps = new ArrayList<>(), apps = new ArrayList<>(), staff = new ArrayList<>(),
            companies = new ArrayList<>();
    public static CompoundTag myJob = new CompoundTag();
    public static boolean loaded, admin, logged;

    private ClientJobs() {}

    public static void request() {
        send("job_sync", new CompoundTag());
    }

    public static void send(String a, CompoundTag t) {
        t.putString("a", a);
        com.minephone.network.Net.toServer(t);
    }

    /** Tournée de l'éboueur : eboueur, reste ; et si elle est en cours, fait, total, gain, nom, x, y, z. */
    public static CompoundTag tournee = new CompoundTag();

    static void tournee(CompoundTag t) {
        boolean guide = tournee.contains("total") && Gps.active && Gps.destX == tournee.getInt("x") && Gps.destZ == tournee.getInt("z");
        tournee = t;
        if (!t.contains("total")) {
            if (guide) Gps.stop();
        } else if (t.getBoolean("gps")) Gps.start(t.getInt("x"), t.getInt("y"), t.getInt("z"), t.getString("nom"));
    }

    static void update(CompoundTag t) {
        admin = t.getBoolean("admin");
        logged = t.getBoolean("logged");
        fill(offers, t, "offers");
        fill(myApps, t, "myApps");
        fill(apps, t, "apps");
        fill(staff, t, "staff");
        fill(companies, t, "companies");
        myJob = t.getCompound("myJob");
        loaded = true;
    }

    private static void fill(List<CompoundTag> l, CompoundTag t, String k) {
        l.clear();
        for (Tag x : t.getList(k, Tag.TAG_COMPOUND)) l.add((CompoundTag) x);
    }

    public static CompoundTag offer(long id) {
        for (CompoundTag o : offers) if (o.getLong("id") == id) return o;
        return null;
    }

    /** Offres visibles du public (les agents et les patrons reçoivent aussi leurs offres masquées). */
    public static List<CompoundTag> published() {
        return offers.stream().filter(o -> o.getBoolean("open")).toList();
    }

    /** Une de mes entreprises MineBusiness, ou null. */
    public static CompoundTag company(String id) {
        for (CompoundTag c : companies) if (c.getString("id").equals(id)) return c;
        return null;
    }

    /** Employeur et lieu d'une offre : « Chez Marco · 12 Rue de la Paix », « Commissariat » ou « En ville ». */
    public static String where(CompoundTag o) {
        String c = o.getString("company"), p = o.getString("place");
        return c.isEmpty() ? (p.isEmpty() ? "En ville" : p) : p.isEmpty() ? c : c + " · " + p;
    }

    public static String status(String s) {
        return switch (s) {
            case "ok" -> "Acceptée";
            case "no" -> "Refusée";
            default -> "En attente";
        };
    }
}

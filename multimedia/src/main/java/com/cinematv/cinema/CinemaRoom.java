package com.cinematv.cinema;

import com.cinematv.block.SoundFx;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToLongFunction;

/**
 * Une salle de cinéma, gérée par un ordinateur. Tout se calcule à partir de l'heure du serveur et de {@link #start} :
 * chaque joueur en déduit la même image au même moment, même s'il arrive en cours de film ou si le serveur redémarre.
 */
public final class CinemaRoom {
    /** WAIT : salle ouverte, pas de séance. ADS : vidéos avant le film. CREDITS : fin du film, lumières qui remontent. */
    public enum Phase { WAIT, ADS, FILM, CREDITS, PAUSE }

    /** Groupes de lumières : la salle, les allées, et ceux que le gérant crée. */
    public static final int HALL = 0, AISLE = 1, GROUPS = 8;
    /** Noir entre deux vidéos (ms). */
    public static final long GAP = 1500;
    public static final int MAX_SHOWS = 40, MAX_ADS = 12;

    /** Séance programmée, à l'heure du calendrier du monde ({@link CineTime}). {@code days} : un bit par jour de la semaine du calendrier ; 0 = une seule fois. */
    public static final class Show {
        public int id, days;
        public String film = "";
        public boolean ads = true, on = true;
        /** En vente sur Mineciné et aux distributeurs, et prix de la place (centimes). */
        public boolean sell;
        public long price;
        /** Places vendues pour les séances à venir (affichage). */
        public int sold;
        /** Prochain départ ({@link CineTime}). */
        public long next;

        /** Même heure, au prochain jour de la semaine choisi. */
        long after(long at) {
            for (int i = 0; i < 64; i++) {
                at += CineTime.DAY;
                if (plays(at)) break;
            }
            return at;
        }

        /** Le jour de cet instant fait-il partie de ceux de la séance ? */
        boolean plays(long at) {
            return (days >> CineTime.date(at).weekday() & 1) != 0;
        }

        /** Départs à venir, sur 8 jours au plus. */
        public List<Long> dates(long now) {
            List<Long> out = new ArrayList<>();
            if (!on) return out;
            boolean repeat = (days & 0x7F) != 0;
            for (long at = next; at < now + 8 * CineTime.DAY; at = after(at)) {
                if (at > now) out.add(at);
                if (!repeat) break;
            }
            return out;
        }

        CompoundTag save() {
            CompoundTag c = new CompoundTag();
            c.putInt("Id", id);
            c.putString("Film", film);
            c.putBoolean("Ads", ads);
            c.putBoolean("On", on);
            c.putBoolean("Sell", sell);
            c.putLong("Price", price);
            c.putInt("Sold", sold);
            c.putLong("At", next);
            c.putInt("Days", days);
            return c;
        }

        static Show load(CompoundTag c) {
            Show s = new Show();
            s.id = c.getInt("Id");
            s.film = c.getString("Film");
            s.ads = c.getBoolean("Ads");
            s.on = c.getBoolean("On");
            s.sell = c.getBoolean("Sell");
            s.price = c.getLong("Price");
            s.sold = c.getInt("Sold");
            // Avant la 2.10, l'heure était réelle : elle est ramenée au calendrier au premier passage (update).
            s.next = c.contains("At") ? c.getLong("At") : -c.getLong("Next");
            s.days = c.getInt("Days");
            return s;
        }
    }

    /** L'ordinateur sert de régie (toujours vrai pour la régie cinéma, à la première utilisation pour le PC de gestion). */
    public boolean enabled;

    /** Entreprise de type cinéma qui exploite la salle ("" : pas encore choisie). */
    public String company = "";
    /** Plan de salle : rangées et places par rangée. */
    public int rows = 5, cols = 8;
    /** Séance qui n'a pas pu avoir lieu (vidéo introuvable) : les places sont à rembourser. */
    public int failedShow = -1;
    public long failedAt;

    // ---- Programme
    public final List<String> ads = new ArrayList<>();
    public final List<Show> shows = new ArrayList<>();
    private int nextId = 1;

    // ---- Séance en cours : vidéos à la suite, durées, et heure de départ de la première (0 = attente des joueurs)
    public final List<String> queue = new ArrayList<>();
    public long[] durs = {};
    public boolean hasAds;
    public long start, waitSince;
    /** Position (ms) si la séance est en pause, sinon -1. */
    public long pausedAt = -1;
    private long lastBegin, lastEnd;
    /** Heure de fin au calendrier, pubs comprises : calculée une fois au départ, puis seulement après une pause, un saut dans le film ou dans le temps. */
    public long end;
    /** Départ pour lequel {@link #end} a été calculée. */
    private long endFor;
    /** Dernier passage, en temps réel et dans le calendrier : repère un saut dans le temps. */
    private long seenAt, seenWorld;
    public Phase phase = Phase.WAIT;
    /** Dernier problème, affiché dans le logiciel. */
    public String note = "";
    /** Joueurs prêts / présents pendant l'attente du départ. */
    public int ready, present;

    // ---- Page web (YouTube, navigateur) : ouverte chez un gérant, puis projetée. Les spectateurs reçoivent son image et son son.
    public String web = "";
    public java.util.UUID webBy;
    /** Projetée dans la salle ; sinon le gérant la prépare et l'écran garde son affichage. Vidéo seule : sans le site autour. */
    public boolean webShow, webClean = true;
    /** Titre du film et adresse de son affiche, écrits par le gérant pour les panneaux ("" : inconnus). */
    public String webName = "", webImage = "";
    public static final int MAX_NAME = 80;

    public boolean webOn() {
        return enabled && !web.isEmpty() && webBy != null && !running();
    }

    /** Montrée sur les écrans de la salle. */
    public boolean webLive() {
        return webShow && webOn();
    }

    public void closeWeb() {
        web = "";
        webBy = null;
        webShow = false;
        webClean = true;
        webName = webImage = "";
    }

    // ---- Lumières : niveaux en % de chaque groupe par étape, rideau par étape (bits)
    /** Nom des groupes ; "" : place libre. */
    public final String[] groups = {"Salle", "Allées", "", "", "", "", "", ""};
    public final int[][] scenes = {levels(100, 100), levels(35, 60), levels(0, 15), levels(30, 80), levels(45, 80)};
    public int curtains = 0b11110;
    public boolean auto = true, curtain;
    public int fade = 6, credits = 120;
    public final int[] from = levels(100, 100), to = levels(100, 100);
    public long fadeAt;
    public int fadeMs = 1;

    // ---- Son et écran
    public int volume = 80, adsVolume = 60;
    public final SoundFx fx = new SoundFx();
    public boolean slate = true, cover, test;
    /** Enceintes Atmos, en % : entourage, plafond, caisson, mouvement 8D ; et vibration des sièges 4D. */
    public final int[] atmos = {100, 100, 100, 0};
    public int rumble = 60;
    public String message = "";

    // ------------------------------------------------------------------ temps

    public boolean running() {
        return !queue.isEmpty();
    }

    /** Position dans la séance (ms) ; négative juste avant le départ. */
    public long position(long now) {
        return pausedAt >= 0 ? pausedAt : start == 0 ? 0 : now - start;
    }

    /** Début de la vidéo {@code i} dans la séance (ms) ; {@code i} = nombre de vidéos : fin de la séance. */
    public long offset(int i) {
        long t = 0;
        for (int k = 0; k < i; k++) t += durs[k] + (k < durs.length - 1 ? GAP : 0);
        return t;
    }

    public int index(long pos) {
        int i = 0;
        while (i < durs.length - 1 && pos >= offset(i + 1)) i++;
        return i;
    }

    public Phase phaseAt(long now) {
        if (webLive()) return Phase.FILM;
        if (!running() || start == 0 && pausedAt < 0) return Phase.WAIT;
        long pos = position(now);
        if (pausedAt < 0 && pos >= offset(durs.length)) return Phase.WAIT;
        if (pausedAt >= 0) return Phase.PAUSE;
        if (index(pos) < durs.length - 1) return Phase.ADS;
        // une vidéo courte ne passe pas tout entière en générique
        long lead = Math.min(credits * 1000L, durs[durs.length - 1] / 4);
        return credits > 0 && pos >= offset(durs.length) - lead ? Phase.CREDITS : Phase.FILM;
    }

    /** L'écran montre quelque chose (séance, écran d'attente ou mire). */
    public boolean display() {
        return enabled && (running() || slate || test);
    }

    // ------------------------------------------------------------------ séance

    /** Prépare une séance. {@code at} : heure de départ, ou 0 pour attendre que les joueurs présents aient la vidéo. */
    public boolean begin(String film, boolean withAds, long at, long now, ToLongFunction<String> duration) {
        List<String> q = new ArrayList<>();
        List<Long> d = new ArrayList<>();
        long f = duration.applyAsLong(film);
        if (f <= 0) {
            note = "« " + film + " » est introuvable ou n'a pas de durée lisible.";
            return false;
        }
        if (withAds) for (String a : ads) {
            long t = duration.applyAsLong(a);
            if (t <= 0) continue; // publicité supprimée : on s'en passe
            q.add(a);
            d.add(t);
        }
        hasAds = !q.isEmpty();
        q.add(film);
        d.add(f);
        closeWeb(); // une séance lancée ou programmée reprend l'écran
        queue.clear();
        queue.addAll(q);
        durs = d.stream().mapToLong(Long::longValue).toArray();
        start = at;
        waitSince = lastBegin = now;
        pausedAt = -1;
        test = false;
        note = "";
        return true;
    }

    public void stop() {
        queue.clear();
        durs = new long[0];
        start = 0;
        pausedAt = -1;
        ready = present = 0;
    }

    /** Arrêt à la main : les séances dont l'heure est passée pendant celle-ci sont abandonnées avec elle. */
    public void cancel(long world) {
        stop();
        closeWeb();
        for (Show s : new ArrayList<>(shows)) if (s.on && s.next <= world) advance(s, world);
    }

    public void pause(long now) {
        if (running() && start != 0 && pausedAt < 0) pausedAt = Math.max(0, Math.min(now - start, offset(durs.length)));
    }

    public void resume(long now) {
        if (pausedAt < 0) return;
        start = now - pausedAt;
        pausedAt = -1;
    }

    public void seek(long pos, long now) {
        if (!running() || start == 0) return;
        pos = Math.max(0, Math.min(pos, offset(durs.length) - 1000));
        if (pausedAt >= 0) pausedAt = pos;
        else start = now - pos;
    }

    /**
     * Avance la salle à l'heure {@code now} (réelle) et {@code world} (calendrier, {@link CineTime}). {@code players} : joueurs présents ; {@code readyNow} : ceux qui ont déjà
     * la première vidéo. Renvoie vrai si quelque chose a changé.
     */
    public boolean update(long now, long world, int players, int readyNow, ToLongFunction<String> duration) {
        boolean changed = false;
        for (Show s : shows) if (s.next < 0) {
            s.next = (world + Math.max(CineTime.MINUTE, CineTime.world(-s.next - now))) / CineTime.MINUTE * CineTime.MINUTE;
            changed = true;
        }
        // Nuit passée à dormir, /time set : les séances de ce saut n'ont pas encore commencé.
        boolean jump = seenAt != 0 && world - seenWorld > CineTime.world(now - seenAt) + 10 * CineTime.MINUTE;
        boolean back = seenAt == 0; // la salle vient d'être rechargée
        seenAt = now;
        seenWorld = world;
        if (running() && start != 0 && pausedAt < 0 && now - start >= offset(durs.length)) {
            lastEnd = start + offset(durs.length);
            stop();
            changed = true;
        }
        if (!running()) changed |= startDue(now, world, jump, players, duration);
        if (running() && start == 0) {
            changed |= ready != readyNow || present != players;
            ready = readyNow;
            present = players;
            long waited = now - waitSince;
            // Tout le monde l'a (ou personne n'est là) ; sinon on n'attend pas indéfiniment un joueur lent
            if (back && waited > 5000) { // tout le monde est parti pendant l'attente : le film a commencé sans eux
                start = waitSince + 1500;
                changed = true;
            } else if (readyNow >= players || readyNow > 0 && waited > 30_000 || waited > 180_000) {
                start = now + (players > 0 ? 1500 : 0);
                changed = true;
            }
        }
        if (running() && start != 0 && pausedAt < 0 && (endFor != start || jump)) {
            long t = world + CineTime.world(offset(durs.length) - position(now));
            end = Math.round(t / (double) CineTime.MINUTE) * CineTime.MINUTE;
            endFor = start;
            changed = true;
        }
        Phase p = phaseAt(now);
        if (p != phase) {
            phase = p;
            if (auto) scene(p, now);
            changed = true;
        }
        return changed;
    }

    /** Lance la séance programmée dont l'heure est passée, s'il y en a une. */
    private boolean startDue(long now, long world, boolean jump, int players, ToLongFunction<String> duration) {
        boolean changed = false;
        for (Show s : new ArrayList<>(shows)) {
            if (running()) break; // les suivantes attendent la fin de celle-ci
            if (!s.on || s.next > world) continue;
            long at = s.next, due = jump ? now : now - CineTime.real(world - at);
            boolean delayed = due >= lastBegin && due < lastEnd; // son heure est tombée pendant la séance d'avant
            advance(s, world);
            changed = true;
            boolean late = now - due > 5000 && !delayed;
            // Salle vide ou pas chargée à l'heure dite : le film a commencé sans attendre, on le prend en cours
            if (!begin(s.film, s.ads, late || players == 0 ? (delayed ? now : due) : 0, now, duration)) {
                failedShow = s.id;
                failedAt = at;
                continue;
            }
            if (start != 0 && now - start >= offset(durs.length)) stop();
        }
        return changed;
    }

    /** Prochaine date d'une séance qui se répète ; sinon elle est retirée. */
    private void advance(Show s, long world) {
        if ((s.days & 0x7F) == 0) {
            shows.remove(s);
            return;
        }
        do s.next = s.after(s.next);
        while (s.next <= world);
    }

    /** {@code day} : numéro du jour dans le calendrier, {@code minute} depuis minuit. Une séance répétée commence au premier jour choisi. */
    public String addShow(String film, boolean withAds, long day, int minute, int days, boolean sell, long price, long world) {
        if (shows.size() >= MAX_SHOWS) return "Pas plus de " + MAX_SHOWS + " séances.";
        Show s = new Show();
        s.days = days & 0x7F;
        long next = day * CineTime.DAY + minute * CineTime.MINUTE;
        if (s.days != 0 && next <= world + 800 * CineTime.DAY) for (int i = 0; i < 1000 && (next <= world || !s.plays(next)); i++) next += CineTime.DAY;
        if (next <= world || next > world + 800 * CineTime.DAY) return "Choisis une heure à venir.";
        s.id = nextId++;
        s.film = film;
        s.ads = withAds;
        s.next = next;
        s.sell = sell;
        s.price = Math.max(0, Math.min(price, 1_000_000));
        shows.add(s);
        shows.sort(java.util.Comparator.comparingLong(x -> x.next));
        return "";
    }

    /** Vidéos dont un joueur présent aura besoin : la suite de la séance, puis celles des séances des 30 minutes à venir. */
    public List<String> wanted(long now, long world) {
        var out = new java.util.LinkedHashSet<String>();
        if (running()) for (int i = index(position(now)); i < queue.size(); i++) out.add(queue.get(i));
        for (Show s : shows) {
            if (!s.on || s.next > world + CineTime.world(1_800_000)) continue;
            if (s.ads) out.addAll(ads);
            out.add(s.film);
        }
        return new ArrayList<>(out);
    }

    // ------------------------------------------------------------------ lumières

    private static int[] levels(int hall, int aisle) {
        int[] v = new int[GROUPS];
        java.util.Arrays.fill(v, hall);
        v[AISLE] = aisle;
        return v;
    }

    /** Groupe d'une lampe ; celui qui a été supprimé redevient « Salle ». */
    public int group(int z) {
        return z > 0 && z < GROUPS && !groups[z].isEmpty() ? z : HALL;
    }

    /** Nouveau groupe, réglé comme la salle. Renvoie son numéro, -1 s'il n'y a plus de place. */
    public int addGroup(String name, long now) {
        name = name.strip();
        for (int z = AISLE + 1; z < GROUPS; z++) {
            if (!groups[z].isEmpty()) continue;
            groups[z] = name.isEmpty() ? "Groupe " + (z - AISLE) : name;
            for (int[] s : scenes) s[z] = s[HALL];
            from[z] = from[HALL];
            to[z] = to[HALL];
            return z;
        }
        return -1;
    }

    public void scene(Phase p, long now) {
        dim(scenes[p.ordinal()], fade * 1000, now);
        curtain = (curtains >> p.ordinal() & 1) != 0;
    }

    /** Fondu vers de nouveaux niveaux, à partir de la lumière du moment. */
    public void dim(int[] goal, int ms, long now) {
        for (int z = 0; z < GROUPS; z++) {
            from[z] = Math.round(light(z, now));
            to[z] = Mth.clamp(goal[z], 0, 100);
        }
        fadeAt = now;
        fadeMs = Math.max(1, ms);
    }

    /** Un seul groupe change ; les autres finissent le leur dans le même temps. */
    public void dim(int group, int level, int ms, long now) {
        int[] goal = to.clone();
        goal[group] = level;
        dim(goal, ms, now);
    }

    /** Niveau d'un groupe (0..100) à l'heure {@code now}. */
    public float light(int zone, long now) {
        float t = Mth.clamp((now - fadeAt) / (float) fadeMs, 0, 1);
        t = t * t * (3 - 2 * t);
        return from[zone] + (to[zone] - from[zone]) * t;
    }

    // ------------------------------------------------------------------ sauvegarde

    private static ListTag strings(List<String> l) {
        ListTag t = new ListTag();
        for (String s : l) t.add(StringTag.valueOf(s));
        return t;
    }

    private static void read(CompoundTag t, String key, List<String> out) {
        out.clear();
        for (Tag x : t.getList(key, Tag.TAG_STRING)) out.add(x.getAsString());
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("On", enabled);
        t.putString("Biz", company);
        t.putInt("Rows", rows);
        t.putInt("Cols", cols);
        t.put("Ads", strings(ads));
        ListTag l = new ListTag();
        for (Show s : shows) {
            l.add(s.save());
        }
        t.put("Shows", l);
        t.putInt("NextId", nextId);
        t.put("Queue", strings(queue));
        t.put("Durs", new LongArrayTag(durs));
        t.putBoolean("HasAds", hasAds);
        t.putLong("Start", start);
        t.putLong("Wait", waitSince);
        t.putLong("Paused", pausedAt);
        t.putLong("Begin", lastBegin);
        t.putLong("End", lastEnd);
        t.putLong("EndAt", end);
        t.putLong("EndFor", endFor);
        t.putInt("Phase", phase.ordinal());
        t.putString("Note", note);
        t.putInt("Ready", ready);
        t.putInt("Present", present);
        for (int i = 0; i < scenes.length; i++) t.putIntArray("Scene" + i, scenes[i]);
        t.put("Groups", strings(List.of(groups)));
        t.putInt("Curtains", curtains);
        t.putBoolean("Auto", auto);
        t.putBoolean("Curtain", curtain);
        t.putInt("Fade", fade);
        t.putInt("Credits", credits);
        t.putIntArray("From", from);
        t.putIntArray("To", to);
        t.putLong("FadeAt", fadeAt);
        t.putInt("FadeMs", fadeMs);
        t.putInt("Vol", volume);
        t.putInt("AdsVol", adsVolume);
        t.put("Fx", fx.save());
        t.putBoolean("Slate", slate);
        t.putIntArray("Atmos", atmos);
        t.putInt("Rumble", rumble);
        t.putBoolean("Cover", cover);
        t.putBoolean("Test", test);
        t.putString("Msg", message);
        if (webBy != null) {
            t.putString("Web", web);
            t.putUUID("WebBy", webBy);
            t.putBoolean("WebShow", webShow);
            t.putBoolean("WebClean", webClean);
            t.putString("WebName", webName);
            t.putString("WebImage", webImage);
        }
        return t;
    }

    private static void ints(CompoundTag t, String key, int[] out) {
        int[] v = t.getIntArray(key);
        for (int i = 0; i < Math.min(v.length, out.length); i++) // deux groupes seulement avant la 2.11
            out[i] = Mth.clamp(v[i], 0, 100);
    }

    public void load(CompoundTag t) {
        enabled = t.getBoolean("On");
        company = t.getString("Biz");
        rows = Mth.clamp(t.getInt("Rows"), 1, 12);
        cols = Mth.clamp(t.getInt("Cols"), 1, 16);
        read(t, "Ads", ads);
        shows.clear();
        for (Tag x : t.getList("Shows", Tag.TAG_COMPOUND)) {
            shows.add(Show.load((CompoundTag) x));
        }
        nextId = Math.max(1, t.getInt("NextId"));
        read(t, "Queue", queue);
        durs = t.getLongArray("Durs");
        if (durs.length != queue.size()) stop();
        else {
            hasAds = t.getBoolean("HasAds");
            start = t.getLong("Start");
            waitSince = t.getLong("Wait");
            pausedAt = t.getLong("Paused");
            ready = t.getInt("Ready");
            present = t.getInt("Present");
        }
        lastBegin = t.getLong("Begin");
        lastEnd = t.getLong("End");
        end = t.getLong("EndAt");
        endFor = t.getLong("EndFor");
        phase = Phase.values()[Mth.clamp(t.getInt("Phase"), 0, Phase.values().length - 1)];
        note = t.getString("Note");
        closeWeb();
        if (t.hasUUID("WebBy")) {
            web = t.getString("Web");
            webBy = t.getUUID("WebBy");
            webShow = t.getBoolean("WebShow");
            webClean = t.getBoolean("WebClean");
            webName = t.getString("WebName");
            webImage = t.getString("WebImage");
        }
        for (int i = 0; i < scenes.length; i++) ints(t, "Scene" + i, scenes[i]);
        ListTag g = t.getList("Groups", Tag.TAG_STRING);
        for (int z = AISLE + 1; z < GROUPS; z++) groups[z] = z < g.size() ? g.getString(z) : "";
        curtains = t.getInt("Curtains");
        auto = t.getBoolean("Auto");
        curtain = t.getBoolean("Curtain");
        fade = Mth.clamp(t.getInt("Fade"), 0, 30);
        credits = Mth.clamp(t.getInt("Credits"), 0, 900);
        ints(t, "From", from);
        ints(t, "To", to);
        fadeAt = t.getLong("FadeAt");
        fadeMs = Math.max(1, t.getInt("FadeMs"));
        volume = Mth.clamp(t.getInt("Vol"), 0, 100);
        adsVolume = Mth.clamp(t.getInt("AdsVol"), 0, 100);
        fx.load(t.getCompound("Fx"));
        slate = t.getBoolean("Slate");
        int[] at = t.getIntArray("Atmos"); // absent dans une salle d'avant : réglages par défaut
        if (at.length == atmos.length) for (int i = 0; i < at.length; i++) atmos[i] = Mth.clamp(at[i], 0, i == 3 ? 100 : 200);
        if (t.contains("Rumble")) rumble = Mth.clamp(t.getInt("Rumble"), 0, 100);
        cover = t.getBoolean("Cover");
        test = t.getBoolean("Test");
        message = t.getString("Msg");
    }
}

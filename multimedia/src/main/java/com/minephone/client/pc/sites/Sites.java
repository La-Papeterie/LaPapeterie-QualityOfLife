package com.minephone.client.pc.sites;

import com.minephone.client.pc.Navigateur;
import com.minephone.client.pc.PcField;
import com.minephone.client.pc.Planche;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import java.util.ArrayList;
import java.util.List;

/** Annuaire des sites du mod, et pages du navigateur : accueil, recherche, erreurs. */
public final class Sites {
    public record Entree(String hote, String nom, String desc, String icone, int haut, int bas) {}

    public static final List<Entree> TOUS = List.of(
            new Entree("minemail.fr", "MineMail", "Ta boîte mail et ton compte MineConnect", "lettre", 0xFF3B9BF0, 0xFF0F5FB0),
            new Entree("minegram.com", "MineGram", "Photos et stories de tes amis", "coeur", 0xFFF9A03F, 0xFFC1359B),
            new Entree("ants.gouv.fr", "ANTS", "Agence Nationale des Titres Sécurisés : amendes, permis, titres", "voiture", 0xFF3A3AC4, 0xFF000091),
            new Entree("info.gouv.fr", "Info.gouv", "Tes papiers d'identité : créer et consulter ta carte d'identité", "carte", 0xFF4B4BD8, 0xFF000091),
            new Entree("creditcraft.fr", "CréditCraft", "Ta banque en ligne : solde, IBAN, virements", "banque", 0xFF12B594, 0xFF0B2E4F),
            new Entree("minetravail.fr", "MineTravail", "Offres d'emploi de la ville : postule et suis tes candidatures", "mallette", 0xFFFF9A4A, 0xFFE86410),
            new Entree("admin.minetravail.fr", "MineTravail Agents", "Espace des agents de la ville : métiers, candidatures, employés", "immeuble", 0xFF2B5C86, 0xFF14213D));

    private static final Entree AUTRE = new Entree("", "Site", "", "site", 0xFF6B7C93, 0xFF465468);

    private Sites() {}

    public static Entree de(String url) {
        String h = url.contains("/") ? url.substring(0, url.indexOf('/')) : url;
        for (Entree e : TOUS) if (e.hote.equals(h)) return e;
        return AUTRE;
    }

    public static String adresse(String u) {
        u = u.trim();
        if (u.isEmpty()) return "";
        String b = u.toLowerCase();
        if (b.startsWith("https://")) b = b.substring(8);
        if (b.startsWith("http://")) b = b.substring(7);
        if (b.startsWith("www.")) b = b.substring(4);
        if (b.endsWith("/")) b = b.substring(0, b.length() - 1);
        if (b.matches("\\d+\\.\\d+\\.\\d+\\.\\d+(/.*)?")) return b;
        return !b.contains(".") || b.contains(" ") ? "recherche?q=" + u : b;
    }

    public static Page page(String url, boolean enLigne) {
        if (url.isEmpty()) return new Accueil();
        if (!enLigne) return new HorsLigne();
        if (url.startsWith("recherche?q=")) return new Recherche(url.substring(12));
        return switch (url.contains("/") ? url.substring(0, url.indexOf('/')) : url) {
            case "192.1.1.18" -> new BoxSite();
            case "minegram.com" -> new GramSite();
            case "minemail.fr" -> new MailSite();
            case "ants.gouv.fr" -> new AntsSite();
            case "info.gouv.fr" -> new GouvSite();
            case "creditcraft.fr" -> new BankSite();
            case "minetravail.fr" -> new MineTravailSite(false);
            case "admin.minetravail.fr" -> new MineTravailSite(true);
            default -> new Introuvable(url);
        };
    }

    private static List<Entree> cherche(String q) {
        String b = q.toLowerCase();
        List<Entree> l = new ArrayList<>();
        for (Entree e : TOUS) {
            String tout = (e.nom + " " + e.desc + " " + e.hote).toLowerCase();
            boolean ok = tout.contains(b) || b.contains(e.nom.toLowerCase());
            for (String mot : b.split(" ")) ok |= mot.length() > 2 && tout.contains(mot);
            if (ok) l.add(e);
        }
        return l;
    }

    /** Résultat : pastille du site, adresse, titre et description ; rend le bas. */
    private static float resultat(Page p, Entree e, float x, float y, float w) {
        Toile t = p.t;
        float k = p.ui.anim("s" + e.hote, p.ui.zone("s" + e.hote, x, y, w, 96, () -> p.n.va(e.hote)));
        if (k > .02f) t.rond(x - 12, y, w + 24, 96, 14, Toile.voile(Planche.TEXTE, .045f * k));
        Planche.tuile(t, e.icone, e.haut, e.bas, x, y + 16, 40);
        t.texte(e.nom, x + 54, y + 26, 16, 500, Planche.TEXTE);
        t.texte("https://" + e.hote, x + 54, y + 46, 15, 400, 0xFF1D7A3C);
        t.texte(e.nom + " · " + t.coupe(e.desc, 19, 500, w - 200), x, y + 76, 19, 500, 0xFF1A3FBF);
        return y + 108;
    }

    private static final class Accueil extends Page {
        private final PcField q = new PcField("Rechercher sur le web").max(100);

        @Override public String titre() { return "Nouvel onglet"; }

        @Override
        protected float dessine(float x, float y, float w, float h) {
            boolean mob = etroit(w);
            t.degrade(x, y, w, Math.max(h, 700), 0xFFEAF2FF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFF3EDFF);
            float cx = x + w / 2, ty = y + (mob ? 70 : h * .2f), taille = mob ? 44 : 60;
            float lw = t.largeur("Mine", taille, 600), tot = lw + t.largeur("Search", taille, 600);
            t.texte("Mine", cx - tot / 2, ty, taille, 600, 0xFF1F6FE5);
            t.texte("Search", cx - tot / 2 + lw, ty, taille, 600, 0xFF12A67E);
            q.onEnter = v -> n.va(v);
            float sw = Math.min(680, w - 32), sy = ty + (mob ? 46 : 62);
            t.ombre(cx - sw / 2, sy + 4, sw, 56, 28, 18, 0x24203050);
            t.rond(cx - sw / 2, sy, sw, 56, 28, n.foyer == q ? Planche.BLEU : 0xFFD9E0EC);
            t.rond(cx - sw / 2 + 1.5f, sy + 1.5f, sw - 3, 53, 26.5f, 0xFFFFFFFF);
            ui.zone("q", cx - sw / 2, sy, sw, 56, () -> n.foyer = q);
            t.icone("chercher", cx - sw / 2 + 32, sy + 28, 24, 2.1f, Planche.DOUX);
            boolean on = n.foyer == q;
            t.texte(q.value.isEmpty() && !on ? q.placeholder : q.value + (on && ui.temps % 1 < .55f ? "|" : ""), cx - sw / 2 + 58, sy + 28, 20, 400, q.value.isEmpty() && !on ? Planche.PALE : Planche.TEXTE);
            float cw = mob ? (w - 24) / 3 : 132, by = sy + 100;
            int parL = Math.max(1, Math.min(TOUS.size(), (int) ((w - 20) / cw)));
            for (int i = 0; i < TOUS.size(); i++) {
                Entree e = TOUS.get(i);
                int ligne = i / parL, dans = Math.min(parL, TOUS.size() - ligne * parL);
                float bx = cx - dans * cw / 2 + i % parL * cw, cy = by + ligne * 134;
                float k = ui.anim("a" + i, ui.zone("a" + i, bx + 4, cy, cw - 8, 126, () -> n.va(e.hote)));
                if (k > .02f) t.rond(bx + 4, cy, cw - 8, 126, 16, Toile.voile(Planche.TEXTE, .05f * k));
                t.ombre(bx + cw / 2 - 28, cy + 18, 56, 56, 14, 10, 0x30203050);
                Planche.tuile(t, e.icone, e.haut, e.bas, bx + cw / 2 - 28, cy + 14 - 2 * k, 56);
                List<String> l = t.lignes(e.nom, 16, 500, cw - 14);
                for (int j = 0; j < Math.min(2, l.size()); j++) t.centre(l.get(j), bx + cw / 2, cy + 90 + j * 19, 16, 500, Planche.TEXTE);
            }
            return by + (TOUS.size() + parL - 1) / parL * 134 + 30;
        }
    }

    private static final class Recherche extends Page {
        private final String q;
        Recherche(String q) { this.q = q; }
        @Override public String titre() { return q + " - MineSearch"; }

        @Override
        protected float dessine(float x, float y, float w, float h) {
            t.rect(x, y, w, Math.max(h, 900), 0xFFFFFFFF);
            float m = marge(w, 860), ix = x + m, iw = w - 2 * m;
            float fin = t.texte("Mine", ix, y + 46, 28, 600, 0xFF1F6FE5);
            t.texte("Search", fin, y + 46, 28, 600, 0xFF12A67E);
            List<Entree> l = cherche(q);
            t.texte(l.isEmpty() ? "Aucun résultat pour « " + q + " ». Sites de la ville :" : l.size() + (l.size() > 1 ? " résultats" : " résultat") + " pour « " + q + " »", ix, y + 86, 17, 400, Planche.DOUX);
            y += 112;
            for (Entree e : l.isEmpty() ? TOUS : l) y = resultat(this, e, ix, y, iw);
            return y + 20;
        }
    }

    private static final class HorsLigne extends Page {
        @Override public String titre() { return "Pas de connexion"; }

        @Override
        protected float dessine(float x, float y, float w, float h) {
            t.rect(x, y, w, Math.max(h, 500), 0xFFFFFFFF);
            float m = marge(w, 620), ix = x + m, iw = w - 2 * m;
            t.icone("horsligne", ix + 34, y + 100, 68, 1.8f, Planche.PALE);
            t.texte(t.coupe("Pas de connexion Internet", 30, 600, iw), ix, y + 172, 30, 600, Planche.TEXTE);
            float b = n.texte("Relie l'appareil au Wi-Fi : Paramètres, Réseau et Internet. La clé est écrite sur l'étiquette de la box (clic droit sur la box).", ix, y + 200, iw, Planche.DOUX) + 14;
            if (n.ordi() != null) n.bouton("reseau", "Ouvrir les paramètres réseau", ix, b, 280, 44, 0, () -> n.ordi().openApp("network"));
            return b + 80;
        }
    }

    private static final class Introuvable extends Page {
        private final String url;
        Introuvable(String url) { this.url = url; }
        @Override public String titre() { return url; }

        @Override
        protected float dessine(float x, float y, float w, float h) {
            t.rect(x, y, w, Math.max(h, 900), 0xFFFFFFFF);
            float m = marge(w, 860), ix = x + m, iw = w - 2 * m;
            t.texte(t.coupe("Impossible d'atteindre cette page", 30, 600, iw), ix, y + 60, 30, 600, Planche.TEXTE);
            y = n.texte("Vérifie l'orthographe de « " + url + " ». Sites disponibles :", ix, y + 90, iw, Planche.DOUX) + 16;
            for (Entree e : TOUS) y = resultat(this, e, ix, y, iw);
            return y + 20;
        }
    }
}

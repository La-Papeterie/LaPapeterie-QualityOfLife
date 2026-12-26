package com.cinematv;

import java.text.Normalizer;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chaînes de la TNT (numéros de l'Arcom depuis le 6 juin 2025). Chacune ouvre la page de direct officielle de son éditeur, dans le navigateur du joueur :
 * certaines demandent un compte gratuit ({@link Service}), une seule fois pour toutes les télés du joueur. Une télé réglée sur une chaîne a l'adresse « tnt:6 ».
 */
public final class Tnt {
    /** @param noms autres façons de la dire, sans accents, séparées par « | » ; {@code compte} : l'éditeur demande de se connecter. */
    public record Chaine(int numero, String nom, String noms, int couleur, boolean compte, String url) {
        public Service service() {
            for (Service s : SERVICES) if (url.startsWith(s.accueil)) return s;
            return null;
        }
    }

    /** Plateforme d'un groupe : un compte pour toutes ses chaînes. {@code connexion} vide : elle se fait depuis la page du direct. */
    public record Service(String nom, String noms, int couleur, String accueil, String connexion) {}

    public static final List<Service> SERVICES = List.of(
            new Service("M6+", "m6 plus|m six plus", 0xE4003A, "https://www.m6.fr/", "https://www.m6.fr/connexion"),
            new Service("TF1+", "tf1 plus|tf un plus|t f 1 plus|t f un plus", 0x1F3FD1, "https://www.tf1.fr/", "https://www.tf1.fr/compte/connexion"),
            new Service("France TV", "france tv|france television|france televisions|france t v", 0xE0322F, "https://www.france.tv/", "https://www.france.tv/connexion/"),
            new Service("RMC+", "rmc plus|r m c plus", 0x7B2CBF, "https://www.rmcplus.fr/", ""));

    /** Page ouverte dans l'espace commun du navigateur, et non dans celui de la télé : la connexion vaut alors partout, et reste d'une partie à l'autre. */
    public static boolean commun(String url) { return de(url) != null || SERVICES.stream().anyMatch(s -> url.startsWith(s.accueil)); }

    public static final List<Chaine> CHAINES = List.of(
            new Chaine(1, "TF1", "tf1|tf un|t f 1|t f un|la une", 0x1F3FD1, true, "https://www.tf1.fr/tf1/direct"),
            new Chaine(2, "France 2", "france 2|france deux|la deux", 0xE0322F, true, "https://www.france.tv/france-2/direct.html"),
            new Chaine(3, "France 3", "france 3|france trois|la trois", 0x2478D0, true, "https://www.france.tv/france-3/direct.html"),
            new Chaine(4, "France 4", "france 4|france quatre|la quatre", 0x8A3CC4, true, "https://www.france.tv/france-4/direct.html"),
            new Chaine(5, "France 5", "france 5|france cinq|la cinq", 0x1F9D55, true, "https://www.france.tv/france-5/direct.html"),
            new Chaine(6, "M6", "m6|m six|la six", 0x3A3F4A, true, "https://www.m6.fr/m6/direct"),
            new Chaine(7, "Arte", "arte|la sept", 0xF2552C, false, "https://www.arte.tv/fr/direct/"),
            new Chaine(8, "LCP - Public Sénat", "lcp|l c p|public senat|la chaine parlementaire", 0x7A1F3D, false, "https://www.publicsenat.fr/direct"),
            new Chaine(9, "W9", "w9|w neuf|double v 9|double v neuf", 0xD8429B, true, "https://www.m6.fr/w9/direct"),
            new Chaine(10, "TMC", "tmc|t m c", 0x0F8FBF, true, "https://www.tf1.fr/tmc/direct"),
            new Chaine(11, "TFX", "tfx|t f x", 0xE8641F, true, "https://www.tf1.fr/tfx/direct"),
            new Chaine(12, "Gulli", "gulli|goulli|gully", 0x37A93C, true, "https://www.m6.fr/gulli/direct"),
            new Chaine(13, "BFM TV", "bfm|bfm tv|b f m|b f m tv|bfmtv", 0x0B4EA2, false, "https://www.bfmtv.com/en-direct/"),
            new Chaine(14, "CNews", "cnews|c news|ces news|c'news", 0xC4161C, false, "https://www.cnews.fr/le-direct"),
            new Chaine(15, "LCI", "lci|l c i", 0x1B2A6B, false, "https://www.tf1info.fr/direct/"),
            new Chaine(16, "franceinfo", "franceinfo|france info", 0xE5A900, false, "https://www.franceinfo.fr/en-direct/tv.html"),
            new Chaine(17, "CStar", "cstar|c star|ces stars", 0x2B2B33, true, "https://www.canalplus.com/chaines/cstar/"),
            new Chaine(18, "T18", "t18|t dix huit|t 18", 0x0E7C86, false, "https://t18.fr/direct"),
            new Chaine(19, "NOVO19", "novo19|novo 19|novo dix neuf", 0x5A2BE0, false, "https://novo19.ouest-france.fr/player/novo19"),
            new Chaine(20, "TF1 Séries Films", "tf1 series films|tf un series films|series films", 0x3F6BE8, true, "https://www.tf1.fr/tf1-series-films/direct"),
            new Chaine(21, "L'Équipe", "l equipe|equipe", 0xD5001C, false, "https://www.lequipe.fr/tv/en-direct/"),
            new Chaine(22, "6ter", "6ter|six ter|sister", 0x8BC34A, true, "https://www.m6.fr/6ter/direct"),
            new Chaine(23, "RMC Story", "rmc story|r m c story", 0x7B2CBF, true, "https://www.rmcplus.fr/direct/rmc_story"),
            new Chaine(24, "RMC Découverte", "rmc decouverte|r m c decouverte", 0x0077B6, true, "https://www.rmcplus.fr/direct/rmc_decouverte"),
            new Chaine(25, "RMC Life", "rmc life|r m c life", 0xE36397, true, "https://www.rmcplus.fr/direct/rmc_life"));

    private Tnt() {}

    /** Chaîne d'une adresse « tnt:6 », ou null. */
    public static Chaine de(String url) { return url != null && url.matches("tnt:\\d{1,2}") ? numero(Integer.parseInt(url.substring(4))) : null; }

    public static Chaine numero(int n) { return n >= 1 && n <= CHAINES.size() ? CHAINES.get(n - 1) : null; }

    /** Chaîne suivante (+1) ou précédente (-1), en boucle. */
    public static Chaine voisine(Chaine c, int pas) { return CHAINES.get(Math.floorMod((c == null ? pas > 0 ? -1 : 0 : c.numero - 1) + pas, CHAINES.size())); }

    // ---------------------------------------------------------------- à la voix

    /** Ce que Lumi doit faire de la télé. {@code quoi} : url, allume, eteins, pas (chaîne d'à côté), volume (à ajouter), son (à régler), muet, pause. */
    public record Ordre(String quoi, String url, int valeur, String dit) {}

    private static final String TELE = "(?:tele|teles|television|televiseur|tv|ecran)";
    private static final Pattern SUR_TELE = Pattern.compile(" (?:sur|a|dans|de|avec) (?:la |l |le |ma |mon )?" + TELE + "\\b.*$");
    private static final Pattern CHOIX = Pattern.compile("^(?:mets|met|mettre|mais|passe|passer|lance|lancer|va|regarde|regarder|change|zappe|ouvre|affiche|je veux(?: voir| regarder)?)(?: moi)?(?: pour)?(?: sur)? (.+)$");
    private static final String[] NOMBRES = {"zero", "une?", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix", "onze", "douze", "treize", "quatorze", "quinze", "seize", "dix sept", "dix huit", "dix neuf", "vingt", "vingt (?:et )?une?", "vingt deux", "vingt trois", "vingt quatre", "vingt cinq"};

    private static int nombre(String s) {
        if (s.matches("\\d{1,2}")) return Integer.parseInt(s);
        for (int i = 0; i < NOMBRES.length; i++) if (s.matches(NOMBRES[i])) return i;
        return -1;
    }

    /** Phrase en minuscules, sans accents ni ponctuation. Null : ce n'est pas pour la télé (une vidéo à diffuser, une musique…). */
    public static Ordre ordre(String c) {
        boolean tele = c.matches(".*\\b" + TELE + "\\b.*");
        if (tele && c.matches("^(allume|allumer|rallume|demarre) .*")) return new Ordre("allume", "", 0, "J'allume la télé.");
        if (tele && c.matches("^(eteins|eteint|eteindre|coupe|arrete) (la |l |le |ma )?" + TELE + ".*")) return new Ordre("eteins", "", 0, "J'éteins la télé.");
        if (tele && c.matches(".*\\b(coupe|mute)\\b.*\\b(son|volume)\\b.*")) return new Ordre("muet", "", 0, "Son de la télé coupé.");
        if (tele && c.matches(".*\\b(son|volume)\\b.*")) {
            Matcher m = Pattern.compile("\\b(?:a )(\\d{1,3})\\b").matcher(c);
            if (m.find()) return new Ordre("son", "", Math.min(100, Integer.parseInt(m.group(1))), "Télé à " + m.group(1) + " pour cent.");
            if (c.matches(".*\\b(monte|augmente|plus fort|hausse)\\b.*")) return new Ordre("volume", "", 15, "Je monte le son de la télé.");
            if (c.matches(".*\\b(baisse|diminue|moins fort)\\b.*")) return new Ordre("volume", "", -15, "Je baisse le son de la télé.");
        }
        if (tele && c.matches(".*\\b(pause|reprends|remets la lecture)\\b.*")) return new Ordre("pause", "", 0, "D'accord.");
        if (c.matches(".*\\bchaine (suivante|d apres|du dessus)\\b.*")) return new Ordre("pas", "", 1, "Chaîne suivante.");
        if (c.matches(".*\\bchaine (precedente|d avant|du dessous)\\b.*")) return new Ordre("pas", "", -1, "Chaîne précédente.");
        Matcher m = CHOIX.matcher(c);
        if (!m.matches()) return null;
        String q = SUR_TELE.matcher(m.group(1)).replaceFirst("").trim();
        if (q.matches("(la )?(tnt|t n t|" + TELE + ")")) return new Ordre("url", "tvos:tnt", 0, "Voilà les chaînes.");
        if (tele || m.group(1).startsWith("youtube tv")) { // une appli de la télé
            String app = q.replaceFirst("^(l |la |le )?(appli|application) ", "");
            if (app.matches("you ?tube( tv)?")) return new Ordre("url", "https://www.youtube.com/tv", 0, "Je lance YouTube sur la télé.");
            if (app.matches("twitch|touitch")) return new Ordre("url", "https://www.twitch.tv", 0, "Je lance Twitch sur la télé.");
            if (app.matches("pape ?flix|papet flix")) return new Ordre("url", "tvos:papeflix", 0, "Je lance Papeflix sur la télé.");
            if (app.matches("daily ?motion")) return new Ordre("url", "https://www.dailymotion.com", 0, "Je lance Dailymotion sur la télé.");
            if (app.matches("(l )?accueil|(le )?menu")) return new Ordre("url", "tvos:home", 0, "Accueil de la télé.");
        }
        for (Service x : SERVICES) for (String nom : x.noms.split("\\|")) if (q.equals(nom)) return new Ordre("url", x.accueil, 0, "J'ouvre " + x.nom + ".");
        boolean chaine = q.matches("^(la |l )?(chaine|numero|canal)\\b.*");
        String n = q.replaceFirst("^(la |le |l )?(chaine|numero|canal)( numero)? ", "");
        for (Chaine x : CHAINES) for (String nom : x.noms.split("\\|")) if (n.equals(nom) || n.equals("la " + nom)) return choix(x);
        // « la 12 », « la chaîne 12 » ; « mets 12 » tout court est trop vague
        int k = nombre(n.replaceFirst("^la ", ""));
        return k > 0 && (chaine || n.startsWith("la ") || tele) && numero(k) != null ? choix(numero(k)) : null;
    }

    private static Ordre choix(Chaine c) { return new Ordre("url", "tnt:" + c.numero, 0, "Je mets " + c.nom + "."); }

    static String plat(String s) { return Normalizer.normalize(s.toLowerCase(), Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("[^a-z0-9]+", " ").trim(); }
}

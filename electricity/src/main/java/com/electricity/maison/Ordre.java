package com.electricity.maison;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Phrase dite à Lumi pour la maison : « allume la lumière du salon », « ferme les volets à moitié », « éteins tout à 23 heures ».
 * Phrase en minuscules, sans accents ni ponctuation. Sans classe de Minecraft : testable seul.
 */
public final class Ordre {
    public static final int SANS_HEURE = Integer.MIN_VALUE;

    /** « lamp », « shutter », « outlet ». */
    public String genre = "";
    /** Groupe ou appareil nommé ; vides : à deviner d'après la place du joueur. */
    public String groupe = "", appareil = "";
    public boolean partout, stop, once;
    public Boolean on;
    /** Valeurs de 0 à 100, ou null. {@code delta} : un peu plus, un peu moins. */
    public Integer bri, open, delta, rgb, kelvin;
    /** Minute de la journée, {@link Programme#LEVER}, {@link Programme#COUCHER}, ou {@link #SANS_HEURE}. */
    public int heure = SANS_HEURE;

    private Ordre() {}

    private static final Map<String, Integer> COULEURS = Map.ofEntries(Map.entry("rouge", 0xFF2020), Map.entry("orange", 0xFF7A1A), Map.entry("jaune", 0xFFD21A), Map.entry("vert", 0x20E040), Map.entry("verte", 0x20E040), Map.entry("bleu", 0x2A5BFF),
            Map.entry("bleue", 0x2A5BFF), Map.entry("turquoise", 0x18D8D0), Map.entry("cyan", 0x18D8D0), Map.entry("violet", 0x9B2BFF), Map.entry("violette", 0x9B2BFF), Map.entry("rose", 0xFF4FA0), Map.entry("mauve", 0xB070FF));
    private static final String[] UNITES = {"zero", "un", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix", "onze", "douze", "treize", "quatorze", "quinze", "seize"};
    private static final String[] DIZAINES = {"", "", "vingt", "trente", "quarante", "cinquante", "soixante"};

    /** Nombre de 0 à 100, en chiffres ou en lettres, ou -1. */
    public static int nombre(String s) {
        s = s.trim().replaceAll("^(une)$", "un");
        if (s.matches("\\d{1,3}")) return Integer.parseInt(s);
        if (s.equals("cent")) return 100;
        for (int n = 0; n < 100; n++) if (lettres(n).equals(s.replace(" et ", " ")) || n > 20 && n % 10 == 1 && s.equals(lettres(n - 1) + " et une")) return n;
        return -1;
    }

    private static String lettres(int n) {
        if (n <= 16) return UNITES[n];
        if (n < 20) return "dix " + UNITES[n - 10];
        if (n >= 80) return n == 80 ? "quatre vingt" : "quatre vingt " + lettres(n - 80);
        if (n >= 60) return n == 60 ? "soixante" : "soixante " + lettres(n - 60);
        return DIZAINES[n / 10] + (n % 10 == 0 ? "" : " " + UNITES[n % 10]);
    }

    private static final String MOT = "(?:\\d{1,3}|zero|une?|deux|trois|quatre|cinq|six|sept|huit|neuf|dix|onze|douze|treize|quatorze|quinze|seize|vingts?|trente|quarante|cinquante|soixante|cent)", NB = "(" + MOT + "(?: (?:et )?" + MOT + "){0,3})";
    private static final Pattern HEURE = Pattern.compile("\\b(?:a|vers|pour) (?:" + NB + " (?:heures?|h)\\b(?: (et demie?|et quart|moins le quart|" + NB + "(?! pour ?cent)))?|(midi|minuit)\\b)"), SOLEIL = Pattern.compile("\\b(?:au |a |quand le |le )?(coucher|lever|couche|leve)(?: du| de)? soleil\\b|\\bau (coucher|lever) (?:du )?soleil\\b|\\bquand (?:le )?soleil se (couche|leve)\\b|\\b(?:quand il fait|a la tombee de la) nuit\\b");
    private static final Pattern POURCENT = Pattern.compile("\\b(?:a )?" + NB + " ?(?:pour ?cents?|%)");

    /** Rend null si la phrase ne parle pas de la maison. {@code groupes} et {@code appareils} : leurs noms, sous la même forme que la phrase. */
    public static Ordre lit(String c, List<String> groupes, List<String> appareils) {
        if (c.matches(".*\\b(teles?|television|tv|ecran|musique|lampe torche|torche|flash)\\b.*")) return null;
        Ordre o = new Ordre();
        String s = " " + c.replaceAll("\\b(s il te plait|stp|merci|maintenant)\\b", " ").replaceAll("\\s+", " ").trim() + " ";
        // Heure d'abord, pour que ses chiffres ne passent pas pour une intensité
        Matcher m = SOLEIL.matcher(s);
        if (m.find()) {
            o.heure = m.group().contains("lev") ? Programme.LEVER : Programme.COUCHER;
            s = s.substring(0, m.start()) + " " + s.substring(m.end());
        } else if ((m = HEURE.matcher(s)).find()) {
            int h = m.group(4) != null ? m.group(4).equals("midi") ? 12 : 0 : nombre(m.group(1)), min = 0;
            String r = m.group(2);
            if (r != null) min = r.startsWith("et demi") ? 30 : r.equals("et quart") ? 15 : r.equals("moins le quart") ? -15 : nombre(r);
            if (h < 0 || h > 24 || min > 59) return null;
            s = s.substring(0, m.start()) + " " + s.substring(m.end());
            // « 8 heures du soir », « 3 heures de l'après-midi », ou « tous les soirs à 10 heures »
            if (h < 12 && s.matches(".*\\b(du soir|de l apres midi|(tous les|ce|chaque) soirs?|chaque apres midi)\\b.*")) h += 12;
            o.heure = Math.floorMod(h * 60 + min, 1440);
            s = s.replaceAll("\\b(du soir|du matin|de l apres midi)\\b", " ");
        }
        boolean toujours = s.matches(".*\\b(tous les|toutes les|chaque) (jours?|soirs?|matins?|nuits?)\\b.*");
        o.once = o.heure != SANS_HEURE && !toujours;
        s = s.replaceAll("\\b(tous les|toutes les|chaque|ce|cette) (jours?|soirs?|matins?|nuits?)\\b", " ").replaceAll("\\s+", " ");

        o.groupe = trouve(s, groupes);
        o.appareil = trouve(s, appareils);
        o.partout = s.matches(".*\\b(tout|toute|toutes|tous|partout)\\b.*");
        boolean volet = s.matches(".*\\b(volets?|stores?|voler|volaient?)\\b.*"), prise = s.matches(".*\\bprises?\\b.*");
        boolean lumiere = s.matches(".*\\b(lumieres?|lampes|eclairages?|ampoules?|led)\\b.*") || s.contains(" lampe ") && (!o.groupe.isEmpty() || !o.appareil.isEmpty());
        boolean allume = s.matches(".*\\b(allumer?|allumes|rallume)\\b.*"), eteins = s.matches(".*\\b(eteins?|eteint|eteindre|eteigne|etain)\\b.*");
        o.genre = volet ? "shutter" : prise ? "outlet" : lumiere || (allume || eteins) && (!o.groupe.isEmpty() || !o.appareil.isEmpty() || o.partout) ? "lamp" : "";
        Integer couleur = null;
        for (var e : COULEURS.entrySet()) if (s.contains(" en " + e.getKey() + " ") || s.contains(" couleur " + e.getKey() + " ") || s.contains(" lumiere " + e.getKey() + " ")) couleur = e.getValue();
        if (o.genre.isEmpty() && couleur != null && !o.groupe.isEmpty()) o.genre = "lamp"; // « mets le salon en bleu »
        if (o.genre.isEmpty()) return null;

        int valeur = -1;
        if ((m = POURCENT.matcher(s)).find()) valeur = nombre(m.group(1));
        else if (s.matches(".*\\ba (la )?moitie\\b.*")) valeur = 50;
        else if (s.matches(".*\\baux? trois quarts?\\b.*")) valeur = 75;
        else if (s.matches(".*\\bau quart\\b.*")) valeur = 25;
        if (valeur > 100) valeur = 100;

        if (volet) {
            boolean ferme = s.matches(".*\\b(ferme|fermer|fermes|baisse|baisser|descends?|descendre)\\b.*"), ouvre = s.matches(".*\\b(ouvre|ouvrir|ouvres|leve|lever|remonte|remonter|monte|monter)\\b.*");
            if (s.matches(".*\\b(stop|stoppe|arrete|arreter)\\b.*")) o.stop = true;
            else if (valeur >= 0) o.open = ferme ? 100 - valeur : valeur; // « fermé à 30 % » laisse 70 % d'ouverture
            else if (ferme || ouvre) o.open = ferme ? 0 : 100;
            else return null;
            return o;
        }
        if (prise) {
            if (eteins || s.matches(".*\\b(coupe|couper|arrete|debranche|desactive)\\b.*")) o.on = false;
            else if (allume || s.matches(".*\\b(active|remets|mets en marche|branche|demarre)\\b.*")) o.on = true;
            else return null;
            return o;
        }
        if (eteins || s.matches(".*\\bcoupe\\b.*")) {
            o.on = false;
            return o;
        }
        if (valeur == 0) {
            o.on = false;
            return o;
        }
        if (valeur > 0) o.bri = valeur;
        if (couleur != null) o.rgb = couleur;
        else if (s.matches(".*\\bblanc(he)? froide?\\b.*")) o.kelvin = 6000;
        else if (s.matches(".*\\bblanc(he)?( chaude?)?\\b.*")) o.kelvin = 2700;
        if (o.bri == null) {
            if (s.matches(".*\\b(tamise|tamisee|tamiser)\\b.*")) o.bri = 25;
            else if (s.matches(".*\\b(a fond|au maximum|au max)\\b.*")) o.bri = 100;
            else if (s.matches(".*\\b(baisse|baisser|diminue|moins fort|moins de)\\b.*")) o.delta = -25;
            else if (s.matches(".*\\b(monte|augmente|plus fort|plus de)\\b.*")) o.delta = 25;
        }
        if (allume || o.bri != null || o.rgb != null || o.kelvin != null) o.on = true;
        return o.on == null && o.delta == null ? null : o;
    }

    /** Le plus long des noms présents dans la phrase. */
    private static String trouve(String s, List<String> noms) {
        String best = "";
        for (String n : noms) if (n.length() > best.length() && n.length() > 1 && s.contains(" " + n + " ")) best = n;
        return best;
    }
}

package com.minephone.lumi;

import java.text.Normalizer;
import java.util.List;
import java.util.Set;

/**
 * « Lumi » a-t-il vraiment été dit ? L'écoute guidée n'a qu'un petit vocabulaire : elle ramène n'importe quoi à « Lumi »
 * (« la lumière », « lui mis », « tu l'humilies »). On ne la croit que si le mot ouvre la phrase et si l'écoute libre n'a pas entendu
 * un vrai mot au même moment. Réglé sur 450 phrases dites par la voix de synthèse (ReveilTest).
 */
public final class Reveil {
    /** Un mot entendu, avec sa place dans le temps (secondes) et la confiance du modèle. */
    public record Mot(String mot, double debut, double fin, double sur) {}

    /** Ce qui peut précéder « Lumi ». */
    private static final Set<String> AVANT = Set.of("dis", "dit", "hey", "he", "eh", "ok", "et", "alors", "bon", "salut", "bonjour", "coucou", "merci", "euh", "ah", "oh", "non", "oui", "dix");
    /** Mots courants qui sonnent comme « Lumi ». */
    private static final Set<String> SOSIES = Set.of("lui", "lumiere", "lumieres", "lundi", "mis", "limite", "lumineux", "mille", "minuit", "mime");
    private static final double SUR = .85, LIBRE = .8, PAUSE = .3;

    private Reveil() {}

    /** Instant où finit « Lumi », ou -1. {@code guide} et {@code libre} : les deux écoutes, sur la même horloge. */
    public static double cherche(List<Mot> guide, List<Mot> libre) {
        for (int i = 0; i < guide.size(); i++) {
            Mot w = guide.get(i);
            if (w.mot.equals("lumi") && w.sur >= SUR && ouvre(guide, i) && !dement(guide, i, libre)) return w.fin;
        }
        return -1;
    }

    /** Rien d'autre qu'un « dis », « hey »… juste avant ; ou un silence. */
    private static boolean ouvre(List<Mot> g, int i) {
        double debut = g.get(i).debut;
        for (int k = i - 1; k >= 0 && debut - g.get(k).fin < PAUSE; k--) {
            if (!AVANT.contains(plat(g.get(k).mot))) return false;
            debut = g.get(k).debut;
        }
        return true;
    }

    /** L'écoute libre a entendu, avec assurance, un autre mot à cette place, ou une phrase déjà commencée. */
    private static boolean dement(List<Mot> g, int i, List<Mot> libre) {
        Mot w = g.get(i);
        boolean appel = i > 0 && w.debut - g.get(i - 1).fin < PAUSE && g.get(i - 1).sur >= .9 && Set.of("dis", "hey", "ok").contains(plat(g.get(i - 1).mot)); // « Dis Lumi » : presque sûr
        for (Mot f : libre) {
            String p = plat(f.mot);
            if (AVANT.contains(p) || proche(p)) continue;
            double commun = Math.min(f.fin, w.fin) - Math.max(f.debut, w.debut), ecart = w.debut - f.fin;
            if (f.sur >= LIBRE && commun > .5 * Math.min(f.fin - f.debut, w.fin - w.debut) && (!appel || p.matches("(lumi|umi|limi|lundi).*"))) return true;
            if (f.sur >= .9 && p.length() > 2 && ecart >= 0 && ecart < PAUSE - .1) return true;
        }
        return false;
    }

    /** Pendant la phrase, sans confiance ni horloge : sert seulement à montrer qu'elle écoute. */
    public static boolean debut(String guide, String libre) {
        int n = 0;
        for (String m : guide.split(" ")) {
            if (m.equals("lumi")) {
                for (String f : libre.split(" ")) if (n-- <= 0 && SOSIES.contains(plat(f))) return false;
                return true;
            }
            if (!AVANT.contains(plat(m))) return false;
            n++;
        }
        return false;
    }

    private static boolean proche(String p) {
        if (SOSIES.contains(p)) return false;
        p = p.replace('y', 'i').replace("h", "").replaceAll("(.)\\1", "$1");
        return p.startsWith("lum") || p.startsWith("loum") || p.length() <= 6 && ecart(p, "lumi") <= 2;
    }

    /** Minuscules sans accents ni ponctuation. */
    static String plat(String s) { return Normalizer.normalize(s.toLowerCase(), Normalizer.Form.NFD).replaceAll("[^a-z0-9]", ""); }

    private static int ecart(String a, String b) {
        int[] p = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) p[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int[] c = new int[b.length() + 1];
            c[0] = i;
            for (int j = 1; j <= b.length(); j++) c[j] = Math.min(Math.min(c[j - 1] + 1, p[j] + 1), p[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
            p = c;
        }
        return p[b.length()];
    }
}

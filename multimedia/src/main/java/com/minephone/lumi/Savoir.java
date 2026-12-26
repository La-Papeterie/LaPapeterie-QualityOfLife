package com.minephone.lumi;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Ce que Lumi sait de la ville : les livres de formation et quelques repères, cherchés par mots. */
public final class Savoir {
    public record Passage(String titre, String texte) {}
    /** {@code score} : part du sens de la question retrouvée, de 0 à 1. */
    public record Trouve(Passage passage, double score) {}

    private static final Set<String> VIDES = new HashSet<>(Arrays.asList(("a ai as au aux avec c ca ce ces cette comment combien d dans de des dis doit donc du elle en est et etre fait faire faut il ils j je l la le les leur lui ma mais me mes mon n ne nous on ou par pas peut peux plus pour pourquoi "
            + "q qu quand que quel quelle quelles quels qui quoi s sa se ses si son sont sur t ta te tes toi ton tu un une va vers veux vous y sert servir utilise utiliser marche fonctionne explique moi dire sais").split(" ")));

    private final List<Passage> passages;
    private final List<Set<String>> mots = new ArrayList<>();
    private final Map<String, Integer> frequence = new HashMap<>();

    public Savoir(List<Passage> passages) {
        this.passages = passages;
        for (Passage p : passages) {
            Set<String> m = racines(p.titre + " " + p.texte);
            mots.add(m);
            for (String s : m) frequence.merge(s, 1, Integer::sum);
        }
    }

    /** Livre de formation : « # Titre », « == Chapitre », puis des lignes « 1. objet | texte », « ! texte », « * texte »… */
    public static List<Passage> livre(String texte) {
        List<Passage> l = new ArrayList<>();
        String livre = "", chapitre = "";
        StringBuilder b = new StringBuilder();
        for (String s : (texte + "\n== ").split("\r?\n")) {
            if (s.startsWith("# ")) livre = s.substring(2).split("\\|")[0].strip();
            else if (s.startsWith("==")) {
                if (!b.isEmpty()) l.add(new Passage(livre + ", " + chapitre, b.toString().strip()));
                b.setLength(0);
                chapitre = s.substring(2).strip();
            } else if (!s.startsWith("@") && !s.isBlank()) {
                String t = s.replaceFirst("^([0-9]+\\.|[>!?*])\\s*", "");
                int k = t.indexOf('|');
                if (k >= 0 && t.substring(0, k).contains(":")) t = t.substring(k + 1);
                t = t.replaceAll("\\[[^\\]]*\\]", "").replace("« » »", "la flèche"); // touches et boutons, illisibles à voix haute
                b.append(t.strip()).append(t.strip().matches(".*[.!?]") ? " " : ". ");
                if (b.length() > 420) { // un passage reste court : c'est ce qu'elle lira
                    l.add(new Passage(livre + ", " + chapitre, b.toString().strip()));
                    b.setLength(0);
                }
            }
        }
        return l;
    }

    static String plat(String s) { return Normalizer.normalize(s.toLowerCase(), Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("[^a-z0-9]+", " ").strip(); }

    /** Mots utiles, réduits à leur début : « branches », « brancher » et « branchement » se rejoignent. */
    static Set<String> racines(String s) {
        Set<String> r = new HashSet<>();
        for (String m : plat(s).split(" ")) if (m.length() > 1 && !VIDES.contains(m)) r.add(m.length() > 5 ? m.substring(0, 5) : m.replaceFirst("(es|s|x)$", ""));
        return r;
    }

    /** « Comment… », « à quoi sert… » : une question pour les livres, pas un trajet à lancer. {@code q} sans accents. */
    public static boolean explication(String q) {
        return q.matches("^(comment|pourquoi|a quoi|qu est ce|c est quoi|explique|quand|que faire|quoi faire|que faut il|quel|quelle)\\b.*") && !q.matches(".*\\b(plus proche|comment (je |on |tu |peut on )?(vais|va|aller|se rendre|rejoindre)|heure|meteo|temps)\\b.*");
    }

    /** Nombre de mots utiles d'une question. */
    public static int nombre(String q) { return racines(q).size(); }

    public List<Trouve> cherche(String question, int max) {
        Set<String> q = racines(question);
        double total = 0;
        for (String m : q) total += poids(m);
        List<Trouve> l = new ArrayList<>();
        if (total == 0) return l;
        for (int i = 0; i < passages.size(); i++) {
            double s = 0;
            Set<String> titre = racines(passages.get(i).titre);
            for (String m : q) if (mots.get(i).contains(m)) s += poids(m) * (titre.contains(m) ? 1.15 : 1);
            if (s > 0) l.add(new Trouve(passages.get(i), Math.min(1, s / total)));
        }
        l.sort((a, b) -> Double.compare(b.score, a.score));
        return l.subList(0, Math.min(max, l.size()));
    }

    private double poids(String m) { return Math.log(1 + (passages.size() + 1.0) / (frequence.getOrDefault(m, 0) + 1)); }

    /** Le passage du texte qui répond le mieux : des phrases qui se suivent, en {@code max} lettres environ. */
    public static String extrait(String question, String texte, int max) {
        String[] l = texte.replaceAll("\\s+", " ").split("(?<=[.!?])\\s+(?=[A-ZÀ-Ý0-9«])");
        Set<String> q = racines(question);
        String mieux = "";
        double note = -1;
        for (int i = 0; i < l.length; i++) {
            StringBuilder b = new StringBuilder(l[i]);
            for (int j = i + 1; j < l.length && b.length() + l[j].length() < max; j++) b.append(' ').append(l[j]);
            Set<String> m = racines(b.toString()), tete = racines(l[i]);
            double n = 0;
            for (String s : q) n += (m.contains(s) ? 1 : 0) + (tete.contains(s) ? .1 : 0);
            if (n > note) { // à égalité, le plus tôt
                note = n;
                mieux = b.toString();
            }
        }
        if (mieux.length() <= max * 1.5) return mieux;
        int c = mieux.lastIndexOf(' ', (int) (max * 1.5));
        return mieux.substring(0, c < 0 ? max : c) + "…";
    }
}

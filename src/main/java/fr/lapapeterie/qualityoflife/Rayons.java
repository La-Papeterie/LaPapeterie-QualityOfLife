package fr.lapapeterie.qualityoflife;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Plan du magasin, lu dans {@code menu/rayons.txt}. Ne connaît pas Minecraft : {@code tools/rayons} vérifie le rangement hors du jeu. */
public final class Rayons {
    /** Un objet vu par les règles. {@code marques} : étiquettes du jeu, plus « mange » et « bloc ». */
    public record Fiche(String id, String onglet, Set<String> marques) {}

    /** {@code rang} : place de l'objet dans l'allée. */
    public record Place(int rayon, int allee, int rang) {}

    public static final class Rayon {
        public final String nom, image;
        public final List<String> allees = new ArrayList<>();

        Rayon(String nom, String image) {
            this.nom = nom;
            this.image = image;
        }
    }

    private record Mot(boolean non, char genre, Pattern motif, String marque) {
        boolean va(Fiche f) {
            return non != switch (genre) {
                case '#' -> f.marques.contains(marque);
                case '~' -> motif.matcher(f.onglet).matches();
                default -> motif.matcher(f.id).matches();
            };
        }
    }

    private record Regle(Place place, List<Mot> mots) {
        boolean va(Fiche f) {
            for (Mot m : mots) if (!m.va(f)) return false;
            return true;
        }
    }

    public final List<Rayon> rayons = new ArrayList<>();
    private final List<Regle> avant = new ArrayList<>(), regles = new ArrayList<>(), apres = new ArrayList<>(), aussi = new ArrayList<>();

    public static Rayons lis() {
        try (InputStream in = Rayons.class.getResourceAsStream("/assets/lapapeterie_qualityoflife/menu/rayons.txt")) {
            return new Rayons(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public Rayons(InputStream in) throws IOException {
        Map<String, String> noms = new LinkedHashMap<>();
        Rayon r = null;
        int rang = 0;
        var lignes = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        for (String l; (l = lignes.readLine()) != null; rang++) {
            l = l.strip();
            if (l.isEmpty() || l.startsWith("# ") || l.startsWith("#  ")) continue;
            if (l.startsWith("$") && l.contains(" = ")) {
                noms.put(l.substring(1, l.indexOf(' ')), l.substring(l.indexOf(" = ") + 3));
            } else if (l.startsWith("== ")) {
                String[] p = l.substring(3).split(" \\| ");
                rayons.add(r = new Rayon(p[0].strip(), p[1].strip()));
            } else if (l.startsWith("-- ")) {
                r.allees.add(l.substring(3));
            } else {
                char c = l.charAt(0);
                List<Regle> ou = c == '!' ? avant : c == '?' ? apres : c == '+' ? aussi : regles;
                List<Mot> mots = new ArrayList<>();
                for (String m : (ou == regles ? l : l.substring(1)).split(" ")) mots.add(mot(m, noms));
                ou.add(new Regle(new Place(rayons.size() - 1, r.allees.size() - 1, rang), mots));
            }
        }
    }

    private static Mot mot(String m, Map<String, String> noms) {
        boolean non = m.startsWith("^");
        if (non) m = m.substring(1);
        char g = m.charAt(0);
        if (g == '#' || g == '%') return new Mot(non, '#', null, m.substring(1));
        for (var e : noms.entrySet()) m = m.replace("${" + e.getKey() + "}", e.getValue()).replace("$" + e.getKey(), e.getValue());
        m = m.replaceAll("\\{([^}]*)}", "(?:.*_)?(?:$1)(?:_.*)?");
        return new Mot(non, g, Pattern.compile(g == '~' ? m.substring(1) : m), null);
    }

    /** Vraie place de l'objet. */
    public Place place(Fiche f) {
        for (List<Regle> l : List.of(avant, regles, apres)) for (Regle r : l) if (r.va(f)) return r.place;
        throw new IllegalStateException(f.id); // impossible : la dernière règle prend tout
    }

    /** Autres allées où l'objet est montré aussi. */
    public List<Place> aussi(Fiche f) {
        return aussi.stream().filter(r -> r.va(f)).map(Regle::place).toList();
    }
}

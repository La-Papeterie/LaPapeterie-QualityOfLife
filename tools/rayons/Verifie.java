import fr.lapapeterie.qualityoflife.Rayons;
import java.nio.file.*;
import java.util.*;

/** Vérifie le rangement du créatif hors du jeu : java -cp <classes> tools/rayons/Verifie.java objets.tsv [nombre d'exemples]
 *  objets.tsv : id, onglet, nom, nbt, mangeable, classes, classes du bloc, étiquettes. */
class Verifie {
    public static void main(String[] a) throws Exception {
        Rayons r;
        try (var in = Files.newInputStream(Path.of("src/main/resources/assets/lapapeterie_qualityoflife/menu/rayons.txt"))) { r = new Rayons(in); }
        int max = a.length > 1 ? Integer.parseInt(a[1]) : 6;
        Map<String, List<String>> m = new HashMap<>();
        long t = System.nanoTime();
        for (String l : Files.readAllLines(Path.of(a[0]))) {
            String[] f = l.split("\t", -1);
            if (f[0].equals("minecraft:air") || f[0].startsWith("mts:")) continue;
            Set<String> s = new HashSet<>(List.of(f[7].replaceAll("[\\[\\]]", "").split(", ")));
            if (f[4].equals("true")) s.add("mange");
            if (!f[6].isEmpty()) s.add("bloc");
            Rayons.Fiche q = new Rayons.Fiche(f[0], f[1], s);
            Rayons.Place p = r.place(q);
            m.computeIfAbsent(p.rayon() + "/" + p.allee(), k -> new ArrayList<>()).add(f[0].replaceFirst("^minecraft:", ""));
        }
        System.out.println((System.nanoTime() - t) / 1000000 + " ms");
        for (int i = 0; i < r.rayons.size(); i++) {
            System.out.println("== " + r.rayons.get(i).nom);
            for (int j = 0; j < r.rayons.get(i).allees.size(); j++) {
                List<String> l = m.getOrDefault(i + "/" + j, List.of());
                int pas = Math.max(1, l.size() / max);
                StringBuilder e = new StringBuilder();
                for (int k = 0; k < l.size(); k += pas) e.append(l.get(k)).append(' ');
                System.out.println("  " + r.rayons.get(i).allees.get(j) + " (" + l.size() + ") " + e);
            }
        }
    }
}

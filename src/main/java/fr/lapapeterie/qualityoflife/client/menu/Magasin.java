package fr.lapapeterie.qualityoflife.client.menu;

import fr.lapapeterie.qualityoflife.Rayons;
import fr.lapapeterie.vehicules.mts.Garage;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;

/** Tous les objets du créatif (jeu et mods), rangés selon {@link Rayons}. */
final class Magasin {
    /** Un objet en rayon. */
    static final class Produit {
        final ItemStack s;
        final int rang;
        private String cherche;
        /** Nom sur deux lignes, préparé à la largeur de la page. */
        String[] nom;

        Produit(ItemStack s, int rang) {
            this.s = s;
            this.rang = rang;
        }

        /** Nom et identifiant, sans accents. */
        String cherche() {
            if (cherche == null) cherche = simple(s.getHoverName().getString() + " " + BuiltInRegistries.ITEM.getKey(s.getItem()));
            return cherche;
        }
    }

    record Allee(String nom, List<Produit> produits) {}

    record Rayon(String nom, ItemStack image, List<Allee> allees) {
        int nombre() {
            return allees.stream().mapToInt(a -> a.produits.size()).sum();
        }
    }

    private record Origine(Item objet, String onglet) {}

    private static Rayons plan;
    private static final Map<Origine, List<Rayons.Place>> PLACES = new HashMap<>();

    final List<Rayon> rayons = new ArrayList<>();
    int total;

    static String simple(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace("œ", "oe").replace("Œ", "oe").toLowerCase(Locale.ROOT);
    }

    Magasin() {
        if (plan == null) plan = Rayons.lis();
        List<List<List<Produit>>> t = new ArrayList<>();
        for (Rayons.Rayon r : plan.rayons) {
            List<List<Produit>> l = new ArrayList<>();
            for (int i = 0; i < r.allees.size(); i++) l.add(new ArrayList<>());
            t.add(l);
        }
        Set<ItemStack> vus = ItemStackLinkedSet.createTypeAndTagSet();
        List<ItemStack> vehicules = new ArrayList<>();
        for (CreativeModeTab o : CreativeModeTabs.allTabs()) {
            if (o.getType() != CreativeModeTab.Type.CATEGORY) continue;
            String onglet = String.valueOf(BuiltInRegistries.CREATIVE_MODE_TAB.getKey(o));
            for (ItemStack s : o.getDisplayItems()) {
                if (s.isEmpty() || !vus.add(s)) continue;
                total++;
                if (BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals("mts")) vehicules.add(s);
                else for (Rayons.Place p : PLACES.computeIfAbsent(new Origine(s.getItem(), onglet), k -> places(s, onglet))) t.get(p.rayon()).get(p.allee()).add(new Produit(s, p.rang()));
            }
        }
        for (int i = 0; i < t.size(); i++) {
            Rayons.Rayon r = plan.rayons.get(i);
            List<Allee> allees = new ArrayList<>();
            if (r.nom.equals("Véhicules")) { // les packs de véhicules savent déjà se ranger : marques, genres, pièces
                Map<String, List<Produit>> g = new LinkedHashMap<>();
                Garage.range(vehicules).forEach((k, l) -> g.computeIfAbsent(k.nom(), n -> new ArrayList<>()).addAll(l.stream().map(s -> new Produit(s, 0)).toList()));
                g.forEach((n, l) -> allees.add(new Allee(n, l)));
            }
            for (int j = 0; j < r.allees.size(); j++) {
                List<Produit> l = t.get(i).get(j);
                l.sort(Comparator.comparingInt(p -> p.rang));
                if (!l.isEmpty()) allees.add(new Allee(r.allees.get(j), l));
            }
            if (!allees.isEmpty()) rayons.add(new Rayon(r.nom, image(r.image, allees), allees));
        }
    }

    private static ItemStack image(String id, List<Allee> allees) {
        return BuiltInRegistries.ITEM.getOptional(new ResourceLocation(id)).map(ItemStack::new).orElse(allees.get(0).produits.get(0).s);
    }

    private static List<Rayons.Place> places(ItemStack s, String onglet) {
        Set<String> marques = new HashSet<>();
        s.getTags().forEach(k -> marques.add(k.location().toString()));
        if (s.getItem().isEdible()) marques.add("mange");
        if (s.getItem() instanceof BlockItem) marques.add("bloc");
        Rayons.Fiche f = new Rayons.Fiche(BuiltInRegistries.ITEM.getKey(s.getItem()).toString(), onglet, marques);
        List<Rayons.Place> l = new ArrayList<>(plan.aussi(f));
        l.add(plan.place(f));
        return l;
    }

    /** Allées qui contiennent tous les mots cherchés, dans l'ordre du magasin. */
    List<Allee> cherche(String texte) {
        String[] mots = simple(texte).trim().split("\\s+");
        List<Allee> r = new ArrayList<>();
        Set<ItemStack> vus = new HashSet<>(); // un objet montré à deux endroits ne sort qu'une fois
        for (Rayon y : rayons) for (Allee a : y.allees) {
            List<Produit> l = a.produits.stream().filter(p -> {
                for (String m : mots) if (!p.cherche().contains(m)) return false;
                return vus.add(p.s);
            }).toList();
            if (!l.isEmpty()) r.add(new Allee(y.nom + " · " + a.nom, l));
        }
        return r;
    }
}

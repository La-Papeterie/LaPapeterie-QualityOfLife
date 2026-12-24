package com.minephone;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/** Numéros d'urgence : noms, motifs proposés et métiers qui y répondent. Sans classe de Minecraft (testé par SecoursTest). */
public final class Secours {
    public static final List<String> NUMEROS = List.of("15", "17", "18");

    private Secours() {}

    /** Service joint en composant ce numéro (le 112 arrive au SAMU), ou "" si ce n'est pas un numéro d'urgence. */
    public static String service(String numero) {
        return numero.equals("112") ? "15" : NUMEROS.contains(numero) ? numero : "";
    }

    public static String nom(String num) {
        return switch (num) {
            case "15" -> "SAMU";
            case "17" -> "Police";
            case "18" -> "Pompiers";
            default -> num;
        };
    }

    public static List<String> motifs(String num) {
        return switch (num) {
            case "15" -> List.of("Personne inconsciente", "Blessure grave", "Malaise", "Accident de la route", "Brûlure", "Noyade");
            case "17" -> List.of("Agression", "Vol", "Cambriolage", "Accident de la route", "Tapage", "Personne suspecte");
            case "18" -> List.of("Incendie", "Accident de la route", "Personne coincée", "Explosion", "Inondation", "Noyade");
            default -> List.of();
        };
    }

    /** Services auxquels répond un métier, d'après son nom ou son préfixe : « Policier », « SAMU », « Sapeur-pompier »… */
    public static Set<String> services(String metier) {
        String m = Normalizer.normalize(metier, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        Set<String> s = new TreeSet<>();
        if (m.matches("(?s).*(\\bsamu\\b|\\bsmur\\b|medecin|ambulanc|infirmi|urgentiste|chirurgi).*")) s.add("15");
        if (m.matches("(?s).*(\\bpolic|gendarm).*")) s.add("17");
        if (m.matches("(?s).*pompier.*")) s.add("18");
        return s;
    }
}

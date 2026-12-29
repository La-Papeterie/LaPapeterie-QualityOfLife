package com.minephone.client.pc;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;

/** Applications de l'ordinateur. Seules celles de base sont là au départ ; les autres se prennent dans le Store. */
public final class PcApps {
    public static final String PRO = "Espaces Professionnels";

    /** {@code base} : toujours installée. {@code admin} : visible des administrateurs seulement. */
    public record App(String id, String nom, String cat, String icone, int haut, int bas, String phrase, boolean base, boolean admin) {}

    public static final List<App> TOUTES = List.of(
            new App("browser", "Navigateur", "Système", "site", 0xFF35B6E8, 0xFF1668C7, "", true, false),
            new App("settings", "Paramètres", "Système", "general", 0xFF8B95A5, 0xFF4B5563, "", true, false),
            new App("notepad", "Bloc-notes", "Système", "document", 0xFF5BA8F5, 0xFF2F6FC4, "", true, false),
            new App("photos", "Photos", "Système", "image", 0xFF4FA3E3, 0xFF2E7D5B, "", true, false),
            new App("store", "Store", "Système", "sac", 0xFF5B8DEF, 0xFF7C3AED, "", true, false),
            new App("gps", "GPS Studio", PRO, "cible", 0xFF34C77B, 0xFF0E8F5B, "Routes, ponts, tunnels, adresses et quêtes sur la carte.", false, false),
            new App("reseau", "Réseau électrique", PRO, "eclair", 0xFFFBBF24, 0xFFD9660B, "Postes, TGBT et compteurs en direct, avec les coupures.", false, false),
            new App("eau", "Réseau d'eau", PRO, "goutte", 0xFF38BDF8, 0xFF0369A1, "Compteurs d'eau des logements : litres, coupures et relevés.", false, false),
            new App("quetes", "Quêtes", PRO, "coche", 0xFFF59E0B, 0xFFB45309, "Les missions données aux nouveaux joueurs.", false, true),
            new App("tableau", "Tableau de bord", PRO, "graphismes", 0xFF6366F1, 0xFF4338CA, "Joueurs, métiers, argent et incidents de la ville.", false, true),
            new App("lumi", "Lumi Studio", PRO, "discussion", 0xFFB06CF5, 0xFF6D3BD1, "Apprends de nouvelles demandes à Lumi.", false, false),
            new App("bank", "CréditCraft", "Argent", "banque", 0xFF2FA37C, 0xFF0B6B4F, "Ta banque : comptes, virements et cartes.", false, false),
            new App("chrome", "Chrome", "Internet", "site", 0xFFF2A33A, 0xFFDB4437, "Un autre navigateur pour tes sites.", false, false));

    private PcApps() {}

    public static App de(String id) {
        for (App a : TOUTES) if (a.id.equals(id)) return a;
        return null;
    }

    /** Applications prises dans le Store sur cet ordinateur. */
    private static Set<String> prises(CompoundTag set) { return new LinkedHashSet<>(Arrays.asList(set.getString("apps").split(","))); }

    public static boolean installee(CompoundTag set, String id) {
        App a = de(id);
        return a != null && (a.base || prises(set).contains(id));
    }

    public static void installe(CompoundTag set, String id, boolean oui) {
        Set<String> l = prises(set);
        l.remove("");
        if (oui) l.add(id);
        else l.remove(id);
        set.putString("apps", String.join(",", l));
    }

    /** Applications du menu Démarrer : celles de base, puis celles du Store dans l'ordre où elles ont été prises. */
    public static List<App> menu(CompoundTag set, boolean admin) {
        List<App> out = new ArrayList<>();
        for (App a : TOUTES) if (a.base) out.add(a);
        for (String id : prises(set)) {
            App a = de(id);
            if (a != null && !a.base && (admin || !a.admin)) out.add(a);
        }
        return out;
    }
}

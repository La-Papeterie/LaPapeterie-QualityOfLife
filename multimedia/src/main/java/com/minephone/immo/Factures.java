package com.minephone.immo;

import com.electricity.eau.ReseauEau;
import com.electricity.grid.Grid;
import com.electricity.grid.Node;
import com.minephone.api.BusinessApi;
import com.minephone.api.Economy;
import com.minephone.server.PhoneData;
import com.minephone.server.ServerEco;
import com.minephone.server.ServerMail;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

/**
 * Factures d'électricité et d'eau (PhoneData.eco.factures), une de chaque tous les 7 jours joués, payables à la banque CréditCraft. L'argent
 * va à l'entreprise du réseau (type « energie » ou « eau »), sinon il sort du jeu. Impayée : un rappel, puis la coupure jusqu'au paiement.
 * Dans le logement, « conso » garde ce qui n'est pas encore facturé : payeur, jf (jours joués), fe et fl (Wh, litres), me et ml (centimes).
 */
public final class Factures {
    private Factures() {}

    private static final int GARDEES = 40;

    private static CompoundTag root(MinecraftServer s) {
        CompoundTag e = PhoneData.get(s).eco;
        if (!e.contains("factures")) e.put("factures", new CompoundTag());
        CompoundTag r = e.getCompound("factures");
        if (!r.contains("l")) r.put("l", new ListTag());
        return r;
    }

    private static List<CompoundTag> liste(MinecraftServer s) {
        return root(s).getList("l", Tag.TAG_COMPOUND).stream().map(x -> (CompoundTag) x).toList();
    }

    /** Les factures d'un joueur, la plus récente d'abord. */
    public static ListTag de(MinecraftServer s, UUID u) {
        ListTag out = new ListTag();
        for (CompoundTag f : liste(s)) if (f.getString("u").equals(u.toString())) out.add(0, f.copy());
        return out;
    }

    private static String titre(CompoundTag f) { return (f.getString("k").equals("e") ? "Électricité" : "Eau") + " - " + f.getString("nom"); }

    // ------------------------------------------------ chaque passage

    /** Ajoute ce qui vient d'être consommé à la prochaine facture. */
    static void compte(CompoundTag conso, double wh, double litres, double ce, double cl) {
        ajoute(conso, "fe", wh);
        ajoute(conso, "fl", litres);
        ajoute(conso, "me", ce);
        ajoute(conso, "ml", cl);
    }

    private static void ajoute(CompoundTag t, String k, double v) { t.putDouble(k, t.getDouble(k) + v); }

    static void tick(MinecraftServer s, long jour) {
        CompoundTag r = root(s), vus = r.getCompound("vus");
        boolean nouveau = r.contains("day") && jour != r.getLong("day");
        for (ServerPlayer p : s.getPlayerList().getPlayers()) vus.putBoolean(p.getUUID().toString(), true);
        for (CompoundTag l : Logements.liste(s)) {
            CompoundTag c = Conso.de(l);
            UUID chef = Logements.chef(l);
            String payeur = chef == null ? "" : chef.toString();
            if (!payeur.equals(c.getString("payeur"))) change(s, l, payeur);
            else if (nouveau && chef != null && Logements.occupants(l).stream().anyMatch(u -> vus.contains(u.toString()))) {
                c.putInt("jf", c.getInt("jf") + 1);
                if (Bail.echeance(c.getInt("jf"))) facture(s, l, chef);
            }
        }
        if (nouveau) {
            for (CompoundTag f : liste(s)) if (!f.getBoolean("paye") && vus.contains(f.getString("u"))) vieillit(s, f);
        }
        for (CompoundTag f : liste(s)) if (!f.getBoolean("paye") && f.getBoolean("coupe")) {
            CompoundTag l = Logements.trouve(s, f.getLong("l"));
            if (l != null && coupe(l, f)) PhoneData.get(s).setDirty();
        }
        r.put("vus", nouveau ? new CompoundTag() : vus);
        if (nouveau || !r.contains("day")) {
            r.putLong("day", jour);
            PhoneData.get(s).setDirty();
        }
    }

    /** Nouvel occupant : l'ancien reçoit sa dernière facture, et le nouveau repart de zéro avec l'eau et le courant. */
    private static void change(MinecraftServer s, CompoundTag l, String payeur) {
        CompoundTag c = Conso.de(l);
        if (!c.getString("payeur").isEmpty()) {
            UUID avant = UUID.fromString(c.getString("payeur"));
            facture(s, l, avant);
            for (CompoundTag f : liste(s)) if (coupee(f, l.getLong("id"), avant.toString())) retablit(s, f);
        }
        for (String k : new String[]{"jf", "fe", "fl", "me", "ml"}) c.remove(k);
        c.putString("payeur", payeur);
        PhoneData.get(s).setDirty();
    }

    /** Logement supprimé : même chose, sans successeur. */
    static void supprime(MinecraftServer s, CompoundTag l) { change(s, l, ""); }

    private static void facture(MinecraftServer s, CompoundTag l, UUID u) {
        CompoundTag c = Conso.de(l);
        c.putInt("jf", 0);
        emet(s, l, u, "e", c.getDouble("fe"), c.getDouble("me"));
        emet(s, l, u, "w", c.getDouble("fl"), c.getDouble("ml"));
    }

    private static void emet(MinecraftServer s, CompoundTag l, UUID u, String k, double quantite, double centimes) {
        long cts = Math.round(centimes);
        if (cts < 1) return; // rien à payer : ce peu attend la prochaine facture
        CompoundTag c = Conso.de(l), f = new CompoundTag();
        c.putDouble(k.equals("e") ? "fe" : "fl", 0);
        c.putDouble(k.equals("e") ? "me" : "ml", 0);
        f.putLong("id", PhoneData.get(s).id());
        f.putString("u", u.toString());
        f.putLong("l", l.getLong("id"));
        f.putString("nom", Conso.nom(l));
        f.putString("k", k);
        f.putDouble("q", quantite);
        f.putLong("amt", cts);
        f.putLong("ts", System.currentTimeMillis());
        ListTag t = root(s).getList("l", Tag.TAG_COMPOUND);
        t.add(f);
        // on ne perd que de vieilles factures payées
        List<CompoundTag> payees = liste(s).stream().filter(x -> x.getBoolean("paye") && x.getString("u").equals(u.toString())).toList();
        for (int i = 0; i < payees.size() - GARDEES; i++) t.remove(payees.get(i));
        PhoneData.get(s).setDirty();
        previent(s, f, "Nouvelle facture", titre(f) + " : " + ServerEco.money(cts) + ", à payer à la banque sous " + Releve.COUPURE + " jours");
    }

    private static void previent(MinecraftServer s, CompoundTag f, String sujet, String texte) {
        UUID u = UUID.fromString(f.getString("u"));
        Conso.dit(s.getPlayerList().getPlayer(u), texte);
        ServerMail.toPlayer(s, u, "factures@creditcraft.fr", sujet + " : " + ServerEco.money(f.getLong("amt")),
                texte + ".\n\nRègle-la dans l'appli CréditCraft de ton téléphone, ou sur creditcraft.fr, page « Factures ».");
        ServerPlayer p = s.getPlayerList().getPlayer(u);
        if (p != null) ServerEco.sync(p);
    }

    private static void vieillit(MinecraftServer s, CompoundTag f) {
        f.putInt("j", f.getInt("j") + 1);
        switch (Releve.suite(f.getInt("j"))) {
            case RAPPEL -> previent(s, f, "Rappel", titre(f) + " : " + ServerEco.money(f.getLong("amt")) + " toujours impayée, coupure dans " + (Releve.COUPURE - Releve.RAPPEL) + " jours");
            case COUPURE -> {
                CompoundTag l = Logements.trouve(s, f.getLong("l"));
                if (l == null || !Conso.de(l).getString("payeur").equals(f.getString("u"))) return; // il n'habite plus là
                f.putBoolean("coupe", true);
                coupe(l, f);
                previent(s, f, "Coupure", titre(f) + " : impayée, " + (f.getString("k").equals("e") ? "le courant est coupé" : "l'eau est coupée") + " jusqu'au paiement");
            }
            default -> {}
        }
    }

    private static boolean coupee(CompoundTag f, long logement, String u) {
        return !f.getBoolean("paye") && f.getBoolean("coupe") && f.getLong("l") == logement && f.getString("u").equals(u);
    }

    /**
     * Coupe les compteurs du logement, et ceux posés depuis pour contourner la coupure. « m » : compteurs déjà vus et leur index (un index
     * qui baisse : compteur changé) ; la compagnie peut donc rouvrir elle-même. « nous » : ceux que la facture a coupés, les seuls à rouvrir.
     */
    private static boolean coupe(CompoundTag l, CompoundTag f) {
        Conso.Compteurs c = Conso.compteurs(l);
        if (c == null) return false;
        CompoundTag m = f.getCompound("m"), nous = f.getCompound("nous");
        int avant = m.size();
        boolean change = false;
        if (f.getString("k").equals("e")) {
            for (Node n : c.elec()) if (neuf(m, n.pos, n.energy)) {
                change = true;
                if (Grid.of(c.monde()).impaye(n, true)) nous.putBoolean(String.valueOf(n.pos), true);
            }
        } else for (var e : c.eau().entrySet()) if (neuf(m, e.getKey(), e.getValue().litres)) {
            change = true;
            if (ReseauEau.de(c.monde()).impaye(e.getKey(), true)) nous.putBoolean(String.valueOf(e.getKey()), true);
        }
        f.put("m", m);
        f.put("nous", nous);
        return change || m.size() != avant;
    }

    private static boolean neuf(CompoundTag m, long pos, double index) {
        String k = String.valueOf(pos);
        if (m.contains(k) && index >= m.getDouble(k)) return false;
        m.putDouble(k, index);
        return true;
    }

    /** Rouvre ce que cette facture a coupé, même loin de tout joueur. Une autre facture impayée du même réseau garde la coupure et prend le relais. */
    private static boolean retablit(MinecraftServer s, CompoundTag f) {
        CompoundTag nous = f.getCompound("nous").copy();
        f.remove("nous");
        f.putBoolean("coupe", false);
        for (CompoundTag o : liste(s)) if (coupee(o, f.getLong("l"), f.getString("u")) && o.getString("k").equals(f.getString("k"))) {
            CompoundTag n = o.getCompound("nous");
            n.merge(nous);
            o.put("nous", n);
            return false;
        }
        CompoundTag l = Logements.trouve(s, f.getLong("l"));
        net.minecraft.server.level.ServerLevel w = l == null ? null : Logements.monde(s, l);
        if (w == null) return false;
        for (String k : nous.getAllKeys()) {
            long p = Long.parseLong(k);
            if (f.getString("k").equals("w")) ReseauEau.de(w).impaye(p, false);
            else {
                Node n = Grid.of(w).get(p);
                if (n != null) Grid.of(w).impaye(n, false);
            }
        }
        return !nous.isEmpty();
    }

    // ------------------------------------------------ paiement

    /** Paie une facture avec le compte {@code u} ; rend ce qu'il faut dire au joueur. */
    public static String paie(MinecraftServer s, UUID u, long id) {
        for (CompoundTag f : liste(s)) {
            if (f.getLong("id") != id || !f.getString("u").equals(u.toString()) || f.getBoolean("paye")) continue;
            long amt = f.getLong("amt");
            if (!Economy.withdraw(s, u, amt, "Facture " + titre(f))) return "Solde insuffisant : il te faut " + ServerEco.money(amt);
            f.putBoolean("paye", true);
            f.putLong("payeTs", System.currentTimeMillis());
            PhoneData.get(s).setDirty();
            String type = f.getString("k").equals("e") ? "energie" : "eau";
            for (BusinessApi.Business b : BusinessApi.all(s)) if (b.type().equals(type)) {
                BusinessApi.recordSale(s, b.id(), type + ":" + f.getString("nom"), amt, titre(f));
                break;
            }
            if (f.getBoolean("coupe") && retablit(s, f)) {
                return "Facture payée : " + (type.equals("eau") ? "l'eau est rétablie" : "le courant est rétabli");
            }
            return "Facture payée";
        }
        return "Facture introuvable";
    }
}

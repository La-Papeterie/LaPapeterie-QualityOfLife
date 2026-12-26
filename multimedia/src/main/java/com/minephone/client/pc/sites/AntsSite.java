package com.minephone.client.pc.sites;

import com.minephone.client.ClientEco;
import com.minephone.client.VehClient;
import com.minephone.client.pc.Jeu;
import com.minephone.client.pc.Papiers;
import com.minephone.client.pc.PcField;
import com.minephone.client.pc.Planche;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * ANTS : avis de contravention (radars du module Véhicules, payables par carte et code), amendes de l'État et permis.
 * Espace agent : amendes de tous les joueurs, ajout, annulation, délai. Administrateurs : cartes grises.
 */
final class AntsSite extends Page {
    private static final int VERT = 0xFF1F7A35, ROUGE = GouvSite.ROUGE;
    private final Connexion connexion = new Connexion();
    private String onglet = "moi", quoi = "", aSupprimer = "";
    private long choisi = -1;
    private final PcField code = new PcField("Code").max(4), conducteur = new PcField("Pseudo du conducteur").max(16), pseudo = new PcField("Pseudo").max(16), motif = new PcField("Motif").max(60), montant = new PcField("Montant (€)").max(10);

    AntsSite() { code.digits = code.secret = true; }

    @Override public String titre() { return "ANTS - Mon espace"; }
    @Override public int couleur() { return GouvSite.ETAT; }
    @Override public void ouverte() { ClientEco.request(); }

    private static void envoie(String a, long id) {
        CompoundTag t = new CompoundTag();
        t.putLong("id", id);
        ClientEco.send(a, t);
    }

    @Override
    protected float dessine(float x, float y, float w, float h) {
        float cy = GouvSite.entete(this, x, y, w, "ANTS", "Agence Nationale des Titres Sécurisés") + 28, m = marge(w, 1000), ix = x + m, iw = w - 2 * m;
        if (!ClientEco.loaded) {
            t.texte("Chargement…", ix, cy + 14, 18, 400, Planche.DOUX);
            return cy + 200;
        }
        if (!ClientEco.logged()) return connexion.dessine(n, ix, cy, iw, "l'ANTS et Info.gouv") + 60;
        cy = Connexion.connecte(n, ix, cy, iw) + 10;
        boolean agent = ClientEco.role.equals("agent"), admin = ClientEco.admin;
        if (onglet.equals("agent") && !agent || onglet.equals("gris") && !admin) onglet = "moi";
        if (agent || admin) {
            List<String[]> l = new java.util.ArrayList<>();
            l.add(new String[]{"moi", "Mon espace"});
            if (agent) l.add(new String[]{"agent", "Espace agent"});
            if (admin) l.add(new String[]{"gris", "Cartes grises (admin)"});
            cy = onglets("an", l.toArray(new String[0][]), onglet, ix, cy, iw, o -> {
                onglet = o;
                if (o.equals("agent")) ClientEco.send("pro_ants_list", new CompoundTag());
                if (o.equals("gris")) ClientEco.send("pro_cg_list", new CompoundTag());
            }) + 8;
        }
        cy = switch (onglet) {
            case "agent" -> agent(ix, cy, iw);
            case "gris" -> cartesGrises(ix, cy, iw);
            default -> moi(ix, cy, iw);
        };
        return pied("ANTS · Service de l'État", x, Math.max(cy + 10, y + h - 80), w);
    }

    private float vide(String s, float x, float y, float w) { return n.texte(s, x, y, w, Planche.DOUX) + 6; }

    // ---------------------------------------------------------------- cartes grises

    private float cartesGrises(float x, float y, float w) {
        gros("Cartes grises émises", x, y + 14);
        n.lien("an/maj", "Actualiser", x + w - t.largeur("Actualiser", 17, 500), y + 14, 17, () -> ClientEco.send("pro_cg_list", new CompoundTag()));
        y += 44;
        if (!ClientEco.cg.getBoolean("veh")) return vide("Le module Véhicules n'est pas installé sur le serveur.", x, y, w);
        ListTag l = ClientEco.cg.getList("list", Tag.TAG_COMPOUND);
        if (l.isEmpty()) return vide("Aucune carte grise émise.", x, y, w);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag r = l.getCompound(i);
            String p = r.getString("plate");
            boolean sur = aSupprimer.equals(p);
            float bas = etroit(w) ? 60 : 0, tx = etroit(w) ? x + 20 : x + 190, tw = etroit(w) ? w - 40 : w - 360;
            n.bloc(x, y, w, 68 + bas);
            plaque(p, x + 20, y + 34);
            t.texte(t.coupe(r.getString("model"), 18, 600, tw), tx, y + 24 + bas, 18, 600, Planche.TEXTE);
            t.texte(t.coupe(r.getString("owner") + " · " + Jeu.date(r.getLong("date")), 15, 400, tw), tx, y + 47 + bas, 15, 400, Planche.DOUX);
            n.bouton("cg" + p, sur ? "Confirmer" : "Supprimer", x + w - 140, y + 14, 120, 40, 2, () -> {
                if (!sur) {
                    aSupprimer = p;
                    return;
                }
                CompoundTag t = new CompoundTag();
                t.putString("plate", p);
                ClientEco.send("pro_cg_delete", t);
                aSupprimer = "";
            });
            y += 78 + bas;
        }
        return y;
    }

    private void plaque(String p, float x, float cy) {
        t.rond(x, cy - 18, 150, 36, 6, 0xFF20242C);
        t.rond(x + 2, cy - 16, 146, 32, 4.5f, 0xFFFFFFFF);
        t.rond(x + 2, cy - 16, 16, 32, 4.5f, 0xFF0B4DA2);
        t.centre(p, x + 83, cy, 19, 600, 0xFF14171E);
    }

    // ---------------------------------------------------------------- joueur

    private float moi(float x, float y, float w) {
        long du = ClientEco.unpaidTotal();
        CompoundTag pm = ClientEco.permit;
        String[][] c = {{"Montant à payer", du > 0 ? ClientEco.money(du) : "Rien à payer", "amende"}, {"Permis de conduire", pm.isEmpty() ? "Aucun" : ClientEco.hasPermit() ? pm.getInt("points") + " / 12 points" : "Annulé", "voiture"},
                {"Solde CréditCraft", ClientEco.money(ClientEco.balance()), "banque"}};
        int col = etroit(w) ? 1 : 3;
        float cw = (w - (col - 1) * 16) / col;
        for (int i = 0; i < 3; i++) {
            float bx = x + i % col * (cw + 16), by = y + i / col * 96;
            n.bloc(bx, by, cw, 84);
            t.rond(bx + 18, by + 20, 44, 44, 12, 0xFFECECFE);
            t.icone(c[i][2], bx + 40, by + 42, 26, 2, GouvSite.ETAT);
            t.texte(c[i][0], bx + 78, by + 29, 15, 400, Planche.DOUX);
            t.texte(t.coupe(c[i][1], 20, 600, cw - 92), bx + 78, by + 54, 20, 600, i == 0 && du > 0 ? ROUGE : Planche.TEXTE);
        }
        y += (col == 1 ? 3 : 1) * 96 + 18;
        y = permis(x, y, w) + 20;
        gros("Avis de contravention", x, y + 14);
        y += 42;
        if (ClientEco.vfines.isEmpty()) y = vide(VehClient.present() ? "Aucun avis de contravention à ton nom." : "Service des radars indisponible.", x, y, w);
        for (CompoundTag f : ClientEco.vfines) y = avis(f, x, y, w);
        if (!VehClient.lastMessage().isEmpty()) y = n.texte(VehClient.lastMessage(), x, y, w, GouvSite.ETAT) + 6;
        y += 16;
        gros("Autres amendes", x, y + 14);
        y += 42;
        if (ClientEco.fines.isEmpty()) y = vide("Aucune amende.", x, y, w);
        for (int i = ClientEco.fines.size() - 1; i >= 0; i--) {
            CompoundTag f = ClientEco.fines.get(i);
            long id = f.getLong("id");
            boolean paye = f.getBoolean("paid");
            boolean mob = etroit(w);
            float my = mob ? y + 76 : y + 35;
            n.bloc(x, y, w, mob ? 112 : 70);
            t.texte(t.coupe(f.getString("motif"), 18, 600, mob ? w - 48 : w - 280), x + 24, y + 25, 18, 600, Planche.TEXTE);
            t.texte(Jeu.date(f.getLong("ts")) + (f.getString("agent").isEmpty() ? "" : " · agent " + f.getString("agent")), x + 24, y + 48, 15, 400, Planche.DOUX);
            t.droite(ClientEco.money(f.getLong("amt")), x + w - 124, my, 18, 600, paye ? VERT : ROUGE);
            if (paye) n.puce("Payée", x + w - 88, my, Planche.VERT);
            else n.bouton("fi" + id, "Payer", x + w - 108, my - 20, 88, 40, 0, () -> envoie("eco_fine_pay", id));
            y += mob ? 122 : 80;
        }
        y = vide("Les « autres amendes » sont prélevées sur ton compte CréditCraft.", x, y, w);
        n.lien("an/gouv", "Mes papiers d'identité sur Info.gouv", x, y + 14, 17, () -> n.va("info.gouv.fr"));
        return y + 50;
    }

    private float permis(float x, float y, float w) {
        CompoundTag pm = ClientEco.permit;
        gros("Mon permis de conduire", x, y + 14);
        y += 44;
        if (!ClientEco.hasPermit()) {
            y = n.texte(pm.isEmpty() ? "Tu n'as pas de permis. Sans permis valide, impossible de conduire ou de demander une carte grise." : "Ton permis a été annulé : plus de points. Tu dois le repasser.", x, y, w, pm.isEmpty() ? Planche.TEXTE : ROUGE);
            if (!ClientEco.hasId()) y = vide("Il faut d'abord une carte d'identité (Info.gouv).", x, y, w);
            n.bouton("an/permis", "Demander mon permis · 250,00 €", x, y + 8, 310, 46, 0, () -> ClientEco.send("eco_permit", new CompoundTag()));
            return n.texte("12 points à la délivrance. Excès de vitesse : moins de 20 km/h, 1 point ; 20 à 29, 2 points ; 30 à 39, 3 points ; 40 à 49, 4 points ; 50 et plus, 6 points. Annulation à 0 point.", x, y + 70, w, Planche.DOUX);
        }
        float cw = Math.min(w, 460), b = Papiers.permis(t, pm, x, y, cw) + 18;
        n.bouton("an/dup", "Obtenir un duplicata", x, b, 210, 42, 1, () -> ClientEco.send("eco_permit_duplicate", new CompoundTag()));
        boolean cote = w - cw > 300;
        float lx = cote ? x + cw + 30 : x, ly = cote ? y : b + 62;
        ListTag log = pm.getList("log", Tag.TAG_COMPOUND);
        t.texte("Points perdus", lx, ly + 10, 19, 600, Planche.TEXTE);
        ly += 34;
        if (log.isEmpty()) t.texte("Aucun. Continue comme ça.", lx, ly + 8, 17, 400, Planche.DOUX);
        for (int i = log.size() - 1; i >= Math.max(0, log.size() - 5); i--) {
            CompoundTag e = log.getCompound(i);
            t.texte(e.getInt("pts") + " pts", lx, ly + 10, 17, 600, ROUGE);
            t.texte(t.coupe(e.getString("reason") + " · " + Jeu.date(e.getLong("ts")), 16, 400, x + w - lx - 80), lx + 74, ly + 10, 16, 400, Planche.TEXTE);
            ly += 32;
        }
        return Math.max(b + 56, ly + 10);
    }

    private float avis(CompoundTag f, float x, float y, float w) {
        long id = f.getLong("id");
        boolean du = f.getBoolean("open"), ici = du && choisi == id;
        boolean mob = etroit(w);
        float bas = mob ? du ? 128 : 60 : 0, h = 82 + bas + (ici ? mob ? 84 : 60 : 0), tx = mob ? x + 20 : x + 190, tw = mob ? w - 40 : w - 540, ty = mob ? y + 58 : y, by = mob ? y + 144 : y + 21;
        n.bloc(x, y, w, h);
        plaque(f.getString("plate"), x + 20, y + 41);
        t.texte(t.coupe(f.getInt("speed") + " km/h au lieu de " + f.getInt("limit"), 18, 600, tw), tx, ty + 30, 18, 600, Planche.TEXTE);
        t.texte(t.coupe("N° " + id + " · " + Jeu.date(f.getLong("ts")) + " · " + f.getString("model") + " · " + f.getString("label"), 15, 400, tw), tx, ty + 54, 15, 400, Planche.DOUX);
        t.droite(ClientEco.money(f.getLong("amt")), x + w - (du && !mob ? 232 : 26), y + 41, 19, 600, du ? ROUGE : VERT);
        if (!du) return y + h + 10;
        n.bouton("vp" + id, "Payer", x + w - 214, by, 84, 40, 0, () -> ouvre(id, "paye", code));
        n.bouton("vd" + id, "Désigner", x + w - 122, by, 102, 40, 1, () -> ouvre(id, "designe", conducteur));
        if (!ici) return y + h + 10;
        boolean paye = quoi.equals("paye");
        PcField c = paye ? code : conducteur;
        Runnable va = () -> {
            if (paye) {
                if (code.value.length() != 4) return;
                VehClient.pay(id, code.value);
            } else VehClient.designate(id, conducteur.value.trim());
            c.value = "";
            choisi = -1;
            n.foyer = null;
        };
        c.onEnter = v -> va.run();
        float sy = y + 88 + bas;
        t.texte(paye ? "Carte bancaire sur toi, et son code :" : "Conducteur au volant :", x + 24, mob ? sy + 6 : sy + 20, 17, 500, Planche.TEXTE);
        float lx = mob ? x + 24 : x + 40 + t.largeur(paye ? "Carte bancaire sur toi, et son code :" : "Conducteur au volant :", 17, 500);
        if (mob) sy += 22;
        n.champ("an/saisie", null, c, lx, sy, paye ? 100 : 220);
        n.bouton("an/valide", "Valider", lx + (paye ? 110 : 230), sy, mob ? 90 : 100, 40, 0, va);
        return y + h + 10;
    }

    private void ouvre(long id, String q, PcField c) {
        boolean ferme = choisi == id && quoi.equals(q);
        choisi = ferme ? -1 : id;
        quoi = q;
        c.value = "";
        n.foyer = ferme ? null : c;
    }

    // ---------------------------------------------------------------- agent

    private float agent(float x, float y, float w) {
        CompoundTag d = ClientEco.agent;
        boolean mob = etroit(w);
        t.rond(x, y, w, mob ? 230 : 126, 14, 0xFFECECFE);
        t.texte("Dresser une amende", x + 24, y + 30, 20, 600, GouvSite.ETAT);
        float c = (w - 48 - 150) / 4;
        if (mob) {
            n.champ("ag/pseudo", null, pseudo, x + 24, y + 58, w - 48);
            n.champ("ag/motif", null, motif, x + 24, y + 108, w - 48);
            n.champ("ag/montant", null, montant, x + 24, y + 158, w - 168);
        } else {
            n.champ("ag/pseudo", null, pseudo, x + 24, y + 58, c);
            n.champ("ag/motif", null, motif, x + 34 + c, y + 58, c * 2);
            n.champ("ag/montant", null, montant, x + 44 + c * 3, y + 58, c);
        }
        n.bouton("ag/va", "Émettre", x + w - 134, mob ? y + 158 : y + 58, 110, 40, 0, () -> {
            long a = ClientEco.parse(montant.value);
            if (pseudo.value.isBlank() || motif.value.isBlank() || a <= 0) return;
            CompoundTag t = new CompoundTag();
            t.putString("player", pseudo.value.trim());
            t.putString("motif", motif.value.trim());
            t.putLong("amt", a);
            ClientEco.send("pro_fine_add", t);
            motif.value = montant.value = "";
        });
        y += mob ? 254 : 150;
        gros(etroit(w) ? "Avis des radars" : "Avis de contravention (radars)", x, y + 14);
        n.lien("ag/maj", "Actualiser", x + w - t.largeur("Actualiser", 17, 500), y + 14, 17, () -> ClientEco.send("pro_ants_list", new CompoundTag()));
        y += 42;
        ListTag v = d.getList("vfines", Tag.TAG_COMPOUND);
        if (v.isEmpty()) y = vide(VehClient.present() ? "Aucun avis." : "Module Véhicules absent.", x, y, w);
        for (int i = v.size() - 1; i >= 0; i--) {
            CompoundTag f = v.getCompound(i);
            long id = f.getLong("id");
            boolean inconnu = f.getString("holder").isEmpty();
            float tw = mob ? w - 48 : w - 250, by = mob ? y + 70 : y + 17;
            n.bloc(x, y, w, mob && f.getBoolean("open") ? 124 : 74);
            t.texte(t.coupe((inconnu ? "À identifier" : f.getString("holder")) + " · " + f.getString("plate") + " · " + f.getInt("speed") + " / " + f.getInt("limit") + " km/h", 18, 600, tw), x + 24, y + 26, 18, 600, inconnu ? ROUGE : Planche.TEXTE);
            t.texte(t.coupe("N° " + id + " · " + Jeu.date(f.getLong("ts")) + " · conducteur : " + f.getString("driver") + " · " + f.getString("label") + " · " + ClientEco.money(f.getLong("amt")), 15, 400, tw), x + 24, y + 51, 15, 400, Planche.DOUX);
            if (f.getBoolean("open")) {
                n.bouton("ve" + id, "+3 jours", x + w - 218, by, 92, 40, 1, () -> envoie("pro_vfine_extend", id));
                n.bouton("va" + id, "Annuler", x + w - 118, by, 98, 40, 2, () -> envoie("pro_vfine_cancel", id));
            }
            y += mob && f.getBoolean("open") ? 134 : 84;
        }
        y += 14;
        gros("Citoyens", x, y + 14);
        y += 42;
        ListTag gens = d.getList("people", Tag.TAG_COMPOUND);
        if (gens.isEmpty()) y = vide("Aucun dossier.", x, y, w);
        for (Tag g : gens) {
            CompoundTag p = (CompoundTag) g;
            ListTag fl = p.getList("fines", Tag.TAG_COMPOUND);
            long du = 0;
            for (Tag f : fl) if (!((CompoundTag) f).getBoolean("paid")) du += ((CompoundTag) f).getLong("amt");
            String u = p.getString("uuid"), cni = p.getCompound("id").getString("numero");
            n.bloc(x, y, w, 68 + fl.size() * 46);
            n.initiale(p.getString("name"), x + 42, y + 34, 19, GouvSite.ETAT);
            t.texte(p.getString("name"), x + 74, y + 25, 18, 600, Planche.TEXTE);
            t.texte(p.getCompound("id").getString("nom").isEmpty() ? "Sans carte d'identité" : "CNI " + cni, x + 74, y + 47, 15, 400, Planche.DOUX);
            t.droite("Impayé : " + ClientEco.money(du), x + w - 24, y + 34, 17, 600, du > 0 ? ROUGE : VERT);
            y += 68;
            for (Tag z : fl) {
                CompoundTag f = (CompoundTag) z;
                long id = f.getLong("id");
                t.rect(x + 24, y, w - 48, 1, Planche.CARTE2);
                t.texte(t.coupe(f.getString("motif") + " · " + ClientEco.money(f.getLong("amt")), 17, 400, w - 220), x + 28, y + 23, 17, 400, Planche.TEXTE);
                if (f.getBoolean("paid")) n.puce("Payée", x + w - 92, y + 23, Planche.VERT);
                else n.bouton("fc" + u + id, "Annuler", x + w - 118, y + 5, 96, 36, 1, () -> {
                    CompoundTag t = new CompoundTag();
                    t.putString("uuid", u);
                    t.putLong("id", id);
                    ClientEco.send("pro_fine_cancel", t);
                });
                y += 46;
            }
            y += 10;
        }
        return y + 10;
    }
}

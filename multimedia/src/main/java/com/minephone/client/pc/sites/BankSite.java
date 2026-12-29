package com.minephone.client.pc.sites;

import com.minephone.client.ClientEco;
import com.minephone.client.pc.Jeu;
import com.minephone.client.pc.PcField;
import com.minephone.client.pc.Planche;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** CréditCraft : banque en ligne (solde, RIB, virements, historique) et espace des conseillers. */
final class BankSite extends Page {
    private static final int NUIT = 0xFF0B2E4F, VERT = 0xFF00A884;
    private final PcField iban = new PcField("FR76 …").max(40), montant = new PcField("0,00").max(12), motif = new PcField("Facultatif").max(40),
            ajuste = new PcField("+50 ou -20").max(12), raison = new PcField("Motif").max(40);
    private final Connexion connexion = new Connexion();
    private String onglet = "comptes", erreur = "", ouverte = "", client = "";

    @Override public String titre() { return "CréditCraft - Mes comptes"; }
    @Override public int couleur() { return VERT; }
    @Override public void ouverte() { ClientEco.request(); }

    /** Monogramme : deux « C » imbriqués. */
    static void logo(Toile t, float x, float cy, float s, int texte, int fond) {
        t.disque(x + s / 2, cy, s / 2, VERT);
        t.disque(x + s / 2, cy, s * .35f, fond);
        t.disque(x + s * .6f, cy, s * .3f, 0xFF5CE0B8);
        t.disque(x + s * .6f, cy, s * .19f, fond);
        t.disque(x + s * .6f, cy, s * .09f, 0xFF5CE0B8);
        t.rect(x + s * .68f, cy - s * .11f, s * .4f, s * .22f, fond);
        float f = t.texte("Crédit", x + s * 1.2f, cy, s * .78f, 600, texte);
        t.texte("Craft", f, cy, s * .78f, 600, VERT);
    }

    private void choisit(String o) {
        onglet = o;
        if (o.equals("pro")) ClientEco.send("pro_bank_list", new CompoundTag());
        if (o.equals("virement")) n.foyer = iban;
    }

    @Override
    protected float dessine(float x, float y, float w, float h) {
        boolean mob = etroit(w);
        float m = marge(w, 1080), ix = x + m, iw = w - 2 * m;
        t.rect(x, y, w, 72, 0xFFFFFFFF);
        t.rect(x, y + 72, w, 1, Planche.BORD);
        logo(t, ix, y + 36, 32, NUIT, 0xFFFFFFFF);
        if (!mob) {
            t.texte(t.coupe(ClientEco.player, 17, 500, 180), x + w - m - 46 - t.largeur(t.coupe(ClientEco.player, 17, 500, 180), 17, 500), y + 36, 17, 500, Planche.TEXTE);
            n.initiale(ClientEco.player, x + w - m - 18, y + 36, 18, VERT);
        }
        float cy = y + 92;
        cy = onglets("bk", new String[][]{{"comptes", "Mes comptes"}, {"virement", "Virement"}, {"factures", ClientEco.impayees().isEmpty() ? "Factures" : "Factures (" + ClientEco.impayees().size() + ")"}, {"pro", "Espace conseiller"}}, onglet, ix, cy, iw, this::choisit) + 6;
        if (!ClientEco.loaded) {
            t.texte("Connexion sécurisée…", ix, cy + 20, 19, 400, Planche.DOUX);
            return cy + 200;
        }
        cy = switch (onglet) {
            case "virement" -> virement(ix, cy, Math.min(iw, 700));
            case "factures" -> factures(ix, cy, iw);
            case "pro" -> conseiller(ix, cy, iw);
            default -> comptes(ix, cy, iw, mob);
        };
        return pied("CréditCraft · Banque en ligne · Vos dépôts sont garantis par La Papeterie", x, Math.max(cy + 10, y + h - 80), w);
    }

    private float comptes(float x, float y, float w, boolean mob) {
        gros("Bonjour " + ClientEco.player, x, y + 14);
        t.texte(Jeu.jourEntier(), x, y + 42, 17, 400, Planche.DOUX);
        y += 66;
        float cw = mob ? w : w * .56f, rw = mob ? w : w - cw - 20;
        t.ombre(x, y + 10, cw, 206, 20, 26, 0x400B2E4F);
        t.rond(x, y, cw, 206, 20, 0xFF17517F, NUIT);
        t.texte("Compte courant", x + 28, y + 34, 18, 500, 0xFFB9CCDF);
        t.texte(ClientEco.money(ClientEco.balance()), x + 28, y + 78, 42, 600, 0xFFFFFFFF);
        List<CompoundTag> hist = ClientEco.history();
        // Évolution du solde
        int nb = Math.min(40, hist.size());
        if (nb > 1) {
            double haut = 1, bas = Double.MAX_VALUE;
            double[] v = new double[nb];
            for (int i = 0; i < nb; i++) {
                v[nb - 1 - i] = ClientEco.balanceAfter(i);
                haut = Math.max(haut, v[nb - 1 - i]);
                bas = Math.min(bas, v[nb - 1 - i]);
            }
            float gx = x + 28, gw = cw - 56;
            int col = Math.max(2, Math.round(gw / 3));
            for (int i = 0; i < col; i++) {
                double p = i / (double) (col - 1) * (nb - 1), f = v[(int) p] + (v[Math.min(nb - 1, (int) p + 1)] - v[(int) p]) * (p - (int) p);
                float gh = 8 + (float) ((f - bas) / Math.max(1, haut - bas)) * 52, px = Math.round((gx + i * gw / col) * t.u) / t.u, pl = Math.round((gx + (i + 1) * gw / col) * t.u) / t.u - px;
                t.degrade(px, y + 190 - gh, pl, gh, 0x605CE0B8, 0x085CE0B8, 0x085CE0B8, 0x605CE0B8);
                t.rect(px, y + 189 - gh, pl, 2.5f, 0xFF5CE0B8);
            }
        } else t.texte("Solde disponible, mis à jour à l'instant", x + 28, y + 168, 16, 400, 0xFFB9CCDF);
        float rx = mob ? x : x + cw + 20, ry = mob ? y + 226 : y;
        n.bloc(rx, ry, rw, 206);
        t.texte("Relevé d'identité bancaire", rx + 24, ry + 34, 19, 600, Planche.TEXTE);
        t.texte("IBAN", rx + 24, ry + 66, 14, 500, Planche.PALE);
        float ti = Math.min(19, 19 * (rw - 48) / Math.max(1, t.largeur(ClientEco.iban(), 19, 500)));
        t.texte(ClientEco.iban(), rx + 24, ry + 88, ti, 500, Planche.TEXTE);
        t.texte("BIC", rx + 24, ry + 116, 14, 500, Planche.PALE);
        t.texte("CRCFFRPPXXX", rx + 60, ry + 116, 16, 500, Planche.TEXTE);
        n.bouton("bk/copie", "Copier l'IBAN", rx + 24, ry + 144, 150, 40, 1, () -> Jeu.copie(ClientEco.iban()));
        n.bouton("bk/vire", "Faire un virement", rx + 184, ry + 144, Math.min(190, rw - 208), 40, 0, () -> choisit("virement"));
        y = (mob ? ry : y) + 240;
        gros("Dernières opérations", x, y);
        y += 28;
        if (hist.isEmpty()) {
            n.bloc(x, y, w, 70);
            t.texte("Aucune opération pour le moment.", x + 24, y + 35, 18, 400, Planche.DOUX);
            return y + 90;
        }
        float tot = 12;
        for (CompoundTag o : hist) tot += cle(o).equals(ouverte) ? 116 : 64;
        n.bloc(x, y, w, tot);
        y += 6;
        for (int i = 0; i < hist.size(); i++) {
            CompoundTag o = hist.get(i);
            long a = o.getLong("amt"), ts = o.getLong("ts");
            String c = cle(o);
            boolean ici = c.equals(ouverte), plus = a > 0;
            float lh = ici ? 116 : 64, k = ui.anim("op" + i, ui.zone("op" + i, x + 6, y, w - 12, lh, () -> ouverte = ici ? "" : c));
            if (k > .02f || ici) t.rond(x + 6, y, w - 12, lh, 10, Toile.voile(VERT, ici ? .08f : .06f * k));
            t.disque(x + 44, y + 32, 20, plus ? 0xFFDDF6EE : 0xFFEDF0F5);
            t.icone(plus ? "bas" : "haut", x + 44, y + 32, 24, 2.4f, plus ? VERT : Planche.DOUX);
            String l = o.getString("label").isEmpty() ? plus ? "Virement reçu" : "Paiement" : o.getString("label");
            t.texte(t.coupe(l, 18, 500, w - 270), x + 78, y + 23, 18, 500, Planche.TEXTE);
            t.texte(Jeu.dateHeure(ts), x + 78, y + 45, 15, 400, Planche.DOUX);
            t.droite((plus ? "+" : "") + ClientEco.money(a), x + w - 28, y + 32, 19, 600, plus ? 0xFF008A6C : Planche.TEXTE);
            if (ici) {
                t.texte("Le " + Jeu.date(ts) + " à " + Jeu.heure(ts), x + 78, y + 74, 16, 400, Planche.DOUX);
                t.texte("Solde après : " + ClientEco.money(ClientEco.balanceAfter(i)), x + 78, y + 97, 16, 500, Planche.TEXTE);
            }
            y += lh;
        }
        return y + 26;
    }

    /** Électricité et eau de ses logements. */
    private float factures(float x, float y, float w) {
        gros("Mes factures", x, y + 14);
        t.texte("Électricité et eau, tous les 7 jours joués. Impayée 7 jours : le compteur est coupé.", x, y + 44, 17, 400, Planche.DOUX);
        y += 72;
        if (ClientEco.factures.isEmpty()) {
            n.bloc(x, y, w, 70);
            t.texte("Aucune facture pour le moment.", x + 24, y + 35, 18, 400, Planche.DOUX);
            return y + 90;
        }
        for (CompoundTag f : ClientEco.factures) {
            boolean paye = f.getBoolean("paye"), elec = f.getString("k").equals("e"), coupe = !paye && f.getBoolean("coupe");
            n.bloc(x, y, w, 78);
            t.disque(x + 44, y + 39, 21, elec ? 0xFFFEF3C7 : 0xFFE0F2FE);
            t.icone(elec ? "eclair" : "goutte", x + 44, y + 39, 24, 2.2f, elec ? 0xFFD97706 : 0xFF0284C7);
            t.texte(t.coupe((elec ? "Électricité" : "Eau") + " · " + f.getString("nom"), 19, 600, w - 330), x + 80, y + 27, 19, 600, Planche.TEXTE);
            t.texte(ClientEco.quantite(f) + ", " + (paye ? "payée le " + Jeu.date(f.getLong("payeTs")) : coupe ? elec ? "impayée : courant coupé" : "impayée : eau coupée" : "du " + Jeu.date(f.getLong("ts"))), x + 80, y + 52, 16, 400, coupe ? 0xFFC62828 : Planche.DOUX);
            t.droite(ClientEco.money(f.getLong("amt")), x + w - (paye ? 26 : 156), y + 39, 21, 600, paye ? Planche.DOUX : Planche.TEXTE);
            if (!paye) n.bouton("fac" + f.getLong("id"), "Payer", x + w - 138, y + 18, 114, 42, 0, () -> ClientEco.paie(f));
            y += 88;
        }
        return y + 10;
    }

    private static String cle(CompoundTag o) { return o.getLong("ts") + "|" + o.getString("label"); }

    private float virement(float x, float y, float w) {
        gros("Faire un virement", x, y + 14);
        t.texte("Disponible : " + ClientEco.money(ClientEco.balance()), x, y + 44, 17, 400, Planche.DOUX);
        y += 68;
        n.bloc(x, y, w, 330);
        float ix = x + 26, iw = w - 52, cy = y + 22;
        cy = n.champ("vir/iban", "IBAN du bénéficiaire", iban, ix, cy, iw);
        cy = n.champ("vir/montant", "Montant (€)", montant, ix, cy, Math.min(iw, 220));
        cy = n.champ("vir/motif", "Motif", motif, ix, cy, iw);
        if (!erreur.isEmpty()) t.texte(erreur, ix, cy + 28, 17, 500, 0xFFC62828);
        n.bouton("vir/va", "Valider le virement", ix + iw - 220, cy + 6, 220, 46, 0, this::envoie);
        return y + 350;
    }

    private void envoie() {
        long c = ClientEco.parse(montant.value);
        erreur = iban.value.replace(" ", "").length() < 15 ? "IBAN invalide" : c <= 0 ? "Montant invalide" : c > ClientEco.balance() ? "Solde insuffisant" : "";
        if (!erreur.isEmpty()) return;
        CompoundTag t = new CompoundTag();
        t.putString("iban", iban.value);
        t.putLong("amt", c);
        t.putString("label", motif.value);
        ClientEco.send("eco_transfer", t);
        montant.value = motif.value = "";
        onglet = "comptes";
    }

    /** Conseillers : tous les comptes, crédit et débit avec motif, dernières opérations. */
    private float conseiller(float x, float y, float w) {
        if (!ClientEco.role.equals("banquier")) {
            if (ClientEco.logged()) {
                y = Connexion.connecte(n, x, y, w);
                return n.texte("Ce compte n'est pas un compte banquier. Connecte-toi avec une adresse @creditcraft.fr.", x, y + 10, w, Planche.DOUX) + 30;
            }
            return connexion.dessine(n, x, y + 10, w, "l'espace réservé aux conseillers CréditCraft") + 30;
        }
        y = Connexion.connecte(n, x, y, w) + 6;
        gros("Comptes clients" + (ClientEco.ecoMod ? " (banque La Papeterie)" : ""), x, y + 14);
        y += 42;
        ListTag l = ClientEco.banker.getList("accounts", Tag.TAG_COMPOUND);
        if (l.isEmpty()) t.texte("Aucun compte.", x, y + 14, 18, 400, Planche.DOUX);
        for (Tag g : l) {
            CompoundTag a = (CompoundTag) g;
            String id = a.getString("uuid");
            boolean ici = id.equals(client);
            ListTag hist = a.getList("hist", Tag.TAG_COMPOUND);
            int nb = Math.min(6, hist.size());
            boolean mob = etroit(w);
            float bas = mob ? 50 : 0, bh = ici ? 146 + bas + nb * 30 : 70;
            n.bloc(x, y, w, bh);
            ui.zone("cl" + id, x, y, w, 70, () -> {
                client = ici ? "" : id;
                ajuste.value = raison.value = "";
            });
            n.initiale(a.getString("name"), x + 42, y + 35, 20, NUIT);
            t.texte(a.getString("name"), x + 76, y + 25, 19, 600, Planche.TEXTE);
            t.texte(a.getString("iban"), x + 76, y + 48, 15, 400, Planche.DOUX);
            t.droite(ClientEco.money(a.getLong("bal")), x + w - 24, y + 35, 20, 600, a.getLong("bal") < 0 ? 0xFFC62828 : 0xFF008A6C);
            if (ici) {
                n.champ("aj/montant", null, ajuste, x + 24, y + 78, mob ? w - 48 : 150);
                n.champ("aj/motif", null, raison, mob ? x + 24 : x + 184, y + 78 + bas, mob ? w - 184 : w - 344);
                n.bouton("aj/va", "Appliquer", x + w - 150, y + 78 + bas, 126, 40, 0, () -> {
                    String v = ajuste.value.trim();
                    long c = ClientEco.parse(v.replace("-", "").replace("+", ""));
                    if (c <= 0) return;
                    CompoundTag t = new CompoundTag();
                    t.putString("uuid", id);
                    t.putLong("amt", v.startsWith("-") ? -c : c);
                    t.putString("label", raison.value);
                    ClientEco.send("pro_bank_adjust", t);
                    ajuste.value = raison.value = "";
                });
                for (int i = 0; i < nb; i++) {
                    CompoundTag o = hist.getCompound(hist.size() - 1 - i);
                    long m = o.getLong("amt");
                    t.texte(t.coupe(o.getString("label"), 16, 400, w - 190), x + 28, y + 144 + bas + i * 30, 16, 400, Planche.TEXTE);
                    t.droite((m > 0 ? "+" : "") + ClientEco.money(m), x + w - 28, y + 144 + bas + i * 30, 16, 500, m > 0 ? 0xFF008A6C : Planche.TEXTE);
                }
            }
            y += bh + 10;
        }
        return y + 20;
    }
}

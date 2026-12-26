package com.minephone.client.pc.sites;

import com.minephone.client.ClientEco;
import com.minephone.client.pc.Papiers;
import com.minephone.client.pc.PcField;
import com.minephone.client.pc.Planche;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Info.gouv : création et consultation de la carte d'identité, registre des agents. */
final class GouvSite extends Page {
    static final int ETAT = 0xFF000091, ROUGE = 0xFFE1000F;
    private final PcField nom = new PcField("Nom").max(24), prenom = new PcField("Prénom").max(24), naissance = new PcField("JJ/MM/AAAA").max(10), lieu = new PcField("Ville de naissance").max(24), taille = new PcField("178").max(3);
    private String sexe = "", erreur = "", onglet = "papiers";
    private final Connexion connexion = new Connexion();

    GouvSite() { taille.digits = true; }

    @Override public String titre() { return "Info.gouv - Mes papiers"; }
    @Override public int couleur() { return ETAT; }
    @Override public void ouverte() { ClientEco.request(); }

    /** Bandeau « République française » commun aux sites de l'État ; rend le bas. */
    static float entete(Page p, float x, float y, float w, String site, String sous) {
        boolean mob = etroit(w);
        float h = mob ? 96 : 118, m = marge(w, 1000), ix = x + m;
        p.t.rect(x, y, w, h, 0xFFFFFFFF);
        p.t.rect(ix, y + 22, 13, 24, ETAT);
        p.t.rect(ix + 13, y + 22, 13, 24, 0xFFF3F3FA);
        p.t.rect(ix + 26, y + 22, 13, 24, ROUGE);
        p.t.texte("RÉPUBLIQUE", ix, y + 60, 16, 600, 0xFF161616);
        p.t.texte("FRANÇAISE", ix, y + 77, 16, 600, 0xFF161616);
        if (!mob) p.t.texte("Liberté, Égalité, Fraternité", ix, y + 97, 11, 400, 0xFF5A5A66);
        float sx = ix + 150;
        p.t.rect(sx - 20, y + 24, 1, h - 48, Planche.BORD);
        p.t.texte(site, sx, y + h / 2 - 12, mob ? 23 : 28, 600, 0xFF161616);
        p.t.texte(p.t.coupe(sous, 16, 400, w - (sx - x) - 16), sx, y + h / 2 + 18, 16, 400, 0xFF5A5A66);
        p.t.rect(x, y + h, w, 3, ETAT);
        return y + h + 3;
    }

    @Override
    protected float dessine(float x, float y, float w, float h) {
        float cy = entete(this, x, y, w, "Info.gouv", "Le site officiel de vos démarches") + 28, m = marge(w, 1000), ix = x + m, iw = w - 2 * m;
        if (!ClientEco.loaded) {
            t.texte("Chargement…", ix, cy + 14, 18, 400, Planche.DOUX);
            return cy + 200;
        }
        if (!ClientEco.logged()) return connexion.dessine(n, ix, cy, iw, "Info.gouv et l'ANTS") + 60;
        cy = Connexion.connecte(n, ix, cy, iw) + 10;
        if (ClientEco.role.equals("agent")) {
            cy = onglets("gv", new String[][]{{"papiers", "Mes papiers"}, {"registre", "Registre (agent)"}}, onglet, ix, cy, iw, o -> {
                onglet = o;
                if (o.equals("registre")) ClientEco.send("pro_ants_list", new CompoundTag());
            }) + 6;
            if (onglet.equals("registre")) return pied("Info.gouv · Service de l'État", x, registre(ix, cy, iw), w);
        }
        return pied("Info.gouv · Service de l'État", x, Math.max(ClientEco.hasId() ? carte(ix, cy, iw) : demande(ix, cy, Math.min(iw, 760)), y + h - 80), w);
    }

    private float registre(float x, float y, float w) {
        gros("Registre des cartes d'identité", x, y + 14);
        y += 44;
        for (Tag g : ClientEco.agent.getList("people", Tag.TAG_COMPOUND)) {
            CompoundTag p = (CompoundTag) g, id = p.getCompound("id");
            if (id.getString("nom").isEmpty()) continue;
            String u = p.getString("uuid");
            n.bloc(x, y, w, 74);
            t.texte(t.coupe(id.getString("nom") + " " + id.getString("prenom") + " (" + p.getString("name") + ")", 19, 600, w - 190), x + 24, y + 26, 19, 600, Planche.TEXTE);
            t.texte(t.coupe("N° " + id.getString("numero") + " · né(e) le " + id.getString("naissance") + " à " + id.getString("lieu") + " · " + id.getString("sexe") + " · " + id.getString("taille"), 15, 400, w - 190), x + 24, y + 51, 15, 400, Planche.DOUX);
            n.bouton("gv/r" + u, "Révoquer", x + w - 136, y + 17, 114, 40, 2, () -> {
                CompoundTag t = new CompoundTag();
                t.putString("uuid", u);
                ClientEco.send("pro_id_revoke", t);
            });
            y += 84;
        }
        return y + 10;
    }

    private float carte(float x, float y, float w) {
        gros("Ma carte d'identité", x, y + 14);
        y = n.texte("Elle est valable 15 ans.", x, y + 34, w, Planche.DOUX) + 14;
        float cw = Math.min(w, 520);
        float b = Papiers.identite(t, ClientEco.id, x, y, cw) + 24;
        n.bouton("gv/dup", "Obtenir un duplicata", x, b, 220, 44, 0, () -> ClientEco.send("eco_id_duplicate", new CompoundTag()));
        boolean cote = w - cw > 320;
        float lx = cote ? x + cw + 28 : x, ly = cote ? y : b + 64, lw = cote ? w - cw - 28 : w;
        t.rond(lx, ly, lw, 116, 12, 0xFFECECFE);
        t.rect(lx, ly + 12, 4, 92, ETAT);
        t.texte("Démarches liées", lx + 24, ly + 34, 19, 600, ETAT);
        n.lien("gv/ants", t.coupe("Amendes et permis : site de l'ANTS", 17, 500, lw - 40), lx + 24, ly + 72, 17, () -> n.va("ants.gouv.fr"));
        return Math.max(b + 70, ly + 140);
    }

    private float demande(float x, float y, float w) {
        gros("Demander ma carte d'identité", x, y + 14);
        y = n.texte("Remplis ce formulaire : la carte est délivrée tout de suite.", x, y + 34, w, Planche.DOUX) + 12;
        n.bloc(x, y, w, etroit(w) ? 376 : 344);
        float ix = x + 28, iw = w - 56, d = (iw - 16) / 2, cy = y + 24;
        n.champ("gv/nom", "Nom de famille", nom, ix, cy, d);
        cy = n.champ("gv/prenom", "Prénom", prenom, ix + d + 16, cy, d);
        n.champ("gv/naissance", "Date de naissance", naissance, ix, cy, d);
        cy = n.champ("gv/lieu", "Lieu de naissance", lieu, ix + d + 16, cy, d);
        n.champ("gv/taille", "Taille (cm)", taille, ix, cy, d);
        t.texte("Sexe", ix + d + 16, cy + 9, 16, 400, Planche.DOUX);
        String[] s = {"M", "F", "X"};
        for (int i = 0; i < 3; i++) {
            String v = s[i];
            n.bouton("gv/s" + v, v, ix + d + 16 + i * 66, cy + 22, 58, 40, sexe.equals(v) ? 0 : 1, () -> sexe = v);
        }
        cy += 84;
        if (!erreur.isEmpty()) t.texte(t.coupe(erreur, 16, 500, etroit(w) ? iw : iw - 230), ix, etroit(w) ? cy + 66 : cy + 23, 16, 500, ROUGE);
        n.bouton("gv/va", "Valider ma demande", ix + iw - 220, cy, 220, 46, 0, this::envoie);
        return y + 400;
    }

    private void envoie() {
        erreur = nom.value.isBlank() || prenom.value.isBlank() || lieu.value.isBlank() || sexe.isEmpty() || taille.value.isBlank() ? "Tous les champs sont obligatoires."
                : !naissance.value.matches("\\d{2}/\\d{2}/\\d{4}") ? "Date de naissance : format JJ/MM/AAAA." : "";
        if (!erreur.isEmpty()) return;
        CompoundTag t = new CompoundTag();
        t.putString("nom", nom.value);
        t.putString("prenom", prenom.value);
        t.putString("naissance", naissance.value);
        t.putString("lieu", lieu.value);
        t.putString("sexe", sexe);
        t.putString("taille", taille.value + " cm");
        ClientEco.send("eco_id_create", t);
    }
}

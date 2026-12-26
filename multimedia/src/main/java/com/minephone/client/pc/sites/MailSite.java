package com.minephone.client.pc.sites;

import com.minephone.client.ClientEco;
import com.minephone.client.pc.Jeu;
import com.minephone.client.pc.PcField;
import com.minephone.client.pc.Planche;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import java.util.List;
import net.minecraft.nbt.CompoundTag;

/** MineMail en version web : réception, envoyés, rédaction. */
final class MailSite extends Page {
    private static final int[] TEINTES = {0xFF3B82F6, 0xFF14B8A6, 0xFFF59E0B, 0xFFEC4899, 0xFF8B5CF6, 0xFF22A35A};
    private final Connexion connexion = new Connexion();
    private String dossier = "in";
    private long lu = -1;
    private boolean ecrit;
    private final PcField a = new PcField("prenom.nom@minemail.fr").max(50), objet = new PcField("Objet du message").max(60), corps = new PcField("Écris ton message…").max(1500);

    MailSite() { corps.onEnter = v -> corps.value += "\n"; }

    @Override public String titre() { return "MineMail"; }
    @Override public int couleur() { return 0xFF0F6CBD; }
    @Override public void ouverte() { ClientEco.request(); }

    private void redige(String pour, String sujet) {
        ecrit = true;
        lu = -1;
        a.value = pour;
        objet.value = sujet;
        corps.value = "";
        n.foyer = pour.isEmpty() ? a : corps;
    }

    private void va(String d) {
        dossier = d;
        ecrit = false;
        lu = -1;
    }

    @Override
    protected float dessine(float x, float y, float w, float h) {
        boolean mob = etroit(w);
        t.rect(x, y, w, 68, 0xFFFFFFFF);
        t.rect(x, y + 68, w, 1, Planche.BORD);
        t.icone("lettre", x + 40, y + 34, 32, 2.2f, Planche.BLEU);
        t.texte("MineMail", x + 66, y + 34, 26, 600, Planche.TEXTE);
        if (!ClientEco.logged()) return connexion.dessine(n, x + 16, y + 110, w - 32, "ta boîte mail et aux sites MineConnect") + 60;
        float cy = y + 90, side = mob ? 0 : 250, lx = x + side + (mob ? 14 : 20), lw = w - side - (mob ? 28 : 48);
        Connexion.connecte(n, mob ? x + 16 : x + w - 28 - Math.min(460, w - 320), mob ? y + 78 : y + 19, mob ? w - 32 : Math.min(460, w - 320));
        String recu = "Réception" + (ClientEco.unread() > 0 ? " (" + ClientEco.unread() + ")" : "");
        if (mob) {
            cy = y + 124;
            cy = onglets("ml", new String[][]{{"new", "Nouveau"}, {"in", recu}, {"sent", "Envoyés"}}, ecrit ? "new" : dossier, lx, cy, lw, o -> {
                if (o.equals("new")) redige("", "");
                else va(o);
            });
        } else {
            n.bouton("ml/new", "Nouveau message", x + 20, cy, side - 24, 48, 0, () -> redige("", ""));
            String[][] d = {{"in", recu, "lettre"}, {"sent", "Envoyés", "envoi"}};
            for (int i = 0; i < 2; i++) {
                String[] o = d[i];
                float fy = cy + 66 + i * 50;
                boolean ici = !ecrit && dossier.equals(o[0]);
                float k = ui.anim("ml" + i, ui.zone("ml" + i, x + 20, fy, side - 24, 44, () -> va(o[0])));
                t.rond(x + 20, fy, side - 24, 44, 22, ici ? Planche.SELECT : Toile.voile(Planche.TEXTE, .05f * k));
                t.icone(o[2], x + 48, fy + 22, 22, 2, ici ? Planche.BLEU : Planche.DOUX);
                t.texte(o[1], x + 72, fy + 22, 18, ici ? 600 : 500, Planche.TEXTE);
            }
        }
        if (ecrit) return redaction(lx, cy, lw, Math.max(380, h - 260));
        List<CompoundTag> l = dossier.equals("in") ? ClientEco.inbox : ClientEco.sent;
        for (CompoundTag m : l) if (m.getLong("id") == lu) return message(m, lx, cy, lw);
        n.bloc(lx, cy, lw, l.isEmpty() ? 200 : l.size() * 76 + 10);
        if (l.isEmpty()) {
            t.icone("lettre", lx + lw / 2, cy + 76, 60, 1.8f, Planche.PALE);
            t.centre("Aucun message", lx + lw / 2, cy + 138, 20, 500, Planche.DOUX);
            return cy + 240;
        }
        cy += 5;
        for (int i = 0; i < l.size(); i++) {
            CompoundTag m = l.get(i);
            long id = m.getLong("id");
            boolean neuf = dossier.equals("in") && !m.getBoolean("read");
            String qui = m.getString(dossier.equals("in") ? "from" : "to");
            float my = cy, k = ui.anim("m" + id, ui.zone("m" + id, lx + 5, cy, lw - 10, 76, () -> {
                lu = id;
                if (!neuf) return;
                CompoundTag t = new CompoundTag();
                t.putLong("id", id);
                ClientEco.send("mail_read", t);
            }));
            if (k > .02f) t.rond(lx + 5, my, lw - 10, 76, 10, Toile.voile(Planche.BLEU, .06f * k));
            if (i > 0) t.rect(lx + 78, my, lw - 96, 1, Planche.CARTE2);
            n.initiale(qui, lx + 44, my + 38, 21, TEINTES[Math.floorMod(qui.hashCode(), TEINTES.length)]);
            String d = Jeu.dateHeure(m.getLong("ts"));
            float dw = t.largeur(d, 15, 400);
            t.texte(t.coupe(qui, 18, neuf ? 600 : 500, lw - dw - 130), lx + 78, my + 24, 18, neuf ? 600 : 500, Planche.TEXTE);
            t.texte(t.coupe(m.getString("subj") + "  " + m.getString("body").replace("\n", " "), 16, neuf ? 500 : 400, lw - 130), lx + 78, my + 50, 16, neuf ? 500 : 400, neuf ? Planche.TEXTE : Planche.DOUX);
            t.droite(d, lx + lw - 22, my + 24, 15, 400, neuf ? Planche.BLEU : Planche.PALE);
            if (neuf) t.disque(lx + lw - 27, my + 50, 5.5f, Planche.BLEU);
            cy += 76;
        }
        return cy + 40;
    }

    private float message(CompoundTag m, float x, float y, float w) {
        List<String> l = t.lignes(m.getString("body"), 19, 400, w - 56);
        boolean mob = etroit(w);
        float h = (mob ? 230 : 190) + l.size() * 28;
        n.bloc(x, y, w, h);
        boolean recu = dossier.equals("in");
        String qui = m.getString(recu ? "from" : "to");
        n.icone("ml/retour", "gauche", x + 34, y + 36, 18, Planche.TEXTE, () -> lu = -1);
        t.texte(t.coupe(m.getString("subj"), 24, 600, w - (mob ? 120 : 240)), x + 66, y + 36, 24, 600, Planche.TEXTE);
        if (recu) {
            n.icone("ml/sup", "poubelle", x + w - 34, y + 36, 18, 0xFFC62828, () -> {
                CompoundTag t = new CompoundTag();
                t.putLong("id", m.getLong("id"));
                ClientEco.send("mail_del", t);
                lu = -1;
            });
            n.bouton("ml/rep", "Répondre", x + w - (mob ? 146 : 180), mob ? y + h - 54 : y + 17, 118, 38, 0, () -> redige(qui, "RE: " + m.getString("subj")));
        }
        t.rect(x + 24, y + 68, w - 48, 1, Planche.CARTE2);
        n.initiale(qui, x + 46, y + 102, 21, TEINTES[Math.floorMod(qui.hashCode(), TEINTES.length)]);
        t.texte(t.coupe((recu ? "" : "À ") + qui, 18, 600, w - 110), x + 80, y + 93, 18, 600, Planche.TEXTE);
        t.texte(Jeu.dateHeure(m.getLong("ts")), x + 80, y + 114, 15, 400, Planche.DOUX);
        for (int i = 0; i < l.size(); i++) t.texte(l.get(i), x + 28, y + 160 + i * 28, 19, 400, Planche.TEXTE);
        return y + h + 40;
    }

    private float redaction(float x, float y, float w, float h) {
        n.bloc(x, y, w, h + 250);
        gros("Nouveau message", x + 28, y + 36);
        float cy = n.champ("ml/a", "À", a, x + 28, y + 64, w - 56);
        cy = n.champ("ml/objet", "Objet", objet, x + 28, cy, w - 56);
        n.zoneTexte("ml/corps", corps, x + 28, cy + 6, w - 56, h - 30, 19);
        cy += h - 10;
        n.bouton("ml/envoie", "Envoyer", x + w - 168, cy, 140, 46, 0, () -> {
            if (a.value.isBlank()) return;
            CompoundTag t = new CompoundTag();
            t.putString("to", a.value.trim());
            t.putString("subj", objet.value.isBlank() ? "(sans objet)" : objet.value);
            t.putString("body", corps.value);
            ClientEco.send("mail_send", t);
            va("sent");
        });
        n.bouton("ml/jette", "Annuler", x + w - 294, cy, 114, 46, 1, () -> va(dossier));
        return y + h + 290;
    }
}

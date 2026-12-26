package com.minephone.client.pc.sites;

import com.minephone.client.ClientPhone;
import com.minephone.client.pc.Jeu;
import com.minephone.client.pc.PcField;
import com.minephone.client.pc.Planche;
import com.minephone.network.Net;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** MineGram en version web : fil (abonnements ou tout), j'aime, commentaires, suggestions. */
final class GramSite extends Page {
    private static final int BLEU = 0xFF0095F6, ENCRE = 0xFF14171E, GRIS = 0xFF737C8C, LIGNE = 0xFFE3E6EC;
    private static final int[] TEINTES = {0xFFE1306C, 0xFFF77737, 0xFF833AB4, 0xFF3B82F6, 0xFF14B8A6, 0xFFF59E0B};
    private boolean tout, cree;
    private long commente;
    private final PcField nom = new PcField("Identifiant").max(16), mail = new PcField("adresse@minemail.fr").max(50), passe = new PcField("Mot de passe").max(30), texte = new PcField("Ajouter un commentaire…").max(200);

    GramSite() {
        passe.secret = true;
        passe.onEnter = v -> entre();
    }

    @Override public String titre() { return "MineGram"; }
    @Override public int couleur() { return BLEU; }
    @Override public void ouverte() { fait("pc_gram", new CompoundTag()); }

    private static void fait(String a, CompoundTag t) {
        t.putString("a", a);
        Net.toServer(t);
    }

    private void entre() {
        CompoundTag t = new CompoundTag();
        t.putString("app", "gram");
        t.putString("email", mail.value.trim());
        t.putString("pass", passe.value);
        t.putString("user", nom.value.trim());
        fait(cree ? "app_register" : "app_login", t);
        passe.value = "";
    }

    private static String qui(String num) {
        String s = ClientPhone.gramNames.getString(num);
        return s.isEmpty() ? "?" : s;
    }

    private void rond(String nom, float cx, float cy, float r, boolean anneau) {
        if (anneau) {
            t.disque(cx, cy, r + 4, 0xFFE1306C);
            t.disque(cx, cy, r + 2, 0xFFFFFFFF);
        }
        n.initiale(nom, cx, cy, r, TEINTES[Math.floorMod(nom.hashCode(), TEINTES.length)]);
    }

    @Override
    protected float dessine(float x, float y, float w, float h) {
        boolean mob = etroit(w);
        t.rect(x, y, w, Math.max(h, 20000), 0xFFFAFBFC);
        boolean moi = !ClientPhone.gramMe.isEmpty();
        float side = mob ? 0 : 250;
        String[][] nav = {{"maison", "Accueil"}, {"chercher", "Explorer"}, {"actualise", "Actualiser"}};
        Runnable[] f = {() -> tout = false, () -> tout = true, this::ouverte};
        if (mob) {
            t.rect(x, y, w, 60, 0xFFFFFFFF);
            t.rect(x, y + 60, w, 1, LIGNE);
            t.texte("MineGram", x + 18, y + 30, 27, 600, ENCRE);
            for (int i = 0; i < 3 && moi; i++) {
                float cx = x + w - 116 + i * 42;
                ui.zone("gr" + i, cx - 20, y + 10, 40, 40, f[i]);
                t.icone(nav[i][0], cx, y + 30, 26, i < 2 && tout == (i == 1) ? 2.8f : 1.8f, ENCRE);
            }
            y += 61;
        } else {
            t.rect(x, y, side, Math.max(h, 20000), 0xFFFFFFFF);
            t.rect(x + side, y, 1, Math.max(h, 20000), LIGNE);
            t.texte("MineGram", x + 30, y + 52, 32, 600, ENCRE);
            for (int i = 0; i < 3 && moi; i++) {
                boolean ici = i < 2 && tout == (i == 1);
                float ny = y + 100 + i * 60, k = ui.anim("gr" + i, ui.zone("gr" + i, x + 14, ny, side - 28, 54, f[i]));
                if (k > .02f) t.rond(x + 14, ny, side - 28, 54, 12, Toile.voile(ENCRE, .06f * k));
                t.icone(nav[i][0], x + 42, ny + 27, 28 + 2 * k, ici ? 2.8f : 1.9f, ENCRE);
                t.texte(nav[i][1], x + 72, ny + 27, 19, ici ? 600 : 400, ENCRE);
            }
            if (moi) {
                rond(ClientPhone.gramMe, x + 42, y + 310, 17, false);
                t.texte(t.coupe("@" + ClientPhone.gramMe, 18, 500, side - 90), x + 72, y + 310, 18, 500, ENCRE);
            }
        }
        float reste = w - side;
        if (!moi) return connexion(x + side + reste / 2 - Math.min(420, reste - 32) / 2, y + 50, Math.min(420, reste - 32)) + 60;
        boolean sugg = reste > 860;
        float fw = Math.min(520, reste - 28), fx = sugg ? x + side + (reste - fw - 330) / 2 : x + side + (reste - fw) / 2, cy = y + 24;
        if (sugg) suggestions(fx + fw + 40, y + 34, 290);
        List<CompoundTag> fil = new ArrayList<>();
        for (int i = ClientPhone.gramPosts.size() - 1; i >= 0; i--) {
            CompoundTag p = ClientPhone.gramPosts.get(i);
            if (tout || p.getString("f").equals(ClientPhone.gramKey) || ClientPhone.gramFollowing.contains(p.getString("f"))) fil.add(p);
        }
        if (fil.isEmpty()) {
            t.icone("image", fx + fw / 2, cy + 110, 70, 1.6f, 0xFFB6BDCA);
            t.centre(tout ? "Aucune publication" : "Ton fil est vide", fx + fw / 2, cy + 180, 24, 600, ENCRE);
            t.centre(tout ? "Sois le premier à publier." : "Abonne-toi à des comptes dans Explorer.", fx + fw / 2, cy + 214, 17, 400, GRIS);
            return cy + 300;
        }
        for (CompoundTag p : fil) cy = post(p, fx, cy, fw) + 22;
        return cy + 20;
    }

    private float connexion(float x, float y, float w) {
        float h = cree ? 440 : 420;
        n.bloc(x, y, w, h);
        t.centre("MineGram", x + w / 2, y + 60, 38, 600, ENCRE);
        t.centre(cree ? "Inscris-toi pour voir les photos de tes amis." : "Connecte-toi pour voir les photos de tes amis.", x + w / 2, y + 100, 16, 400, GRIS);
        float cy = n.champ("gr/nom", null, nom, x + 32, y + 134, w - 64) + 4;
        if (cree) cy = n.champ("gr/mail", null, mail, x + 32, cy, w - 64) + 4;
        cy = n.champ("gr/passe", null, passe, x + 32, cy, w - 64) + 4;
        n.bouton("gr/va", cree ? "S'inscrire" : "Se connecter", x + 32, cy + 6, w - 64, 46, 0, this::entre);
        cy += 82;
        if (!cree) {
            String o = "Mot de passe oublié ?";
            n.lien("gr/oubli", o, x + w / 2 - t.largeur(o, 16, 500) / 2, cy, 16, () -> {
                if (nom.value.isBlank()) return;
                CompoundTag t = new CompoundTag();
                t.putString("app", "gram");
                t.putString("user", nom.value.trim());
                fait("app_forgot", t);
            });
            cy += 40;
        }
        String o = cree ? "J'ai un compte" : "Créer un compte";
        n.lien("gr/autre", o, x + w / 2 - t.largeur(o, 17, 500) / 2, cy, 17, () -> cree = !cree);
        return y + h;
    }

    private void suggestions(float x, float y, float w) {
        t.texte("Suggestions", x, y, 18, 600, GRIS);
        y += 24;
        int i = 0;
        for (String num : ClientPhone.gramNames.getAllKeys()) {
            if (num.equals(ClientPhone.gramKey) || ClientPhone.gramFollowing.contains(num) || i++ >= 6) continue;
            rond(qui(num), x + 19, y + 24, 19, false);
            t.texte(t.coupe(qui(num), 17, 600, w - 130), x + 50, y + 24, 17, 600, ENCRE);
            n.lien("gr/s" + num, "Suivre", x + w - t.largeur("Suivre", 16, 500), y + 24, 16, () -> {
                CompoundTag t = new CompoundTag();
                t.putString("num", num);
                fait("pc_gram_follow", t);
            });
            y += 54;
        }
    }

    private float post(CompoundTag p, float x, float y, float w) {
        long id = p.getLong("id"), photo = p.getLong("p");
        Jeu.Image im = Jeu.photo(photo);
        float ih = photo <= 0 ? 150 : im == null ? w * .75f : Math.min(w * 1.25f, w * im.h() / Math.max(1, im.w()));
        ListTag com = p.getList("com", Tag.TAG_COMPOUND), aime = p.getList("likes", Tag.TAG_STRING);
        String auteur = qui(p.getString("f")), leg = p.getString("cap");
        List<String> lignes = new ArrayList<>();
        List<Integer> gras = new ArrayList<>();
        if (!leg.isEmpty()) ligne(auteur, leg, w - 36, lignes, gras);
        for (int i = Math.max(0, com.size() - (commente == id ? 20 : 2)); i < com.size(); i++) ligne(com.getCompound(i).getString("name"), com.getCompound(i).getString("tx"), w - 36, lignes, gras);
        boolean ici = commente == id;
        float h = 66 + ih + 88 + lignes.size() * 25 + (ici ? 56 : 0) + 8;
        n.bloc(x, y, w, h);
        rond(auteur, x + 36, y + 33, 17, true);
        t.texte(auteur, x + 66, y + 33, 18, 600, ENCRE);
        float cy = y + 66;
        if (im != null) t.image(im.tex(), true, x + 1, cy, w - 2, ih, 0, 0, 1, 1, 0xFFFFFFFF);
        else {
            t.rect(x + 1, cy, w - 2, ih, 0xFFEEF0F4);
            if (!p.getString("item").isEmpty()) Jeu.objet(t, p.getString("item"), x + w / 2 - 40, cy + ih / 2 - 40, 80);
        }
        cy += ih;
        boolean ok = false;
        for (Tag g : aime) ok |= g.getAsString().equals(ClientPhone.gramKey);
        boolean moi = ok;
        float k = ui.anim("li" + id, ui.zone("li" + id, x + 12, cy + 8, 42, 42, () -> {
            CompoundTag t = new CompoundTag();
            t.putLong("post", id);
            fait("pc_gram_like", t);
        }));
        t.icone("coeur", x + 33, cy + 29, 30 + 3 * k, moi ? 4.5f : 2, moi ? 0xFFFF3040 : ENCRE);
        ui.zone("co" + id, x + 56, cy + 8, 42, 42, () -> {
            commente = ici ? 0 : id;
            texte.value = "";
            n.foyer = ici ? null : texte;
        });
        t.icone("discussion", x + 77, cy + 30, 28, 2, ENCRE);
        t.texte(aime.size() + " J'aime", x + 18, cy + 66, 17, 600, ENCRE);
        cy += 88;
        for (int i = 0; i < lignes.size(); i++) {
            String s = lignes.get(i);
            int g = gras.get(i);
            float fx = g == 0 ? x + 18 : t.texte(s.substring(0, g), x + 18, cy + 8, 17, 600, ENCRE) + 6;
            t.texte(s.substring(g).stripLeading(), fx, cy + 8, 17, 400, ENCRE);
            cy += 25;
        }
        if (ici) {
            Runnable va = () -> {
                if (texte.value.isBlank()) return;
                CompoundTag t = new CompoundTag();
                t.putLong("post", id);
                t.putString("tx", texte.value);
                fait("pc_gram_comment", t);
                texte.value = "";
            };
            texte.onEnter = v -> va.run();
            n.champ("gr/com", null, texte, x + 14, cy + 6, w - 134);
            n.bouton("gr/pub", "Publier", x + w - 110, cy + 6, 96, 40, 0, va);
        }
        return y + h;
    }

    /** Coupe « nom texte » en lignes ; la première commence par le nom en gras. */
    private void ligne(String nom, String s, float w, List<String> l, List<Integer> gras) {
        List<String> c = t.lignes(nom + " " + s, 17, 500, w);
        for (int i = 0; i < c.size(); i++) {
            l.add(c.get(i));
            gras.add(i == 0 ? Math.min(nom.length(), c.get(0).length()) : 0);
        }
    }
}

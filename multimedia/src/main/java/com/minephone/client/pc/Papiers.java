package com.minephone.client.pc;

import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** Carte d'identité et permis de conduire, dessinés d'après leurs données. Proportions d'une vraie carte. */
public final class Papiers extends Planche {
    private static final int BLEU_ETAT = 0xFF000091, ROUGE_ETAT = 0xFFE1000F, ENCRE = 0xFF1C2230;
    private final CompoundTag carte;
    private final boolean permis;

    /** Une carte seule, au milieu de l'écran. */
    public Papiers(CompoundTag carte, boolean permis) {
        this.carte = carte;
        this.permis = permis;
    }

    @Override
    protected void dessine() {
        float w = Math.min(860, W - 80), h = w * .63f, x = X + (W - w) / 2, y = Y + (H - h) / 2 - 20;
        if (permis) permis(t, carte, x, y, w);
        else identite(t, carte, x, y, w);
        t.centre("Échap pour fermer", X + W / 2, y + h + 44, 20, 400, 0xFFC8CEDA);
    }

    /** Titulaire (le joueur local si la carte n'en a pas). */
    private static UUID titulaire(CompoundTag c) { return c.hasUUID("owner") ? c.getUUID("owner") : Jeu.moi(); }

    private static void fond(Toile t, float x, float y, float w, float h, int haut, int bas) {
        t.ombre(x, y + w * .015f, w, h, w * .035f, w * .035f, 0x50203050);
        t.rond(x, y, w, h, w * .035f, haut, bas);
        t.entre(x, y, w, h);
        for (int i = 0; i < 9; i++) t.disque(x + w * (.18f + i * .1f), y + h * (i % 2 == 0 ? .82f : .3f), w * .13f, 0x12FFFFFF); // guillochis
        t.sort();
    }

    private static void drapeau(Toile t, float x, float y, float h) {
        t.rect(x, y, h * .5f, h, BLEU_ETAT);
        t.rect(x + h * .5f, y, h * .5f, h, 0xFFFFFFFF);
        t.rect(x + h, y, h * .5f, h, ROUGE_ETAT);
    }

    private static void photo(Toile t, CompoundTag c, float x, float y, float w, float h) {
        t.rond(x - 2, y - 2, w + 4, h + 4, 6, 0xFFB4BCCB);
        t.rond(x, y, w, h, 5, 0xFFDCE4EF, 0xFFC3CFDF);
        t.rond(x + w * .1f, y + h * .78f, w * .8f, h * .22f, 5, 0xFF3B5B8A);
        Jeu.visage(t, titulaire(c), x + w * .14f, y + h * .08f, w * .72f);
    }

    /** Rend le bas. */
    public static float identite(Toile t, CompoundTag c, float x, float y, float w) {
        float h = w * .63f, u = w / 100;
        fond(t, x, y, w, h, 0xFFE3EEFC, 0xFFF8E6EF);
        drapeau(t, x + 4 * u, y + 4 * u, 5 * u);
        t.texte("RÉPUBLIQUE FRANÇAISE", x + 14 * u, y + 5 * u, 3.3f * u, 600, BLEU_ETAT);
        t.texte("CARTE NATIONALE D'IDENTITÉ", x + 14 * u, y + 9 * u, 2.7f * u, 500, BLEU_ETAT);
        t.droite("FRA", x + w - 5 * u, y + 6.5f * u, 4.2f * u, 600, BLEU_ETAT);
        photo(t, c, x + 5 * u, y + 15 * u, 25 * u, 31 * u);
        String[][] l = {{"NOM", c.getString("nom")}, {"Prénoms", c.getString("prenom")}, {"Sexe", c.getString("sexe")}, {"Né(e) le", c.getString("naissance")}, {"Lieu de naissance", c.getString("lieu")}, {"Taille", c.getString("taille")}};
        float[][] ou = {{34, 17}, {34, 25}, {34, 33}, {46, 33}, {34, 41}, {72, 33}};
        for (int i = 0; i < l.length; i++) {
            t.texte(l[i][0], x + ou[i][0] * u, y + ou[i][1] * u, 1.9f * u, 400, 0xFF66708A);
            t.texte(t.coupe(l[i][1], 3.1f * u, 600, (i == 0 || i == 1 || i == 4 ? 40 : 22) * u), x + ou[i][0] * u, y + (ou[i][1] + 3.2f) * u, 3.1f * u, 600, ENCRE);
        }
        t.droite("N° " + c.getString("numero"), x + w - 5 * u, y + 17 * u, 2.4f * u, 500, ENCRE);
        t.droite("Délivrée le " + Jeu.date(c.getLong("delivre")), x + w - 5 * u, y + 21 * u, 2 * u, 400, 0xFF66708A);
        t.rond(x + 3 * u, y + h - 12 * u, w - 6 * u, 9 * u, 1.2f * u, 0x18000000);
        String nom = c.getString("nom").toUpperCase().replace(' ', '<'), pre = c.getString("prenom").toUpperCase().replace(' ', '<');
        String[] mrz = {("IDFRA" + nom + "<".repeat(36)).substring(0, 36), (c.getString("numero").replace(" ", "") + "<" + pre + "<".repeat(36)).substring(0, 36)};
        for (int k = 0; k < 2; k++) for (int i = 0; i < 36; i++) t.centre(String.valueOf(mrz[k].charAt(i)), x + (6 + i * 2.51f) * u, y + h + (-9.4f + k * 3.8f) * u, 2.7f * u, 500, 0xFF2A3040);
        return y + h;
    }

    /** Rend le bas. */
    public static float permis(Toile t, CompoundTag c, float x, float y, float w) {
        float h = w * .63f, u = w / 100;
        fond(t, x, y, w, h, 0xFFF9DCE5, 0xFFEBBCCC);
        t.rond(x + 4 * u, y + 4 * u, 9 * u, 7 * u, u, BLEU_ETAT);
        t.centre("F", x + 8.5f * u, y + 7.5f * u, 4.4f * u, 600, 0xFFFFD700);
        t.texte("PERMIS DE CONDUIRE", x + 16 * u, y + 6 * u, 4 * u, 600, 0xFF7A1F3D);
        t.texte("RÉPUBLIQUE FRANÇAISE", x + 16 * u, y + 10.3f * u, 2.3f * u, 500, 0xFF7A1F3D);
        photo(t, c, x + 5 * u, y + 16 * u, 25 * u, 31 * u);
        String[][] l = {{"1.", c.getString("nom")}, {"2.", c.getString("prenom")}, {"3.", c.getString("naissance") + "  " + c.getString("lieu")}, {"4a.", Jeu.date(c.getLong("delivre"))}, {"5.", c.getString("numero")}, {"9.", "B"}};
        for (int i = 0; i < l.length; i++) {
            float cy = y + (19 + i * 5.6f) * u;
            t.texte(l[i][0], x + 34 * u, cy, 2.2f * u, 500, 0xFF7A1F3D);
            t.texte(t.coupe(l[i][1], 3.2f * u, 600, 52 * u), x + 39 * u, cy, 3.2f * u, 600, ENCRE);
        }
        if (!c.contains("points")) return y + h;
        boolean ok = c.getBoolean("valid");
        t.droite(ok ? c.getInt("points") + " / 12 points" : "ANNULÉ", x + w - 5 * u, y + h - 6 * u, 3.6f * u, 600, ok ? 0xFF1F7A35 : ROUGE_ETAT);
        if (!ok) {
            t.rect(x, y + h * .42f, w, 12 * u, 0xE0E1000F);
            t.centre("PERMIS ANNULÉ", x + w / 2, y + h * .42f + 6 * u, 6.5f * u, 600, 0xFFFFFFFF);
        }
        return y + h;
    }
}

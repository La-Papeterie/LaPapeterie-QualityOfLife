package fr.lapapeterie.qualityoflife.client.menu.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Accueil, pause, connexion et messages : titre, grand bouton et liste à gauche, la vue reste libre à droite. */
public final class PageColonne extends Page {
    private record Entree(String icone, String label, Supplier<String> pastille, Runnable clic) {}

    public final String titre;
    /** Phrase sous le titre, puis la partie en gras. */
    private final Supplier<String> phrase, gras;
    private String icone, principal;
    private Runnable action;
    private final List<Entree> entrees = new ArrayList<>();
    /** Joueurs en ville : négatif si on ne sait pas. */
    private Supplier<Integer> joueurs;
    private boolean attente;

    public PageColonne(String titre, Supplier<String> phrase, Supplier<String> gras) {
        this.titre = titre;
        this.phrase = phrase;
        this.gras = gras;
    }

    public PageColonne principal(String icone, String label, Runnable clic) { this.icone = icone; principal = label; action = clic; return this; }

    public PageColonne entree(String icone, String label, Supplier<String> pastille, Runnable clic) { entrees.add(new Entree(icone, label, pastille, clic)); return this; }

    public PageColonne joueurs(Supplier<Integer> j) { joueurs = j; return this; }

    /** Barre animée tant que quelque chose se charge. */
    public PageColonne attente() { attente = true; return this; }

    @Override
    public void dessine(Ui ui) {
        Toile t = ui.t;
        ui.voileGauche(1);
        float x = 120, l = 430;
        List<String> texte = gras != null ? List.of(phrase.get()) : t.lignes(phrase.get(), 27, 300, 640);
        if (texte.size() > 9) texte = texte.subList(0, 9);
        float haut = 129 + 36 * texte.size() + 48 + (attente ? 30 : 0) + (principal == null ? 0 : 84 + 26) + 66 * entrees.size();
        float y = Math.max(36, (t.h - haut) / 2 - 6);

        t.alpha = ui.entree(0, .35f);
        t.dx = -18 * (1 - ui.entree(0, .45f));
        t.texte(titre, x - 3, y + 39, 78, 700, Ui.BLANC);
        t.rond(x, y + 104, 72, 5, 2.5f, Ui.OR);
        y += 129;
        for (String s : texte) {
            float fx = t.texte(s, x, y + 18, 27, 300, Ui.CLAIR);
            if (gras != null) t.texte(gras.get(), fx, y + 18, 27, 500, 0xFFFFFFFF);
            y += 36;
        }
        y += 48;
        if (attente) {
            t.rond(x, y - 14, l, 6, 3, 0x26FFFFFF);
            float k = (float) (.5 - .5 * Math.cos(ui.temps * 2.4));
            t.rond(x + (l - 130) * k, y - 14, 130, 6, 3, Ui.OR);
            y += 30;
        }
        if (principal != null) {
            ui.principal("principal", icone, principal, x, y, l, 84, action);
            y += 84 + 26;
        }
        int i = 0;
        for (Entree e : entrees) {
            float k = ui.entree(.05f + .035f * i++, .4f);
            t.alpha = k;
            t.dx = -18 * (1 - k);
            ui.entree("e" + i, e.icone, e.label, e.pastille == null ? null : e.pastille.get(), false, x, y, l, 66, 27, e.clic);
            y += 66;
        }
        t.dx = 0;
        t.alpha = ui.entree(.3f, .4f);
        if (joueurs != null) {
            int n = joueurs.get();
            float cy = Math.max(y + 34, t.h - 78);
            if (cy > t.h - 16) cy = t.h - 16;
            t.disque(158, cy, 6, n < 0 ? 0xFF7C8494 : Ui.VERT);
            String s = n < 0 ? "" : String.valueOf(n);
            float fx = t.texte(s, 178, cy, 22, 600, 0xFFFFFFFF);
            t.texte(n == -1 ? "Recherche du serveur…" : n < 0 ? "Serveur injoignable" : n == 1 ? " joueur en ville" : n == 0 ? " joueur en ville" : " joueurs en ville", fx, cy, 22, 300, Ui.CLAIR);
        }
        t.alpha = 1;
    }
}

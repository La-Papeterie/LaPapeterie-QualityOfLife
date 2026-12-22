package fr.lapapeterie.qualityoflife.client.menu.ui;

import java.util.List;

/** Onglet « Nouveautés » : une note par mise à jour de mod. */
public final class PageNotes extends Page {
    public record Partie(String titre, List<String> points) {}

    /** Une mise à jour. {@code date} est déjà écrite pour le lecteur. */
    public record Note(String titre, String mod, String version, String date, boolean neuve, List<Partie> parties) {}

    private final List<Note> notes;
    private final Runnable retour;
    private int choix;
    private final Ui.Defile liste = new Ui.Defile(), texte = new Ui.Defile();
    private float souris;

    public PageNotes(List<Note> notes, Runnable retour) { this.notes = notes; this.retour = retour; }

    @Override
    public void dessine(Ui ui) {
        Toile t = ui.t;
        souris = ui.mx;
        t.rect(0, 0, t.w, t.h, Toile.voile(Ui.NUIT, .7f));
        t.alpha = ui.entree(0, .25f);
        t.dy = 14 * (1 - ui.entree(0, .35f));
        ui.tete("Nouveautés", retour);
        float h = t.h - 190 - Math.max(40, Math.min(90, t.h * .083f)), px = 570, pw = Math.min(1230, t.w - 570 - Math.min(120, t.w * .05f));
        t.rond(px, 190, pw, h, 30, Ui.PANNEAU);
        if (notes.isEmpty()) {
            t.texte("Aucune note pour le moment.", px + 44, 190 + 60, 24, 300, Ui.CLAIR);
            return;
        }
        ui.defile("dl", liste, 522, 190, h, notes.size() * 96);
        t.entre(110, 190, 402, h);
        for (int i = 0; i < notes.size(); i++) {
            Note n = notes.get(i);
            float y = 190 + i * 96 - liste.pos;
            if (y > 190 + h || y < 90) continue;
            int k = i;
            float s = ui.anim("n" + i, ui.zone("n" + i, 120, y, 390, 90, () -> { if (choix != k) { choix = k; texte.zero(); ui.force("page", 0); } })), c = ui.anim("nc" + i, i == choix);
            t.rond(120, y, 390, 90, 18, Toile.voile(0xFFFFFFFF, .125f * Math.max(s * .7f, c)));
            t.texte(t.coupe(n.titre, 24, 500, n.neuve ? 306 : 338), 146, y + 33, 24, 500, 0xFFFFFFFF);
            t.texte(t.coupe(n.mod + " " + n.version + " · " + n.date, 19, 300, 338), 146, y + 62, 19, 300, Ui.GRIS);
            if (n.neuve) t.disque(484, y + 33, 5, Ui.OR);
        }
        t.sort();

        Note n = notes.get(Math.min(choix, notes.size() - 1));
        float x = px + 44, l = pw - 108, a = t.alpha;
        t.alpha = a * ui.vers("page", 1, 12);
        t.entre(px, 194, pw, h - 8);
        float y0 = 190 + 40 - texte.pos, y = y0;
        for (String s : t.lignes(n.titre, 42, 600, l)) { t.texte(s, x, y + 26, 42, 600, Ui.BLANC); y += 50; }
        t.texte(n.mod + " " + n.version + " · " + n.date, x, y + 20, 21, 300, Ui.GRIS);
        y += 48;
        for (Partie p : n.parties) {
            y += 22;
            if (p.titre != null && !p.titre.isEmpty()) { t.texte(p.titre, x, y + 14, 25, 600, Ui.OR); y += 42; }
            for (String s : p.points) {
                List<String> ls = t.lignes(s, 23, 300, l - 28);
                t.disque(x + 8, y + 17, 4, 0xFF6D7484);
                for (String q : ls) { t.texte(q, x + 28, y + 17, 23, 300, 0xFFE1E3E8); y += 34; }
                y += 9;
            }
        }
        t.sort();
        t.alpha = a;
        ui.defile("dt", texte, px + pw - 22, 220, h - 60, y - y0 + 20 + 40 - 60);
    }

    @Override
    public boolean molette(double d) { return souris < 545 ? liste.molette(d) : texte.molette(d); }
}

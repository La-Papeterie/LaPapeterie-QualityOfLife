package com.minephone.client.pc;

import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;

/** Contour des fenêtres : ombre, barre de titre et boutons. */
final class Cadre extends Planche {
    private final ComputerScreen os;
    PlancheWin f;
    boolean devant;

    Cadre(ComputerScreen os) { this.os = os; }

    @Override
    protected void dessine() {
        float x = f.maximized ? 0 : f.x, y = f.maximized ? 0 : f.y, w = f.maximized ? W : f.w, h = f.maximized ? H - Barre.HAUTEUR : f.h, b = PlancheWin.BARRE;
        int barre = Toile.melange(PANNEAU, BLEU, devant ? .07f : 0);
        if (f.maximized) t.rect(x, y, w, h, barre);
        else {
            t.ombre(x, y + 14, w, h, 12, devant ? 40 : 22, devant ? 0x96000000 : 0x60000000);
            t.rond(x - 1, y - 1, w + 2, h + 2, 12, devant ? Toile.melange(BORD, BLEU, .35f) : BORD);
            t.rect(x - 1, y + h - 16, w + 2, 17, devant ? Toile.melange(BORD, BLEU, .35f) : BORD); // le contenu a des coins droits en bas
            t.rond(x, y, w, h, 11, barre);
        }
        PcApps.App a = PcApps.de(f.icon);
        if (a != null) tuile(t, a, x + 12, y + 9, 22);
        t.texte(t.coupe(f.titre(), 17, 500, w - 210), x + 44, y + b / 2, 17, 500, devant ? TEXTE : DOUX);
        bout("reduire", "moins", x + w - 144, y, () -> f.minimized = true, false);
        bout("agrandir", f.maximized ? "double" : "carre", x + w - 96, y, () -> f.maximized = !f.maximized, false);
        bout("fermer", "croix", x + w - 48, y, () -> os.close(f), true);
    }

    private void bout(String id, String icone, float x, float y, Runnable r, boolean rouge) {
        float k = ui.anim(f.icon + id, devant && ui.zone(id, x, y, 48, PlancheWin.BARRE, r));
        if (k > .02f) t.rond(x + 3, y + 4, 42, PlancheWin.BARRE - 8, 7, Toile.voile(rouge ? 0xFFE0392B : TEXTE, rouge ? k : .12f * k));
        t.icone(icone, x + 24, y + PlancheWin.BARRE / 2, 21, 1.9f, rouge ? Toile.melange(TEXTE, 0xFFFFFFFF, k) : TEXTE);
    }
}

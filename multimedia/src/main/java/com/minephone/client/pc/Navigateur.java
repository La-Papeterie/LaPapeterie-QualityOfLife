package com.minephone.client.pc;

import com.minephone.client.pc.sites.Page;
import com.minephone.client.pc.sites.Sites;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import java.util.ArrayList;
import java.util.List;

/** Navigateur à onglets pour les sites du mod (sans Chromium), sur l'ordinateur et sur le téléphone. */
public final class Navigateur extends Planche {
    private static final class Onglet {
        String url = "";
        Page page;
        final List<String> avant = new ArrayList<>(), apres = new ArrayList<>();
        final Ui.Defile defile = new Ui.Defile();
    }

    private final boolean mobile;
    private final String depart;
    private final List<Onglet> onglets = new ArrayList<>();
    private Onglet ici;
    private boolean grille, enLigne = true;
    private final PcField adresse = new PcField("Rechercher ou saisir une adresse").max(200);
    /** Ordinateur qui l'affiche ; null sur le téléphone. */
    ComputerScreen os;
    /** Dernier onglet fermé. */
    Runnable fin = () -> {};

    public Navigateur(String url, boolean mobile) {
        depart = url;
        this.mobile = mobile;
        adresse.onEnter = v -> {
            foyer = null;
            va(v.trim());
        };
    }

    public ComputerScreen ordi() { return os; }
    public String url() { return ici == null ? "" : ici.url; }
    public String titre() { return ici == null ? "Nouvel onglet" : ici.page.titre(); }
    public void enLigne(boolean oui) { enLigne = oui; }

    private boolean connecte() { return os == null ? enLigne : os.online; }

    private void nouveau(String u) {
        ici = new Onglet();
        onglets.add(ici);
        charge(u);
    }

    private void charge(String u) {
        ici.url = Sites.adresse(u);
        ici.page = Sites.page(ici.url, connecte());
        ici.defile.zero();
        adresse.value = ici.url;
        foyer = null;
        ici.page.ouverte();
    }

    public void va(String u) {
        ici.avant.add(ici.url);
        ici.apres.clear();
        charge(u);
    }

    private void recule() {
        if (ici.avant.isEmpty()) return;
        ici.apres.add(ici.url);
        charge(ici.avant.remove(ici.avant.size() - 1));
    }

    private void avance() {
        if (ici.apres.isEmpty()) return;
        ici.avant.add(ici.url);
        charge(ici.apres.remove(ici.apres.size() - 1));
    }

    private void prend(Onglet o) {
        ici = o;
        adresse.value = o.url;
        foyer = null;
    }

    private void ferme(Onglet o) {
        int i = onglets.indexOf(o);
        onglets.remove(o);
        if (onglets.isEmpty()) {
            if (mobile) nouveau("");
            else fin.run();
        } else if (ici == o) prend(onglets.get(Math.max(0, i - 1)));
    }

    @Override
    protected void dessine() {
        if (ici == null) nouveau(depart);
        if (mobile) {
            telephone();
            return;
        }
        // Onglets
        t.rect(X, Y, W, 46, Toile.melange(PANNEAU, TEXTE, .05f));
        float tw = Math.max(90, Math.min(240, (W - 80) / onglets.size()));
        for (int i = 0; i < onglets.size(); i++) {
            Onglet o = onglets.get(i);
            float x = X + 10 + i * tw, k = ui.anim("o" + i, ui.zone("o" + i, x, Y + 6, tw - 4, 40, () -> prend(o)));
            if (o == ici) {
                t.rond(x, Y + 6, tw - 4, 50, 10, PANNEAU);
            } else if (k > .02f) t.rond(x, Y + 8, tw - 4, 34, 9, Toile.voile(TEXTE, .07f * k));
            Sites.Entree e = Sites.de(o.url);
            tuile(t, e.icone(), e.haut(), e.bas(), x + 10, Y + 16, 20);
            t.texte(t.coupe(o.page.titre(), 16, 500, tw - 72), x + 38, Y + 26, 16, 500, o == ici ? TEXTE : DOUX);
            float f = ui.anim("f" + i, ui.zone("f" + i, x + tw - 32, Y + 14, 24, 24, () -> ferme(o)));
            if (f > .02f) t.disque(x + tw - 20, Y + 26, 12, Toile.voile(TEXTE, .12f * f));
            t.icone("croix", x + tw - 20, Y + 26, 15, 1.9f, DOUX);
        }
        icone("plus", "plus", X + 28 + onglets.size() * tw, Y + 26, 14, TEXTE, () -> nouveau(""));
        // Barre d'adresse
        t.rect(X, Y + 46, W, 54, PANNEAU);
        t.rect(X, Y + 99, W, 1, BORD);
        String[][] nav = {{"avant", "gauche"}, {"apres", "droite"}, {"maj", "actualise"}, {"accueil", "maison"}};
        Runnable[] faire = {this::recule, this::avance, () -> charge(ici.url), () -> va("")};
        for (int i = 0; i < 4; i++) {
            boolean on = i > 1 || !(i == 0 ? ici.avant : ici.apres).isEmpty();
            float cx = X + 30 + i * 42, k = ui.anim(nav[i][0], on && ui.zone(nav[i][0], cx - 18, Y + 54, 36, 36, faire[i]));
            if (k > .02f) t.disque(cx, Y + 72, 18, Toile.voile(TEXTE, .1f * k));
            t.icone(nav[i][1], cx, Y + 72, 21, 2, on ? TEXTE : PALE);
        }
        champ("adresse", null, adresse, X + 182, Y + 52, W - 246);
        String u = ici.url, titre = ici.page.titre();
        boolean garde = !u.isEmpty() && !u.startsWith("recherche");
        icone("etoile", "etoile", X + W - 32, Y + 72, 17, garde ? TEXTE : PALE, () -> { if (garde && os != null) os.addShortcut(u, titre, ""); });
        page(X, Y + 100, W, H - 100);
    }

    private void page(float x, float y, float w, float h) {
        boolean noir = sombre;
        int accent = BLEU;
        theme(false, ici.page.couleur());
        ui.teinteBarre = TEXTE;
        t.rect(x, y, w, h, FOND);
        t.entre(x, y, w, h);
        float haut = y - ici.defile.pos, bas = ici.page.rend(this, x, haut, w, h);
        t.sort();
        ui.defile("page", ici.defile, x + w - 12, y + 6, h - 12, bas - haut + 12);
        theme(noir, accent);
    }

    /** Version du téléphone : barre en bas et onglets en grille. */
    private void telephone() {
        float b = Y + H - 62;
        if (grille) {
            t.rect(X, Y, W, H, 0xFF1C1F27);
            t.centre(onglets.size() + (onglets.size() > 1 ? " onglets" : " onglet"), X + W / 2, Y + 30, 20, 600, 0xFFFFFFFF);
            float cw = (W - 44) / 2;
            for (int i = 0; i < onglets.size(); i++) {
                Onglet o = onglets.get(i);
                float x = X + 16 + i % 2 * (cw + 12), y = Y + 60 + i / 2 * 126;
                ui.zone("o" + i, x, y, cw, 114, () -> {
                    prend(o);
                    grille = false;
                });
                t.rond(x, y, cw, 114, 14, o == ici ? 0xFFFFFFFF : 0xFFD9DEE8);
                Sites.Entree e = Sites.de(o.url);
                tuile(t, e.icone(), e.haut(), e.bas(), x + 14, y + 14, 34);
                t.texte(t.coupe(o.page.titre(), 16, 600, cw - 28), x + 14, y + 68, 16, 600, 0xFF171B24);
                t.texte(t.coupe(o.url.isEmpty() ? "Accueil" : o.url, 14, 400, cw - 28), x + 14, y + 90, 14, 400, 0xFF56617A);
                ui.zone("f" + i, x + cw - 40, y, 40, 40, () -> ferme(o));
                t.icone("croix", x + cw - 22, y + 24, 18, 2, 0xFF56617A);
            }
            ui.zone("plus", X, b, 90, 62, () -> {
                nouveau("");
                grille = false;
            });
            t.icone("plus", X + 40, b + 30, 28, 2.2f, 0xFFFFFFFF);
            ui.zone("ok", X + W - 90, b, 90, 62, () -> grille = false);
            t.centre("OK", X + W - 40, b + 30, 20, 600, 0xFF4DA3FF);
            return;
        }
        page(X, Y, W, H - 62);
        t.rect(X, b, W, 62, 0xFFF7F8FB);
        t.rect(X, b, W, 1, 0xFFDDE3EC);
        ui.zone("avant", X, b, 48, 62, this::recule);
        t.icone("gauche", X + 26, b + 30, 25, 2.2f, ici.avant.isEmpty() ? 0xFFB6BECC : 0xFF1F6FE5);
        float ax = X + 50, aw = W - 160;
        boolean on = foyer == adresse;
        ui.zone("adresse", ax, b + 10, aw, 40, () -> {
            adresse.value = ici.url;
            foyer = adresse;
        });
        t.rond(ax, b + 10, aw, 40, 20, on ? 0xFFFFFFFF : 0xFFE6EAF2);
        String hote = ici.url.isEmpty() ? "Rechercher ou saisir un site" : ici.url.contains("/") ? ici.url.substring(0, ici.url.indexOf('/')) : ici.url;
        t.entre(ax + 12, b + 10, aw - 24, 40);
        if (on) {
            String s = adresse.value + (ui.temps % 1 < .55f ? "|" : "");
            t.texte(s, ax + 14 - Math.max(0, t.largeur(s, 17, 400) - aw + 34), b + 30, 17, 400, 0xFF171B24);
        } else t.centre(t.coupe(hote, 17, 500, aw - 30), ax + aw / 2, b + 30, 17, 500, ici.url.isEmpty() ? 0xFF8A94A8 : 0xFF171B24);
        t.sort();
        ui.zone("maj", X + W - 104, b, 46, 62, () -> charge(ici.url));
        t.icone("actualise", X + W - 82, b + 30, 23, 2, 0xFF1F6FE5);
        ui.zone("grille", X + W - 56, b, 56, 62, () -> grille = true);
        t.rond(X + W - 44, b + 17, 26, 26, 6, 0xFF1F6FE5);
        t.rond(X + W - 42, b + 19, 22, 22, 4.5f, 0xFFF7F8FB);
        t.centre(String.valueOf(onglets.size()), X + W - 31, b + 30, 15, 600, 0xFF1F6FE5);
    }

    @Override public void molette(float x, float y, double d) { if (ici != null) ici.defile.molette(d); }

    private Boolean avant;

    /** La connexion change : la page se recharge. */
    @Override
    public void tic() {
        if (ici != null && avant != null && avant != connecte()) charge(ici.url);
        avant = connecte();
    }
}

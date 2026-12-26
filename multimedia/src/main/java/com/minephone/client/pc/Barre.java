package com.minephone.client.pc;

import com.minephone.client.ClientEco;
import com.minephone.client.Gps;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import java.util.ArrayList;
import java.util.List;

/** Barre des tâches, menu Démarrer, zone de notification et messages. */
final class Barre extends Planche {
    static final float HAUTEUR = 54;
    private static final List<String> EPINGLES = List.of("browser", "photos", "settings", "notepad", "store");
    private final ComputerScreen os;
    boolean menu;
    private final PcField cherche = new PcField("Rechercher une application").max(30);

    Barre(ComputerScreen os) {
        this.os = os;
        cherche.onEnter = v -> {
            List<PcApps.App> l = apps();
            if (!l.isEmpty()) ouvre(l.get(0).id());
        };
    }

    void bascule() {
        menu = !menu;
        cherche.value = "";
        foyer = menu ? cherche : null;
    }

    /** La souris est-elle sur la barre ou sur le menu ? */
    boolean sous(float x, float y) { return y >= H - HAUTEUR || menu && x >= mx() && x < mx() + 660 && y >= my() && y < my() + mh(); }

    private float mh() { return Math.min(620, H - HAUTEUR - 30); }
    private float mx() { return W / 2 - 330; }
    private float my() { return H - HAUTEUR - 14 - mh(); }

    private void ouvre(String id) {
        menu = false;
        foyer = null;
        os.openApp(id);
    }

    private List<PcApps.App> apps() {
        String q = cherche.value.strip().toLowerCase();
        return PcApps.menu(os.set, Gps.admin).stream().filter(a -> a.nom().toLowerCase().contains(q)).toList();
    }

    @Override
    protected void dessine() {
        float y = H - HAUTEUR;
        t.rect(0, y, W, HAUTEUR, Toile.voile(sombre ? 0xFF151B26 : 0xFFEEF2F8, .94f));
        t.trait(0, y, W, Toile.voile(TEXTE, .12f));
        // Applications, au centre
        List<Object> l = new ArrayList<>(EPINGLES);
        for (PlancheWin w : os.fenetres()) if (!EPINGLES.contains(w.icon) || compte(w.icon, l) > 0 && os.trouve(w.icon) != w) l.add(w);
        float pas = Math.min(54, (W - 560) / (l.size() + 1)), x = W / 2 - pas * (l.size() + 1) / 2;
        float k = ui.anim("menu", ui.zone("menu", x, y, pas, HAUTEUR, this::bascule));
        if (k > .02f || menu) t.rond(x + 4, y + 5, pas - 8, HAUTEUR - 10, 8, Toile.voile(TEXTE, menu ? .14f : .1f * k));
        for (int i = 0; i < 4; i++) t.rond(x + pas / 2 - 13 + i % 2 * 14, y + HAUTEUR / 2 - 13 + i / 2 * 14, 12, 12, 2.5f, 0xFF6CC0FF, 0xFF1F7FE8);
        for (Object o : l) {
            x += pas;
            PlancheWin w = o instanceof PlancheWin p ? p : os.trouve((String) o);
            String id = w == null ? (String) o : w.icon;
            boolean devant = w != null && w == os.devant();
            k = ui.anim("b" + id + (o instanceof PlancheWin ? "+" + l.indexOf(o) : ""), ui.zone("b" + l.indexOf(o), x, y, pas, HAUTEUR, () -> {
                menu = false;
                if (w == null) os.openApp(id);
                else if (devant) w.minimized = true;
                else os.montre(w);
            }));
            if (k > .02f || devant) t.rond(x + 4, y + 5, pas - 8, HAUTEUR - 10, 8, Toile.voile(TEXTE, devant ? .13f : .1f * k));
            PcApps.App a = PcApps.de(id);
            if (a != null) tuile(t, a, x + pas / 2 - 16, y + 10 - 2 * k, 32);
            if (w != null) t.rond(x + pas / 2 - (devant ? 10 : 4), y + HAUTEUR - 7, devant ? 20 : 8, 3.5f, 2, devant ? BLEU : PALE);
            if (k > .6f) infobulle(w == null ? a == null ? id : a.nom() : w.titre(), x + pas / 2, y - 22);
        }
        zoneNotif(y);
        if (menu) menuDemarrer();
        message(y);
        int clair = os.setting("bright", 100);
        if (os.set.getBoolean("night")) t.rect(0, 0, W, H, 0x26FF8A00);
        if (clair < 100) t.rect(0, 0, W, H, (int) ((100 - clair) * 1.8f) << 24);
    }

    private static int compte(String id, List<Object> l) { return (int) l.stream().filter(id::equals).count(); }

    private void infobulle(String s, float cx, float cy) {
        float w = t.largeur(s, 16, 500) + 24;
        t.rond(cx - w / 2, cy - 16, w, 32, 8, PANNEAU);
        t.centre(s, cx, cy, 16, 500, TEXTE);
    }

    private void zoneNotif(float y) {
        String h = Jeu.heure(), d = Jeu.jour();
        float x = W - 16;
        t.droite(h, x, y + 19, 16, 500, TEXTE);
        t.droite(d, x, y + 38, 15, 400, DOUX);
        x -= Math.max(t.largeur(h, 16, 500), t.largeur(d, 15, 400)) + 20;
        float w = os.laptop ? 108 : 76, k = ui.anim("notif", ui.zone("notif", x - w, y + 6, w, HAUTEUR - 12, () -> ouvre("network")));
        if (k > .02f) t.rond(x - w, y + 6, w, HAUTEUR - 12, 8, Toile.voile(TEXTE, .1f * k));
        float cx = x - 20;
        if (os.laptop) {
            t.icone("batterie", cx, y + HAUTEUR / 2, 26, 1.8f, TEXTE);
            cx -= 34;
        }
        t.icone("son", cx, y + HAUTEUR / 2, 23, 1.8f, os.setting("vol", 70) == 0 ? PALE : TEXTE);
        t.icone(os.online ? "wifi" : "horsligne", cx - 34, y + HAUTEUR / 2, 24, 2, os.online ? TEXTE : ROUGE);
    }

    private void menuDemarrer() {
        float x = mx(), y = my(), w = 660, h = mh();
        t.ombre(x, y + 14, w, h, 16, 44, 0x80000000);
        t.rond(x - 1, y - 1, w + 2, h + 2, 17, BORD);
        t.rond(x, y, w, h, 16, sombre ? 0xFF1A2230 : 0xFFF8FAFD);
        ui.zone("menu/fond", x, y, w, h, () -> {});
        champ("menu/cherche", null, cherche, x + 32, y + 28, w - 64);
        t.texte(cherche.value.isBlank() ? "Applications" : "Résultats", x + 34, y + 98, 18, 600, TEXTE);
        float sx = x + w - 34 - t.largeur("Store", 17, 500);
        lien("menu/store", "Store", sx, y + 98, 17, () -> ouvre("store"));
        float cw = (w - 40) / 5, cy = y + 122;
        List<PcApps.App> l = apps();
        for (int i = 0; i < l.size(); i++) {
            PcApps.App a = l.get(i);
            float ax = x + 20 + i % 5 * cw, ay = cy + i / 5 * 112;
            if (ay + 108 > y + h - 70) break;
            float k = ui.anim("menu/" + a.id(), ui.zone("menu/" + a.id(), ax + 2, ay, cw - 4, 108, () -> ouvre(a.id())));
            if (k > .02f) t.rond(ax + 2, ay, cw - 4, 108, 12, Toile.voile(TEXTE, .08f * k));
            tuile(t, a, ax + cw / 2 - 25, ay + 14 - 2 * k, 50);
            t.centre(t.coupe(a.nom(), 16, 500, cw - 12), ax + cw / 2, ay + 85, 16, 500, TEXTE);
        }
        if (l.isEmpty()) t.centre("Aucune application. Regarde dans le Store.", x + w / 2, cy + 60, 18, 400, DOUX);
        t.rect(x + 1, y + h - 66, w - 2, 1, BORD);
        String moi = Jeu.pseudo();
        initiale(moi, x + 52, y + h - 33, 19, BLEU);
        t.texte(moi, x + 84, y + h - 33, 18, 600, TEXTE);
        icone("menu/eteindre", "puissance", x + w - 46, y + h - 33, 20, TEXTE, os::onClose);
    }

    /** Virement, erreur… : une bulle en bas à droite pendant quelques secondes. */
    private void message(float bas) {
        long age = System.currentTimeMillis() - ClientEco.lastMsgAt;
        if (age > 4000 || ClientEco.lastMsg.isEmpty()) return;
        float k = Math.min(1, age / 220f) * Math.min(1, (4000 - age) / 300f), w = 420;
        List<String> l = t.lignes(ClientEco.lastMsg, 18, 400, w - 86);
        float h = 32 + l.size() * 25, x = W - (w + 18) * k, y = bas - h - 16;
        t.ombre(x, y + 8, w, h, 14, 24, 0x70000000);
        t.rond(x, y, w, h, 14, PANNEAU);
        t.rond(x + 16, y + h / 2 - 18, 36, 36, 10, Toile.voile(BLEU, .2f));
        t.icone("info", x + 34, y + h / 2, 22, 2, BLEU);
        for (int i = 0; i < l.size(); i++) t.texte(l.get(i), x + 68, y + 29 + i * 25, 18, 400, TEXTE);
    }
}

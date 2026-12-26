package fr.lapapeterie.qualityoflife.client.menu.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Souris, clavier et éléments communs des menus. Tout est redessiné à chaque image ; les zones cliquables posées
 * pendant le dessin servent aux clics jusqu'à l'image suivante.
 */
public final class Ui {
    // ---------- Couleurs ----------
    public static final int BLANC = 0xFFF5F3EE, CLAIR = 0xFFC9CCD3, GRIS = 0xFFA9AEBB, OR = 0xFFE3AE4F, OR_HAUT = 0xFFEDBB60, OR_BAS = 0xFFDDA443,
            ENCRE = 0xFF1A1408, NUIT = 0xFF090C12, PANNEAU = 0x9E12161F, ROUGE = 0xFFE5735F, VERT = 0xFF5FD08A;

    /** Appelée pendant un glissement, avec la position dans la zone (0 à 1). */
    public interface Glisse { void a(double f); }

    private record Zone(String id, float x0, float y0, float x1, float y1, Runnable clic, Glisse glisse, Runnable fin, float g0, float g1) {}

    public final Toile t;
    public float mx = -1, my = -1, dt;
    /** Secondes depuis l'ouverture. */
    public float temps;
    private final List<Zone> zones = new ArrayList<>();
    private final Map<String, Float> anims = new HashMap<>();
    private String foyer;
    private Zone prise;
    /** Bruit de clic. */
    public Runnable son = () -> {};
    public boolean main;
    /** Couleur des barres de défilement : foncée sur un fond clair. */
    public int teinteBarre = 0xFFFFFFFF;

    public Ui(Toile t) { this.t = t; }

    public void debut(int lpx, int hpx, float sx, float sy, float dt) {
        t.debut(lpx, hpx);
        float x = sx / t.u, y = sy / t.u;
        if (Math.abs(x - mx) + Math.abs(y - my) > 1.5f) foyer = null;
        mx = x;
        my = y;
        this.dt = Math.min(.1f, dt);
        temps += this.dt;
        zones.clear();
        main = false;
    }

    /** Valeur qui glisse vers 0 ou 1 selon l'état : sert aux survols et aux interrupteurs. */
    public float anim(String id, boolean oui) { return vers(id, oui ? 1 : 0, 14); }

    public float vers(String id, float but, float vitesse) {
        Float a = anims.get(id);
        float r = a == null ? but : a + (but - a) * (1 - (float) Math.exp(-dt * vitesse));
        if (Math.abs(r - but) < .002f) r = but;
        anims.put(id, r);
        return r;
    }

    public void force(String id, float v) { anims.put(id, v); }

    /** Apparition en douceur : 0 au début, 1 ensuite. */
    public float entree(float retard, float duree) {
        float k = Math.max(0, Math.min(1, (temps - retard) / duree));
        return 1 - (1 - k) * (1 - k) * (1 - k);
    }

    // ---------- Zones ----------
    private Zone pose(String id, float x, float y, float w, float h, Runnable clic, Glisse glisse, Runnable fin) {
        int[] k = t.cadre();
        x += t.dx; y += t.dy;
        Zone z = new Zone(id, Math.max(x, k[0] / t.u), Math.max(y, k[1] / t.u), Math.min(x + w, k[2] / t.u), Math.min(y + h, k[3] / t.u), clic, glisse, fin, x, x + w);
        if (z.x1 > z.x0 && z.y1 > z.y0) zones.add(z);
        return z;
    }

    private boolean dans(Zone z, float x, float y) { return x >= z.x0 && x < z.x1 && y >= z.y0 && y < z.y1; }

    /** Zone cliquable. Vrai si elle est survolée (souris) ou choisie (clavier). */
    public boolean zone(String id, float x, float y, float w, float h, Runnable clic) {
        Zone z = pose(id, x, y, w, h, clic, null, null);
        return actif(z);
    }

    public boolean curseur(String id, float x, float y, float w, float h, Glisse g, Runnable fin) {
        return actif(pose(id, x, y, w, h, null, g, fin));
    }

    private boolean actif(Zone z) {
        if (prise != null) return prise.id.equals(z.id);
        boolean r = foyer != null ? foyer.equals(z.id) : dans(z, mx, my);
        main |= r;
        return r;
    }

    public boolean tenu(String id) { return prise != null && prise.id.equals(id); }

    /** Vrai si le clic a servi. */
    public boolean clic(float sx, float sy) {
        float x = sx / t.u, y = sy / t.u;
        for (int i = zones.size() - 1; i >= 0; i--) {
            Zone z = zones.get(i);
            if (!dans(z, x, y)) continue;
            active(z, x);
            return true;
        }
        return false;
    }

    private void active(Zone z, float x) {
        if (z.glisse != null) { prise = z; z.glisse.a((x - z.g0) / (z.g1 - z.g0)); }
        else if (z.clic != null) { son.run(); z.clic.run(); }
    }

    public boolean glisse(float sx) {
        if (prise == null) return false;
        prise.glisse.a((sx / t.u - prise.g0) / (prise.g1 - prise.g0));
        return true;
    }

    public boolean lache() {
        if (prise == null) return false;
        Zone z = prise;
        prise = null;
        if (z.fin != null) z.fin.run();
        son.run();
        return true;
    }

    /** Passe à l'élément suivant (1) ou précédent (-1) au clavier. */
    public void avance(int sens) {
        if (zones.isEmpty()) return;
        int i = -1;
        for (int k = 0; k < zones.size(); k++) if (zones.get(k).id.equals(foyer)) i = k;
        foyer = zones.get(i < 0 ? sens > 0 ? 0 : zones.size() - 1 : Math.floorMod(i + sens, zones.size())).id;
    }

    public boolean entrer() {
        for (Zone z : zones) if (z.id.equals(foyer) && z.clic != null) { son.run(); z.clic.run(); return true; }
        return false;
    }

    // ---------- Éléments communs ----------
    public interface Fond { void dessine(Toile t); }

    /** Voile sombre à gauche, transparent à droite : le texte reste lisible sur n'importe quelle photo. */
    public void voileGauche(float force) {
        float[] x = {0, .24f, .52f, .72f}, a = {.88f, .72f, .18f, 0};
        float l = Math.min(t.w, 1920);
        for (int i = 0; i < 3; i++) {
            int g = Toile.voile(NUIT, a[i] * force), d = Toile.voile(NUIT, a[i + 1] * force);
            t.degrade(x[i] * l, 0, (x[i + 1] - x[i]) * l, t.h, g, g, d, d);
        }
        t.degrade(0, t.h * .74f, t.w, t.h * .26f + 1, NUIT & 0xFFFFFF, Toile.voile(NUIT, .5f * force), Toile.voile(NUIT, .5f * force), NUIT & 0xFFFFFF);
    }

    /** Grand bouton doré. */
    public void principal(String id, String icone, String label, float x, float y, float w, float h, Runnable clic) {
        float k = anim(id, zone(id, x, y, w, h, clic));
        t.ombre(x, y + 10, w, h, 20, 26, Toile.voile(OR, .18f + .2f * k));
        t.rond(x, y, w, h, 20, Toile.melange(OR_HAUT, 0xFFFFD489, k), Toile.melange(OR_BAS, 0xFFEDB658, k));
        t.icone(icone, x + 46 + 3 * k, y + h / 2, 32, 2.6f, ENCRE);
        t.texte(label, x + 80 + 4 * k, y + h / 2, 31, 600, ENCRE);
    }

    /** Ligne de menu : icône, texte, et pastille facultative. */
    public void entree(String id, String icone, String label, String pastille, boolean choisi, float x, float y, float w, float h, float taille, Runnable clic) {
        float k = anim(id, zone(id, x, y, w, h, clic)), c = anim(id + "/c", choisi), f = Math.max(k * .8f, c);
        if (f > 0) t.rond(x, y + 1, w, h - 2, 18, Toile.voile(0xFFFFFFFF, .125f * f));
        int teinte = Toile.melange(CLAIR, 0xFFFFFFFF, Math.max(k, c));
        t.icone(icone, x + 46, y + h / 2, 29, 1.9f, Toile.melange(teinte, OR, c));
        t.texte(label, x + 82 + 4 * k * (1 - c), y + h / 2, taille, choisi ? 500 : 400, teinte);
        if (pastille != null) {
            float l = Math.max(32, t.largeur(pastille, 18, 600) + 22);
            t.rond(x + w - 32 - l, y + h / 2 - 15, l, 30, 15, OR);
            t.centre(pastille, x + w - 32 - l / 2, y + h / 2, 18, 600, ENCRE);
        }
    }

    /** Petit bouton gris (doré si important). */
    public void bouton(String id, String label, float x, float y, float w, float h, boolean important, Runnable clic) {
        float k = clic == null ? 0 : anim(id, zone(id, x, y, w, h, clic));
        if (important) t.rond(x, y, w, h, 14, Toile.melange(OR, 0xFFF6CB7E, k));
        else t.rond(x, y, w, h, 14, Toile.voile(0xFFFFFFFF, clic == null ? .05f : .1f + .1f * k));
        t.centre(t.coupe(label, 21, important ? 600 : 400, w - 20), x + w / 2, y + h / 2, 21, important ? 600 : 400, important ? ENCRE : clic == null ? GRIS : 0xFFFFFFFF);
    }

    public float largeurBouton(String label) { return t.largeur(label, 21, 600) + 52; }

    /** Bouton rond avec une icône. */
    public void rondIcone(String id, String icone, float cx, float cy, float r, int couleur, Runnable clic) {
        float k = anim(id, zone(id, cx - r, cy - r, 2 * r, 2 * r, clic));
        t.disque(cx, cy, r, Toile.voile(0xFFFFFFFF, .1f + .12f * k));
        t.icone(icone, cx, cy, r * .98f, 2.3f, couleur);
    }

    /** Titre d'un écran, avec le bouton de retour. */
    public void tete(String titre, Runnable retour) {
        rondIcone("retour", "retour", 148, 110, 28, 0xFFFFFFFF, retour);
        t.texte(titre, 202, 110, 50, 600, BLANC);
    }

    // ---------- Défilement ----------
    /** Position d'une liste qui défile, adoucie. */
    public static final class Defile {
        public float but, pos, max;
        private boolean pris;

        public boolean molette(double d) {
            if (max <= 0) return false;
            but = Math.max(0, Math.min(max, but - (float) d * 90));
            return true;
        }

        public void zero() { but = pos = 0; }
    }

    /** À appeler avant de dessiner le contenu, haut de {@code total}, dans un cadre haut de {@code h}. */
    public void defile(String id, Defile d, float x, float y, float h, float total) {
        d.max = Math.max(0, total - h);
        d.but = Math.max(0, Math.min(d.max, d.but));
        d.pos += (d.but - d.pos) * (1 - (float) Math.exp(-dt * 18));
        if (Math.abs(d.but - d.pos) < .3f) d.pos = d.but;
        if (d.max <= 0) return;
        float l = Math.max(48, h * h / total), course = h - l, by = y + course * d.pos / d.max;
        float k = anim(id, curseurVertical(id, x - 8, y, 22, h, l, d));
        t.rond(x, by, 6, l, 3, Toile.voile(teinteBarre, .16f + .25f * k));
    }

    private Defile barre;
    private float barreY, barreH, barreL, barreD;

    private boolean curseurVertical(String id, float x, float y, float w, float h, float l, Defile d) {
        if (barre == d) {
            barreY = y; barreH = h; barreL = l;
            d.but = d.pos = Math.max(0, Math.min(d.max, (my - barreD - y) / (h - l) * d.max));
            return true;
        }
        return zone(id, x, y, w, h, () -> {
            float by = y + (h - l) * d.pos / Math.max(1, d.max);
            barre = d;
            barreD = my >= by && my < by + l ? my - by : l / 2;
        });
    }

    /** Fin d'appui sur la souris : la barre de défilement est lâchée. */
    public void relache() { barre = null; }
}

package com.minephone.client.pc;

import com.minephone.client.RoadOverlay;
import com.minephone.client.Roads;
import com.minephone.gps.Trace;
import com.minephone.quetes.Mission;
import com.minephone.quetes.ServerQuetes;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/**
 * GPS Studio : routes, adresses et quêtes du GPS, partagées avec tous les joueurs (modification : administrateurs).
 * On choisit une route toute prête, on la trace ; les ponts et tunnels se posent ensuite dessus.
 */
public final class GpsStudio extends Planche {
    /** Le jeu, vu du logiciel. */
    public interface Monde {
        String dim();
        /** x, y, z du joueur. */
        double[] moi();
        /** Nom, x, z des autres joueurs. */
        List<Object[]> autres();
        boolean admin();
        List<CompoundTag> lieux();
        List<Mission> missions();
        /** Touche qui valide une mission. */
        String touche();
        void envoie(CompoundTag t);
        /** Hauteur la plus basse du monde. */
        int bas();
    }

    private static final int JAUNE = 0xFFFFD60A, C_PONT = 0xFFFF9F2E, C_TUNNEL = 0xFFB98CFF, NUL = Integer.MIN_VALUE;
    private static final String[] ONGLETS = {"Carte", "Routes", "Adresses", "Quêtes"};

    private final Monde m;
    private int onglet;
    private final Ui.Defile palette = new Ui.Defile(), fiche = new Ui.Defile(), table = new Ui.Defile();
    private final PcField cherche = new PcField("Rechercher…").max(40);
    private final Vue v = new Vue();
    private boolean cadree;

    // ---- outil en main : rien (déplacer, choisir), un modèle de route, un pont ou un tunnel
    private ModeleRoute modele;
    private String ouvrage;
    /** Premier clic d'un ouvrage : distance sur la route choisie, ou -1. */
    private double debut = -1;

    // ---- route en cours : nouvelle (id 0) ou choisie
    private long id;
    /** x, y (NUL : au sol), z. */
    private final List<int[]> pts = new ArrayList<>();
    private List<Trace.Ouvrage> ov = new ArrayList<>();
    private boolean forme, change;
    private int tire = -1;
    private String type = "rue";
    private ModeleRoute genre = ModeleRoute.DOUBLE;
    private boolean pietons;
    private int largeur;
    private final PcField nom = new PcField("Rue de la Paix, D12, A6…").max(48), vitesse = new PcField("50").max(3), peage = new PcField("0").max(6),
            ville = new PcField("Ville").max(32), cp = new PcField("Code").max(10), pays = new PcField("Pays").max(32);
    private final PcField[] depart = {new PcField("X").max(9), new PcField("sol").max(5), new PcField("Z").max(9)}, arrivee = {new PcField("X").max(9), new PcField("sol").max(5), new PcField("Z").max(9)};
    private String lus = "";

    // ---- adresses
    private long lieu;
    private final PcField lNom = new PcField("12 rue de la Paix").max(48), lCat = new PcField("Rue, lieu, commerce…").max(24);
    private final PcField[] lPos = {new PcField("X").max(9), new PcField("Y").max(5), new PcField("Z").max(9)};
    private String erreur = "";

    // ---- quêtes
    private String qId = "", qDim = "", qMsg = "";
    private int qRegle;
    private boolean qActive, qGps;
    private final PcField qTitre = new PcField("Va à la banque").max(40), qTexte = new PcField("Ce que le joueur doit faire").max(120), qNombre = new PcField("10").max(5);
    private final PcField[] qPos = {new PcField("X").max(9), new PcField("Y").max(5), new PcField("Z").max(9)};

    public GpsStudio(Monde m) { this.m = m; }

    void quetes() { onglet = 3; }

    // ================================================================ dessin

    private boolean edite() { return m.admin() && (id != 0 || modele != null || !pts.isEmpty()); }

    @Override
    protected void fond(Crayon c) {
        if (onglet != 0) return;
        float gauche = m.admin() ? 316 : 0, droite = edite() ? 392 : 0;
        v.x = X + 12 + gauche;
        v.y = Y + 72;
        float large = W - 24 - gauche - droite;
        if (v.w > 0) v.cx += (large - v.w) / 2 / v.ppb; // la fiche s'ouvre : la carte ne bouge pas sous la souris
        v.w = large;
        v.h = H - 84;
        double[] moi = m.moi();
        if (!cadree) {
            cadree = true;
            v.cx = moi[0];
            v.cz = moi[2];
        }
        c.carte(v.x, v.y, v.w, v.h, v.cx, v.cz, v.ppb);
        c.cadre(v.x, v.y, v.w, v.h);
        for (int passe = 0; passe < 3; passe++) for (Roads.Way w : Roads.WAYS) if (w.dim.equals(m.dim()) && w.id != id) route(c, w, passe);
        Roads.Way s = choisie();
        if (s != null || pts.size() > 1) enCours(c);
        c.fin();
    }

    private float epaisseur(int largeur) { return Math.max(4, Math.min(70, largeur * v.ppb * .9f)); }

    /** Passe 0 : bords, 1 : chaussée, 2 : marquages. */
    private void route(Crayon c, Roads.Way w, int passe) {
        float e = epaisseur(w.width);
        for (Roads.Morceau t : Roads.morceaux(w)) {
            float x0 = v.ex(t.x0()), y0 = v.ez(t.z0()), x1 = v.ex(t.x1()), y1 = v.ez(t.z1());
            if (Math.max(x0, x1) < v.x - e || Math.min(x0, x1) > v.x + v.w + e || Math.max(y0, y1) < v.y - e || Math.min(y0, y1) > v.y + v.h + e) continue;
            troncon(c, x0, y0, x1, y1, e, couleur(w), w.dir, w.width, t.kind(), passe);
        }
    }

    private void troncon(Crayon c, float x0, float y0, float x1, float y1, float e, int couleur, int sens, int large, String kind, int passe) {
        float[] l = {x0, y0, x1, y1};
        if (passe == 0) {
            c.trait(l, e + (kind.isEmpty() ? 3 : 9), kind.equals(Trace.PONT) ? C_PONT : kind.equals(Trace.TUNNEL) ? 0xFF5B3E99 : 0xFF0B1018);
            return;
        }
        if (passe == 1) {
            c.trait(l, e, kind.equals(Trace.TUNNEL) ? Toile.melange(couleur, 0xFF1A1426, .62f) : couleur);
            return;
        }
        float len = (float) Math.hypot(x1 - x0, y1 - y0);
        if (len < 1) return;
        float ux = (x1 - x0) / len, uy = (y1 - y0) / len;
        if (sens == 0 && e >= 14) for (int k = large >= 10 ? -1 : 0; k <= (large >= 10 ? 1 : 0); k++) for (float d = 4; d + 9 < len; d += 20)
            c.trait(new float[]{x0 + ux * d - uy * e / 4 * k, y0 + uy * d + ux * e / 4 * k, x0 + ux * (d + 9) - uy * e / 4 * k, y0 + uy * (d + 9) + ux * e / 4 * k}, Math.max(1.4f, e * .05f), k == 0 && large >= 10 ? 0xFFFFE27A : 0xFFFFFFFF);
        if (sens != 0 && e >= 7) for (float d = 18; d < len - 8; d += 54) {
            float f = Math.min(8, e * .32f) * sens, x = x0 + ux * d, y = y0 + uy * d;
            c.trait(new float[]{x - ux * f - uy * f, y - uy * f + ux * f, x + ux * f * .6f, y + uy * f * .6f, x - ux * f + uy * f, y - uy * f - ux * f}, Math.max(1.8f, e * .1f), 0xFFFFFFFF);
        }
    }

    private static int couleur(Roads.Way w) { return teinte(w.type, w.noCar); }

    static int teinte(String type, boolean pietons) {
        if (pietons) return 0xFF3C9A63;
        return switch (type) {
            case "autoroute" -> 0xFF3569C9;
            case "voie rapide" -> 0xFF2A86A8;
            case "nationale" -> 0xFFC24A45;
            case "départementale" -> 0xFFC79A2B;
            case "boulevard", "avenue", "route" -> 0xFF6F7A8C;
            case "chemin" -> 0xFF93714A;
            case "piéton", "allée" -> 0xFF3C9A63;
            case "parking" -> 0xFF4C5668;
            case "rond-point" -> 0xFF7D62C4;
            default -> 0xFF566275;
        };
    }

    /** Route choisie ou en train d'être tracée. */
    private void enCours(Crayon c) {
        float e = epaisseur(largeur);
        double[] d = Trace.distances(pts);
        for (int passe = 0; passe < 3; passe++) for (int i = 0; i + 1 < pts.size(); i++) {
            double len = d[i + 1] - d[i];
            List<Double> bouts = new ArrayList<>(List.of(d[i], d[i + 1]));
            List<Trace.Ouvrage> tous = new ArrayList<>(ov);
            if (debut >= 0 && ouvrage != null) tous = Trace.propres(avec(tous, ouvrage, debut, sous()), (int) Math.ceil(d[d.length - 1]));
            for (Trace.Ouvrage o : tous) for (double b : new double[]{o.a(), o.b()}) if (b > d[i] && b < d[i + 1]) bouts.add(b);
            bouts.sort(null);
            for (int k = 0; k + 1 < bouts.size(); k++) {
                double[] p = Trace.au(pts, d, bouts.get(k)), q = Trace.au(pts, d, bouts.get(k + 1));
                float x0 = v.ex(p[0]), y0 = v.ez(p[1]), x1 = v.ex(q[0]), y1 = v.ez(q[1]);
                if (len <= 0) continue;
                if (passe == 0) c.trait(new float[]{x0, y0, x1, y1}, e + 12, JAUNE);
                troncon(c, x0, y0, x1, y1, e, teinte(type, pietons), genre.sens, largeur, Trace.a(tous, (bouts.get(k) + bouts.get(k + 1)) / 2), passe);
            }
        }
    }

    private static List<Trace.Ouvrage> avec(List<Trace.Ouvrage> l, String kind, double a, double b) {
        List<Trace.Ouvrage> n = new ArrayList<>(l);
        n.add(new Trace.Ouvrage(kind, (int) Math.round(Math.min(a, b)), (int) Math.round(Math.max(a, b))));
        return n;
    }

    /** Distance, sur la route choisie, du point sous la souris. */
    private double sous() {
        double x = v.mx(ui.mx) - .5, z = v.mz(ui.my) - .5, bd = 1e9, at = 0;
        double[] d = Trace.distances(pts);
        for (int i = 0; i + 1 < pts.size(); i++) {
            int[] a = pts.get(i), b = pts.get(i + 1);
            double vx = b[0] - a[0], vz = b[2] - a[2], l2 = vx * vx + vz * vz, k = l2 < 1e-6 ? 0 : Math.max(0, Math.min(1, ((x - a[0]) * vx + (z - a[2]) * vz) / l2)), e = Math.hypot(a[0] + vx * k - x, a[2] + vz * k - z);
            if (e < bd) {
                bd = e;
                at = d[i] + (d[i + 1] - d[i]) * k;
            }
        }
        return at;
    }

    @Override
    protected void dessine() {
        if (id != 0 && Roads.byId(id) == null) abandonne();
        lisCoordonnees();
        // Fond, sauf sous la carte
        if (onglet == 0) {
            t.rect(X, Y, W, v.y - Y, FOND);
            t.rect(X, v.y, v.x - X, v.h, FOND);
            t.rect(v.x + v.w, v.y, X + W - v.x - v.w, v.h, FOND);
            t.rect(X, v.y + v.h, W, Y + H - v.y - v.h + 1, FOND);
        } else t.rect(X, Y, W, H, FOND);
        t.rond(X + 14, Y + 14, 40, 40, 11, 0xFF2F6BE0, 0xFF1D4AA8);
        t.icone("fleche", X + 34, Y + 34, 24, 2.4f, 0xFFFFFFFF);
        t.texte("GPS Studio", X + 66, Y + 34, 26, 600, TEXTE);
        onglets("onglet", ONGLETS, onglet, X + 240, Y + 14, 40, i -> {
            onglet = i;
            table.zero();
            cherche.value = "";
        });
        pastille(m.admin() ? "Administrateur" : "Lecture seule", X + W - 14, Y + 34, m.admin() ? VERT : ORANGE);
        switch (onglet) {
            case 0 -> pageCarte();
            case 1 -> pageRoutes();
            case 2 -> pageLieux();
            default -> pageQuetes();
        }
    }

    // ================================================================ carte

    private void pageCarte() {
        t.entre(v.x, v.y, v.w, v.h);
        float pris = 0;
        List<float[]> noms = new ArrayList<>();
        if (v.ppb >= 1) for (Roads.Way w : Roads.WAYS) {
            if (!w.dim.equals(m.dim()) || w.name.isBlank()) continue;
            int[] c = Roads.middle(w);
            if (c == null || !v.dans(v.ex(c[0]), v.ez(c[2]))) continue;
            float x = v.ex(c[0]), y = v.ez(c[2]), l = t.largeur(w.name, 16, 600) / 2 + 14;
            if (noms.stream().anyMatch(n -> Math.abs(n[0] - x) < n[2] + l && Math.abs(n[1] - y) < 28)) continue;
            noms.add(new float[]{x, y, l});
            etiquette(w.name, x, y, w.id == id ? JAUNE : TEXTE);
        }
        if (m.admin() && ouvrage == null) for (int i = 0; i < pts.size(); i++) {
            float x = v.ex(pts.get(i)[0]), y = v.ez(pts.get(i)[2]);
            boolean s = Math.hypot(ui.mx - x, ui.my - y) < 13;
            t.disque(x, y, s ? 12 : 10, 0xFF0B1018);
            t.disque(x, y, s ? 10 : 8, 0xFFFFFFFF);
            t.disque(x, y, s ? 7 : 5, i == 0 ? VERT : i == pts.size() - 1 ? ROUGE : ORANGE);
            if (i == 0 || i == pts.size() - 1 && i > 0) etiquette(i == 0 ? "Départ" : "Arrivée", x, y - 28, i == 0 ? VERT : 0xFFFF9C9C);
        }
        for (Object[] j : m.autres()) {
            float x = v.ex((double) j[1] - .5), y = v.ez((double) j[2] - .5);
            t.disque(x, y, 9, 0xFFFFFFFF);
            t.disque(x, y, 7, VERT);
            etiquette((String) j[0], x, y - 24, TEXTE);
        }
        double[] moi = m.moi();
        t.disque(v.ex(moi[0] - .5), v.ez(moi[2] - .5), 10, 0xFFFFFFFF);
        t.disque(v.ex(moi[0] - .5), v.ez(moi[2] - .5), 7.5f, BLEU);
        // Position et consigne
        String ici = v.dans(ui.mx, ui.my) ? "X " + (int) Math.floor(v.mx(ui.mx)) + "   Z " + (int) Math.floor(v.mz(ui.my)) : "";
        if (!ici.isEmpty()) etiquette(ici, v.x + 24 + t.largeur(ici, 16, 600) / 2, v.y + v.h - 26, DOUX);
        String aide = consigne();
        if (!aide.isEmpty()) {
            float l = t.largeur(aide, 19, 500) + 44;
            t.rond(v.x + (v.w - l) / 2, v.y + 14, l, 42, 21, 0xE60B0F16);
            t.centre(aide, v.x + v.w / 2, v.y + 35, 19, 500, TEXTE);
        }
        t.sort();
        float bx = v.x + v.w - 34;
        icone("z+", "plus", bx, v.y + v.h - 126, 21, TEXTE, () -> v.zoome(v.x + v.w / 2, v.y + v.h / 2, 1.5));
        icone("z-", "moins", bx, v.y + v.h - 80, 21, TEXTE, () -> v.zoome(v.x + v.w / 2, v.y + v.h / 2, 1 / 1.5));
        icone("moi", "cible", bx, v.y + v.h - 34, 21, TEXTE, () -> {
            v.cx = moi[0];
            v.cz = moi[2];
        });
        if (m.admin()) palette();
        if (edite()) fiche(X + W - 392, v.y, 380, v.h);
    }

    private String consigne() {
        if (!m.admin()) return "";
        if (ouvrage != null) {
            String n = ouvrage.equals(Trace.PONT) ? "pont" : "tunnel";
            return debut < 0 ? "Clique sur une route, là où le " + n + " commence" : "Clique où le " + n + " finit";
        }
        if (modele != null && id == 0) return pts.isEmpty() ? "Clique sur la carte pour poser le départ" : pts.size() == 1 ? "Clique pour poser la suite de la route" : "Continue, ou enregistre avec Entrée";
        if (id != 0) return "Tire un point pour le déplacer · clic droit pour l'enlever";
        return "";
    }

    private void palette() {
        float x = X + 12, y = v.y, w = 304, h = v.h;
        panneau(x, y, w, h);
        outil("deplacer", "fleche", "Choisir et déplacer", null, x + 12, y + 12, w - 24, modele == null && ouvrage == null, TEXTE, () -> {
            modele = null;
            ouvrage = null;
            debut = -1;
            if (id == 0) abandonne();
        });
        float haut = section("Routes à tracer", x + 14, y + 72, w - 28), bas = y + h - 166;
        t.entre(x, haut, w, bas - haut);
        ui.defile("palette", palette, x + w - 12, haut, bas - haut, ModeleRoute.values().length * 70);
        for (int i = 0; i < ModeleRoute.values().length; i++) {
            ModeleRoute r = ModeleRoute.values()[i];
            float ly = haut + i * 70 - palette.pos;
            boolean on = modele == r && id == 0 && ouvrage == null;
            float k = ui.anim("m" + i, ui.zone("m" + i, x + 12, ly, w - 32, 64, () -> prend(r)));
            t.rond(x + 12, ly, w - 32, 64, 11, on ? BLEU : Toile.melange(CARTE, CARTE2, k));
            if (on) t.rond(x + 14, ly + 2, w - 36, 60, 9, 0xFF1C3358);
            vignette(r, x + 20, ly + 10);
            t.texte(t.coupe(r.nom, 19, 600, w - 134), x + 104, ly + 22, 19, 600, TEXTE);
            t.texte(t.coupe(r.detail, 16, 400, w - 134), x + 104, ly + 44, 16, 400, DOUX);
        }
        t.sort();
        float oy = section("À poser sur une route", x + 14, y + h - 156, w - 28);
        outil("pont", "pont", "Pont", null, x + 12, oy, w - 24, Trace.PONT.equals(ouvrage), C_PONT, () -> pose(Trace.PONT));
        outil("tunnel", "tunnel", "Tunnel", null, x + 12, oy + 58, w - 24, Trace.TUNNEL.equals(ouvrage), C_TUNNEL, () -> pose(Trace.TUNNEL));
    }

    private void outil(String cle, String icone, String label, String droite, float x, float y, float w, boolean on, int couleur, Runnable r) {
        float k = ui.anim("o/" + cle, ui.zone("o/" + cle, x, y, w, 50, r));
        t.rond(x, y, w, 50, 11, on ? BLEU : Toile.melange(CARTE, CARTE2, k));
        if (on) t.rond(x + 2, y + 2, w - 4, 46, 9, 0xFF1C3358);
        t.icone(icone, x + 30, y + 25, 28, 2.2f, couleur);
        t.texte(label, x + 58, y + 25, 19, 600, TEXTE);
        if (droite != null) t.droite(droite, x + w - 14, y + 25, 17, 500, DOUX);
    }

    /** Dessin d'un modèle, vu de dessus. */
    private void vignette(ModeleRoute r, float x, float y) {
        float w = 72, h = 44;
        if (r == ModeleRoute.ROND) {
            t.rond(x, y, w, h, 8, 0xFF25402D);
            t.disque(x + w / 2, y + h / 2, 21, teinte(r.type, false));
            t.disque(x + w / 2, y + h / 2, 8, 0xFF3B7A4B);
            t.icone("annuler", x + w / 2, y + h / 2, 38, 1.8f, 0xD0FFFFFF);
            return;
        }
        t.rond(x, y, w, h, 8, 0xFF25402D);
        float e = r.voies == 4 ? 36 : r.voies == 2 ? 28 : r.voies == 1 ? 20 : 16, cy = y + h / 2;
        t.rect(x, cy - e / 2, w, e, teinte(r.type, r.pietons));
        if (r.voies == 4) for (int k = -1; k <= 1; k++) for (int i = 0; i < 5; i++) t.rect(x + 4 + i * 14, cy + k * 9 - 1, k == 0 ? i == 4 ? 12 : 14 : 7, k == 0 ? 2 : 1.6f, k == 0 ? 0xFFFFE27A : 0xFFFFFFFF);
        if (r.voies == 2) for (int i = 0; i < 5; i++) t.rect(x + 4 + i * 14, cy - 1, 8, 2, 0xFFFFFFFF);
        if (r.sens != 0) for (float f : r.voies == 2 ? new float[]{-7.5f, 7.5f} : new float[]{0}) t.icone(r.sens > 0 ? "droite" : "gauche", x + w / 2, cy + f, r.voies == 2 ? 17 : 24, 3, 0xFFFFFFFF);
        if (r == ModeleRoute.PIETON) t.icone("apparence", x + w / 2, cy, 17, 2.4f, 0xFFFFFFFF);
    }

    private void prend(ModeleRoute r) {
        abandonne();
        modele = r;
        ouvrage = null;
        applique(r, true);
    }

    private void applique(ModeleRoute r, boolean neuf) {
        genre = r;
        largeur = r.largeur;
        pietons = r.pietons;
        if (neuf || r == ModeleRoute.ROND || r == ModeleRoute.CHEMIN || r == ModeleRoute.PIETON || r == ModeleRoute.PARKING) {
            type = r.type;
            vitesse.value = String.valueOf(r.vitesse);
        }
        change = true;
    }

    private void pose(String kind) {
        if (id == 0) abandonne();
        modele = null;
        ouvrage = kind.equals(ouvrage) ? null : kind;
        debut = -1;
    }

    /** Vide la fiche ; l'outil reste en main pour tracer la suivante. */
    private void abandonne() {
        id = 0;
        pts.clear();
        ov = new ArrayList<>();
        forme = change = false;
        tire = -1;
        debut = -1;
        nom.value = "";
        peage.value = "0";
        fiche.zero();
        ecrisCoordonnees();
        if (modele != null) applique(modele, true);
        change = false;
    }

    private Roads.Way choisie() { return id == 0 ? null : Roads.byId(id); }

    private void choisis(Roads.Way w) {
        id = w.id;
        pts.clear();
        for (long n : w.n) {
            int[] p = Roads.NODES.get(n);
            if (p != null && p[3] == 0) pts.add(new int[]{p[0], p[1], p[2]});
        }
        ov = new ArrayList<>(w.ov);
        modele = null;
        forme = change = false;
        debut = -1;
        genre = ModeleRoute.de(w.model, w.type, w.dir, w.width, w.noCar);
        type = w.type;
        pietons = w.noCar;
        largeur = w.width;
        nom.value = w.name;
        vitesse.value = String.valueOf(w.speed);
        peage.value = String.valueOf(w.toll);
        ville.value = w.city;
        cp.value = w.cp;
        pays.value = w.country;
        fiche.zero();
        ecrisCoordonnees();
    }

    // ---- coordonnées de départ et d'arrivée : suivent la carte, et la carte les suit

    private String saisie() {
        StringBuilder s = new StringBuilder();
        for (PcField[] a : new PcField[][]{depart, arrivee}) for (PcField f : a) s.append(f.value).append('|');
        return s.toString();
    }

    private void ecrisCoordonnees() {
        ecris(depart, pts.isEmpty() ? null : pts.get(0));
        ecris(arrivee, pts.size() < 2 ? null : pts.get(pts.size() - 1));
        lus = saisie();
    }

    private static void ecris(PcField[] f, int[] p) {
        for (int i = 0; i < 3; i++) f[i].value = p == null || p[i] == NUL ? "" : String.valueOf(p[i]);
    }

    /** x, y, z, ou null si X ou Z manque. Y vide : au sol. */
    static int[] lis(PcField[] f) {
        try {
            return new int[]{Integer.parseInt(f[0].value.trim()), f[1].value.isBlank() ? NUL : Integer.parseInt(f[1].value.trim()), Integer.parseInt(f[2].value.trim())};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void lisCoordonnees() {
        String s = saisie();
        if (s.equals(lus)) return;
        lus = s;
        int[] a = lis(depart), b = lis(arrivee);
        if (a != null) {
            if (pts.isEmpty()) pts.add(a);
            else if (!Arrays.equals(pts.get(0), a)) pts.set(0, a);
            forme = change = true;
        }
        if (b != null && !pts.isEmpty()) {
            if (pts.size() == 1) pts.add(b);
            else pts.set(pts.size() - 1, b);
            forme = change = true;
        }
    }

    // ---- fiche

    private void fiche(float x, float y, float w, float h) {
        panneau(x, y, w, h);
        Roads.Way s = choisie();
        float bas = y + h - (s == null ? 66 : 122);
        t.entre(x, y + 4, w, bas - y - 4);
        float total = 860 + ov.size() * 50 + (s == null ? 0 : 0), cy = y + 14 - fiche.pos, ix = x + 18, iw = w - 44;
        ui.defile("fiche", fiche, x + w - 14, y + 10, bas - y - 14, total);
        titre(s == null ? "Nouvelle route" : t.coupe(s.label(), 26, 600, iw), ix, cy + 14);
        cy += 36;
        double[] d = pts.size() < 2 ? new double[]{0} : Trace.distances(pts);
        t.texte(pts.size() < 2 ? "Trace-la sur la carte, ou donne ses coordonnées" : Math.round(d[d.length - 1]) + " blocs · " + pts.size() + " points", ix, cy + 6, 17, 400, DOUX);
        cy += 26;
        cy = champ("nom", "Nom", nom, ix, cy, iw);
        List<String> types = List.of(Roads.TYPES);
        cy = choix("type", "Type de route", types.stream().map(GpsStudio::grand).toList(), types.indexOf(type), ix, cy, iw, i -> {
            type = types.get(i);
            vitesse.value = String.valueOf(Roads.defSpeed(type));
            change = true;
        });
        List<ModeleRoute> mods = List.of(ModeleRoute.values());
        cy = choix("modele", "Modèle", mods.stream().map(r -> r.nom + " · " + r.detail).toList(), mods.indexOf(genre), ix, cy, iw, i -> applique(mods.get(i), false));
        cy = section("Départ et arrivée", ix, cy + 6, iw);
        cy = position("dep", "Départ", depart, 0, ix, cy, iw);
        cy = position("arr", "Arrivée", arrivee, 1, ix, cy, iw);
        t.texte("Hauteur Y vide : la route se pose sur le sol.", ix, cy + 6, 16, 400, PALE);
        cy = section("Ponts et tunnels", ix, cy + 24, iw);
        if (ov.isEmpty()) {
            t.texte(s == null ? "À poser une fois la route enregistrée." : "Choisis Pont ou Tunnel à gauche.", ix, cy + 6, 17, 400, DOUX);
            cy += 28;
        }
        for (int i = 0; i < ov.size(); i++) {
            int n = i;
            Trace.Ouvrage o = ov.get(i);
            boolean pont = o.kind().equals(Trace.PONT);
            t.rond(ix, cy, iw, 44, 10, CARTE);
            t.icone(pont ? "pont" : "tunnel", ix + 24, cy + 22, 26, 2.2f, pont ? C_PONT : C_TUNNEL);
            t.texte(t.coupe((pont ? "Pont" : "Tunnel") + ", " + (o.b() - o.a()) + " blocs, à " + o.a() + " m", 17, 500, iw - 96), ix + 46, cy + 22, 17, 500, TEXTE);
            icone("ov-" + i, "poubelle", ix + iw - 24, cy + 22, 16, 0xFFFFA3A3, () -> {
                ov.remove(n);
                enregistre(true);
            });
            cy += 50;
        }
        cy = section("Circulation", ix, cy + 8, iw);
        champ("vit", "Vitesse (km/h)", vitesse, ix, cy, (iw - 12) / 2);
        cy = champ("peage", "Péage (€)", peage, ix + (iw + 12) / 2, cy, (iw - 12) / 2);
        cy = section("Où", ix, cy + 6, iw);
        champ("ville", "Ville", ville, ix, cy, iw * .62f - 6);
        cy = champ("cp", "Code postal", cp, ix + iw * .62f + 6, cy, iw * .38f - 6);
        champ("pays", "Pays", pays, ix, cy, iw);
        t.sort();
        // Actions
        boolean pret = pts.size() >= 2;
        bouton("enr", s == null ? "Enregistrer la route" : "Enregistrer", x + 14, bas + 10, w - 142, 46, 0, pret ? () -> enregistre(false) : null);
        bouton("ann", s == null ? "Effacer" : "Fermer", x + w - 118, bas + 10, 104, 46, 1, this::abandonne);
        if (s == null) return;
        float bw = (w - 44) / 3;
        bouton("tp", "Y aller", x + 14, bas + 66, bw, 42, 1, () -> envoie("gps_road_tp", s.id));
        bouton("sol", "Au sol", x + 22 + bw, bas + 66, bw, 42, 1, () -> envoie("gps_road_sol", s.id));
        bouton("sup", "Supprimer", x + 30 + 2 * bw, bas + 66, bw, 42, 2, () -> {
            envoie("gps_road_del", s.id);
            abandonne();
        });
    }

    private float position(String cle, String label, PcField[] f, int bout, float x, float y, float w) {
        t.texte(label, x, y + 9, 16, 400, DOUX);
        float cw = (w - 50 - 24) / 3, by = y + 22;
        for (int i = 0; i < 3; i++) champ(cle + i, null, f[i], x + i * (cw + 8), by, i == 1 ? cw : cw);
        icone(cle + "/moi", "cible", x + w - 21, by + 20, 20, TEXTE, () -> {
            double[] p = m.moi();
            f[0].value = String.valueOf((int) Math.floor(p[0]));
            f[1].value = String.valueOf((int) Math.floor(p[1]) - 1);
            f[2].value = String.valueOf((int) Math.floor(p[2]));
        });
        return by + 50;
    }

    static String grand(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }

    private void envoie(String a, long way) {
        CompoundTag c = new CompoundTag();
        c.putString("a", a);
        c.putLong("id", way);
        m.envoie(c);
    }

    private static int nombre(PcField f, int defaut) {
        try {
            return Integer.parseInt(f.value.trim());
        } catch (NumberFormatException e) {
            return defaut;
        }
    }

    /** @param reste garde la route choisie (pose d'un ouvrage) */
    private void enregistre(boolean reste) {
        if (pts.size() < 2) return;
        CompoundTag c = new CompoundTag();
        c.putString("a", "gps_road_save");
        c.putLong("id", id);
        if (id == 0 || forme) {
            ListTag l = new ListTag();
            for (int[] p : pts) {
                CompoundTag q = new CompoundTag();
                q.putInt("x", p[0]);
                if (p[1] != NUL) q.putInt("y", p[1]);
                q.putInt("z", p[2]);
                l.add(q);
            }
            c.put("pts", l);
        }
        ListTag o = new ListTag();
        for (Trace.Ouvrage u : ov) {
            CompoundTag q = new CompoundTag();
            q.putString("k", u.kind());
            q.putInt("a", u.a());
            q.putInt("b", u.b());
            o.add(q);
        }
        c.put("ov", o);
        c.putString("name", nom.value.trim());
        c.putString("type", type);
        c.putString("model", genre.id);
        c.putInt("dir", genre.sens);
        c.putInt("width", largeur);
        c.putInt("speed", nombre(vitesse, Roads.defSpeed(type)));
        c.putInt("toll", nombre(peage, 0));
        c.putBoolean("nocar", pietons);
        c.putString("city", ville.value.trim());
        c.putString("cp", cp.value.trim());
        c.putString("country", pays.value.trim());
        m.envoie(c);
        if (reste) forme = change = false;
        else abandonne();
    }

    // ---- souris sur la carte

    /** Point sous la souris, accroché au départ du tracé ou à un point de route tout proche. */
    private int[] accroche(float x, float y) {
        int[] best = null;
        double bd = 13;
        List<int[]> l = new ArrayList<>();
        if (!pts.isEmpty() && tire < 0) l.add(pts.get(0));
        for (Roads.Way w : Roads.WAYS) if (w.dim.equals(m.dim()) && w.id != id) for (long n : w.n) if (Roads.NODES.get(n) != null) l.add(Roads.NODES.get(n));
        for (int[] p : l) {
            double d = Math.hypot(v.ex(p[0]) - x, v.ez(p[2]) - y);
            if (d < bd) {
                bd = d;
                best = p;
            }
        }
        return best != null ? new int[]{best[0], best[1], best[2]} : new int[]{(int) Math.floor(v.mx(x)), NUL, (int) Math.floor(v.mz(y))};
    }

    private int point(float x, float y) {
        for (int i = pts.size() - 1; i >= 0; i--) if (Math.hypot(v.ex(pts.get(i)[0]) - x, v.ez(pts.get(i)[2]) - y) < 13) return i;
        return -1;
    }

    private Roads.Way sousRoute(float x, float y) {
        Roads.Way best = null;
        double bd = 1e9;
        for (Roads.Way w : Roads.WAYS) if (w.dim.equals(m.dim())) for (int i = 0; i + 1 < w.n.length; i++) {
            int[] a = Roads.NODES.get(w.n[i]), b = Roads.NODES.get(w.n[i + 1]);
            if (a == null || b == null) continue;
            double x0 = v.ex(a[0]), y0 = v.ez(a[2]), dx = v.ex(b[0]) - x0, dy = v.ez(b[2]) - y0, l2 = dx * dx + dy * dy, k = l2 == 0 ? 0 : Math.max(0, Math.min(1, ((x - x0) * dx + (y - y0) * dy) / l2));
            double d = Math.hypot(x0 + k * dx - x, y0 + k * dy - y);
            if (d < Math.max(12, epaisseur(w.width) / 2 + 3) && d < bd) {
                bd = d;
                best = w;
            }
        }
        return best;
    }

    @Override
    protected void appui(float x, float y, int bouton) {
        if (onglet != 0 || !v.dans(x, y)) return;
        if (m.admin() && bouton == 0 && ouvrage == null) {
            int i = point(x, y);
            boolean ferme = modele != null && id == 0 && i == 0 && pts.size() >= 3;
            if (i >= 0 && !ferme) {
                tire = i;
                return;
            }
            if (modele != null && id == 0) {
                int[] p = accroche(x, y);
                pts.add(p);
                forme = change = true;
                ecrisCoordonnees();
                return;
            }
        }
        v.prend(x, y);
        clicDroit = bouton == 1;
    }

    private boolean clicDroit;

    @Override
    public void bouge(float x, float y) {
        if (tire >= 0 && tire < pts.size()) {
            int[] p = accroche(x, y), a = pts.get(tire);
            if (a[0] == p[0] && a[2] == p[2]) return;
            pts.set(tire, p);
            forme = change = true;
            ecrisCoordonnees();
        } else v.glisse(x, y);
    }

    @Override
    public void lache(float x, float y, int bouton) {
        if (tire >= 0) {
            tire = -1;
            return;
        }
        if (!v.pose() || onglet != 0 || !m.admin()) return;
        if (clicDroit) {
            int i = point(x, y);
            if (i < 0 && id == 0) i = pts.size() - 1;
            if (i >= 0 && (id == 0 || pts.size() > 2)) {
                pts.remove(i);
                forme = change = true;
                ecrisCoordonnees();
            }
            return;
        }
        Roads.Way w = sousRoute(x, y);
        if (ouvrage != null) {
            if (debut >= 0) {
                double fin = sous();
                if (Math.abs(fin - debut) >= Trace.COURT) {
                    ov = new ArrayList<>(Trace.propres(avec(ov, ouvrage, debut, fin), (int) Math.ceil(Trace.distances(pts)[pts.size() - 1])));
                    enregistre(true);
                }
                debut = -1;
            } else if (w != null) {
                if (w.id != id) choisis(w);
                debut = sous();
            }
        } else if (w != null) {
            if (w.id == id && pts.size() < 400) ajoute(x, y);
            else choisis(w);
        } else if (id != 0 && !change) abandonne();
    }

    /** Clic sur la route choisie : un point de plus à cet endroit, à tirer ensuite. */
    private void ajoute(float x, float y) {
        double s = sous();
        double[] d = Trace.distances(pts);
        for (int i = 0; i + 1 < d.length; i++) if (s > d[i] + 2 && s < d[i + 1] - 2) {
            double[] p = Trace.au(pts, d, s);
            pts.add(i + 1, new int[]{(int) Math.round(p[0]), NUL, (int) Math.round(p[1])});
            forme = change = true;
            ecrisCoordonnees();
            return;
        }
    }

    @Override
    public void molette(float x, float y, double d) {
        if (onglet == 0) {
            if (v.dans(x, y)) v.zoome(x, y, d > 0 ? 1.25 : .8);
            else if (x < v.x) palette.molette(d);
            else fiche.molette(d);
        } else if (x > X + W - 400 && fiche.max > 0) fiche.molette(d);
        else table.molette(d);
    }

    @Override
    public boolean touche(int code) {
        if (onglet != 0 || !m.admin()) return false;
        if ((code == 257 || code == 335) && pts.size() >= 2) enregistre(false);
        else if (code == 259 && id == 0 && !pts.isEmpty()) { // retour arrière
            pts.remove(pts.size() - 1);
            ecrisCoordonnees();
        } else return false;
        return true;
    }

    // ================================================================ liste des routes

    private void entete(String[] noms, float[] x, float y, float w) {
        t.rond(X + 12, y, w, 40, 10, CARTE);
        for (int i = 0; i < noms.length; i++) t.texte(noms[i], x[i], y + 20, 17, 600, DOUX);
    }

    private void pageRoutes() {
        float y = Y + 76, w = W - 24;
        champ("cherche", null, cherche, X + 12, y, 360);
        String q = cherche.value.trim().toLowerCase();
        List<Roads.Way> l = new ArrayList<>();
        double km = 0;
        for (Roads.Way r : Roads.WAYS) {
            km += Roads.length(r) / 1000;
            if (q.isEmpty() || (r.label() + " " + r.type + " " + Roads.place(r)).toLowerCase().contains(q)) l.add(r);
        }
        l.sort(Comparator.comparing(r -> r.label().toLowerCase()));
        t.texte(l.size() + (l.size() > 1 ? " routes" : " route") + String.format(" · %.1f km en tout", km), X + 392, y + 20, 18, 400, DOUX);
        int enfouies = Roads.enfouies(m.dim(), m.bas()).size();
        if (m.admin()) bouton("solTout", enfouies > 0 ? "Réparer : " + enfouies + (enfouies > 1 ? " routes sous terre" : " route sous terre") : "Reposer toutes les routes au sol", X + W - 12 - 360, y, 360, 42, enfouies > 0 ? 0 : 1, () -> envoie("gps_road_sol", 0));
        float haut = y + 104, bas = Y + H - 12;
        float[] c = {X + 70, X + w * .34f, X + w * .48f, X + w * .60f, X + w * .70f, X + w * .82f};
        entete(new String[]{"Nom", "Type", "Sens", "Vitesse", "Ouvrages", "Lieu"}, c, y + 56, w);
        t.entre(X + 12, haut, w, bas - haut);
        ui.defile("table", table, X + W - 24, haut, bas - haut, l.size() * 52);
        for (int i = 0; i < l.size(); i++) {
            Roads.Way r = l.get(i);
            float ly = haut + i * 52 - table.pos;
            if (ly > bas || ly < haut - 52) continue;
            float k = ui.anim("r" + r.id, ui.zone("r" + r.id, X + 12, ly, w - 20, 48, () -> {
                onglet = 0;
                double x0 = 1e9, z0 = 1e9, x1 = -1e9, z1 = -1e9;
                for (long n : r.n) {
                    int[] p = Roads.NODES.get(n);
                    if (p == null) continue;
                    x0 = Math.min(x0, p[0]);
                    x1 = Math.max(x1, p[0]);
                    z0 = Math.min(z0, p[2]);
                    z1 = Math.max(z1, p[2]);
                }
                cadree = true;
                v.cadre(x0, z0, x1, z1);
                if (m.admin()) choisis(r);
            }));
            t.rond(X + 12, ly, w - 20, 48, 10, Toile.melange(PANNEAU, CARTE2, k));
            t.rond(X + 24, ly + 12, 32, 24, 6, couleur(r));
            if (r.dir != 0) t.icone(r.dir > 0 ? "droite" : "gauche", X + 40, ly + 24, 20, 3, 0xFFFFFFFF);
            t.texte(t.coupe(r.label(), 19, 600, c[1] - c[0] - 16), c[0], ly + 24, 19, 600, r.name.isBlank() ? DOUX : TEXTE);
            t.texte(grand(r.type), c[1], ly + 24, 18, 400, TEXTE);
            t.texte(r.dir == 0 ? "Double" : "Unique", c[2], ly + 24, 18, 400, DOUX);
            t.texte(r.speed + " km/h", c[3], ly + 24, 18, 400, TEXTE);
            t.texte(r.ov.isEmpty() ? "—" : String.valueOf(r.ov.size()), c[4], ly + 24, 18, 400, r.ov.isEmpty() ? PALE : C_PONT);
            t.texte(t.coupe(Roads.place(r).isEmpty() ? "—" : Roads.place(r), 18, 400, X + W - 40 - c[5]), c[5], ly + 24, 18, 400, DOUX);
        }
        t.sort();
        if (l.isEmpty()) t.centre(Roads.WAYS.isEmpty() ? "Aucune route : trace la première sur la carte" : "Aucune route ne correspond", X + W / 2, haut + 70, 20, 400, DOUX);
    }

    // ================================================================ adresses

    private void pageLieux() {
        float y = Y + 76, dw = 380, w = W - 36 - dw, haut = y + 104, bas = Y + H - 12;
        champ("cherche", null, cherche, X + 12, y, 360);
        String q = cherche.value.trim().toLowerCase();
        List<CompoundTag> l = new ArrayList<>();
        for (CompoundTag p : m.lieux()) if (q.isEmpty() || (p.getString("name") + " " + p.getString("cat")).toLowerCase().contains(q)) l.add(p);
        float[] c = {X + 64, X + w * .42f, X + w * .62f, X + w * .82f};
        entete(new String[]{"Nom", "Catégorie", "Rue", "Position"}, c, y + 56, w);
        t.entre(X + 12, haut, w, bas - haut);
        ui.defile("table", table, X + w, haut, bas - haut, l.size() * 52);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag p = l.get(i);
            long n = p.getLong("id");
            float ly = haut + i * 52 - table.pos;
            if (ly > bas || ly < haut - 52) continue;
            float k = ui.anim("l" + n, ui.zone("l" + n, X + 12, ly, w - 20, 48, () -> {
                lieu = n;
                lNom.value = p.getString("name");
                lCat.value = p.getString("cat");
                ecris(lPos, new int[]{p.getInt("x"), p.getInt("y"), p.getInt("z")});
                erreur = p.getBoolean("biz") ? "Adresse d'une entreprise : son patron la change dans MineBusiness" : "";
            }));
            t.rond(X + 12, ly, w - 20, 48, 10, lieu == n ? 0xFF24406B : Toile.melange(PANNEAU, CARTE2, k));
            t.icone(p.getBoolean("biz") ? "immeuble" : "maison", X + 38, ly + 24, 24, 2, 0xFFA78BFA);
            t.texte(t.coupe(p.getString("name"), 19, 600, c[1] - c[0] - 14), c[0], ly + 24, 19, 600, TEXTE);
            t.texte(t.coupe(p.getString("cat").isEmpty() ? "—" : p.getString("cat"), 18, 400, c[2] - c[1] - 14), c[1], ly + 24, 18, 400, DOUX);
            Roads.Way r = Roads.nearest(p.getString("dim"), p.getInt("x"), p.getInt("y"), p.getInt("z"), 24);
            t.texte(t.coupe(r == null ? "—" : r.label(), 18, 400, c[3] - c[2] - 14), c[2], ly + 24, 18, 400, DOUX);
            t.texte(t.coupe(p.getInt("x") + ", " + p.getInt("z"), 17, 400, X + w - 14 - c[3]), c[3], ly + 24, 17, 400, PALE);
        }
        t.sort();
        if (l.isEmpty()) t.centre("Aucune adresse", X + 12 + w / 2, haut + 70, 20, 400, DOUX);
        float x = X + W - 12 - dw, ix = x + 18, iw = dw - 36, cy = y + 16;
        panneau(x, y, dw, bas - y);
        titre(lieu > 0 ? "Modifier l'adresse" : "Nouvelle adresse", ix, cy + 14);
        cy += 44;
        if (!m.admin()) {
            texte("Seuls les administrateurs du serveur peuvent ajouter ou modifier les adresses.", ix, cy, iw, DOUX);
            return;
        }
        cy = champ("lnom", "Nom", lNom, ix, cy, iw);
        cy = champ("lcat", "Catégorie", lCat, ix, cy, iw);
        cy = position("lpos", "Position", lPos, 0, ix, cy, iw);
        bouton("lenr", "Enregistrer", ix, cy + 6, iw - 116, 46, 0, () -> {
            int[] p = lis(lPos);
            if (lNom.value.isBlank() || p == null) {
                erreur = lNom.value.isBlank() ? "Donne un nom à l'adresse" : "Coordonnées X et Z à donner";
                return;
            }
            CompoundTag c2 = new CompoundTag();
            c2.putString("a", "gps_save");
            c2.putLong("id", lieu);
            c2.putString("name", lNom.value.trim());
            c2.putString("cat", lCat.value.trim());
            c2.putInt("x", p[0]);
            c2.putInt("y", p[1] == NUL ? 64 : p[1]);
            c2.putInt("z", p[2]);
            m.envoie(c2);
            videLieu();
        });
        bouton("lvid", "Vider", ix + iw - 106, cy + 6, 106, 46, 1, this::videLieu);
        cy += 64;
        if (lieu > 0) {
            bouton("lsup", "Supprimer l'adresse", ix, cy, iw, 42, 2, () -> {
                envoie("gps_del", lieu);
                videLieu();
            });
            cy += 54;
        }
        if (!erreur.isEmpty()) texte(erreur, ix, cy, iw, ORANGE);
    }

    private void videLieu() {
        lieu = 0;
        lNom.value = lCat.value = erreur = "";
        ecris(lPos, null);
    }

    // ================================================================ quêtes

    private String regle(Mission q) {
        return switch (q.regle()) {
            case Mission.LIEU -> q.lieu() ? "Arriver à " + q.nombre() + " blocs de " + q.x() + ", " + q.y() + ", " + q.z() : "Coordonnées à donner : impossible à finir";
            case Mission.DISTANCE -> "S'éloigner de " + q.nombre() + " blocs";
            default -> "Le joueur valide avec la touche " + m.touche();
        };
    }

    private void pageQuetes() {
        float y = Y + 76, dw = 420, w = W - 36 - dw, bas = Y + H - 12, ly = y;
        List<Mission> l = m.missions();
        if (qId.isEmpty() && !l.isEmpty()) ouvre(l.get(0));
        t.texte("Affichées à la fin de la cinématique d'arrivée, dans cet ordre.", X + 14, ly + 12, 18, 400, DOUX);
        ly += 36;
        for (int i = 0; i < l.size(); i++) {
            Mission q = l.get(i);
            boolean on = q.id().equals(qId), manque = q.active() && q.regle() == Mission.LIEU && !q.lieu();
            float k = ui.anim("q" + i, ui.zone("q" + i, X + 12, ly, w, 78, () -> ouvre(q)));
            t.rond(X + 12, ly, w, 78, 13, on ? ORANGE : BORD);
            t.rond(X + 13.5f, ly + 1.5f, w - 3, 75, 12, Toile.melange(on ? CARTE : PANNEAU, CARTE2, k));
            t.disque(X + 48, ly + 39, 18, q.active() ? ORANGE : 0xFF3A4658);
            t.centre(String.valueOf(i + 1), X + 48, ly + 39, 20, 600, 0xFF10151F);
            t.texte(t.coupe(q.titre(), 21, 600, w - 220), X + 82, ly + 27, 21, 600, q.active() ? TEXTE : PALE);
            t.texte(t.coupe(regle(q), 17, 400, w - 110), X + 82, ly + 54, 17, 400, manque ? ORANGE : DOUX);
            if (!q.active()) t.droite("Éteinte", X + w - 6, ly + 27, 17, 500, PALE);
            else if (q.gps()) t.droite("GPS auto", X + w - 6, ly + 27, 17, 500, 0xFF67D4F0);
            ly += 88;
        }
        if (m.admin()) bouton("qre", "Recommencer mes quêtes (moi seulement)", X + 12, ly + 6, 400, 44, 1, () -> {
            CompoundTag c = new CompoundTag();
            c.putString("a", "quete_recommence");
            m.envoie(c);
            qMsg = "Tes quêtes repartent du début";
        });
        float x = X + W - 12 - dw, ix = x + 18, iw = dw - 48, cy = y + 14 - fiche.pos;
        panneau(x, y, dw, bas - y);
        if (!m.admin()) {
            texte("Seuls les administrateurs du serveur peuvent régler les quêtes.", ix, y + 20, iw, DOUX);
            return;
        }
        t.entre(x, y + 4, dw, bas - y - 8);
        ui.defile("fiche", fiche, x + dw - 14, y + 10, bas - y - 20, 620);
        cy = bascule("qact", "Mission active", qActive, ix, cy, iw, () -> qActive = !qActive);
        cy = champ("qti", "Titre", qTitre, ix, cy, iw);
        cy = champ("qte", "Texte", qTexte, ix, cy, iw);
        cy = choix("qreg", "Se valide", List.of("En arrivant à un endroit", "En parcourant une distance", "Par le joueur, avec une touche"), qRegle, ix, cy, iw, i -> {
            if (i != qRegle) qNombre.value = i == Mission.DISTANCE ? "300" : "10";
            qRegle = i;
        });
        if (qRegle != Mission.JOUEUR) cy = champ("qn", qRegle == Mission.LIEU ? "Arrivé à moins de (blocs, 2 à 64)" : "Blocs à parcourir (10 à 10000)", qNombre, ix, cy, iw);
        cy = position("qpos", "Emplacement", qPos, 0, ix, cy, iw);
        cy = bascule("qgps", "Lancer le trajet sur le GPS", qGps, ix, cy, iw, () -> qGps = !qGps);
        bouton("qenr", "Enregistrer", ix, cy + 6, iw, 46, 0, this::enregistreQuete);
        if (!qMsg.isEmpty()) texte(qMsg, ix, cy + 62, iw, ORANGE);
        t.sort();
    }

    private void ouvre(Mission q) {
        qId = q.id();
        qActive = q.active();
        qTitre.value = q.titre();
        qTexte.value = q.texte();
        qRegle = q.regle();
        qNombre.value = String.valueOf(q.nombre());
        ecris(qPos, q.lieu() ? new int[]{q.x(), q.y(), q.z()} : null);
        qDim = q.lieu() ? q.dim() : "";
        qGps = q.gps();
        qMsg = "";
    }

    private void enregistreQuete() {
        if (qId.isEmpty()) return;
        int[] p = lis(qPos);
        boolean vide = qPos[0].value.isBlank() && qPos[1].value.isBlank() && qPos[2].value.isBlank();
        int n = nombre(qNombre, -1);
        qMsg = qTitre.value.isBlank() ? "Donne un titre à la mission" : qGps && vide ? "Le trajet a besoin des coordonnées"
                : !vide && (p == null || p[1] == NUL) ? "Coordonnées X, Y et Z à donner" : qRegle != Mission.JOUEUR && n < 0 ? "Nombre invalide" : "";
        if (!qMsg.isEmpty()) return;
        CompoundTag c = ServerQuetes.ecris(new Mission(qId, qActive, qTitre.value, qTexte.value, qRegle, !vide, vide ? "" : qDim.isEmpty() ? m.dim() : qDim, vide ? 0 : p[0], vide ? 0 : p[1], vide ? 0 : p[2], qRegle == Mission.JOUEUR ? 0 : n, qGps));
        c.putString("a", "quete_regle");
        m.envoie(c);
        qMsg = vide && qActive && qRegle == Mission.LIEU ? "Enregistré, mais sans coordonnées les joueurs resteront bloqués ici" : "Enregistré";
    }
}

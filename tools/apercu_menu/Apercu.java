import fr.lapapeterie.qualityoflife.client.menu.ui.*;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Dessine les menus hors du jeu, avec le vrai code des pages : Apercu dossier fond.png flou.png LxH… */
public class Apercu {
    static BufferedImage rend(Toile t, BufferedImage fond) {
        int L = t.lpx, H = t.hpx;
        BufferedImage o = new BufferedImage(L, H, BufferedImage.TYPE_INT_RGB);
        var g = o.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double k = Math.max(L / (double) fond.getWidth(), H / (double) fond.getHeight());
        g.drawImage(fond, 0, 0, (int) (fond.getWidth() * k), (int) (fond.getHeight() * k), null);
        g.dispose();
        int[] p = o.getRGB(0, 0, L, H, null, 0, L);
        for (Toile.Lot l : t.lots) for (int q = l.debut; q < l.fin; q++) {
            float x0 = t.v[q * 8], y0 = t.v[q * 8 + 1], x1 = t.v[q * 8 + 2], y1 = t.v[q * 8 + 3], u0 = t.v[q * 8 + 4], v0 = t.v[q * 8 + 5], u1 = t.v[q * 8 + 6], v1 = t.v[q * 8 + 7];
            if (x0 != Math.rint(x0) || y0 != Math.rint(y0) || x1 != Math.rint(x1) || y1 != Math.rint(y1)) throw new IllegalStateException("rectangle hors pixels");
            int a = t.c[q * 4], b = t.c[q * 4 + 1], c = t.c[q * 4 + 2], d = t.c[q * 4 + 3];
            boolean uni = a == b && b == c && c == d;
            for (int y = (int) y0; y < y1; y++) for (int x = (int) x0; x < x1; x++) {
                float fx = (x + .5f - x0) / (x1 - x0), fy = (y + .5f - y0) / (y1 - y0);
                float al = 1;
                if (l.image == null) al = (t.atlas.a[(int) ((v0 + (v1 - v0) * fy) * Atlas.T) * Atlas.T + (int) ((u0 + (u1 - u0) * fx) * Atlas.T)] & 255) / 255f;
                if (al == 0) continue;
                int col = uni ? a : Toile.melange(Toile.melange(a, b, fy), Toile.melange(d, c, fy), fx);
                if (l.image != null) col = 0xFF000000 | (int) (90 + 90 * fx) << 16 | (int) (120 * fy + 60) << 8 | 150;
                al *= (col >>> 24) / 255f;
                int i = y * L + x, r = 0;
                for (int s = 0; s < 24; s += 8) r |= Math.round((p[i] >> s & 255) * (1 - al) + (col >> s & 255) * al) << s;
                p[i] = r;
            }
        }
        o.setRGB(0, 0, L, H, p, 0, L);
        return o;
    }

    static double[] son = {.8, .35, .6, 1, .7, 1, .85, .5, .2, .9};

    static List<Ligne> son() {
        List<Ligne> l = new ArrayList<>();
        String[] n = {"Volume général", "Musique", "Blocs musicaux", "Météo", "Blocs", "Créatures hostiles", "Créatures amicales", "Joueurs", "Ambiance", "Voix"};
        for (int i = 0; i < n.length; i++) { int k = i; l.add(new Ligne.Curseur(n[i], () -> son[k], () -> Math.round(son[k] * 100) + " %", v -> son[k] = v, () -> {}, false)); }
        l.add(new Ligne.Choix("Appareil audio", () -> "Haut-parleurs (Realtek High Definition Audio)", s -> {}));
        l.add(new Ligne.Bascule("Sous-titres", () -> true, () -> {}));
        l.add(new Ligne.Bascule("Son directionnel", () -> false, () -> {}));
        l.get(1).aide = () -> "La musique du jeu et des jukebox.\nElle se coupe quand une radio joue à côté de vous.";
        return l;
    }

    static List<Ligne> touches() {
        List<Ligne> l = new ArrayList<>();
        String[] n = {"Avancer", "Reculer", "Gauche", "Droite", "Sauter", "S’accroupir", "Ouvrir le téléphone", "Ceinture"}, k = {"Z", "S", "Q", "D", "Espace", "Maj gauche", "P", "Non attribuée"};
        l.add(new Ligne.Curseur("Sensibilité", () -> .5, () -> "100 %", v -> {}, () -> {}, false));
        l.add(new Ligne.Titre("Déplacements"));
        for (int i = 0; i < n.length; i++) { int j = i; l.add(new Ligne.Touche(n[i], new Ligne.Touche.Etat() {
            public String texte() { return k[j]; } public boolean ecoute() { return j == 2; } public boolean doublon() { return j == 6; }
            public boolean modifiee() { return j == 3 || j == 6; } public void ecouter() {} public void defaut() {} })); }
        return l;
    }

    static List<Ligne> packs() {
        List<Ligne> l = new ArrayList<>();
        String[] n = {"La Papeterie - Réaliste.zip", "LaPapeterie-Realiste-PBR-512.zip", "Fabric Mods", "Par défaut", "La Papeterie - Low 32x32.zip", "La Papeterie - Ultra 512x512.zip"};
        for (int i = 0; i < n.length; i++) { int j = i; if (i == 0) l.add(new Ligne.Titre("Actifs")); if (i == 4) l.add(new Ligne.Titre("Disponibles"));
            l.add(new Ligne.Pack(n[i], new Ligne.Pack.Etat() { public Object icone() { return "x"; } public String description() { return j == 2 ? "" : "Textures de la ville, version " + j; }
                public boolean actif() { return j < 4; } public boolean ajoutable() { return true; } public boolean retirable() { return j < 2; } public boolean monte() { return j == 1; } public boolean descend() { return j == 0; }
                public void bascule() {} public void deplace(int s) {} })); }
        return l;
    }

    static List<PageNotes.Note> notes() {
        List<PageNotes.Note> l = new ArrayList<>();
        String[] t = {"Votre personnage au menu", "Entreprises et GPS", "Zoom réparé", "Le téléphone fait peau neuve, avec de nouvelles applications", "Parc d’attractions"};
        for (int i = 0; i < t.length; i++) l.add(new PageNotes.Note(t[i], "Quality of Life", "2.2." + (6 - i), "22 décembre 2026", i == 0, List.of(
                new PageNotes.Partie("Entreprises", List.of("Une entreprise a maintenant une adresse et apparaît dans le GPS de tous les joueurs.", "Le patron publie ses postes, embauche et licencie depuis MineTravail, et les salaires sont payés par le compte de l’entreprise à la fin de chaque journée travaillée.")),
                new PageNotes.Partie("Papeflix", List.of("Les vidéos du serveur se lancent de nouveau.", "Les fichiers avec une apostrophe ou des crochets dans leur nom s’ouvrent aussi.")))));
        return l;
    }

    static Page page(String n) {
        Runnable r = () -> {};
        return switch (n) {
            case "accueil" -> new PageColonne("La Papeterie", () -> "Bienvenue, ", () -> "Yahiito").principal("jouer", "Rejoindre la ville", r).entree("nouveautes", "Nouveautés", () -> "2", r)
                    .entree("options", "Options", null, r).entree("site", "Site web", null, r).entree("discord", "Discord", null, r).entree("quitter", "Quitter le jeu", null, r).joueurs(() -> 4);
            case "echap" -> new PageColonne("Pause", () -> "La ville continue sans vous", null).principal("jouer", "Reprendre", r).entree("nouveautes", "Nouveautés", null, r)
                    .entree("options", "Options", null, r).entree("discord", "Discord", null, r).entree("quitter", "Quitter la ville", null, r).joueurs(() -> 1);
            case "connexion" -> new PageColonne("En route", () -> "Connexion au serveur…", null).attente().entree("retour", "Annuler", null, r);
            case "deconnecte" -> new PageColonne("Déconnecté", () -> "Vos mods ne correspondent pas à ceux du serveur.\nlapapeterie_qualityoflife : version 2.3.1 demandée, 2.2.6 installée, mettez à jour le modpack depuis le launcher puis reconnectez-vous à la ville\nMinecraft_TransportSimulator_nom_sans_espace_tres_long_pour_verifier_la_coupe_en_bout_de_ligne", null)
                    .principal("jouer", "Réessayer", r).entree("retour", "Menu principal", null, r);
            case "nouveautes" -> new PageNotes(notes(), r);
            default -> {
                List<PageOptions.Categorie> c = new ArrayList<>();
                String[][] k = {{"general", "Général"}, {"graphismes", "Graphismes"}, {"son", "Son"}, {"commandes", "Commandes"}, {"discussion", "Discussion"}, {"apparence", "Apparence"}, {"langue", "Langue"}, {"packs", "Packs de ressources"}, {"accessibilite", "Accessibilité"}, {"mods", "Réglages des mods"}};
                for (String[] s : k) c.add(new PageOptions.Categorie(s[0], s[1], s[1].equals("Commandes"), s[1].equals("Commandes") ? Apercu::touches : s[0].equals("packs") ? Apercu::packs : Apercu::son));
                yield new PageOptions(c, n.equals("touches") ? 3 : n.equals("packs") ? 7 : 2, r);
            }
        };
    }

    public static void main(String[] a) throws Exception {
        BufferedImage fond = ImageIO.read(new File(a[1])), flou = ImageIO.read(new File(a[2]));
        Toile t = new Toile(Apercu.class::getResourceAsStream);
        for (int i = 3; i < a.length; i++) {
            String[] s = a[i].split(":|(?<=\\d)x"); // page:LxH ou page:LxH:sx:sy
            int L = Integer.parseInt(s[1]), H = Integer.parseInt(s[2]);
            float mx = s.length > 3 ? Float.parseFloat(s[3]) * L : -1, my = s.length > 4 ? Float.parseFloat(s[4]) * H : -1;
            Ui ui = new Ui(t);
            Page p = page(s[0]);
            long d = 0;
            for (int f = 0; f < 60; f++) { long n = System.nanoTime(); ui.debut(L, H, mx, my, .05f); p.dessine(ui); d = System.nanoTime() - n; }
            ImageIO.write(rend(t, s[0].equals("accueil") ? fond : flou), "png", new File(a[0], s[0] + "_" + L + "x" + H + ".png"));
            System.out.println(a[i] + " : " + t.n + " rectangles, " + t.lots.size() + " lots, " + d / 1000 + " us");
        }
    }
}

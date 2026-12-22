package fr.lapapeterie.qualityoflife.client.menu.ui;

import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/** Une ligne de réglage dans l'écran des options. */
public abstract class Ligne {
    public final String nom;
    /** Explication affichée au survol, ou null. */
    public Supplier<String> aide = () -> null;

    protected Ligne(String nom) { this.nom = nom; }

    public float hauteur() { return 72; }

    /** Dessine la ligne dans la bande (x, y, w, hauteur). */
    public abstract void dessine(Ui ui, String id, float x, float y, float w);

    public boolean correspond(String cherche) { return nom.toLowerCase().contains(cherche); }

    public boolean trait() { return true; }

    protected void nom(Ui ui, float x, float cy, float max) { ui.t.texte(ui.t.coupe(nom, 23, 400, max), x, cy, 23, 400, Ui.BLANC); }

    /** Titre de groupe. */
    public static final class Titre extends Ligne {
        public Titre(String nom) { super(nom); }
        @Override public float hauteur() { return 62; }
        @Override public boolean trait() { return false; }
        @Override public boolean correspond(String c) { return false; }
        @Override public void dessine(Ui ui, String id, float x, float y, float w) { ui.t.texte(nom, x, y + 38, 21, 600, Ui.OR); }
    }

    public static final class Texte extends Ligne {
        public Texte(String nom) { super(nom); }
        @Override public void dessine(Ui ui, String id, float x, float y, float w) { ui.t.texte(ui.t.coupe(nom, 22, 300, w), x, y + 36, 22, 300, Ui.GRIS); }
    }

    /** Valeur réglée en glissant. */
    public static final class Curseur extends Ligne {
        private final DoubleSupplier valeur;
        private final Supplier<String> texte;
        private final DoubleConsumer regle;
        private final Runnable fin;
        /** Vrai : la valeur n'est appliquée qu'en lâchant (taille de l'interface). */
        private final boolean aLaFin;
        private double attente = -1;

        public Curseur(String nom, DoubleSupplier valeur, Supplier<String> texte, DoubleConsumer regle, Runnable fin, boolean aLaFin) {
            super(nom);
            this.valeur = valeur;
            this.texte = texte;
            this.regle = regle;
            this.fin = fin;
            this.aLaFin = aLaFin;
        }

        @Override
        public void dessine(Ui ui, String id, float x, float y, float w) {
            Toile t = ui.t;
            float l = Math.min(420, w * .36f), sx = x + w - 124 - l, cy = y + 36;
            boolean s = ui.curseur(id, sx - 13, y + 8, l + 26, 56, f -> {
                double v = Math.max(0, Math.min(1, (f * (l + 26) - 13) / l));
                if (aLaFin) attente = v; else regle.accept(v);
            }, () -> {
                if (attente >= 0) { regle.accept(attente); attente = -1; }
                fin.run();
            });
            float k = ui.anim(id, s), v = (float) (attente >= 0 ? attente : valeur.getAsDouble());
            nom(ui, x, cy, sx - x - 24);
            t.rond(sx, cy - 4, l, 8, 4, 0x26FFFFFF);
            t.rond(sx, cy - 4, Math.max(8, l * v), 8, 4, Ui.OR);
            t.ombre(sx + l * v - 12, cy - 10, 24, 24, 12, 6, 0x59000000);
            t.disque(sx + l * v, cy, 13 + 2 * k, 0xFFFFFFFF);
            t.droite(t.coupe(texte.get(), 21, 400, 104), x + w, cy, 21, 400, Toile.melange(Ui.GRIS, 0xFFFFFFFF, k));
        }
    }

    /** Oui ou non. */
    public static final class Bascule extends Ligne {
        private final BooleanSupplier etat;
        private final Runnable clic;

        public Bascule(String nom, BooleanSupplier etat, Runnable clic) { super(nom); this.etat = etat; this.clic = clic; }

        @Override
        public void dessine(Ui ui, String id, float x, float y, float w) {
            Toile t = ui.t;
            boolean s = ui.zone(id, x - 20, y + 4, w + 40, 64, clic);
            float k = ui.anim(id, s), o = ui.anim(id + "/o", etat.getAsBoolean()), cy = y + 36;
            nom(ui, x, cy, w - 100);
            t.rond(x + w - 64, cy - 18, 64, 36, 18, Toile.melange(Toile.voile(0xFFFFFFFF, .14f + .08f * k), Ui.OR, o));
            t.disque(x + w - 46 + 28 * o, cy, 14, 0xFFFFFFFF);
        }
    }

    /** Choix dans une liste, avec deux flèches. */
    public static final class Choix extends Ligne {
        private final Supplier<String> texte;
        private final IntConsumer change;

        public Choix(String nom, Supplier<String> texte, IntConsumer change) { super(nom); this.texte = texte; this.change = change; }

        @Override
        public void dessine(Ui ui, String id, float x, float y, float w) {
            Toile t = ui.t;
            float l = Math.min(330, w * .42f), bx = x + w - l, cy = y + 36;
            boolean g = ui.zone(id + "<", bx, y + 11, 50, 50, () -> change.accept(-1)), d = ui.zone(id + ">", bx + 50, y + 11, l - 50, 50, () -> change.accept(1));
            float kg = ui.anim(id + "<", g), kd = ui.anim(id + ">", d);
            nom(ui, x, cy, w - l - 24);
            t.rond(bx, cy - 25, l, 50, 14, Toile.voile(0xFFFFFFFF, .09f + .06f * Math.max(kg, kd)));
            t.icone("gauche", bx + 26 - 2 * kg, cy, 24, 2.2f, Toile.melange(Ui.GRIS, 0xFFFFFFFF, kg));
            t.icone("droite", bx + l - 26 + 2 * kd, cy, 24, 2.2f, Toile.melange(Ui.GRIS, 0xFFFFFFFF, kd));
            t.centre(t.coupe(texte.get(), 21, 400, l - 104), bx + l / 2, cy, 21, 400, 0xFFFFFFFF);
        }
    }

    /** Ouvre autre chose. */
    public static final class Action extends Ligne {
        private final String bouton;
        private final Runnable clic;

        public Action(String nom, String bouton, Runnable clic) { super(nom); this.bouton = bouton; this.clic = clic; }

        @Override
        public void dessine(Ui ui, String id, float x, float y, float w) {
            float l = ui.largeurBouton(bouton);
            nom(ui, x, y + 36, w - l - 24);
            ui.bouton(id, bouton, x + w - l, y + 11, l, 50, false, clic);
        }
    }

    /** Élément à choisir dans une liste (langue). */
    public static final class Element extends Ligne {
        private final BooleanSupplier choisi;
        private final Runnable clic;

        public Element(String nom, BooleanSupplier choisi, Runnable clic) { super(nom); this.choisi = choisi; this.clic = clic; }

        @Override public float hauteur() { return 60; }

        @Override
        public void dessine(Ui ui, String id, float x, float y, float w) {
            boolean c = choisi.getAsBoolean();
            float k = ui.anim(id, ui.zone(id, x - 20, y + 2, w + 40, 56, clic));
            ui.t.rond(x - 20, y + 2, w + 40, 56, 14, Toile.voile(0xFFFFFFFF, .08f * k));
            ui.t.texte(ui.t.coupe(nom, 22, c ? 500 : 400, w - 50), x, y + 30, 22, c ? 500 : 400, c ? 0xFFFFFFFF : Ui.CLAIR);
            if (c) ui.t.icone("coche", x + w - 14, y + 30, 28, 2.4f, Ui.OR);
        }
    }

    /** Touche du clavier ou de la souris. */
    public static final class Touche extends Ligne {
        /** Ce que l'écran doit savoir d'une touche. */
        public interface Etat {
            String texte();
            boolean ecoute();
            boolean doublon();
            boolean modifiee();
            void ecouter();
            void defaut();
        }

        private final Etat e;

        public Touche(String nom, Etat e) { super(nom); this.e = e; }

        @Override public float hauteur() { return 64; }

        @Override public boolean correspond(String c) { return super.correspond(c) || e.texte().toLowerCase().contains(c); }

        @Override
        public void dessine(Ui ui, String id, float x, float y, float w) {
            Toile t = ui.t;
            float l = Math.min(260, w * .34f), bx = x + w - l - 60, cy = y + 32;
            nom(ui, x, cy, w - l - 90);
            float k = ui.anim(id, ui.zone(id, bx, y + 8, l, 48, e::ecouter));
            t.rond(bx, y + 8, l, 48, 14, e.ecoute() ? Ui.OR : Toile.voile(0xFFFFFFFF, .09f + .1f * k));
            t.centre(e.ecoute() ? "Appuyez…" : t.coupe(e.texte(), 21, 400, l - 24), bx + l / 2, cy, 21, e.ecoute() ? 600 : 400, e.ecoute() ? Ui.ENCRE : e.doublon() ? Ui.ROUGE : 0xFFFFFFFF);
            if (e.modifiee()) ui.rondIcone(id + "r", "annuler", x + w - 22, cy, 20, Ui.CLAIR, e::defaut);
        }
    }

    /** Pack de ressources. */
    public static final class Pack extends Ligne {
        public interface Etat {
            Object icone();
            String description();
            boolean actif();
            boolean ajoutable();
            boolean retirable();
            boolean monte();
            boolean descend();
            void bascule();
            void deplace(int sens);
        }

        private final Etat e;

        public Pack(String nom, Etat e) { super(nom); this.e = e; }

        @Override public float hauteur() { return 96; }

        @Override
        public void dessine(Ui ui, String id, float x, float y, float w) {
            Toile t = ui.t;
            float cy = y + 48;
            t.rond(x, y + 14, 68, 68, 10, 0x1FFFFFFF);
            Object i = e.icone();
            if (i != null) t.image(i, false, x + 2, y + 16, 64, 64, 0, 0, 1, 1, 0xFFFFFFFF);
            boolean peut = e.actif() ? e.retirable() : e.ajoutable();
            float bx = x + w;
            if (peut) ui.rondIcone(id, e.actif() ? "moins" : "plus", bx - 24, cy, 24, e.actif() ? Ui.CLAIR : Ui.OR, e::bascule);
            if (e.descend()) ui.rondIcone(id + "b", "bas", bx - 84, cy, 24, Ui.CLAIR, () -> e.deplace(1));
            if (e.monte()) ui.rondIcone(id + "h", "haut", bx - 144, cy, 24, Ui.CLAIR, () -> e.deplace(-1));
            float max = w - 88 - (e.actif() ? 190 : 70);
            String d = e.description();
            t.texte(t.coupe(nom, 23, 500, max), x + 88, d.isEmpty() ? cy : cy - 15, 23, 500, 0xFFFFFFFF);
            if (!d.isEmpty()) t.texte(t.coupe(d, 19, 300, max), x + 88, cy + 17, 19, 300, Ui.GRIS);
        }
    }
}

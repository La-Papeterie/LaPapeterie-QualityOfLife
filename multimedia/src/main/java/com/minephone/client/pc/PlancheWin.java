package com.minephone.client.pc;

/** Fenêtre de l'ordinateur : un logiciel ({@link Planche}) sous une barre de titre. Position et taille en unités de la toile. */
public class PlancheWin {
    public static final float BARRE = 40;
    public String title;
    public final String icon;
    public float x, y, w, h;
    /** Part de l'écran occupée à l'ouverture ; 0 : tout l'écran. */
    final float part, partH;
    public boolean maximized, minimized;
    protected ComputerScreen os;
    public final Planche planche;
    final Vitre vitre;

    /** Fenêtre plein écran. */
    public PlancheWin(String title, String icon, Planche p) { this(title, icon, p, 0, 0); }

    public PlancheWin(String title, String icon, Planche p, float part, float partH) {
        this.title = title;
        this.icon = icon;
        this.part = part;
        this.partH = partH;
        planche = p;
        vitre = new Vitre(p);
        maximized = part == 0;
    }

    void attache(ComputerScreen pc) { os = pc; }

    /** Nom affiché dans la barre de titre et la barre des tâches. */
    public String titre() { return title; }
    public void tick() { planche.tic(); }
    public void closed() { planche.ferme(); }
}

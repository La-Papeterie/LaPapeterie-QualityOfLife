package fr.lapapeterie.qualityoflife.client.menu.ui;

/** Contenu d'un écran, indépendant du jeu. */
public abstract class Page {
    public abstract void dessine(Ui ui);

    public boolean molette(double d) { return false; }

    /** Touche du clavier (codes GLFW). Vrai si la page s'en est servie. */
    public boolean touche(int code, int scan, boolean maj) { return false; }

    public boolean caractere(char c) { return false; }

    /** Bouton de la souris avant les zones cliquables : sert quand on attend une touche à attribuer. */
    public boolean souris(int bouton) { return false; }

    /** L'écran se ferme. */
    public void ferme() {}
}

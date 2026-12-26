package com.minephone.client.pc;

/** Fenêtre du navigateur. */
public class NavigateurWin extends PlancheWin {
    private final Navigateur nav;

    public NavigateurWin(String url) { this(new Navigateur(url, false)); }

    private NavigateurWin(Navigateur n) {
        super("Navigateur", "browser", n, .74f, .88f);
        nav = n;
        n.fin = () -> os.close(this);
    }

    @Override
    void attache(ComputerScreen pc) {
        super.attache(pc);
        nav.os = pc;
    }

    @Override public String titre() { return nav.titre() + " - Navigateur"; }
}

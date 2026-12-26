package com.minephone.client.pc;

import com.minephone.client.ClientWifi;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** Pour l'aperçu : l'écran entier de l'ordinateur, avec ses fenêtres. */
public final class Ecran extends Planche {
    final ComputerScreen os;
    private final Bureau bureau;
    private final Cadre cadre;
    public final Barre barre;
    private Crayon crayon;

    public Ecran(boolean clair, String... apps) {
        CompoundTag set = new CompoundTag();
        set.putString("apps", "gps,reseau,bank");
        set.putBoolean("light", clair);
        set.putString("notes", "Courses\n- câble 25 mm²\n- deux postes électriques\n\nAppeler la mairie pour la rue de la Paix.");
        set.putLongArray("photos", new long[]{1, 2, 3, 4, 5, 6, 7});
        os = new ComputerScreen(BlockPos.ZERO, set, true, false);
        os.online = true;
        os.ssid = "MineBox-4F2A";
        ClientWifi.scanned = true;
        for (int i = 0; i < 3; i++) {
            CompoundTag n = new CompoundTag();
            n.putString("ssid", new String[]{"MineBox-4F2A", "Casino-Invites", "Mairie"}[i]);
            n.putInt("signal", 4 - i);
            n.putLong("box", i + 1);
            ClientWifi.networks.add(n);
        }
        bureau = new Bureau(os);
        cadre = new Cadre(os);
        barre = new Barre(os);
        for (String a : new String[]{"gps", "reseau", "bank"}) bureau.ajoute("app:" + a, "", "");
        bureau.ajoute("minegram.com", "MineGram", "");
        for (String a : apps) if (a.equals("menu")) barre.bascule(); else os.openApp(a);
    }

    public Planche devant() { return os.devant() == null ? this : os.devant().planche; }
    @Override protected void fond(Crayon c) { crayon = c; }

    @Override
    protected void dessine() {
        os.large = W;
        os.haut = H;
        theme(os.dark(), os.setting("accent", BLEU_DEPART));
        bureau.rend(ui, crayon, X, Y, W, H);
        for (PlancheWin w : os.fenetres()) {
            cadre.f = w;
            cadre.devant = w == os.devant();
            cadre.rend(ui, crayon, X, Y, W, H);
            float b = PlancheWin.BARRE;
            if (w.maximized) w.planche.rend(ui, crayon, 0, b, W, H - Barre.HAUTEUR - b);
            else w.planche.rend(ui, crayon, w.x, w.y + b, w.w, w.h - b);
        }
        barre.rend(ui, crayon, X, Y, W, H);
    }

    @Override public void clic(float sx, float sy, int b) { super.clic(sx, sy, b); }
    @Override protected void appui(float x, float y, int b) { devant().appui(x, y, b); }
    @Override public void molette(float x, float y, double d) { devant().molette(x, y, d); }
}

package com.minephone.client.pc;

import com.minephone.client.pc.sites.Sites;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * Bureau : fond d'écran et raccourcis à déplacer. Un raccourci garde une case (x = 10 + 50 par colonne, y = 10 + 46 par ligne, format d'origine).
 * Son adresse est vide pour le navigateur, « app:nom » pour une application, sinon celle d'un site.
 */
final class Bureau extends Planche {
    private static final float LC = 112, HC = 116;
    private final ComputerScreen os;
    private int pris = -1;
    private boolean bouge;
    private float px, py;

    Bureau(ComputerScreen os) { this.os = os; }

    private ListTag desk() {
        if (!os.set.contains("desk")) {
            ListTag l = new ListTag();
            CompoundTag b = new CompoundTag();
            b.putString("url", "");
            b.putInt("x", 10);
            b.putInt("y", 10);
            l.add(b);
            os.set.put("desk", l);
        }
        return os.set.getList("desk", Tag.TAG_COMPOUND);
    }

    void ajoute(String url, String nom, String icone) {
        ListTag l = desk();
        for (Tag g : l) if (((CompoundTag) g).getString("url").equals(url)) return;
        CompoundTag d = new CompoundTag();
        d.putString("url", url);
        d.putString("name", nom.length() > 24 ? nom.substring(0, 24) : nom);
        d.putString("icon", icone);
        int c = 0, li = 0, lignes = Math.max(1, (int) ((os.haut - Barre.HAUTEUR - 20) / HC));
        while (prise(c, li, -1)) if (++li >= lignes) {
            li = 0;
            c++;
        }
        pose(d, c, li);
        l.add(d);
        os.save();
    }

    void retire(String url) {
        ListTag l = desk();
        if (l.removeIf(g -> ((CompoundTag) g).getString("url").equals(url))) os.save();
    }

    private static int col(CompoundTag d) { return Math.max(0, Math.round((d.getInt("x") - 10) / 50f)); }
    private static int lig(CompoundTag d) { return Math.max(0, Math.round((d.getInt("y") - 10) / 46f)); }

    private static void pose(CompoundTag d, int c, int l) {
        d.putInt("x", 10 + 50 * c);
        d.putInt("y", 10 + 46 * l);
    }

    private boolean prise(int c, int l, int sauf) {
        ListTag d = desk();
        for (int i = 0; i < d.size(); i++) if (i != sauf && col(d.getCompound(i)) == c && lig(d.getCompound(i)) == l) return true;
        return false;
    }

    @Override
    protected void dessine() {
        long photo = os.set.getLong("wallPhoto");
        Jeu.Image f = photo > 0 ? Jeu.photo(photo) : null;
        if (f == null) f = Jeu.fond(os.setting("wall", 0));
        if (f != null) couvre(t, f.tex(), f.w(), f.h(), X, Y, W, H);
        else t.degrade(X, Y, W, H, 0xFF0B2A5C, 0xFF071A3A, 0xFF1B4C8F, 0xFF123B78);
        ListTag l = desk();
        for (int i = 0; i < l.size(); i++) {
            CompoundTag d = l.getCompound(i);
            float x = X + 14 + col(d) * LC, y = Y + 14 + lig(d) * HC;
            boolean tenu = i == pris && bouge;
            if (tenu) {
                x += ui.mx - px;
                y += ui.my - py;
            }
            boolean sous = pris < 0 && dans(x, y, LC - 8, HC - 8);
            if (sous || tenu) t.rond(x, y, LC - 8, HC - 8, 10, tenu ? 0x44FFFFFF : 0x2EFFFFFF);
            String url = d.getString("url"), nom = d.getString("name");
            float ix = x + (LC - 8) / 2 - 27, iy = y + 10;
            t.ombre(ix, iy + 5, 54, 54, 13, 12, 0x55000000);
            if (url.isEmpty() || url.startsWith("app:")) {
                PcApps.App a = PcApps.de(url.isEmpty() ? "browser" : url.substring(4));
                if (a == null) continue;
                tuile(t, a, ix, iy, 54);
                nom = a.nom();
            } else {
                Sites.Entree e = Sites.de(url);
                tuile(t, e.icone(), e.haut(), e.bas(), ix, iy, 54);
                t.disque(ix + 48, iy + 48, 10, 0xFFFFFFFF);
                t.icone("droite", ix + 48, iy + 48, 15, 2.6f, 0xFF1F6FE5);
            }
            List<String> n = t.lignes(nom, 16, 500, LC - 14);
            for (int k = 0; k < Math.min(2, n.size()); k++) {
                float cx = x + (LC - 8) / 2, cy = y + 78 + k * 19;
                t.centre(n.get(k), cx + 1, cy + 1.5f, 16, 500, 0xB0000000);
                t.centre(n.get(k), cx, cy, 16, 500, 0xFFFFFFFF);
            }
        }
    }

    private int sous(float x, float y) {
        ListTag l = desk();
        for (int i = l.size() - 1; i >= 0; i--) {
            CompoundTag d = l.getCompound(i);
            float a = X + 14 + col(d) * LC, b = Y + 14 + lig(d) * HC;
            if (x >= a && y >= b && x < a + LC - 8 && y < b + HC - 8) return i;
        }
        return -1;
    }

    @Override
    protected void appui(float x, float y, int bouton) {
        int i = sous(x, y);
        if (i < 0) return;
        if (bouton == 1) { // clic droit : enlève le raccourci (le navigateur reste)
            if (!desk().getCompound(i).getString("url").isEmpty()) {
                desk().remove(i);
                os.save();
            }
            return;
        }
        pris = i;
        bouge = false;
        px = x;
        py = y;
    }

    @Override public void bouge(float x, float y) { if (pris >= 0 && Math.abs(x - px) + Math.abs(y - py) > 10) bouge = true; }

    @Override
    public void lache(float x, float y, int bouton) {
        int i = pris;
        pris = -1;
        if (i < 0 || i >= desk().size()) return;
        CompoundTag d = desk().getCompound(i);
        if (!bouge) {
            ComputerScreen.click();
            String u = d.getString("url");
            if (u.startsWith("app:")) os.openApp(u.substring(4));
            else os.open(new NavigateurWin(u));
            return;
        }
        int c = Math.round((X + col(d) * LC + x - px) / LC), l = Math.round((Y + lig(d) * HC + y - py) / HC);
        c = Math.max(0, Math.min((int) ((W - LC) / LC), c));
        l = Math.max(0, Math.min((int) ((H - Barre.HAUTEUR - HC) / HC), l));
        if (!prise(c, l, i)) {
            pose(d, c, l);
            os.save();
        }
    }
}

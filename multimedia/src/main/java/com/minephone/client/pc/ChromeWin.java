package com.minephone.client.pc;

import com.minephone.MinePhone;
import com.minephone.client.gui.apps.BrowserApp;
import com.minephone.client.web.Web;
import com.minephone.client.web.WebBrowser;

/** Chrome : le vrai navigateur (Chromium) sur l'ordinateur. Il faut le Wi-Fi ; le son passe aussi par le Bluetooth. */
public class ChromeWin extends PlancheWin {
    private static Page current;

    public ChromeWin(ComputerScreen os) { super("Chrome", "chrome", new Page(os), .78f, .88f); }

    @Override public String titre() { return ((Page) planche).nom(); }

    public static WebBrowser currentBrowser() { return current == null ? null : current.web; }

    private static final class Page extends Planche {
        private final ComputerScreen os;
        private WebBrowser web;
        private int lpx, hpx, tics;
        private float px, py, pw = 1, ph = 1;
        private final PcField url = new PcField("Rechercher sur Google ou saisir une adresse").max(1024);
        private String attend = "https://www.google.com";

        Page(ComputerScreen os) {
            this.os = os;
            url.onEnter = v -> {
                va(BrowserApp.normalize(v));
                foyer = null;
            };
        }

        String nom() { return url.value.isBlank() ? "Chrome" : url.value.replaceFirst("^https?://(www\\.)?", "").replaceFirst("/.*", "") + " - Chrome"; }

        private void va(String u) {
            if (u.isEmpty()) return;
            url.value = u;
            if (web != null) web.loadURL(u);
            else attend = u;
        }

        private void ouvre() {
            if (web != null || !os.online || !Web.isInitialized()) return;
            try {
                web = Web.createBrowser(attend, false, lpx, hpx);
                web.setDevice(WebBrowser.Device.PC);
            } catch (Throwable e) {
                MinePhone.LOGGER.warn("Chrome indisponible : {}", e.toString());
            }
        }

        @Override
        protected void dessine() {
            t.rect(X, Y, W, 56, PANNEAU);
            t.rect(X, Y + 56, W, 1, BORD);
            icone("avant", "gauche", X + 28, Y + 28, 18, TEXTE, () -> { if (web != null) web.goBack(); });
            icone("apres", "droite", X + 70, Y + 28, 18, TEXTE, () -> { if (web != null) web.goForward(); });
            icone("maj", "actualise", X + 112, Y + 28, 18, TEXTE, () -> { if (web != null) web.reload(); });
            champ("url", null, url, X + 142, Y + 8, W - 158);
            px = X;
            py = Y + 57;
            pw = W;
            ph = H - 57;
            int l = Math.max(320, Math.round(pw * t.u)), h = Math.max(240, Math.round(ph * t.u));
            if (web != null && (Math.abs(l - lpx) > 4 || Math.abs(h - hpx) > 4)) web.resize(l, h);
            lpx = l;
            hpx = h;
            ouvre();
            if (web != null) {
                t.image((Integer) web.getRenderer().getTextureID(), true, px, py, pw, ph, 0, 0, 1, 1, 0xFFFFFFFF);
                return;
            }
            t.rect(px, py, pw, ph, FOND);
            t.icone(os.online ? "site" : "horsligne", X + W / 2, py + ph / 2 - 60, 70, 1.8f, PALE);
            t.centre(!os.online ? "Aucune connexion Internet" : Web.isInitialized() ? "Chargement…" : "Préparation du navigateur…", X + W / 2, py + ph / 2 + 6, 24, 600, TEXTE);
            if (!os.online) t.centre("Connecte l'ordinateur au Wi-Fi : Paramètres, Réseau et Internet.", X + W / 2, py + ph / 2 + 42, 18, 400, DOUX);
        }

        private boolean dedans(float x, float y) { return web != null && x >= px && y >= py && x < px + pw && y < py + ph; }
        private int wx(float x) { return (int) ((x - px) * lpx / pw); }
        private int wy(float y) { return (int) ((y - py) * hpx / ph); }

        @Override
        protected void appui(float x, float y, int b) {
            if (!dedans(x, y)) return;
            web.setFocus(true);
            web.sendMousePress(wx(x), wy(y), b);
        }

        @Override public void lache(float x, float y, int b) { if (dedans(x, y)) web.sendMouseRelease(wx(x), wy(y), b); }
        @Override public void bouge(float x, float y) { if (dedans(x, y)) web.sendMouseMove(wx(x), wy(y)); }
        @Override public void molette(float x, float y, double d) { if (dedans(x, y)) web.sendMouseWheel(wx(x), wy(y), d, 0); }

        @Override
        public boolean frappe(int key, int scan, int mods) {
            if (web == null) return false;
            int k = BrowserApp.numpad(key);
            web.sendKeyPress(k, k == key ? scan : org.lwjgl.glfw.GLFW.glfwGetKeyScancode(k), mods);
            return true;
        }

        @Override
        public boolean remonte(int key, int scan, int mods) {
            if (web == null) return false;
            int k = BrowserApp.numpad(key);
            web.sendKeyRelease(k, k == key ? scan : org.lwjgl.glfw.GLFW.glfwGetKeyScancode(k), mods);
            return true;
        }

        @Override
        public boolean ecrit(char c) {
            if (web == null || c == 0) return false;
            web.sendKeyTyped(c, 0);
            return true;
        }

        @Override
        public void tic() {
            current = this;
            if (web == null) return;
            if (++tics % 5 == 0) com.minephone.client.BackgroundMedia.applyVolume(web);
            if (tics % 10 == 0 && foyer != url) {
                String u = web.getURL();
                if (u != null && !u.isEmpty()) url.value = u;
            }
            if (!os.online) ferme();
        }

        @Override
        public void ferme() {
            if (web != null) {
                String u = web.getURL(); // rouverte au retour
                if (u != null && u.startsWith("http")) attend = u;
                web.close();
            }
            web = null;
            if (current == this) current = null;
        }
    }
}

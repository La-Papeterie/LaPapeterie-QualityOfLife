package com.cinematv.client.gui;

import com.cinematv.CinemaTV;
import com.cinematv.block.ClubDeviceBlockEntity;
import com.cinematv.block.ScreenBlockEntity;
import com.cinematv.client.BrowserManager;
import com.cinematv.client.cinema.CinemaClient;
import com.minephone.client.web.Web;
import com.minephone.client.web.WebBrowser;
import fr.lapapeterie.qualityoflife.client.menu.Rendu;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** YouTube et navigateur du logiciel de cinéma : le gérant prépare sa page ici, puis la projette dans la salle. */
public class CinemaWebScreen extends Screen {
    private static final int OR = 0xFFF2B33D, FOND = 0xFF141110, CHAMP = 0xFF0E0C0B, TEXTE = 0xFFF5EEE7, DOUX = 0xFFA99B90;

    private final Screen parent;
    private final BlockPos room;
    private String open;
    private EditBox address;
    private Ui ui;
    private long frame;
    /** Page, en pixels d'écran. */
    private final float[] page = new float[4];
    private boolean held;

    /** @param open recherche ou adresse à ouvrir, null pour retrouver la page en cours */
    public CinemaWebScreen(Screen parent, BlockPos room, String open) {
        super(Component.literal("Navigateur du cinéma"));
        this.parent = parent;
        this.room = room;
        this.open = open;
    }

    private ClubDeviceBlockEntity computer() {
        return minecraft.level != null && minecraft.level.getBlockEntity(room) instanceof ClubDeviceBlockEntity c && c.cinema != null ? c : null;
    }

    private BrowserManager.Entry entry() { return BrowserManager.get().browser(room, ClubDeviceBlockEntity.WebHost.SLOT); }

    /** Une adresse s'ouvre telle quelle ; le reste est cherché sur YouTube. */
    static String url(String in) {
        String s = in.trim(), low = s.toLowerCase(java.util.Locale.ROOT);
        if (s.isEmpty() || low.startsWith("http://") || low.startsWith("https://")) return s;
        if (!s.contains(" ") && s.contains(".")) return "https://" + s;
        return "https://www.youtube.com/results?search_query=" + URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private void go(String in) {
        ClubDeviceBlockEntity c = computer();
        String u = ScreenBlockEntity.sanitizeUrl(url(in));
        if (c == null || !u.toLowerCase(java.util.Locale.ROOT).startsWith("http")) return;
        c.cinema.web = u; // sans attendre la réponse du serveur
        c.cinema.webBy = minecraft.player.getUUID();
        CinemaClient.web(room, "web", "url", u);
        BrowserManager.Entry e = entry();
        if (e != null) {
            e.loadedUrl = u;
            e.browser.loadURL(u);
        }
        address.setFocused(false);
    }

    @Override
    protected void init() {
        if (address == null) {
            address = new EditBox(font, 0, 0, 4000, 20, Component.literal("Adresse")); // jamais dessiné ici : voir render
            address.setMaxLength(ScreenBlockEntity.MAX_URL);
        }
        if (open != null) go(open);
        open = null;
    }

    @Override
    public void tick() {
        ClubDeviceBlockEntity c = computer();
        if (c == null || c.cinema.running()) onClose(); // une séance programmée a pris l'écran
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        ClubDeviceBlockEntity c = computer();
        if (c == null) return;
        BrowserManager.Entry e = BrowserManager.get().request(c.webHost);
        try {
            Toile t = Rendu.toile();
            if (ui == null) ui = new Ui(t);
            long now = System.nanoTime();
            var win = minecraft.getWindow();
            ui.debut(win.getWidth(), win.getHeight(), (float) (mouseX * win.getGuiScale()), (float) (mouseY * win.getGuiScale()), frame == 0 ? 0 : (now - frame) / 1e9f);
            frame = now;
            t.rect(0, 0, t.w + 1, t.h + 1, FOND);
            boolean show = c.cinema.webShow, clean = c.cinema.webClean;
            WebBrowser b = e == null ? null : e.browser;
            ui.bouton("fin", "Retour", 14, 12, 120, 46, false, this::onClose);
            ui.rondIcone("avant", "gauche", 168, 35, 21, TEXTE, () -> { if (b != null) b.goBack(); });
            ui.rondIcone("apres", "droite", 218, 35, 21, TEXTE, () -> { if (b != null) b.goForward(); });
            float right = t.w - 14, x = 256;
            ui.bouton("fermer", "Fermer", right - 120, 12, 120, 46, false, () -> {
                CinemaClient.web(room, "webstop", "", null);
                c.cinema.closeWeb();
                onClose();
            });
            ui.bouton("projeter", show ? "Retirer de l'écran" : "Projeter", right - 350, 12, 220, 46, !show, () -> {
                c.cinema.webShow = !show;
                CinemaClient.web(room, "webshow", "on", !show);
            });
            ui.bouton("seule", clean ? "Vidéo seule : oui" : "Vidéo seule : non", right - 580, 12, 220, 46, false, () -> {
                c.cinema.webClean = !clean;
                CinemaClient.web(room, "webclean", "on", !clean);
            });
            float w = right - 594 - x;
            boolean typing = address.isFocused();
            ui.zone("adresse", x, 12, w, 46, () -> {
                address.setFocused(true);
                if (b != null && b.getURL() != null) address.setValue(b.getURL());
                address.moveCursorToEnd();
                address.setHighlightPos(0);
            });
            t.rond(x, 12, w, 46, 12, typing ? OR : 0xFF372F2B);
            t.rond(x + 1.5f, 13.5f, w - 3, 43, 11, CHAMP);
            String shown = typing ? address.getValue() : b == null || b.getURL() == null ? "" : b.getURL();
            t.entre(x + 14, 12, w - 28, 46);
            if (shown.isEmpty() && !typing) t.texte("Titre à chercher ou adresse", x + 16, 35, 20, 400, DOUX);
            else {
                float at = t.largeur(shown.substring(0, typing ? Math.min(address.getCursorPosition(), shown.length()) : 0), 20, 400), slide = Math.max(0, at - w + 44);
                if (typing && !address.getHighlighted().isEmpty()) t.rect(x + 14, 20, t.largeur(address.getHighlighted(), 20, 400) + 4, 30, 0x66F2B33D);
                t.texte(shown, x + 16 - slide, 35, 20, 400, TEXTE);
                if (typing && System.currentTimeMillis() % 1000 < 500) t.rect(x + 17 + at - slide, 22, 2, 26, TEXTE);
            }
            t.sort();
            float top = 70, h = t.h - top - 14, pw = Math.min(t.w - 28, h * 16 / 9), ph = pw * 9 / 16, px = (t.w - pw) / 2;
            t.rect(px, top, pw, ph, 0xFF000000);
            page[0] = px * t.u; page[1] = top * t.u; page[2] = pw * t.u; page[3] = ph * t.u;
            if (e != null) t.image(e.texture, true, px, top, pw, ph, 0, 0, 1, 1, 0xFFFFFFFF);
            else t.centre(Web.loggingIn() ? "Ferme d'abord la fenêtre du navigateur ouverte sur ton PC." : "Ouverture de la page…", t.w / 2, top + ph / 2, 24, 400, DOUX);
            String url = b == null ? null : b.getURL();
            if (url != null && url.contains("accounts.google.com") && !Web.loggingIn()) // Google refuse les navigateurs pilotés
                ui.bouton("google", "Connexion bloquée ? Ouvrir dans le navigateur", t.w / 2 - 270, top + ph - 66, 540, 50, true, () -> Web.login(b.getURL()));
            Rendu.envoie(g, t);
        } catch (Exception x) {
            CinemaTV.LOGGER.error("Navigateur du cinéma", x);
            minecraft.execute(this::onClose);
        }
    }

    // ------------------------------------------------------------------ souris et clavier

    private double scale() { return minecraft.getWindow().getGuiScale(); }

    private boolean inPage(double mx, double my) {
        double x = mx * scale(), y = my * scale();
        return x >= page[0] && y >= page[1] && x < page[0] + page[2] && y < page[1] + page[3];
    }

    private int px(double mx) {
        BrowserManager.Entry e = entry();
        return e == null || page[2] <= 0 ? 0 : (int) ((mx * scale() - page[0]) * e.resW / page[2]);
    }

    private int py(double my) {
        BrowserManager.Entry e = entry();
        return e == null || page[3] <= 0 ? 0 : (int) ((my * scale() - page[1]) * e.resH / page[3]);
    }

    private WebBrowser browser() {
        BrowserManager.Entry e = entry();
        return e == null ? null : e.browser;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        address.setFocused(false);
        if (button == 0 && ui != null && ui.clic((float) (mx * scale()), (float) (my * scale()))) return true;
        WebBrowser b = browser();
        if (b == null || !inPage(mx, my)) return false;
        held = true;
        b.setFocus(true);
        b.sendMousePress(px(mx), py(my), button);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        WebBrowser b = browser();
        if (held && b != null) b.sendMouseRelease(px(mx), py(my), button);
        held = false;
        return true;
    }

    @Override
    public void mouseMoved(double mx, double my) {
        WebBrowser b = browser();
        if (b != null && (held || inPage(mx, my))) b.sendMouseMove(px(mx), py(my));
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        mouseMoved(mx, my);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        WebBrowser b = browser();
        if (b != null && inPage(mx, my)) b.sendMouseWheel(px(mx), py(my), delta, 0);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (address.isFocused()) address.setFocused(false);
            else onClose();
            return true;
        }
        if (address.isFocused()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) go(address.getValue());
            else address.keyPressed(key, scan, mods);
            return true;
        }
        WebBrowser b = browser();
        if (b != null) b.sendKeyPress(Numpad.key(key), Numpad.scan(key, scan), mods);
        return true;
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        WebBrowser b = browser();
        if (b != null && !address.isFocused()) b.sendKeyRelease(Numpad.key(key), Numpad.scan(key, scan), mods);
        return true;
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (c == 0) return false;
        if (address.isFocused()) return address.charTyped(c, mods);
        WebBrowser b = browser();
        if (b != null) b.sendKeyTyped(c, mods);
        return true;
    }

    @Override
    public void removed() {
        WebBrowser b = browser();
        if (b != null) b.setFocus(false);
    }

    @Override
    public void onClose() { minecraft.setScreen(parent); }

    @Override
    public boolean isPauseScreen() { return false; }
}

package fr.lapapeterie.vehicules.client;

import com.mojang.blaze3d.platform.InputConstants;
import fr.lapapeterie.vehicules.mts.SpeedControl;
import fr.lapapeterie.vehicules.network.ModNetwork;
import fr.lapapeterie.vehicules.network.SpeedActionPacket;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

/**
 * Régulateur / limiteur côté client : touches, et compteur supplémentaire qui affiche
 * la vitesse, la consigne (régulateur) ou la limite (limiteur).
 * Les touches sont enregistrées par le ClientEvents propre à chaque chargeur.
 */
public final class SpeedHud {
    private static final String CATEGORY = "key.categories.lapapeterie_vehicules";
    public static final KeyMapping CRUISE = new KeyMapping("key.lapapeterie_vehicules.cruise", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_END, CATEGORY);
    public static final KeyMapping LIMIT = new KeyMapping("key.lapapeterie_vehicules.limit", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_HOME, CATEGORY);
    public static final KeyMapping PLUS = new KeyMapping("key.lapapeterie_vehicules.speed_up", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_INSERT, CATEGORY);
    public static final KeyMapping MINUS = new KeyMapping("key.lapapeterie_vehicules.speed_down", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_DELETE, CATEGORY);
    public static final KeyMapping[] KEYS = {CRUISE, LIMIT, PLUS, MINUS};

    private static int mode = SpeedControl.OFF;
    private static int target;
    private static float speed;
    private static long receivedAt;

    private SpeedHud() {}

    public static void update(int newMode, int kmh, float currentSpeed) {
        mode = newMode;
        target = kmh;
        speed = currentSpeed;
        receivedAt = System.currentTimeMillis();
    }

    /** Fin de tick client. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        while (CRUISE.consumeClick()) send(SpeedControl.ACT_TOGGLE_CRUISE, 0);
        while (LIMIT.consumeClick()) send(SpeedControl.ACT_TOGGLE_LIMIT, 0);
        while (PLUS.consumeClick()) send(SpeedControl.ACT_ADJUST, 1);
        while (MINUS.consumeClick()) send(SpeedControl.ACT_ADJUST, -1);
    }

    private static void send(int action, int value) {
        // Le serveur vérifie que le joueur est bien au volant.
        ModNetwork.sendToServer(new SpeedActionPacket(action, value));
    }

    /** Mode envoyé par le serveur ; à l'arrêt si plus rien n'arrive. */
    static int mode() {
        return System.currentTimeMillis() - receivedAt > 1500 ? SpeedControl.OFF : mode;
    }

    /** Consigne en km/h, montrée encore un peu après l'arrêt ; 0 : aucune. */
    static int consigne() {
        return System.currentTimeMillis() - receivedAt > 3000 ? 0 : target;
    }

    public static void clear() {
        mode = SpeedControl.OFF;
        receivedAt = 0;
    }

    /** Compteur en bas à droite : vitesse, aiguille de consigne et état. Les voitures ont le leur : {@link Compteur}. */
    public static void render(GuiGraphics g, int width, int height) {
        long age = System.currentTimeMillis() - receivedAt;
        if (Compteur.visible() || receivedAt == 0 || age > 1500 || (mode == SpeedControl.OFF && age > 1200)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) return;
        Font font = mc.font;

        int w = 124, h = 46;
        int x = width - w - 6, y = height - h - 46;
        int accent = mode == SpeedControl.CRUISE ? 0xFF35C46A : mode == SpeedControl.LIMIT ? 0xFFF0A020 : 0xFF888888;
        g.fill(x, y, x + w, y + h, 0xB0101418);
        g.fill(x, y, x + 2, y + h, accent);

        String label = mode == SpeedControl.CRUISE ? "RÉGULATEUR" : mode == SpeedControl.LIMIT ? "LIMITEUR" : "DÉSACTIVÉ";
        g.drawString(font, label, x + 7, y + 4, accent, false);
        String set = mode == SpeedControl.OFF ? "--" : target + " km/h";
        g.drawString(font, set, x + w - 5 - font.width(set), y + 4, 0xFFFFFFFF, false);

        // Vitesse actuelle en grand.
        String cur = String.valueOf(Math.round(speed));
        g.pose().pushPose();
        g.pose().translate(x + 7, y + 15, 0);
        g.pose().scale(1.6f, 1.6f, 1);
        g.drawString(font, cur, 0, 0, 0xFFFFFFFF, false);
        g.pose().popPose();
        g.drawString(font, "km/h", x + 9 + (int) (font.width(cur) * 1.6f), y + 20, 0xFFAAAAAA, false);

        // Barre : vitesse, et repère de la consigne / limite.
        int bx = x + 7, by = y + h - 9, bw = w - 14;
        float scale = Math.max(130, (mode == SpeedControl.OFF ? 0 : target) + 40);
        g.fill(bx, by, bx + bw, by + 4, 0xFF2A2F36);
        int fillW = (int) (bw * Math.min(1f, speed / scale));
        boolean over = mode != SpeedControl.OFF && speed > target + 2;
        g.fill(bx, by, bx + fillW, by + 4, over ? 0xFFE04040 : 0xFFE0E0E0);
        if (mode != SpeedControl.OFF) {
            int mx = bx + (int) (bw * Math.min(1f, target / scale));
            g.fill(mx - 1, by - 3, mx + 1, by + 7, accent);
        }
    }
}

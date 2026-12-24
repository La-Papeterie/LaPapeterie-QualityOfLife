package fr.lapapeterie.vehicules.client;

import com.mojang.blaze3d.platform.InputConstants;
import fr.lapapeterie.vehicules.chantier.Engins;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import fr.lapapeterie.vehicules.network.EnginPacket;
import fr.lapapeterie.vehicules.network.ModNetwork;
import minecrafttransportsimulator.baseclasses.TowingConnection;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

/** Touches et aide à l'écran des engins de chantier. Pavé numérique par défaut, comme les joysticks ; tout se change dans les commandes. */
public final class EnginsClient {
    /** Dans l'ordre des bits de {@link Engins}. */
    public static final KeyMapping[] KEYS = {
            touche("tourelle_gauche", GLFW.GLFW_KEY_KP_4), touche("tourelle_droite", GLFW.GLFW_KEY_KP_6),
            touche("fleche_haut", GLFW.GLFW_KEY_KP_8), touche("fleche_bas", GLFW.GLFW_KEY_KP_2),
            touche("bras_loin", GLFW.GLFW_KEY_KP_9), touche("bras_pres", GLFW.GLFW_KEY_KP_3),
            touche("godet_ferme", GLFW.GLFW_KEY_KP_1), touche("godet_vide", GLFW.GLFW_KEY_KP_7)};

    private static EntityVehicleF_Physics engin;
    private static int envoye, age;

    private EnginsClient() {}

    private static KeyMapping touche(String nom, int code) {
        return new KeyMapping("key.lapapeterie_vehicules." + nom, InputConstants.Type.KEYSYM, code, "key.categories.lapapeterie_engins");
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        engin = null;
        if (mc.level == null || mc.player == null) return;
        Engins.tickClient(mc.level);
        for (EntityVehicleF_Physics v : MtsBridge.vehiclesClient(mc.level))
            if (mc.player.getUUID().equals(MtsBridge.driver(v))) engin = Engins.est(v, Engins.PELLETEUSE) ? v : benne(v, 0);
        int bits = 0;
        if (engin != null && mc.screen == null) for (int i = 0; i < KEYS.length; i++) if (enfoncee(KEYS[i])) bits |= 1 << i;
        // Rappel deux fois par seconde : le serveur oublie une touche dont il n'a plus de nouvelles.
        if (bits != envoye || bits != 0 && ++age >= 10) {
            ModNetwork.sendToServer(new EnginPacket(bits));
            envoye = bits;
            age = 0;
        }
    }

    /** Lue au clavier : si un autre mod se sert de la même touche, Minecraft ne la donne qu'à l'un des deux. */
    private static boolean enfoncee(KeyMapping k) {
        InputConstants.Key c = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.getBoundKeyOf(k);
        return c.getType() == InputConstants.Type.KEYSYM && c.getValue() > 0 ? InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), c.getValue()) : k.isDown();
    }

    private static EntityVehicleF_Physics benne(EntityVehicleF_Physics v, int n) {
        if (Engins.est(v, Engins.BENNE)) return v;
        if (n < 5) for (TowingConnection c : v.towingConnections) if (c.towedVehicle != null) {
            EntityVehicleF_Physics b = benne(c.towedVehicle, n + 1);
            if (b != null) return b;
        }
        return null;
    }

    public static void render(GuiGraphics g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (engin == null || mc.options.hideGui || mc.options.renderDebug) return;
        boolean pelle = Engins.est(engin, Engins.PELLETEUSE);
        int max = pelle ? Engins.CAP_GODET : Engins.CAP_BENNE, n = Engins.total(engin);
        String[] l = pelle ? new String[]{"Tourner : " + t(0) + " / " + t(1), "Flèche : " + t(2) + " / " + t(3), "Bras : " + t(4) + " / " + t(5), "Creuser : " + t(6), "Vider : " + t(7)}
                : new String[]{"Lever : " + t(2), "Baisser : " + t(3)};
        String titre = (pelle ? "Godet " : "Benne ") + n + " / " + max;
        int lw = mc.font.width(titre);
        for (String s : l) lw = Math.max(lw, mc.font.width(s));
        int hh = 20 + l.length * 10, x = 6, y = (h - hh) / 2;
        g.fill(x, y, x + lw + 12, y + hh, 0xB0101418);
        g.fill(x, y, x + 2, y + hh, 0xFFF0A020);
        g.drawString(mc.font, titre, x + 7, y + 4, 0xFFFFFFFF, false);
        g.fill(x + 7, y + 14, x + 7 + lw, y + 16, 0xFF2A2F36);
        g.fill(x + 7, y + 14, x + 7 + lw * n / max, y + 16, 0xFFF0A020);
        for (int i = 0; i < l.length; i++) g.drawString(mc.font, l[i], x + 7, y + 19 + i * 10, 0xFFB8BEC6, false);
    }

    private static String t(int i) {
        return KEYS[i].getTranslatedKeyMessage().getString();
    }
}

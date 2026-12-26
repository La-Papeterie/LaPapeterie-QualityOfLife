package com.minephone.client.gui.apps;

import com.minephone.client.ClientPhone;
import com.minephone.client.Lumi;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;

/** Appli Lumi : l'orbe, le bouton pour parler, l'activation de « Lumi » et des exemples. */
public class LumiApp extends App {
    private static final String[] EXAMPLES = {
            "« Lumi, appelle Paul »",
            "« Lumi, envoie un message à Léa : j'arrive »",
            "« Lumi, mets Daft Punk »",
            "« Lumi, emmène-moi à la mairie »",
            "« Lumi, ferme les volets »",
            "« Lumi, mets la 6 »",
            "« Lumi, quel est mon solde ? »",
            "« Lumi, à quoi sert un disjoncteur ? »",
            "« Lumi, recherche sur Internet : … »",
            "« Lumi ? » … « Oui ? »"};

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        Ui.roundRectV(g, x, y, w, h, 0, 0xFF140A2E, 0xFF05050C);
        int top = y + TOP + 6;
        Ui.scaled(g, "§lLumi", x + w / 2f, top, 1.4f, 0xFFFFFFFF, true);
        String st = Lumi.state;
        long t = System.currentTimeMillis();
        int cx = x + w / 2, cy = top + 60;
        float p = st.equals("listening") ? 1 + Lumi.level * 1.5f + (float) Math.sin(t / 140.0) * 0.08f
                : st.equals("speaking") ? 1 + (float) Math.abs(Math.sin(t / 90.0)) * 0.15f : 1 + (float) Math.sin(t / 600.0) * 0.04f;
        int r = (int) (26 * p);
        Ui.circle(g, cx, cy, r + 6, 0x307A5CFF);
        Ui.circle(g, cx, cy, r, 0xFF7A5CFF);
        Ui.circle(g, cx - 3, cy - 3, (int) (r * 0.75f), 0xFF34C8FF);
        Ui.circle(g, cx + 4, cy + 3, (int) (r * 0.45f), 0xFFFF5CC8);
        Ui.circle(g, cx, cy, (int) (r * 0.2f), 0xFFFFFFFF);
        os.hit(cx - 34, cy - 34, 68, 68, Lumi::talk);
        String label = switch (st) {
            case "loading" -> "Préparation…";
            case "listening" -> "Je t'écoute…";
            case "thinking" -> "…";
            case "speaking" -> "";
            case "error" -> Lumi.error;
            default -> Lumi.enabled() ? "Dis « Lumi » ou touche l'orbe" : "Touche l'orbe pour parler";
        };
        int ly = cy + 40, wrapW = (int) ((w - 20) / Ui.snap(g, Ui.SMALL));
        for (String l : Ui.wrap(font, label, wrapW)) {
            Ui.fit(g, l, x + w / 2f, ly, w - 12, Ui.SMALL, 0xFFB8B8D0, true);
            ly += 9;
        }
        if (!Lumi.heard.isEmpty()) {
            for (String l : Ui.wrap(font, "« " + Lumi.heard + " »", wrapW)) {
                Ui.fit(g, l, x + w / 2f, ly, w - 12, Ui.SMALL, 0xFF8E8EA8, true);
                ly += 8;
            }
        }
        // Une réponse affichée prend la place des exemples
        boolean answered = !Lumi.answer.isEmpty() && !st.equals("listening") && !st.equals("error");
        int lines = 0;
        for (String e : EXAMPLES) lines += Ui.wrap(font, e, wrapW).size();
        int by = answered ? y + h - 38 : y + h - 24 - lines * 8 - EXAMPLES.length * 3 - 36;
        if (answered) {
            ly += 3;
            int limit = by - 12;
            for (String l : Ui.wrap(font, Lumi.answer, wrapW)) {
                if (ly > limit) break;
                Ui.fit(g, l, x + w / 2f, ly, w - 12, Ui.SMALL, 0xFFFFFFFF, true);
                ly += 9;
            }
        }
        // Activation de « Lumi »
        Ui.roundRect(g, x + 8, by, w - 16, 20, 8, 0x40FFFFFF);
        Ui.fit(g, "Écouter « Lumi »", x + 14, by + 7, w - 22, Ui.SMALL, 0xFFFFFFFF, false);
        boolean on = Lumi.enabled();
        int tx = x + w - 34;
        Ui.roundRect(g, tx, by + 4, 22, 12, 6, on ? 0xFF34C759 : 0xFF3A3A3C);
        Ui.circle(g, on ? tx + 16 : tx + 6, by + 10, 5, 0xFFFFFFFF);
        os.hit(x + 8, by, w - 16, 20, () -> {
            ClientPhone.settings().putBoolean("lumiOff", on);
            ClientPhone.saveSettings();
        });
        if (answered) return;
        int ey = by + 27;
        Ui.fit(g, "§lEssaie :", x + 10, ey, w - 18, Ui.SMALL, 0xFFB8B8D0, false);
        ey += 11;
        for (String e : EXAMPLES) {
            for (String l : Ui.wrap(font, e, wrapW)) {
                Ui.fit(g, l, x + 10, ey, w - 18, Ui.SMALL, 0xFF9A9AB8, false);
                ey += 8;
            }
            ey += 3;
        }
    }

    @Override
    public boolean lightStatus() {
        return true;
    }
}

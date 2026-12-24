package com.minephone.skills.client;

import com.minephone.client.gui.App;
import com.minephone.client.gui.Ui;
import com.minephone.skills.ServerSkills;
import com.minephone.skills.Skill;
import com.minephone.skills.SkillData;
import fr.lapapeterie.qualityoflife.Musculature.Zone;
import fr.lapapeterie.temps.WorldCalendar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

import static com.minephone.skills.client.HudDraw.*;

/** Appli Santé : activité du jour et ses limites, muscles par zone, cardio et compétences. Une seule page qui défile. */
public class HealthApp extends App {
    private static final int PINK = 0xFFFF2D55, GREEN = 0xFF34C759, CYAN = 0xFF32ADE6, ORANGE = 0xFFFF9500, PAD = 8, IN = 9;

    private double scrollY;
    private int contentH;
    private long opened;

    @Override
    public void open(String arg) {
        scrollY = 0;
        opened = System.currentTimeMillis();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        float old = HudDraw.zoom;
        HudDraw.menu = false;
        HudDraw.zoom = Math.max(0.1f, g.pose().last().pose().m00()); // le téléphone est agrandi : bords et texte nets
        g.fill(x, y, x + w, y + h, Ui.bg());
        int y0 = y + TOP;
        os.pushClip(g, x, y0, x + w, y + h);
        float cy = y0 + 6 - (float) scrollY;
        cy = header(g, cy);
        cy = today(g, cy);
        cy = hygiene(g, cy);
        cy = mental(g, cy);
        cy = muscles(g, cy);
        cy = cardio(g, cy);
        cy = skills(g, cy);
        contentH = (int) (cy + scrollY - y0) + 10;
        g.flush();
        os.popClip(g);
        HudDraw.zoom = old;
        HudDraw.menu = true;
    }

    // ------------------------------------------------ sections

    private float header(GuiGraphics g, float cy) {
        fit(g, WorldCalendar.today(Minecraft.getInstance().level).full().toUpperCase(), x + PAD + 2, cy, 0.7f, w - 2 * PAD - 4, Ui.sub(), 0);
        text(g, "Santé", x + PAD + 2, cy + 9, 1.6f, Ui.fg(), 0);
        return cy + 28;
    }

    /** Trois anneaux : ce qui a déjà été gagné aujourd'hui, par rapport à la limite. */
    private float today(GuiGraphics g, float cy) {
        float ch = 78, r = 27, cx = x + PAD + IN + r, my = cy + ch / 2 + 6;
        card(g, cy, ch, "Activité du jour", PINK);
        Skill[] s = {Skill.FORCE, Skill.ENDURANCE, Skill.AGILITE};
        String[] names = {"Musculation", "Cardio", "Agilité"};
        int[] colors = {PINK, GREEN, CYAN};
        float in = GymAnim.ease((System.currentTimeMillis() - opened) / 700f);
        float tx = cx + r + 10, room = x + w - PAD - IN - tx;
        for (int i = 0; i < 3; i++) {
            float v = xpToday(s[i]);
            ring(g, cx, my, r - 3 - i * 7.2f, 5.6f, 1, alpha(colors[i], 0.2f));
            ring(g, cx, my, r - 3 - i * 7.2f, 5.6f, v * in, colors[i]);
            float ty = my - 25 + i * 18;
            fit(g, names[i], tx, ty, 0.75f, room, Ui.sub(), 0);
            fit(g, v >= 1 ? "Limite atteinte" : "Reste " + Math.round((1 - v) * 100) + " %", tx, ty + 8, 0.85f, room, colors[i], 0);
        }
        return cy + ch + PAD;
    }

    private float hygiene(GuiGraphics g, float cy) {
        var e = com.minephone.skills.Proprete.de(ClientSkills.hygiene);
        float ch = 58, left = x + PAD + IN, right = x + w - PAD - IN;
        card(g, cy, ch, "Hygiène", 0xFF2BA8A2);
        text(g, e.nom, left, cy + 19, 1.35f, e.couleur, 0);
        text(g, Math.round(ClientSkills.hygiene) + " %", right, cy + 21, 0.9f, e.couleur, 1);
        fit(g, e.conseil, left, cy + 34, 0.68f, right - left, Ui.sub(), 0);
        bar(g, left, cy + 47, right - left, ClientSkills.hygiene / 100, e.couleur);
        return cy + ch + PAD;
    }

    private float mental(GuiGraphics g, float cy) {
        var e = com.minephone.skills.Mental.etat(ClientSkills.moral, ClientSkills.violence, ClientSkills.delits);
        float ch = 92, left = x + PAD + IN, right = x + w - PAD - IN, ry = cy + 46;
        card(g, cy, ch, "État psychologique", 0xFF9B6BDF);
        text(g, e.nom, left, cy + 19, 1.35f, e.couleur, 0);
        fit(g, e.conseil, left, cy + 34, 0.68f, right - left, Ui.sub(), 0);
        String[] n = {"Moral", "Violence", "Délits"};
        float[] v = {ClientSkills.moral, ClientSkills.violence, ClientSkills.delits};
        int[] c = {0xFF5CCB7A, 0xFFE0503A, 0xFFC98A3A};
        for (int i = 0; i < 3; i++, ry += 15) {
            fit(g, n[i], left, ry, 0.75f, (right - left) / 2, Ui.fg(), 0);
            text(g, Math.round(v[i]) + " %", right, ry, 0.75f, c[i], 1);
            bar(g, left, ry + 8, right - left, v[i] / 100, c[i]);
        }
        return cy + ch + PAD;
    }

    private float muscles(GuiGraphics g, float cy) {
        Zone[] zones = Zone.values();
        float fig = 84, row = 25, ch = 20 + fig + 14 + zones.length * row + 2, left = x + PAD + IN, right = x + w - PAD - IN;
        card(g, cy, ch, "Muscles", ORANGE);
        float qx = (right - left) / 4;
        figure(g, left + qx, cy + 20, false);
        figure(g, right - qx, cy + 20, true);
        text(g, "Face", left + qx, cy + 20 + fig, 0.65f, Ui.sub(), 0.5f);
        text(g, "Dos", right - qx, cy + 20 + fig, 0.65f, Ui.sub(), 0.5f);
        float ry = cy + 20 + fig + 13;
        for (Zone z : zones) {
            float v = muscle(z), day = (float) Mth.clamp(ClientSkills.day.getDouble(SkillData.key(z)) / ClientSkills.dayPoints, 0, 1);
            boolean full = day >= 1;
            String pct = v >= 1 ? "Maximum" : String.format("%.1f %%", Math.floor(v * 1000) / 10);
            text(g, ServerSkills.label(z), left, ry, 0.9f, Ui.fg(), 0);
            text(g, pct, right, ry, 0.9f, ORANGE, 1);
            bar(g, left, ry + 9.5f, right - left, v, ORANGE);
            String d = v >= 1 ? "" : full ? "À demain" : "Jour " + Math.round(day * 100) + " %";
            float dayRight = right - width(g, pct) - 6;
            if (dayRight - width(g, d) > left + width(g, ServerSkills.label(z)) + 3) text(g, d, dayRight, ry, 0.65f, full ? GREEN : Ui.sub(), 1);
            fit(g, how(z), left, ry + 14.5f, 0.65f, right - left, Ui.sub(), 0);
            ry += row;
        }
        return cy + ch + PAD;
    }

    private float cardio(GuiGraphics g, float cy) {
        double xp = ClientSkills.xp.getDouble(Skill.ENDURANCE.key());
        int l = Skill.level(xp);
        float ch = 58, left = x + PAD + IN, right = x + w - PAD - IN, col = (right - left) / 3;
        card(g, cy, ch, "Cardio", GREEN);
        String[][] cells = {{String.valueOf(l), "Endurance"}, {"+" + l / 10, l >= 20 ? "Cœurs" : "Cœur"},
                {"+" + (int) Math.round(ClientSkills.speed * 100) + " %", "Vitesse"}};
        for (int i = 0; i < 3; i++) {
            float cx = left + col * (i + 0.5f);
            fit(g, cells[i][0], cx, cy + 21, 1.35f, col - 4, Ui.fg(), 0.5f);
            fit(g, cells[i][1], cx, cy + 34, 0.7f, col - 2, Ui.sub(), 0.5f);
        }
        bar(g, left, cy + 46, right - left, Skill.progress(xp), GREEN);
        return cy + ch + PAD;
    }

    private float skills(GuiGraphics g, float cy) {
        Skill[] all = Skill.values();
        float row = 31, ch = 18 + all.length * row, left = x + PAD + IN, right = x + w - PAD - IN;
        card(g, cy, ch, "Compétences", 0xFF5856D6);
        float ry = cy + 19;
        for (Skill s : all) {
            double xp = ClientSkills.xp.getDouble(s.key());
            int l = Skill.level(xp);
            float cx = left + 10, my = ry + 11, tx = left + 26;
            ring(g, cx, my, 9, 2.2f, 1, alpha(s.color, 0.22f));
            ring(g, cx, my, 9, 2.2f, Skill.progress(xp), s.color);
            icon(g, SkillHud.SKILL_ICONS[s.ordinal()], cx, my, 9, s.color);
            text(g, s.label, tx, ry + 1, 0.9f, Ui.fg(), 0);
            text(g, l >= Skill.MAX ? "Max" : "Niv. " + l, right, ry + 1, 0.9f, s.color, 1);
            fit(g, bonus(s, l), tx, ry + 11, 0.68f, right - tx, Ui.fg(), 0);
            fit(g, s.how, tx, ry + 18.5f, 0.62f, right - tx, Ui.sub(), 0);
            ry += row;
        }
        return cy + ch + PAD;
    }

    // ------------------------------------------------ valeurs

    private static float xpToday(Skill s) {
        return (float) Mth.clamp(ClientSkills.day.getDouble(s.key()) / ClientSkills.dayXp, 0, 1);
    }

    private static float muscle(Zone z) {
        return (float) Mth.clamp(ClientSkills.muscles.getDouble(SkillData.key(z)), 0, 1);
    }

    private static String how(Zone z) {
        return switch (z) {
            case BRAS -> "Haltères, banc, tractions";
            case EPAULES -> "Haltères, sac de frappe";
            case PECTORAUX -> "Banc";
            case DOS -> "Tractions";
            case JAMBES, FESSIERS -> "Course, tapis";
        };
    }

    private static String bonus(Skill s, int l) {
        return switch (s) {
            case FORCE -> String.format("+%.1f dégâts en mêlée", l * 0.03);
            case ENDURANCE -> "Soif ralentie de " + (int) (40 * l / 100f) + " %";
            case INTELLIGENCE -> ClientSkills.books + (ClientSkills.books > 1 ? " livres étudiés" : " livre étudié");
            case SOCIABILITE -> "Bonus à venir";
            case AGILITE -> String.format("+%.1f %% de vitesse", l * 0.08);
        };
    }

    // ------------------------------------------------ dessin

    private void card(GuiGraphics g, float cy, float ch, String title, int color) {
        round(g, x + PAD, cy, w - 2 * PAD, ch, 9, Ui.card());
        text(g, title, x + PAD + IN, cy + 7, 1f, color, 0);
    }

    private static void bar(GuiGraphics g, float bx, float by, float bw, float v, int color) {
        round(g, bx, by, bw, 3, 1.5f, alpha(color, 0.2f));
        SkillHud.fill(g, bx, by, bw, 3, v, color, color);
    }

    /** Même police que le reste du téléphone (le HUD, lui, garde sa police lisse). */
    private static void text(GuiGraphics g, String s, float tx, float ty, float scale, int color, float align) {
        float sc = scale < 0.95f ? Ui.SMALL : scale;
        Ui.scaled(g, s, tx - Ui.font().width(s) * Ui.snap(g, sc) * align, ty, sc, color, false);
    }

    private static float width(GuiGraphics g, String s) {
        return Ui.font().width(s) * Ui.snap(g, Ui.SMALL);
    }

    /** Texte réduit s'il dépasse la largeur donnée ; un petit texte trop long défile. */
    private static void fit(GuiGraphics g, String s, float tx, float ty, float scale, float room, int color, float align) {
        if (align == 0 && scale < 0.95f) Ui.label(g, s, tx, ty, (int) room, color);
        else Ui.fit(g, s, tx, ty, (int) room, scale < 0.95f ? Ui.SMALL : scale, color, align > 0);
    }

    /** Couleur d'une zone : gris au départ, de plus en plus orange. */
    private static int tint(Zone z) {
        float v = muscle(z);
        return mix(skin(), ORANGE, v <= 0 ? 0 : 0.15f + 0.85f * (float) Math.sqrt(v));
    }

    private static int skin() {
        return Ui.dark() ? 0xFF48484A : 0xFFD1D1D6;
    }

    private static void figure(GuiGraphics g, float cx, float ty, boolean back) {
        int body = skin(), arms = tint(Zone.BRAS), sh = tint(Zone.EPAULES), legs = tint(Zone.JAMBES);
        disc(g, cx, ty + 6, 5.5f, body);
        round(g, cx - 2, ty + 10, 4, 5, 1, body);
        round(g, cx - 9, ty + 14, 18, 25, 4, body);
        for (int k = -1; k <= 1; k += 2) {
            round(g, cx + k * 13 - 2.6f, ty + 17, 5.2f, 15, 2.6f, arms);
            round(g, cx + k * 13.6f - 2.2f, ty + 31, 4.4f, 13, 2.2f, arms);
            disc(g, cx + k * 11.5f, ty + 17.5f, 4.3f, sh);
            round(g, cx + k * 4.8f - 4, ty + 39, 8, 21, 3.6f, legs);
            round(g, cx + k * 4.8f - 3, ty + 59, 6, 20, 2.8f, legs);
            if (back) disc(g, cx + k * 4.3f, ty + 38, 4.6f, tint(Zone.FESSIERS));
            else round(g, cx + k * 4.3f - 4, ty + 16, 8, 8, 3, tint(Zone.PECTORAUX));
        }
        if (back) {
            round(g, cx - 8, ty + 15, 16, 11, 4, tint(Zone.DOS));
            round(g, cx - 6, ty + 22, 12, 10, 4, tint(Zone.DOS));
        } else for (int i = 0; i < 3; i++) round(g, cx - 4, ty + 26 + i * 4, 8, 3, 1.2f, mix(body, 0xFF808080, 0.25f));
    }

    // ------------------------------------------------ défilement

    private void move(double d) {
        scrollY = Mth.clamp(scrollY + d, 0, Math.max(0, contentH - (h - TOP)));
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        move(-d * 20);
        return true;
    }

    @Override
    public boolean drag(double mx, double my, double dx, double dy) {
        move(-dy);
        return true;
    }
}

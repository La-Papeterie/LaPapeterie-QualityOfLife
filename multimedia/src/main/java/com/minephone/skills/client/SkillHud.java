package com.minephone.skills.client;

import com.minephone.skills.GymBlock;
import com.minephone.skills.KnowledgeBookItem;
import com.minephone.skills.Skill;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.BlockHitResult;

import static com.minephone.skills.client.HudDraw.*;

/**
 * HUD du joueur : portrait et vitales en bas à gauche, exercice en cours au-dessus de la
 * barre d'inventaire (qui reste celle de Minecraft). Tout tient sous la ligne du chat (40 px en bas de l'écran).
 */
public final class SkillHud {
    private SkillHud() {}

    private static final int HEIGHT = 43;

    /** Hauteur occupée en bas à gauche (0 en créatif ou si le HUD est caché) : le chat et la mini-carte GPS se placent au-dessus. */
    public static int height() {
        return visible() ? Mth.ceil(HEIGHT * zoom() + lift) : 0;
    }

    /** De combien le bas de l'écran monte pour laisser la place à la saisie du chat. */
    public static float lift() {
        return lift;
    }

    /** Agrandissement du bloc de gauche. */
    public static float zoom() {
        return zoom(1.5f);
    }

    /**
     * Petite échelle d'interface sur grand écran : le HUD est agrandi pour rester lisible, jusqu'à {@code max}, sans
     * jamais toucher la barre d'inventaire.
     */
    private static float zoom(float max) {
        var win = Minecraft.getInstance().getWindow();
        float k = Math.min(win.getHeight() / 336f / (float) win.getGuiScale(), (win.getGuiScaledWidth() / 2f - 122) / 130);
        return k < 1.12f ? 1 : Math.min(max, k);
    }

    static void scaled(GuiGraphics g, float k, Runnable draw) {
        HudDraw.zoom = k;
        g.pose().pushPose();
        g.pose().scale(k, k, 1);
        draw.run();
        g.pose().popPose();
        HudDraw.zoom = 1;
    }

    static final int PANEL = 0xD00C1018, TRACK = 0x26FFFFFF, WHITE = BLANC, SOFT = 0xFFC9CCD3, ALERT = 0xFFFF5A4D, GOLD = OR;
    static final int[] SKILL_ICONS = {DUMBBELL, RUNNER, CAP, CHAT, BOLT}; // même ordre que Skill

    private static long last;
    private static float hp = -1, trail, food, thirst, bladder, hygiene, moral, armor, air, level;
    private static long hurtAt;
    private static LocalPlayer owner;
    private static float lift; // chat ouvert : le HUD monte au-dessus de la ligne de saisie

    private static boolean visible() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && !mc.options.hideGui && mc.gameMode != null && mc.gameMode.canHurtPlayer();
    }

    public static void render(GuiGraphics g, float pt) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui || p.isSpectator() || com.minephone.client.CameraMode.active) return;
        float k = zoom();
        long now = System.currentTimeMillis();
        float dt = Math.min(0.1f, (now - last) / 1000f);
        last = now;
        float w = g.guiWidth(), h = g.guiHeight();
        update(p, now, dt);
        lift = Mth.lerp(1 - (float) Math.exp(-dt * 16), lift, mc.screen instanceof net.minecraft.client.gui.screens.ChatScreen ? 15 : 0);
        if (visible()) scaled(g, k, () -> vitals(g, p, (h - lift) / k, now));
        float c = zoom(1.25f); // au centre, moins haut : la ligne de message de Minecraft passe juste au-dessus
        base = (h - 24) / c;
        scaled(g, c, () -> activity(g, mc, p, w / c, h / c, now));
    }

    private static void update(LocalPlayer p, long now, float dt) {
        boolean fresh = p != owner; // connexion ou réapparition : pas d'animation depuis les anciennes valeurs
        owner = p;
        float k = fresh || hp < 0 ? 1 : 1 - (float) Math.exp(-dt * 9);
        float cur = p.getHealth();
        if (p.hurtTime > 0 && p.hurtTime == p.hurtDuration) hurtAt = now;
        hp = Mth.lerp(k, hp, cur);
        if (k == 1 || trail < hp) trail = hp;
        else if (now - hurtAt > 450) trail = Mth.lerp(1 - (float) Math.exp(-dt * 4), trail, hp); // la perte reste visible un instant
        food = Mth.lerp(k, food, p.getFoodData().getFoodLevel() / 20f);
        thirst = Mth.lerp(k, thirst, ClientSkills.thirst / 100f);
        bladder = Mth.lerp(k, bladder, ClientSkills.bladder / 100f);
        hygiene = Mth.lerp(k, hygiene, ClientSkills.hygiene / 100f);
        moral = Mth.lerp(k, moral, ClientSkills.moral / 100f);
        armor = Mth.lerp(k, armor, p.getArmorValue() / 20f);
        air = Mth.lerp(k, air, Math.max(0, p.getAirSupply()) / (float) p.getMaxAirSupply());
        level = Mth.lerp(k, level, p.experienceProgress);
    }

    // ------------------------------------------------------------------ bas gauche

    private static void vitals(GuiGraphics g, LocalPlayer p, float h, long now) {
        float pulse = 0.5f + 0.5f * Mth.sin(now / 160f), hit = Mth.clamp(1 - (now - hurtAt) / 350f, 0, 1);

        // portrait cerclé d'or par l'expérience, niveau en pastille
        float cx = 23, cy = h - 23;
        disc(g, cx, cy, 17.4f, mix(PANEL, 0xD0701A14, hit));
        ring(g, cx, cy, 15.4f, 1.8f, 1, TRACK);
        ring(g, cx, cy, 15.4f, 1.8f, level, OR);
        com.minephone.client.Faces.draw(g, p.getUUID(), cx, cy, 18);
        String lv = String.valueOf(p.experienceLevel);
        float lw = Math.max(12, width(lv, 0.75f) + 7);
        round(g, cx - lw / 2, h - 11.5f, lw, 8.5f, 4.25f, OR_HAUT, OR_BAS);
        text(g, lv, cx, h - 10.1f, 0.75f, ENCRE, 0.5f);

        // vie : capsule, perte récente en clair, absorption en or
        float x = 44, y = h - 40, bw = 84, bh = 12, max = p.getMaxHealth(), abs = p.getAbsorptionAmount(), full = Math.max(max, hp + abs);
        boolean low = p.getHealth() <= max * 0.3f;
        round(g, x, y, bw, bh, bh / 2, low ? mix(PANEL, 0xD0701A14, pulse) : PANEL);
        float ix = x + 1.5f, iy = y + 1.5f, iw = bw - 3, ih = bh - 3;
        round(g, ix, iy, iw, ih, ih / 2, TRACK);
        fill(g, ix, iy, iw, ih, trail / full, mix(0xFF8E4A42, 0xFFFFD2C9, hit * hit), mix(0xFF7A3D36, 0xFFFFBDB2, hit * hit));
        if (abs > 0) fill(g, ix, iy, iw, ih, (hp + abs) / full, OR_HAUT, OR_BAS);
        fill(g, ix, iy, iw, ih, hp / full, 0xFFF08A77, 0xFFD9594A);
        icon(g, HEART, x + 8, y + bh / 2, 7 + hit * 1.5f, 0xFFFFFFFF);
        text(g, String.valueOf(Mth.ceil(p.getHealth() + abs)), x + bw - 6, y + 2.6f, 0.9f, 0xFFFFFFFF, 1);

        // armure : filet d'acier sous la vie
        if (armor > 0.01f) {
            round(g, x + 5, y + bh + 1.5f, bw - 10, 2, 1, PANEL);
            round(g, x + 5, y + bh + 1.5f, (bw - 10) * armor, 2, 1, 0xFFDCE6F0, 0xFF9FB4C8);
        }

        boolean dive = p.getAirSupply() < p.getMaxAirSupply();
        float ry = h - 14, rx = x + 10;
        gauge(g, rx, ry, FOOD, food, 0xFFEFA04B, food <= 0.3f, pulse);
        gauge(g, rx + 21, ry, DROP, thirst, 0xFF62B4F0, thirst <= 0.2f, pulse);
        gauge(g, rx + 42, ry, WC, bladder, 0xFFE9D06A, bladder >= 0.85f, pulse);
        var etat = com.minephone.skills.Mental.etat(ClientSkills.moral, ClientSkills.violence, ClientSkills.delits);
        gauge(g, rx + 63, ry, MENTAL, moral, etat.couleur, moral <= 0.1f || etat == com.minephone.skills.Mental.Etat.PSYCHOPATHE, pulse);
        var proprete = com.minephone.skills.Proprete.de(ClientSkills.hygiene);
        boolean lave = proprete != com.minephone.skills.Proprete.PROPRE; // visible seulement quand il faut se laver
        if (lave) gauge(g, rx + 84, ry, DOUCHE, hygiene, proprete.couleur, proprete.sale(), pulse);
        if (dive) gauge(g, rx + (lave ? 105 : 84), ry, AIR, air, 0xFF86E3DC, air <= 0.3f, pulse);

        // blessures à soigner
        float px = x + bw + 4;
        for (var b : com.minephone.sante.Blessure.values()) {
            if (!com.minephone.sante.client.ClientSante.blessures.contains(b.name())) continue;
            float pw = width(b.nom, 0.75f) + 14;
            round(g, px, y, pw, bh, bh / 2, PANEL);
            disc(g, px + 6, y + bh / 2, 2.2f + 0.6f * pulse, b.couleur);
            text(g, b.nom, px + 11, y + 3.1f, 0.75f, WHITE, 0);
            px += pw + 3;
        }
    }

    /** Jauge ronde : icône au centre, anneau = niveau ; en alerte elle passe au rouge et bat. */
    static void gauge(GuiGraphics g, float cx, float cy, int icon, float v, int color, boolean alert, float pulse) {
        int c = alert ? mix(ALERT, 0xFFFFC2BA, pulse * 0.6f) : color;
        disc(g, cx, cy, 9.6f, alert ? mix(PANEL, 0xD0701A14, pulse) : PANEL);
        ring(g, cx, cy, 8.2f, 1.7f, 1, TRACK);
        ring(g, cx, cy, 8.2f, 1.7f, v, c);
        icon(g, icon, cx, cy, alert ? 8.5f + pulse : 8.5f, alert ? 0xFFFFFFFF : mix(c, BLANC, 0.55f));
    }

    static void fill(GuiGraphics g, float x, float y, float w, float h, float v, int top, int bottom) {
        v = Mth.clamp(v, 0, 1);
        if (v > 0.005f) round(g, x, y, Math.max(h, w * v), h, h / 2, top, bottom);
    }

    // ------------------------------------------------------------------ centre : invite, lecture, sport

    private static void activity(GuiGraphics g, Minecraft mc, LocalPlayer p, float w, float h, long now) {
        ClientSkills.Gym gym = ClientSkills.GYM.get(p.getUUID());
        if (gym != null) {
            gym(g, mc, gym, w, now);
            return;
        }
        if (p.isUsingItem() && p.getUseItem().getItem() instanceof KnowledgeBookItem book) {
            float done = 1 - p.getUseItemRemainingTicks() / (float) KnowledgeBookItem.READ_TICKS;
            panel(g, w, (int) (done * 100) + "%", "lu", book.subject, "Lecture", done, Skill.INTELLIGENCE.color);
            hints(g, w, new Object[]{mc.options.keyUse, "Continuer à lire"});
            return;
        }
        var blesse = com.minephone.sante.client.ClientSante.proche();
        if (mc.screen == null && blesse != null) {
            invite(g, com.minephone.sante.client.ClientSante.SECOURIR, com.minephone.sante.client.ClientSante.porte(p) ? "Poser ou installer le blessé" : "Secourir", w, h);
            return;
        }
        if (mc.screen == null && mc.level != null && mc.hitResult instanceof BlockHitResult hit
                && mc.level.getBlockState(hit.getBlockPos()).getBlock() instanceof GymBlock b) {
            invite(g, mc.options.keyUse, b.getName().getString(), w, h);
        }
    }

    /** Touche et action, sous le viseur. */
    private static void invite(GuiGraphics g, KeyMapping k, String name, float w, float h) {
        float tw = width(name, 0.85f), bw = tw + 26, x = (w - bw) / 2, y = h / 2 + 14;
        plate(g, x, y, bw, 15, 7.5f, 0.85f);
        key(g, k, x + 10, y + 7.5f, 1);
        text(g, name, x + 19, y + 4, 0.85f, WHITE, 0);
    }

    private static void gym(GuiGraphics g, Minecraft mc, ClientSkills.Gym gym, float w, long now) {
        var o = mc.options;
        boolean setup = gym.type.equals("bench") && now - gym.since < GymInput.BENCH_SETUP;
        switch (gym.type) {
            case "treadmill" -> {
                panel(g, w, String.valueOf(gym.count), "secondes", "Tapis de course", gym.shown < 0.05f ? "À l'arrêt" : gym.shown < 0.7f ? "Marche rapide" : "Course",
                        gym.shown, Skill.ENDURANCE.color);
                hints(g, w, new Object[]{o.keyUp, "Marcher"}, new Object[]{o.keySprint, "Courir"}, new Object[]{o.keyShift, "Descendre"});
            }
            case "bag" -> {
                panel(g, w, String.valueOf(gym.count), "coups", "Sac de frappe", "", 1 - (now - gym.punchAt) / 230f, Skill.FORCE.color);
                hints(g, w, new Object[]{o.keyAttack, "Gauche"}, new Object[]{o.keyUse, "Droite"}, new Object[]{o.keyShift, "Arrêter"});
            }
            case "bench" -> {
                panel(g, w, String.valueOf(GymInput.reps), "reps", "Développé couché", setup ? "Mise en place" : "", gym.shown, Skill.FORCE.color);
                hints(g, w, new Object[]{o.keyAttack, "Pousser"}, new Object[]{o.keyUse, "Relâcher"}, new Object[]{o.keyShift, "Reposer"});
            }
            default -> {
                panel(g, w, String.valueOf(GymInput.reps), "reps", "Tractions", "", gym.shown, Skill.AGILITE.color);
                hints(g, w, new Object[]{o.keyAttack, "Monter"}, new Object[]{o.keyUse, "Relâcher"}, new Object[]{o.keyShift, "Lâcher"});
            }
        }
    }

    private static final int PW = 186, PH = 32;
    private static float base; // bas du panneau, juste au-dessus de la barre d'inventaire

    /** Panneau d'activité : grand compteur à gauche, titre, état et jauge à droite. */
    private static void panel(GuiGraphics g, float w, String big, String unit, String title, String state, float v, int color) {
        float x = w / 2f - PW / 2f, y = base - PH;
        plate(g, x, y, PW, PH, 9, 0.85f);
        float bs = Math.min(1.7f, 34 / Math.max(1, width(big, 1)));
        text(g, big, x + 22, y + 11 - 4.5f * bs, bs, 0xFFFFFFFF, 0.5f);
        text(g, unit, x + 22, y + 21, 0.75f, SOFT, 0.5f);
        round(g, x + 43.5f, y + 6, 1, PH - 12, 0.5f, 0x28FFFFFF);
        text(g, title, x + 51, y + 3.5f, 0.9f, WHITE, 0);
        text(g, state, x + PW - 8, y + 4.1f, 0.8f, mix(color, 0xFFFFFFFF, 0.3f), 1);
        float bw = PW - 59;
        round(g, x + 51, y + 14, bw, 4, 2, TRACK);
        boolean top = v > 0.95f;
        fill(g, x + 51, y + 14, bw, 4, v, top ? 0xFF7DF0A6 : mix(color, 0xFFFFFFFF, 0.25f), top ? 0xFF35D07F : color);
    }

    private static void hints(GuiGraphics g, float w, Object[]... list) {
        float x = w / 2f - PW / 2f + 51, y = base - 7;
        for (Object[] e : list) {
            KeyMapping k = (KeyMapping) e[0];
            float kw = keyWidth(k);
            key(g, k, x + kw / 2, y, 1);
            x += kw + 2.5f;
            text(g, (String) e[1], x, y - 3.2f, 0.75f, SOFT, 0);
            x += width((String) e[1], 0.75f) + 6;
        }
    }

    // ------------------------------------------------------------------ touches

    private static int mouse(KeyMapping k) {
        InputConstants.Key b = KeyBindingHelper.getBoundKeyOf(k);
        if (b.getType() != InputConstants.Type.MOUSE) return -1;
        return b.getValue() == 0 ? MOUSE_L : b.getValue() == 1 ? MOUSE_R : -1;
    }

    private static String keyName(KeyMapping k) {
        return switch (KeyBindingHelper.getBoundKeyOf(k).getName()) {
            case "key.keyboard.left.shift", "key.keyboard.right.shift" -> "Maj";
            case "key.keyboard.left.control", "key.keyboard.right.control" -> "Ctrl";
            case "key.keyboard.left.alt", "key.keyboard.right.alt" -> "Alt";
            default -> k.getTranslatedKeyMessage().getString().toUpperCase();
        };
    }

    private static float keyWidth(KeyMapping k) {
        return mouse(k) >= 0 ? 8 : Math.max(9, width(keyName(k), 0.7f) + 5);
    }

    /** Touche réelle du joueur : souris dessinée ou capuchon de clavier. */
    private static void key(GuiGraphics g, KeyMapping k, float cx, float cy, float a) {
        int m = mouse(k);
        if (m >= 0) {
            icon(g, m, cx, cy, 10, alpha(0xFFFFFFFF, a));
            return;
        }
        float kw = keyWidth(k);
        round(g, cx - kw / 2, cy - 4.5f, kw, 9, 2.2f, alpha(0xFF8D96A6, a));
        round(g, cx - kw / 2, cy - 4.5f, kw, 8, 2.2f, alpha(0xFFF2F4F8, a));
        text(g, keyName(k), cx, cy - 3.3f, 0.7f, alpha(0xFF161A22, Math.min(1, a + 0.3f)), 0.5f);
    }
}

package com.minephone.quetes.client;

import com.minephone.client.Gps;
import com.minephone.network.Net;
import com.minephone.quetes.Mission;
import com.minephone.quetes.ServerQuetes;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import fr.lapapeterie.qualityoflife.client.menu.Rendu;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Quêtes des premiers pas chez le joueur : carte à droite de l'écran, touche, et trajet du GPS. */
public final class ClientQuetes {
    private ClientQuetes() {}

    /** Apostrophe, « ù » sur un clavier français : libre dans Minecraft et nos mods. Pas C, déjà prise par la barre d'objets du créatif. */
    public static final KeyMapping TOUCHE = new KeyMapping("key.multimedia.quete", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_APOSTROPHE, "key.categories.minephone");
    /** Temps d'affichage de la liste une fois tout fini. */
    private static final long RESTE = 7000;
    private static final float L = 300;

    /** Toutes les missions, même éteintes : l'ordinateur des admins les montre. */
    public static final List<Mission> MISSIONS = new ArrayList<>();
    private static final Set<String> FAITES = new HashSet<>();
    private static boolean commence, casse;
    private static String odim = "";
    private static double ox, oz;
    private static long finie;
    /** Destination du trajet lancé par une mission : on n'arrête jamais celui que le joueur a choisi lui-même. */
    private static int[] trajet;

    public static void envoie(String action, String id) {
        CompoundTag t = new CompoundTag();
        t.putString("a", action);
        t.putString("id", id);
        Net.toServer(t);
    }

    /** Fin de la cinématique, vue en entier ou passée. */
    public static void finCinematique() {
        if (Minecraft.getInstance().getConnection() != null) envoie("quete_debut", "");
    }

    public static void receive(CompoundTag t) {
        MISSIONS.clear();
        for (Tag x : t.getList("missions", Tag.TAG_COMPOUND)) MISSIONS.add(ServerQuetes.lis(((CompoundTag) x).getString("id"), (CompoundTag) x));
        commence = t.contains("joueur");
        CompoundTag j = t.getCompound("joueur");
        int avant = FAITES.size();
        FAITES.clear();
        for (Tag x : j.getList("faites", Tag.TAG_STRING)) FAITES.add(x.getAsString());
        odim = j.getString("dim");
        ox = j.getDouble("x");
        oz = j.getDouble("z");
        if (!t.getBoolean("neuve")) return;
        if (FAITES.size() > avant) {
            finie = System.currentTimeMillis();
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.3f, .5f));
        }
        if (enTrajet()) Gps.stop();
        Mission m = courante();
        if (m != null && m.gps() && m.lieu() && !Gps.active) part(m);
    }

    private static Mission courante() {
        return commence ? Mission.courante(MISSIONS, FAITES) : null;
    }

    private static boolean enTrajet() {
        return Gps.active && trajet != null && Gps.destX == trajet[0] && Gps.destZ == trajet[1];
    }

    private static boolean ici(String dim) {
        return Minecraft.getInstance().level.dimension().location().toString().equals(dim);
    }

    private static void part(Mission m) {
        if (!ici(m.dim())) {
            dit("Ce lieu est dans une autre dimension.");
            return;
        }
        trajet = new int[]{m.x(), m.z()};
        Gps.start(m.x(), m.y(), m.z(), m.titre());
    }

    private static void dit(String s) {
        Minecraft.getInstance().player.displayClientMessage(Component.literal(s), true);
    }

    public static void tick(Minecraft mc) {
        while (TOUCHE.consumeClick()) {
            Mission m = courante();
            if (m == null || mc.level == null) continue;
            if (m.regle() == Mission.JOUEUR) envoie("quete_valide", m.id());
            else if (enTrajet()) Gps.stop();
            else if (m.lieu()) part(m);
            else dit(m.perdue() ? "Ce lieu n'est pas encore placé : les administrateurs sont prévenus." : "Cette mission n'a pas de trajet.");
        }
    }

    public static void reset() {
        MISSIONS.clear();
        FAITES.clear();
        commence = false;
        finie = 0;
        trajet = null;
    }

    // ------------------------------------------------------------------ dessin

    private static boolean visible() {
        Minecraft mc = Minecraft.getInstance();
        return !casse && commence && mc.player != null && !mc.options.hideGui && !mc.options.renderDebug && !com.minephone.client.CameraMode.active
                && (mc.screen == null || mc.screen instanceof ChatScreen) && (courante() != null || System.currentTimeMillis() - finie < RESTE);
    }

    /** Hauteur prise à droite de l'écran, marge comprise : la liste de courses se met dessous. */
    public static float place(Toile t) {
        if (!visible()) return 0;
        Mission m = courante();
        long n = MISSIONS.stream().filter(Mission::active).count();
        return 46 + n * 30 + (m == null ? 0 : 12 + lignes(t, m).size() * 20 + (pied(m).isEmpty() ? 0 : 26)) + 8 + 12;
    }

    private static List<String> lignes(Toile t, Mission m) {
        String s = m.perdue() ? (m.texte() + "\nLieu pas encore placé, les administrateurs sont prévenus.").trim() : m.texte();
        List<String> l = new ArrayList<>();
        for (String x : s.split("\n")) if (!x.isBlank()) l.addAll(t.lignes(x, 15, 400, L - 66));
        if (enTrajet()) l.addAll(t.lignes(etape(), 15, 600, L - 66));
        return l;
    }

    /** Prochaine consigne du GPS, puis ce qu'il reste de route. */
    private static String etape() {
        int[] v = Gps.nextTurn();
        String reste = Gps.distanceText(Gps.remaining()) + ", " + Gps.durationText(Gps.remaining());
        return v == null ? "Trajet : " + reste : Gps.instruction(v, Gps.distTo(v[0])) + ". Reste " + reste;
    }

    /** Ce que fait la touche, s'il y a quelque chose à faire. */
    private static String pied(Mission m) {
        return m.regle() == Mission.JOUEUR ? "C'est fait" : !m.lieu() ? "" : enTrajet() ? "Arrêter le trajet" : "Lancer le trajet";
    }

    private static String reste(Mission m) {
        var p = Minecraft.getInstance().player;
        if (m.regle() == Mission.DISTANCE && ici(odim)) return Math.min(m.nombre(), (int) Math.hypot(p.getX() - ox, p.getZ() - oz)) + " / " + m.nombre() + " m";
        return m.lieu() && ici(m.dim()) ? Gps.distanceText((int) Math.hypot(p.getX() - m.x(), p.getZ() - m.z())) : "";
    }

    public static void render(GuiGraphics g) {
        if (!visible()) return;
        try {
            Toile t = Rendu.toile();
            var f = Minecraft.getInstance().getWindow();
            t.debut(f.getWidth(), f.getHeight());
            dessine(t, t.w - L - 16, t.h * .2f);
            Rendu.envoie(g, t);
        } catch (java.io.IOException | RuntimeException | LinkageError e) {
            casse = true;
            LogUtils.getLogger().error("Quêtes", e);
        }
    }

    private static void dessine(Toile t, float x, float y) {
        Mission en = courante();
        List<Mission> l = MISSIONS.stream().filter(Mission::active).toList();
        t.rond(x, y, L, place(t) - 12, 16, 0xC812161F);
        t.texte(en == null ? "Bravo, tout est fait !" : "Tes premiers pas", x + 16, y + 24, 18, 600, Ui.OR);
        t.droite(l.stream().filter(m -> FAITES.contains(m.id())).count() + " / " + l.size(), x + L - 16, y + 24, 15, 600, Ui.GRIS);
        float cy = y + 46;
        for (int i = 0; i < l.size(); i++) {
            Mission m = l.get(i);
            boolean fait = FAITES.contains(m.id());
            if (m != en) {
                if (fait) t.icone("coche", x + 28, cy + 14, 20, 2.6f, Ui.VERT);
                else t.centre(String.valueOf(i + 1), x + 28, cy + 14, 15, 600, Ui.GRIS);
                t.texte(t.coupe(m.titre(), 15.5f, 400, L - 66), x + 50, cy + 14, 15.5f, 400, Ui.GRIS);
                cy += 30;
                continue;
            }
            List<String> texte = lignes(t, m);
            String pied = pied(m), reste = reste(m);
            float h = 42 + texte.size() * 20 + (pied.isEmpty() ? 0 : 26);
            t.rond(x + 6, cy, L - 12, h - 4, 10, 0x1AFFFFFF);
            t.disque(x + 28, cy + 18, 12, Ui.OR);
            t.centre(String.valueOf(i + 1), x + 28, cy + 18, 15, 600, 0xFF1C2230);
            t.texte(t.coupe(m.titre(), 17, 600, L - 76 - t.largeur(reste, 14, 600)), x + 50, cy + 18, 17, 600, Ui.BLANC);
            t.droite(reste, x + L - 16, cy + 18, 14, 600, Ui.OR);
            float ly = cy + 43;
            for (String s : texte) {
                t.texte(s, x + 50, ly, 15, 400, 0xFFD5DAE3);
                ly += 20;
            }
            if (!pied.isEmpty()) {
                String touche = TOUCHE.getTranslatedKeyMessage().getString().toUpperCase();
                float w = Math.max(22, t.largeur(touche, 13, 600) + 12);
                t.rond(x + 50, ly - 7, w, 20, 5, 0xFFF2F4F8);
                t.centre(touche, x + 50 + w / 2, ly + 3, 13, 600, 0xFF1C2230);
                t.texte(pied, x + 58 + w, ly + 3, 14, 600, Ui.OR);
            }
            cy += h;
        }
    }
}

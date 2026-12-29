package fr.lapapeterie.vehicules.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import fr.lapapeterie.vehicules.mts.Garage;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import fr.lapapeterie.vehicules.mts.SpeedControl;
import minecrafttransportsimulator.entities.instances.APart;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.entities.instances.PartEngine;
import minecrafttransportsimulator.entities.instances.PartSeat;
import minecrafttransportsimulator.jsondefs.JSONPart.EngineType;
import minecrafttransportsimulator.mcinterface.InterfaceManager;
import minecrafttransportsimulator.systems.CameraSystem;
import minecrafttransportsimulator.systems.CameraSystem.CameraMode;
import minecrafttransportsimulator.systems.ConfigSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

import java.awt.image.BufferedImage;

/**
 * Compteur des voitures, à la place de l'affichage d'Immersive Vehicles (caché par {@code CompteurMtsMixin}).
 * Tout vient du véhicule du client, que MTS tient à jour ; seul l'état du régulateur est envoyé par le serveur ({@link SpeedHud}).
 */
public final class Compteur {
    /** Une image dessinée par {@link CompteurArt}, gardée sur la carte graphique. */
    private static final class Image {
        final ResourceLocation id;
        DynamicTexture tex;
        int l, h;

        Image(String nom) {
            id = new ResourceLocation("lapapeterie_vehicules", "dynamic/compteur_" + nom);
        }

        /** @param bord couleur des pixels transparents : elle évite un liseré sombre sur une image tournée */
        void pose(BufferedImage b, int bord) {
            if (tex == null || l != b.getWidth() || h != b.getHeight()) {
                l = b.getWidth();
                h = b.getHeight();
                tex = new DynamicTexture(l, h, false);
                tex.setFilter(true, false);
                Minecraft.getInstance().getTextureManager().register(id, tex);
            }
            NativeImage n = tex.getPixels();
            int[] p = b.getRGB(0, 0, l, h, null, 0, l);
            for (int i = 0; i < p.length; i++) {
                int c = p[i] >>> 24 == 0 ? bord : p[i];
                n.setPixelRGBA(i % l, i / l, c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255);
            }
            tex.upload();
        }

        void dessine(GuiGraphics g, int x, int y) {
            g.blit(id, x, y, 0, 0, l, h, l, h);
        }
    }

    private static final int NORMAL = 240, SPORT = 400;
    private static final Image CADRANS = new Image("cadrans"), AIGUILLE = new Image("aiguille"), NUMERIQUE = new Image("numerique");

    private static EntityVehicleF_Physics voiture;
    private static boolean estVoiture;
    private static CompteurArt.Etat etat, dessine;
    private static int toursMax, rouge, kmhMax = NORMAL;
    private static String gravure = "";
    private static float pixels;
    /** Valeurs visées, puis valeurs montrées par les aiguilles. */
    private static float tours, kmh, aTours, aKmh;
    private static long derniere;
    private static boolean reserve, surchauffe;
    private static int bips;

    private Compteur() {}

    /** Ce siège est celui du conducteur d'une voiture : notre compteur remplace celui de MTS. */
    public static boolean remplace(EntityVehicleF_Physics v, PartSeat s) {
        return s != null && s.placementDefinition != null && s.placementDefinition.isController && Garage.voiture(v.definition);
    }

    /** Vrai pendant que le compteur est à l'écran. */
    public static boolean visible() {
        Minecraft mc = Minecraft.getInstance();
        if (etat == null || mc.options.hideGui || CameraSystem.customCameraOverlay != null) return false;
        var r = ConfigSystem.client.renderingSettings;
        return InterfaceManager.clientInterface.getCameraMode() == CameraMode.FIRST_PERSON ? r.renderHUD_1P.value : r.renderHUD_3P.value;
    }

    /** Fin de tick client, après {@link CarPlayVue#tick}. */
    public static void tick() {
        EntityVehicleF_Physics v = CarPlayVue.voiture();
        if (v != voiture) {
            voiture = v;
            estVoiture = v != null && Garage.voiture(v.definition);
            kmhMax = NORMAL;
            tours = kmh = aTours = aKmh = 0;
            reserve = surchauffe = false;
            bips = 0;
        }
        if (v == null || !estVoiture || !(CarPlayVue.siege() instanceof PartSeat s) || !remplace(v, s)) {
            etat = null;
            return;
        }
        PartEngine m = moteur(v);
        boolean marche = m != null && m.running, electrique = m != null && m.definition.engine.type == EngineType.ELECTRIC;
        int max = m == null || m.definition.engine.maxRPM <= 0 ? 7000 : m.definition.engine.maxRPM;
        int sur = m == null ? 0 : m.definition.engine.maxSafeRPM;
        toursMax = Math.max(2000, (max + 999) / 1000 * 1000);
        rouge = sur > 0 && sur < toursMax ? sur : max * 9 / 10;
        tours = m == null ? 0 : (float) Math.abs(m.rpm);
        kmh = (float) MtsBridge.speedKmh(v);
        if (kmh > NORMAL) kmhMax = SPORT;

        double place = MtsBridge.fuelCapacity(v);
        float plein = place <= 0 ? -1 : (float) (MtsBridge.fuelLevel(v) / place);
        int temp = m == null ? 0 : (int) Math.round(m.temp);
        // un petit écart entre l'allumage et l'extinction, pour qu'un témoin ne clignote pas au seuil
        boolean r = plein >= 0 && plein < CompteurArt.RESERVE + (reserve ? .02f : 0);
        boolean c = m != null && m.temp > PartEngine.OVERHEAT_TEMP_1 - (surchauffe ? 3 : 0);
        if (c && !surchauffe) bips = 18;
        else if (r && !reserve && bips == 0) bips = 1;
        reserve = r;
        surchauffe = c;
        if (bips > 0 && (bips-- - 1) % 6 == 0)
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), surchauffe ? 1.6f : 1, .5f));

        // les clignotants battent comme sur une vraie voiture ; l'alerte de surchauffe aussi
        boolean allume = System.currentTimeMillis() / 380 % 2 == 0;
        etat = new CompteurArt.Etat(Math.round(kmh), rapport(v, m), plein < 0 ? -1 : Math.round(plein * 100) / 100f, electrique, temp,
                mode(), SpeedHud.consigne(), marche,
                v.leftTurnLightVar.isActive && allume, v.rightTurnLightVar.isActive && allume, v.parkingBrakeVar.isActive,
                v.headLightVar.isActive || v.runningLightVar.isActive, reserve, surchauffe);
    }

    private static int mode() {
        return switch (SpeedHud.mode()) {
            case SpeedControl.CRUISE -> CompteurArt.REGULATEUR;
            case SpeedControl.LIMIT -> CompteurArt.LIMITEUR;
            default -> CompteurArt.ARRET;
        };
    }

    /** Le moteur qui tourne, sinon le premier. */
    private static PartEngine moteur(EntityVehicleF_Physics v) {
        PartEngine m = null;
        for (APart p : v.allParts) if (p instanceof PartEngine e && e.definition.engine != null && (m == null || !m.running && e.running)) m = e;
        return m;
    }

    private static String rapport(EntityVehicleF_Physics v, PartEngine m) {
        if (m == null) return "";
        int n = (int) m.currentGearVar.currentValue;
        if (n == 0) return "N";
        if (n < 0) return "R";
        boolean auto = m.isAutomaticVar.isActive || v.isSimpleThrottleVar.isActive;
        return !auto ? String.valueOf(n) : m.definition.engine.type == EngineType.ELECTRIC ? "D" : "D" + n;
    }

    /** Compteur en bas au milieu, dessiné au pixel près quelle que soit l'échelle de l'interface. */
    public static void render(GuiGraphics g, int width, int height) {
        CompteurArt.Etat e = etat;
        if (e == null || !visible()) return;
        float s = (float) Minecraft.getInstance().getWindow().getGuiScale();
        float px = s * Math.min(1, width * .6f / CompteurArt.L);
        String voulu = toursMax + "/" + rouge + "/" + kmhMax;
        if (px != pixels || !voulu.equals(gravure)) {
            if (px != pixels) {
                AIGUILLE.pose(CompteurArt.aiguille(px), CompteurArt.AIGUILLE);
                dessine = null;
            }
            CADRANS.pose(CompteurArt.cadrans(px, toursMax, rouge, kmhMax), 0);
            pixels = px;
            gravure = voulu;
        }
        if (!e.equals(dessine)) {
            NUMERIQUE.pose(CompteurArt.numerique(px, e), 0);
            dessine = e;
        }
        long t = System.nanoTime();
        float suit = 1 - (float) Math.exp(-Math.min(.25f, (t - derniere) / 1e9f) * 14);
        derniere = t;
        aTours += (tours - aTours) * suit;
        aKmh += (kmh - aKmh) * suit;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        var p = g.pose();
        p.pushPose();
        p.scale(1 / s, 1 / s, 1);
        p.translate(Math.round((width * s - CADRANS.l) / 2), Math.round((height - 1) * s) - CADRANS.h, 0);
        CADRANS.dessine(g, 0, 0);
        NUMERIQUE.dessine(g, Math.round(CompteurArt.NX * px), Math.round(CompteurArt.NY * px));
        aiguille(g, CompteurArt.TOURS_X * px, px, aTours / toursMax);
        aiguille(g, CompteurArt.VITESSE_X * px, px, aKmh / kmhMax);
        p.popPose();
        RenderSystem.disableBlend();
    }

    private static void aiguille(GuiGraphics g, float x, float px, float part) {
        var p = g.pose();
        p.pushPose();
        p.translate(x, CompteurArt.CY * px, 0);
        p.mulPose(Axis.ZP.rotationDegrees(CompteurArt.angle(part)));
        p.translate(-CompteurArt.AXE * px, -CompteurArt.AH / 2f * px, 0);
        AIGUILLE.dessine(g, 0, 0);
        p.popPose();
    }
}

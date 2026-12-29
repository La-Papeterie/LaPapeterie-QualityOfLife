package fr.lapapeterie.vehicules.client;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import fr.lapapeterie.vehicules.LaPapeterieVehicules;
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
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
    private static final Image FOND = new Image("fond"), ALLUME = new Image("allume"), AIGUILLE = new Image("aiguille"), NUMERIQUE = new Image("numerique"), BORD = new Image("bord");

    private static EntityVehicleF_Physics voiture;
    private static boolean estVoiture;
    private static CompteurArt.Etat etat, dessine;
    private static CompteurArt.Modele modele = CompteurArt.DEFAUT;
    /** Véhicule (pack:nom) → compteur ; ceux qui manquent ont le compteur par défaut. */
    private static Map<String, String> choix;
    private static int toursMax, rouge, kmhMax = NORMAL;
    private static Object gravure;
    private static List<Object> bord = List.of();
    /** Valeurs visées, puis valeurs montrées par les aiguilles. */
    private static float tours, kmh, aTours, aKmh, aPlein, aTemp;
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

    /** De combien remonter le message d'action pour qu'il ne touche ni le compteur ni l'ordinateur de bord. */
    public static float hausse() {
        return !visible() ? 0 : BordClient.montre() && !BordClient.lignes().isEmpty() ? 40 : 24;
    }

    /** Fin de tick client, après {@link CarPlayVue#tick}. */
    public static void tick() {
        EntityVehicleF_Physics v = CarPlayVue.voiture();
        if (v != voiture) {
            voiture = v;
            estVoiture = v != null && Garage.voiture(v.definition);
            modele = estVoiture ? modele(v) : CompteurArt.DEFAUT;
            kmhMax = NORMAL;
            tours = kmh = aTours = aKmh = aPlein = aTemp = 0;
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

    private static CompteurArt.Modele modele(EntityVehicleF_Physics v) {
        if (choix == null) {
            choix = new HashMap<>();
            try (var in = new InputStreamReader(Compteur.class.getResourceAsStream("/assets/lapapeterie_vehicules/compteurs.json"), StandardCharsets.UTF_8)) {
                for (var e : JsonParser.parseReader(in).getAsJsonObject().entrySet()) for (var n : e.getValue().getAsJsonArray()) choix.put(n.getAsString(), e.getKey());
            } catch (Exception e) {
                LaPapeterieVehicules.LOGGER.warn("Compteurs par marque illisibles : compteur par défaut partout", e);
            }
        }
        return CompteurStyles.TOUS.getOrDefault(choix.getOrDefault(v.definition.packID + ":" + v.definition.systemName, "defaut"), CompteurArt.DEFAUT);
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
        CompteurArt.Modele m = modele;
        CompteurArt.Grad d = new CompteurArt.Grad(toursMax, rouge, kmhMax);
        Object voulu = List.of(m, d, px);
        if (!voulu.equals(gravure)) {
            FOND.pose(CompteurArt.image(px, q -> m.fond(q, d)), 0);
            ALLUME.pose(CompteurArt.image(px, q -> m.allume(q, d)), 0);
            AIGUILLE.pose(CompteurArt.aiguille(px, m), m.couleur);
            dessine = null;
            gravure = voulu;
        }
        if (!e.equals(dessine)) {
            NUMERIQUE.pose(CompteurArt.image(px, q -> m.numerique(q, e)), 0);
            dessine = e;
        }
        long t = System.nanoTime();
        float suit = 1 - (float) Math.exp(-Math.min(.25f, (t - derniere) / 1e9f) * 14);
        derniere = t;
        aTours += (tours - aTours) * suit;
        aKmh += (kmh - aKmh) * suit;
        aPlein += (Math.max(0, e.carburant()) - aPlein) * suit;
        aTemp += (e.temp() - aTemp) * suit;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        var p = g.pose();
        p.pushPose();
        p.scale(1 / s, 1 / s, 1);
        p.translate(Math.round((width * s - FOND.l) / 2), Math.round((height - 1) * s) - FOND.h, 0);
        List<List<String>> lignes = BordClient.montre() ? BordClient.lignes() : List.of();
        if (!lignes.isEmpty()) {
            List<Object> b = List.of(lignes, px);
            if (!b.equals(bord)) BORD.pose(CompteurArt.bandeau(px, lignes), 0);
            bord = b;
            BORD.dessine(g, 0, -BORD.h - Math.round(1.5f * px));
        }
        FOND.dessine(g, 0, 0);
        for (CompteurArt.Jauge j : m.jauges) if (j.genre() != CompteurArt.Genre.AIGUILLE) decouvre(g, j, px);
        NUMERIQUE.dessine(g, 0, 0);
        for (CompteurArt.Jauge j : m.jauges) if (j.genre() == CompteurArt.Genre.AIGUILLE) aiguille(g, j, px);
        p.popPose();
        RenderSystem.disableBlend();
    }

    private static float part(CompteurArt.Valeur v) {
        return Math.max(0, Math.min(1, switch (v) {
            case TOURS -> aTours / toursMax;
            case VITESSE -> aKmh / kmhMax;
            case CARBURANT -> aPlein;
            case TEMP -> CompteurArt.chaleur(aTemp);
        }));
    }

    /** Montre la partie de la couche allumée que cette jauge a atteinte. */
    private static void decouvre(GuiGraphics g, CompteurArt.Jauge j, float px) {
        int x = Math.round(j.x() * px), y = Math.round(j.y() * px), l = Math.round(j.l() * px), h = Math.round(j.h() * px);
        if (j.genre() == CompteurArt.Genre.DROITE) l = Math.round(l * part(j.valeur()));
        else {
            int vu = Math.round(h * part(j.valeur()));
            y += h - vu;
            h = vu;
        }
        if (l > 0 && h > 0) g.blit(ALLUME.id, x, y, x, y, l, h, ALLUME.l, ALLUME.h);
    }

    private static void aiguille(GuiGraphics g, CompteurArt.Jauge j, float px) {
        var p = g.pose();
        p.pushPose();
        p.translate(j.x() * px, j.y() * px, 0);
        p.mulPose(Axis.ZP.rotationDegrees(CompteurArt.angle(part(j.valeur()))));
        p.scale(j.l(), j.l(), 1);
        p.translate(-CompteurArt.AXE * px, -CompteurArt.AH / 2f * px, 0);
        AIGUILLE.dessine(g, 0, 0);
        p.popPose();
    }
}

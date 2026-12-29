package fr.lapapeterie.vehicules.client;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.lapapeterie.vehicules.mts.Garage;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.entities.instances.PartSeat;
import minecrafttransportsimulator.mcinterface.InterfaceManager;
import minecrafttransportsimulator.systems.CameraSystem;
import minecrafttransportsimulator.systems.CameraSystem.CameraMode;
import minecrafttransportsimulator.systems.ConfigSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

import java.util.List;

/**
 * Compteur des voitures à l'écran du conducteur, à la place de l'affichage d'Immersive Vehicles (caché par {@code CompteurMtsMixin}).
 * Tout vient du véhicule du client, que MTS tient à jour ; seul l'état du régulateur est envoyé par le serveur ({@link SpeedHud}).
 */
public final class Compteur {
    private static final Cadran CADRAN = new Cadran();
    private static final Cadran.Image BORD = new Cadran.Image();
    private static List<Object> bord = List.of();
    private static EntityVehicleF_Physics voiture;
    private static int bips;

    private Compteur() {}

    /** Ce siège est celui du conducteur d'une voiture : notre compteur remplace celui de MTS. */
    public static boolean remplace(EntityVehicleF_Physics v, PartSeat s) {
        return s != null && s.placementDefinition != null && s.placementDefinition.isController && Garage.voiture(v.definition);
    }

    /** Vrai pendant que le compteur est à l'écran. */
    public static boolean visible() {
        Minecraft mc = Minecraft.getInstance();
        if (CADRAN.etat == null || mc.options.hideGui || CameraSystem.customCameraOverlay != null) return false;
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
            bips = 0;
        }
        if (v == null || !(CarPlayVue.siege() instanceof PartSeat s) || !remplace(v, s)) {
            CADRAN.etat = null;
            return;
        }
        boolean reserve = CADRAN.reserve, surchauffe = CADRAN.surchauffe;
        CADRAN.lit(v, true);
        if (CADRAN.surchauffe && !surchauffe) bips = 18;
        else if (CADRAN.reserve && !reserve && bips == 0) bips = 1;
        if (bips > 0 && (bips-- - 1) % 6 == 0)
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), CADRAN.surchauffe ? 1.6f : 1, .5f));
    }

    /** Compteur en bas au milieu, dessiné au pixel près quelle que soit l'échelle de l'interface. */
    public static void render(GuiGraphics g, int width, int height) {
        if (!visible()) return;
        float s = (float) Minecraft.getInstance().getWindow().getGuiScale();
        float px = s * Math.min(1, width * .6f / CompteurArt.L);
        CADRAN.prepare(px);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        var p = g.pose();
        p.pushPose();
        p.scale(1 / s, 1 / s, 1);
        p.translate(Math.round((width * s - CADRAN.l()) / 2), Math.round((height - 1) * s) - CADRAN.h(), 0);
        List<List<String>> lignes = BordClient.montre() ? BordClient.lignes() : List.of();
        if (!lignes.isEmpty()) {
            List<Object> b = List.of(lignes, px);
            if (!b.equals(bord)) BORD.pose(CompteurArt.bandeau(px, lignes), 0);
            bord = b;
            BORD.dessine(g, 0, -BORD.h - Math.round(1.5f * px));
        }
        CADRAN.dessine(g, px);
        p.popPose();
        RenderSystem.disableBlend();
    }
}

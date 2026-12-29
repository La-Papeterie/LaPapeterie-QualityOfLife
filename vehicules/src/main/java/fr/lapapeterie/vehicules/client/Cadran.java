package fr.lapapeterie.vehicules.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.math.Axis;
import fr.lapapeterie.vehicules.mts.CompteurChoix;
import fr.lapapeterie.vehicules.mts.MtsBridge;
import fr.lapapeterie.vehicules.mts.SpeedControl;
import minecrafttransportsimulator.entities.instances.APart;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.entities.instances.PartEngine;
import minecrafttransportsimulator.jsondefs.JSONPart.EngineType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Un compteur qui suit une voiture : à l'écran du conducteur ({@link Compteur}), sur un tableau de bord ({@link Tableau}) ou en aperçu ({@link CompteurScreen}). */
final class Cadran {
    /** Une image dessinée par {@link CompteurArt}, gardée sur la carte graphique. */
    static final class Image {
        private static int numero;
        final ResourceLocation id = new ResourceLocation("lapapeterie_vehicules", "dynamic/compteur_" + numero++);
        DynamicTexture tex;
        int l, h;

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
            for (int y = 0, i = 0; y < h; y++) for (int x = 0; x < l; x++, i++) {
                int c = p[i] >>> 24 == 0 ? bord : p[i];
                n.setPixelRGBA(x, y, c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255);
            }
            tex.upload();
        }

        void dessine(GuiGraphics g, int x, int y) {
            g.blit(id, x, y, 0, 0, l, h, l, h);
        }

        void ferme() {
            if (tex != null) Minecraft.getInstance().getTextureManager().release(id);
            tex = null;
        }
    }

    private static final int NORMAL = 240, SPORT = 400;
    /** Les images fixes d'un compteur prennent plusieurs millisecondes : celles des tableaux de bord se dessinent ici, pas sur le fil d'affichage. */
    private static final ExecutorService FIL = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "La Papeterie - compteurs");
        t.setDaemon(true);
        return t;
    });

    private record Gravure(Object voulu, BufferedImage fond, BufferedImage allume, BufferedImage aiguille) {
        static Gravure de(Object voulu, float px, CompteurArt.Modele m, CompteurArt.Grad d) {
            return new Gravure(voulu, CompteurArt.image(px, q -> m.fond(q, d)), CompteurArt.image(px, q -> m.allume(q, d)), CompteurArt.aiguille(px, m));
        }
    }

    private final Image fond = new Image(), allume = new Image(), aiguille = new Image(), numerique = new Image();
    private EntityVehicleF_Physics voiture;
    private CompteurArt.Etat dessine;
    private CompteurArt.Modele modele = CompteurArt.DEFAUT;
    private CompteurArt.Grad grad;
    private Object gravure, demande;
    private CompletableFuture<Gravure> attente;
    private int toursMax = 7000, rouge = 6000, kmhMax = NORMAL;
    /** Valeurs visées, puis valeurs montrées par les aiguilles. */
    private float tours, kmh, aTours, aKmh, aPlein, aTemp;
    private long derniere;

    CompteurArt.Etat etat;
    boolean reserve, surchauffe;

    /** Relit la voiture, une fois par tick. @param conduit ce joueur la conduit : lui seul connaît l'état du régulateur */
    void lit(EntityVehicleF_Physics v, boolean conduit) {
        if (v != voiture) {
            voiture = v;
            kmhMax = NORMAL;
            tours = kmh = aTours = aKmh = aPlein = aTemp = 0;
            reserve = surchauffe = false;
        }
        modele = modele(CompteurChoix.style(v));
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
        reserve = plein >= 0 && plein < CompteurArt.RESERVE + (reserve ? .02f : 0);
        surchauffe = m != null && m.temp > PartEngine.OVERHEAT_TEMP_1 - (surchauffe ? 3 : 0);

        // les clignotants battent comme sur une vraie voiture ; l'alerte de surchauffe aussi
        boolean bat = System.currentTimeMillis() / 380 % 2 == 0;
        etat = new CompteurArt.Etat(Math.round(kmh), rapport(v, m), plein < 0 ? -1 : Math.round(plein * 100) / 100f, electrique, temp,
                conduit ? mode() : CompteurArt.ARRET, conduit ? SpeedHud.consigne() : 0, marche,
                v.leftTurnLightVar.isActive && bat, v.rightTurnLightVar.isActive && bat, v.parkingBrakeVar.isActive,
                v.headLightVar.isActive || v.runningLightVar.isActive, reserve, surchauffe);
    }

    /** Aperçu d'un style, sans voiture. */
    void exemple(String style) {
        modele = modele(style);
        toursMax = 7000;
        rouge = 6000;
        tours = aTours = 3200;
        kmh = aKmh = 90;
        aPlein = .7f;
        aTemp = 90;
        etat = new CompteurArt.Etat(90, "D4", .7f, style.equals("tesla"), 90, CompteurArt.ARRET, 0, true, false, false, false, true, false, false);
    }

    private static CompteurArt.Modele modele(String style) {
        return CompteurStyles.TOUS.getOrDefault(style, CompteurArt.DEFAUT);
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

    /** Des images sont à refaire avant de dessiner. */
    boolean perime(float px) {
        return !voulu(px).equals(gravure) || !etat.equals(dessine);
    }

    /** Les aiguilles sont arrivées : redessiner donnerait la même image. */
    boolean immobile() {
        boolean i = Math.abs(tours - aTours) < toursMax * .0005f && Math.abs(kmh - aKmh) < .1f
                && Math.abs(Math.max(0, etat.carburant()) - aPlein) < .001f && Math.abs(etat.temp() - aTemp) < .1f;
        if (i) derniere = System.nanoTime(); // sinon elles sauteraient au prochain mouvement
        return i;
    }

    private Object voulu(float px) {
        if (grad == null || grad.toursMax() != toursMax || grad.rouge() != rouge || grad.kmhMax() != kmhMax) grad = new CompteurArt.Grad(toursMax, rouge, kmhMax);
        return List.of(modele, grad, px);
    }

    /** Demande les images fixes sans attendre ; vrai quand {@link #prepare} n'aura plus à les dessiner. */
    boolean grave(float px) {
        Object voulu = voulu(px);
        if (voulu.equals(gravure)) return true;
        if (!voulu.equals(demande)) {
            CompteurArt.Modele m = modele;
            CompteurArt.Grad d = grad;
            demande = voulu;
            attente = CompletableFuture.supplyAsync(() -> Gravure.de(voulu, px, m, d), FIL);
        }
        return attente.isDone();
    }

    /** Refait les images qui ont changé. @param px pixels réels par unité du dessin */
    void prepare(float px) {
        CompteurArt.Modele m = modele;
        CompteurArt.Etat e = etat;
        Object voulu = voulu(px);
        if (!voulu.equals(gravure)) {
            boolean faite = voulu.equals(demande) && attente.isDone() && !attente.isCompletedExceptionally();
            Gravure n = faite ? attente.join() : Gravure.de(voulu, px, m, grad);
            demande = null;
            attente = null;
            fond.pose(n.fond, 0);
            allume.pose(n.allume, 0);
            aiguille.pose(n.aiguille, m.couleur);
            dessine = null;
            gravure = voulu;
        }
        if (!e.equals(dessine)) {
            numerique.pose(CompteurArt.image(px, q -> m.numerique(q, e)), 0);
            dessine = e;
        }
    }

    int l() {
        return fond.l;
    }

    int h() {
        return fond.h;
    }

    /** Dessine en pixels réels, coin haut gauche à l'origine, après {@link #prepare}. */
    void dessine(GuiGraphics g, float px) {
        long t = System.nanoTime();
        float suit = 1 - (float) Math.exp(-Math.min(.25f, (t - derniere) / 1e9f) * 14);
        derniere = t;
        aTours += (tours - aTours) * suit;
        aKmh += (kmh - aKmh) * suit;
        aPlein += (Math.max(0, etat.carburant()) - aPlein) * suit;
        aTemp += (etat.temp() - aTemp) * suit;
        fond.dessine(g, 0, 0);
        for (CompteurArt.Jauge j : modele.jauges) if (j.genre() != CompteurArt.Genre.AIGUILLE) decouvre(g, j, px);
        numerique.dessine(g, 0, 0);
        for (CompteurArt.Jauge j : modele.jauges) if (j.genre() == CompteurArt.Genre.AIGUILLE) aiguille(g, j, px);
    }

    void ferme() {
        for (Image i : new Image[]{fond, allume, aiguille, numerique}) i.ferme();
        gravure = null;
        dessine = null;
    }

    private float part(CompteurArt.Valeur v) {
        return Math.max(0, Math.min(1, switch (v) {
            case TOURS -> aTours / toursMax;
            case VITESSE -> aKmh / kmhMax;
            case CARBURANT -> aPlein;
            case TEMP -> CompteurArt.chaleur(aTemp);
        }));
    }

    /** Montre la partie de la couche allumée que cette jauge a atteinte. */
    private void decouvre(GuiGraphics g, CompteurArt.Jauge j, float px) {
        int x = Math.round(j.x() * px), y = Math.round(j.y() * px), l = Math.round(j.l() * px), h = Math.round(j.h() * px);
        if (j.genre() == CompteurArt.Genre.DROITE) l = Math.round(l * part(j.valeur()));
        else {
            int vu = Math.round(h * part(j.valeur()));
            y += h - vu;
            h = vu;
        }
        if (l > 0 && h > 0) g.blit(allume.id, x, y, x, y, l, h, allume.l, allume.h);
    }

    private void aiguille(GuiGraphics g, CompteurArt.Jauge j, float px) {
        var p = g.pose();
        p.pushPose();
        p.translate(j.x() * px, j.y() * px, 0);
        p.mulPose(Axis.ZP.rotationDegrees(CompteurArt.angle(part(j.valeur()))));
        p.scale(j.l(), j.l(), 1);
        p.translate(-CompteurArt.AXE * px, -CompteurArt.AH / 2f * px, 0);
        aiguille.dessine(g, 0, 0);
        p.popPose();
    }
}

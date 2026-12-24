package com.electricity.bord;

import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Pont vers Valkyrien Skies, qui reste facultatif : sans lui, rien ne flotte mais tout se pose. Marche sur tout vaisseau, qu'il vienne d'Eureka, de Clockwork ou de notre console. */
public final class Navire {
    public static final boolean VS = FabricLoader.getInstance().isModLoaded("valkyrienskies"), EUREKA = VS && FabricLoader.getInstance().isModLoaded("vs_eureka");
    public static final long AUCUN = -1;

    private Navire() {}

    /** Vitesse et position du navire dans le monde. {@code lacet} : rad/s, positif vers bâbord. */
    public record Mesure(Vec3 vitesse, double lacet, Vec3 position, double longueur, double masse) {}

    /** Poussée d'un hors-bord, dans le repère du navire. {@code regime} de -1 à 1. */
    public record Helice(Vec3 position, Vec3 direction, double watts, double vmax, double regime) {}

    /** Tout ce que le calcul physique doit savoir : il tourne sur un autre fil et ne lit jamais le monde. */
    public record Pousse(long navire, String dimension, long instant, List<Helice> helices, Vec3 avant, double barre, double vmax, boolean allume, Vec3 ancre, double houle, double masse, Flot flot, boolean pret) {}

    /** Tenue sur l'eau. {@code quille} : hauteur du bas de la coque, repère des blocs ; {@code eau} : surface dans le monde, NaN à sec ; le reste en m³ d'eau. */
    public record Flot(Coque coque, int quille, double eau, double lest, double porte, double ligne, double eureka) {}

    public static void init() { if (VS) NavireVs.init(); }

    public static long id(Level l, BlockPos p) { return VS ? NavireVs.id(l, p) : AUCUN; }

    /** Position du monde d'un point donné dans le repère des blocs. Côté joueur : à l'image affichée. */
    public static Vec3 monde(Level l, BlockPos repere, Vec3 p) { return VS ? NavireVs.point(l, repere, p, true) : p; }

    public static Vec3 bloc(Level l, BlockPos repere, Vec3 p) { return VS ? NavireVs.point(l, repere, p, false) : p; }

    public static Vec3 dirMonde(Level l, BlockPos repere, Vec3 d) { return VS ? NavireVs.direction(l, repere, d, true) : d; }

    public static Vec3 dirBloc(Level l, BlockPos repere, Vec3 d) { return VS ? NavireVs.direction(l, repere, d, false) : d; }

    public static Mesure mesure(ServerLevel l, long id) { return VS && id != AUCUN ? NavireVs.mesure(l, id) : null; }

    /** Touches d'un pilote assis (siège de Valkyrien Skies, barre d'Eureka, siège de commande de Clockwork) : avant, gauche ; null si personne. */
    public static float[] siege(ServerLevel l, long id) { return VS && id != AUCUN ? NavireVs.siege(l, id) : null; }

    public static String dimension(Level l) { return VS ? NavireVs.dimension(l) : ""; }

    /** Coins du navire, compris, dans le repère des blocs : x, y, z, x, y, z. */
    static int[] boite(ServerLevel l, long id) { return VS ? NavireVs.boite(l, id) : null; }

    /** Hauteur de la surface de l'eau sous le navire, NaN s'il est à sec. */
    static double surface(ServerLevel l, long id) { return VS ? NavireVs.surface(l, id) : Double.NaN; }

    /** Hauteur du monde vers le repère des blocs, à l'aplomb du navire. */
    static double enfoncement(ServerLevel l, long id, double y) { return VS ? NavireVs.enfoncement(l, id, y) : Double.NaN; }

    /** La mer du monde touche-t-elle cette case du navire ? */
    static boolean mouille(Level l, BlockPos p) { return l.getFluidState(BlockPos.containing(monde(l, p, Vec3.atCenterOf(p)))).is(net.minecraft.tags.FluidTags.WATER); }

    /** Portance calculée par notre bord pour ce navire, ou NaN. Eureka remet la sienne à chaque calcul : il doit reprendre celle-ci. */
    public static double facteur(long id) { return VS ? NavireVs.facteur(id) : Double.NaN; }

    /** Plus rien de nous à bord : le navire reprend la portance du jeu. */
    static void oublie(long id) { if (VS && id != AUCUN) NavireVs.oublie(id); }

    static void vide() { if (VS) NavireVs.vide(); }

    public static void publie(Pousse p) { if (VS) NavireVs.publie(p); }

    /** Détache la coque du monde. Renvoie le nombre de blocs, 0 si rien, négatif si trop grand. */
    public static int assemble(ServerLevel l, BlockPos p) { return VS ? NavireVs.assemble(l, p) : 0; }

    /** Repose le navire dans le monde (demande Eureka). */
    public static boolean demonte(ServerLevel l, long id, BlockPos p) { return EUREKA && NavireVs.demonte(l, id, p); }

    /** Autres navires autour d'un point : x, y, z, demi-taille. */
    public static List<double[]> autour(Level l, Vec3 c, double r, long sauf) { return VS ? NavireVs.autour(l, c, r, sauf) : List.of(); }

    /** Notre bord calcule-t-il la tenue sur l'eau de ce navire ? */
    public static boolean suivi(long id) { return VS && NavireVs.suivi(id); }

    /** Eureka freine et redresse ses vaisseaux : il laisse la main quand notre bord est allumé. */
    public static boolean pilote(long id) { return VS && NavireVs.pilote(id); }
}

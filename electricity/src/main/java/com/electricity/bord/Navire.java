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
    public record Pousse(long navire, String dimension, long instant, List<Helice> helices, Vec3 avant, double barre, double vmax, boolean allume, Vec3 ancre, double houle, double masse) {}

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

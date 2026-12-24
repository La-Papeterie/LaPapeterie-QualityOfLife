package com.electricity.bord;

import com.electricity.ElectricityMod;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;

/** Tenue sur l'eau d'un navire : coque, flotteurs, ballast et seuils. Hauteurs en blocs au-dessus de la quille, poids en tonnes (1 t = 1 m³ d'eau). */
public final class Flottaison {
    public static final int ARRET = 0, REMPLIR = 1, VIDER = 2, AUTO = 3;
    /** Ce qui empêche la pompe ou la flottaison de bien marcher, montré à l'écran. */
    public static final int RIEN = 0, LOURD = 1, LEGER = 2, SANS_CUVE = 3, SANS_MER = 4, SANS_COURANT = 5, TROP_GRAND = 6, MESURE = 7;
    /** Un mètre cube par seconde demande ceci (W). */
    private static final double WATTS = 2000;
    /** Écart minimal entre les deux seuils. */
    public static final double ECART = 0.4;

    private Releve releve;
    private CompletableFuture<Releve.Resultat> calcul;
    private Releve.Resultat vu;
    private boolean tropGrand;
    private double masseLue;
    private int depuis;

    /** Seuils ; négatif : pas encore déduits de la coque. */
    private double min = -1, max = -1;
    private int mode;
    /** Portance des flotteurs automatiques (m³). */
    private double porte, porteFixe;
    private int sens;
    private double eau = Double.NaN, w = Double.NaN, debit;
    private double masse, ballast, capacite, force, fixe;
    private int nPompes, nFlotteurs;
    private boolean cuve, mer;

    // ---------------------------------------------------------------- règles, testées hors du jeu

    /** Un vingtième de seconde de réglage d'un flotteur automatique : il porte juste ce qui manque pour tenir la ligne. */
    static double portance(double p, double w, double ligne, double tonnes, double force) {
        // Coque noyée : on la remonte sans accumuler une poussée qui la ferait sauter hors de l'eau.
        double ecart = Math.max(-1, Math.min(1, w - ligne));
        return Math.max(0, Math.min(Math.min(force, 1.5 * tonnes), p + tonnes * 0.0225 / Math.max(1, ligne) * ecart));
    }

    /** Flotteur à force constante : elle arrive en quelques secondes, et ne dépasse jamais une fois et demie le poids. */
    static double constante(double p, double tonnes, double force) {
        double but = Math.min(force, 1.5 * tonnes), pas = tonnes * 0.01;
        return p + Math.max(-pas, Math.min(pas, but - p));
    }

    /** Ballast automatique : 1 remplit, -1 vide, 0 attend. On repart d'un seuil et l'on va jusqu'au milieu, pour ne pas hésiter autour. */
    static int sens(int avant, double w, double min, double max, double eau, double porte) {
        double milieu = (min + max) / 2;
        if (avant > 0 && w < milieu || w < min) return 1;
        return eau > 0 && (w > max || porte > 0.5 || avant < 0 && w > milieu) ? -1 : 0;
    }

    // ---------------------------------------------------------------- sauvegarde

    void ecrit(CompoundTag t) {
        if (min >= 0) {
            t.putDouble("fMin", min);
            t.putDouble("fMax", max);
        }
        t.putInt("fMode", mode);
        t.putDouble("fPorte", porte);
    }

    void lit(CompoundTag t) {
        min = t.contains("fMin") ? t.getDouble("fMin") : -1;
        max = t.contains("fMin") ? t.getDouble("fMax") : -1;
        mode = Mth.clamp(t.getInt("fMode"), 0, 3);
        porte = Math.max(0, t.getDouble("fPorte"));
    }

    // ---------------------------------------------------------------- réglages

    /** Seuils de la coque, écrits une fois : des conteneurs empilés sur le pont ne doivent pas les déplacer. */
    private void defaut() {
        min = 0.35 * vu.coque().bord;
        max = Math.max(min + ECART, 0.75 * vu.coque().bord);
    }

    /** Demande d'un joueur depuis l'écran, un flotteur ou une pompe. */
    void regle(CompoundTag t) {
        if (t.contains("mode")) {
            mode = Mth.clamp(t.getInt("mode"), 0, 3);
            sens = 0;
        }
        if (vu == null) return;
        if (t.getBoolean("defaut")) {
            defaut();
            return;
        }
        double h = vu.coque().hauteur, a = min, b = max;
        float x = t.getFloat("min"), y = t.getFloat("max");
        if (t.contains("min") && Float.isFinite(x)) {
            a = Mth.clamp(x, 0.1, Math.max(0.1, h - ECART));
            b = Math.max(b, a + ECART);
        } else if (t.contains("max") && Float.isFinite(y)) {
            b = Mth.clamp(y, 0.1 + ECART, Math.max(0.1 + ECART, h));
            a = Math.min(a, b - ECART);
        } else return;
        min = a;
        max = b;
    }

    // ---------------------------------------------------------------- à chaque tick

    void tick(ServerLevel l, long navire, Navire.Mesure m, List<FlotteurEntity> flotteurs, List<PompeEntity> pompes, boolean courant, int ticks) {
        nPompes = pompes.size();
        nFlotteurs = flotteurs.size();
        force = fixe = ballast = capacite = debit = 0;
        cuve = mer = false;
        for (PompeEntity p : pompes) ballast += p.eau;
        if (m == null) {
            vu = null;
            releve = null;
            calcul = null;
            w = eau = Double.NaN;
            masse = 0;
            return;
        }
        masse = m.masse() / 1000;
        releve(l, navire, m, pompes);
        if (ticks % 5 == 0 || Double.isNaN(eau)) eau = Navire.surface(l, navire);
        if (vu == null) return;
        if (min < 0) defaut();
        double x = Double.isNaN(eau) ? Double.NaN : Navire.enfoncement(l, navire, eau) - vu.quille();
        w = Double.isNaN(x) || Double.isNaN(w) ? x : w + (x - w) * 0.2;

        for (FlotteurEntity f : flotteurs) if (f.fixe) fixe += f.force;
        else force += f.force;
        double poids = masse + vu.fret() + ballast;
        porte = Double.isNaN(x) ? Math.min(porte, force) : portance(porte, x, ligne(), poids, force);
        porteFixe = constante(porteFixe, poids, fixe);
        pompe(l, pompes, courant, ticks);
    }

    private double ligne() { return (min + max) / 2; }

    private void releve(ServerLevel l, long navire, Navire.Mesure m, List<PompeEntity> pompes) {
        depuis++;
        if (calcul != null) {
            if (!calcul.isDone()) return;
            try {
                vu = calcul.join();
            } catch (RuntimeException e) {
                ElectricityMod.LOGGER.error("Coque du navire {} non calculée", navire, e);
            }
            calcul = null;
            depuis = 0;
        } else if (releve != null) {
            if (!releve.avance()) return;
            calcul = releve.calcule();
            releve = null;
        } else if (vu == null && !tropGrand || depuis > 200 || depuis > 40 && Math.abs(m.masse() - masseLue) > 1) {
            int[] b = Navire.boite(l, navire);
            if (b == null) return;
            masseLue = m.masse();
            depuis = 0;
            releve = Releve.de(l, b, pompes);
            tropGrand = releve == null;
            if (tropGrand) vu = null;
        }
    }

    private void pompe(ServerLevel l, List<PompeEntity> pompes, boolean courant, int ticks) {
        if (mode == AUTO) sens = Double.isNaN(w) ? 0 : sens(sens, w, min, max, ballast, porte);
        else sens = mode == REMPLIR ? 1 : mode == VIDER ? -1 : 0;
        ballast = 0;
        for (PompeEntity p : pompes) {
            Releve.Plomberie r = vu.pompes().get(p);
            if (r == null) {
                ballast += p.eau; // posée depuis le dernier relevé
                continue;
            }
            double cap = r.cuve().capacite(), avant = p.eau, eau = Math.min(avant, cap);
            capacite += cap;
            cuve |= cap > 0;
            if (ticks % 10 == 0 || p.mouillee == null) p.mouillee = r.mer().stream().anyMatch(q -> Navire.mouille(l, q));
            boolean prise = sens > 0 ? p.mouillee : !r.mer().isEmpty();
            mer |= prise;
            // Grande ou petite, une cuve se remplit en une minute au plus.
            double d = sens == 0 || !courant || !prise ? 0 : Math.max(1, cap / 60) / 20;
            eau = Mth.clamp(eau + sens * d, 0, cap);
            double bouge = Math.abs(eau - Math.min(avant, cap));
            debit += bouge * 20;
            p.verse(eau, bouge > 0 ? sens : 0, r.cuve(), vu.coque(), vu.origine(), ticks);
            ballast += eau;
        }
        if (mode == REMPLIR && cuve && ballast >= capacite - 1e-6 || mode == VIDER && ballast <= 0) mode = ARRET;
    }

    double watts() { return debit * WATTS; }

    /** Le navire peut être lâché sur l'eau : sa coque est connue, ou ne le sera pas. */
    boolean pret() { return vu != null || tropGrand; }

    Navire.Flot flot() {
        if (vu == null || min < 0) return null;
        // Même portance que donnerait Eureka avec une barre à bord.
        double eureka = vu.eureka() * Math.min(3.333 / Math.max(0.001, masse), 1);
        return new Navire.Flot(vu.coque(), vu.quille(), eau, ballast + vu.fret(), porte + porteFixe, ligne(), eureka);
    }

    private int alerte(boolean courant) {
        if (tropGrand) return TROP_GRAND;
        if (vu == null) return MESURE;
        if (nPompes > 0 && mode != ARRET) {
            if (!cuve) return SANS_CUVE;
            if (sens != 0 && !courant) return SANS_COURANT;
            if (sens != 0 && !mer) return SANS_MER;
        }
        return Double.isNaN(w) ? RIEN : w > max ? LOURD : nPompes > 0 && w < min ? LEGER : RIEN;
    }

    CompoundTag vue(boolean courant) {
        CompoundTag t = new CompoundTag();
        t.putInt("mode", mode);
        t.putInt("sens", debit > 0 ? sens : 0);
        t.putInt("pompes", nPompes);
        t.putInt("flotteurs", nFlotteurs);
        t.putInt("alerte", alerte(courant));
        t.putFloat("masse", (float) masse);
        t.putFloat("ballast", (float) ballast);
        t.putFloat("capacite", (float) capacite);
        t.putFloat("porte", (float) (porte + porteFixe));
        t.putFloat("force", (float) (force + fixe));
        if (vu == null || min < 0) return t;
        Coque c = vu.coque();
        t.putFloat("w", Double.isNaN(w) ? -1 : (float) Math.max(0, w));
        t.putFloat("min", (float) min);
        t.putFloat("max", (float) max);
        t.putFloat("bord", (float) c.bord);
        t.putFloat("hauteur", (float) c.hauteur);
        t.putFloat("air", (float) c.air());
        t.putFloat("fret", (float) vu.fret());
        // Ce que l'on peut encore charger avant d'atteindre le seuil haut, flotteurs à fond.
        t.putFloat("reste", (float) (c.deplace(max) + force + fixe - masse - vu.fret() - ballast));
        return t;
    }
}

package fr.lapapeterie.vehicules.chantier;

import fr.lapapeterie.vehicules.mts.MtsBridge;
import minecrafttransportsimulator.baseclasses.ComputedVariable;
import minecrafttransportsimulator.baseclasses.Point3D;
import minecrafttransportsimulator.baseclasses.TowingConnection;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.DoubleUnaryOperator;

/**
 * Pelleteuse et semi-remorque benne. Tout est décidé par le serveur : le client n'envoie que ses touches.
 * Angles et chargement sont des variables du véhicule : MTS les sauvegarde et les envoie aux joueurs.
 */
public final class Engins {
    public static final String PACK = "lapapeterie_engins", PELLETEUSE = "pelleteuse", BENNE = "semi_benne";
    public static final int CAP_GODET = 8, CAP_BENNE = 256;
    public static final int TOUR_G = 1, TOUR_D = 2, FLECHE_H = 4, FLECHE_B = 8, BRAS_LOIN = 16, BRAS_PRES = 32, GODET_FERME = 64, GODET_VIDE = 128;

    /** Benne au repos, repère du véhicule : fond, bords et charnière. Mêmes cotes dans tools/chantier/engins.py. */
    public static final double FOND = 1.25, BORD = 2.75, LARGE = 1.13, ARRIERE = -2.1, AVANT = 5.8, CHARNIERE_Y = 1.08, CHARNIERE_Z = -2.0, LEVEE_MAX = 48;

    private static final String[] ANGLES = {"engin_tourelle", "engin_fleche", "engin_bras", "engin_godet"};
    private static final double[] VITESSE = {2.4, 1.3, 1.9, 4};
    private static final int DUREE_BLOC = 5;

    /** Ce qui n'a pas besoin d'être sauvegardé : élan des vérins, bloc attaqué, positions lissées. */
    private static final class Etat {
        final double[] v = new double[4], avant = new double[4], ici = new double[4];
        double vBenne;
        BlockPos creuse;
        int temps, attente;
        boolean pret;
    }

    private record Touches(int bits, long tick) {}

    private static final Map<EntityVehicleF_Physics, Etat> ETATS = new WeakHashMap<>(), ETATS_CLIENT = new WeakHashMap<>();
    private static final Map<UUID, Touches> TOUCHES = new HashMap<>();

    private Engins() {}

    public static boolean est(EntityVehicleF_Physics v, String nom) {
        return PACK.equals(v.definition.packID) && nom.equals(v.definition.systemName);
    }

    public static void touches(ServerPlayer j, int bits) {
        if (bits == 0) TOUCHES.remove(j.getUUID());
        else TOUCHES.put(j.getUUID(), new Touches(bits, j.server.getTickCount()));
    }

    public static void arret() {
        TOUCHES.clear();
        ETATS.clear();
    }

    public static void tick(MinecraftServer s) {
        TOUCHES.values().removeIf(t -> s.getTickCount() - t.tick > 30);
        for (ServerLevel l : s.getAllLevels()) {
            List<EntityVehicleF_Physics> tous = MtsBridge.vehicles(l);
            for (EntityVehicleF_Physics v : tous) {
                if (est(v, PELLETEUSE)) pelleteuse(l, v, tous);
                else if (est(v, BENNE)) benne(l, v);
            }
        }
    }

    // ------------------------------------------------------------- Pelleteuse

    private static void pelleteuse(ServerLevel l, EntityVehicleF_Physics v, List<EntityVehicleF_Physics> tous) {
        Etat e = ETATS.computeIfAbsent(v, k -> new Etat());
        ServerPlayer j = conducteur(l, v);
        Touches t = j == null ? null : TOUCHES.get(j.getUUID());
        int bits = t == null ? 0 : t.bits;
        if (bits != 0 && !v.enginesRunning) {
            dit(j, "Démarre le moteur pour utiliser le bras");
            bits = 0;
        }
        double[] a = angles(v);
        if (!e.pret) {
            if (a[1] == 0 && a[2] == 0 && a[3] == 0) { // tout juste posée : bras replié
                System.arraycopy(Bras.REPOS, 0, a, 1, 3);
                for (int i = 1; i < 4; i++) var(v, ANGLES[i]).setTo(a[i], true);
            }
            System.arraycopy(a, 0, e.ici, 0, 4);
            brancheBras(v, e);
            e.pret = true;
        }
        double[] cible = {sens(bits, TOUR_G, TOUR_D), sens(bits, FLECHE_H, FLECHE_B), sens(bits, BRAS_LOIN, BRAS_PRES), sens(bits, GODET_VIDE, GODET_FERME)};
        boolean creuse = false;
        for (int i = 0; i < 4; i++) {
            e.v[i] += (cible[i] * VITESSE[i] - e.v[i]) * .28;
            if (Math.abs(e.v[i]) < .02) {
                e.v[i] = 0;
                continue;
            }
            double[] n = a.clone();
            n[i] = i == 0 ? a[0] + e.v[0] : Math.max(Bras.MIN[i - 1], Math.min(Bras.MAX[i - 1], a[i] + e.v[i]));
            if (n[i] == a[i]) {
                e.v[i] = 0;
                continue;
            }
            BlockPos bute = bute(l, v, a, n);
            if (bute != null) {
                e.v[i] *= .3; // le bras force contre le bloc, il avance dès qu'il cède
                if (!creuse && (bits & GODET_VIDE) == 0) creuse = creuse(l, v, e, j, bute);
                continue;
            }
            a = n;
        }
        if (!creuse && e.creuse != null) {
            l.destroyBlockProgress(v.uniqueUUID.hashCode(), e.creuse, -1);
            e.creuse = null;
        }
        for (int i = 0; i < 4; i++) if (var(v, ANGLES[i]).currentValue != a[i]) var(v, ANGLES[i]).setTo(a[i], true);
        System.arraycopy(e.ici, 0, e.avant, 0, 4);
        System.arraycopy(a, 0, e.ici, 0, 4);

        if (e.attente > 0) e.attente--;
        if ((bits & GODET_VIDE) != 0 && e.attente == 0 && Bras.ouverture(a) < -.2 && total(v) > 0) {
            e.attente = 3;
            verseGodet(l, v, j, a, tous);
        }
    }

    private static double sens(int bits, int plus, int moins) {
        return ((bits & plus) != 0 ? 1 : 0) - ((bits & moins) != 0 ? 1 : 0);
    }

    private static double[] angles(EntityVehicleF_Physics v) {
        double[] a = new double[4];
        for (int i = 0; i < 4; i++) a[i] = var(v, ANGLES[i]).currentValue;
        return a;
    }

    /**
     * Premier bloc plein où le mouvement de a vers n ferait entrer le godet. Ce qui ne se creuse pas (roche, ou godet plein)
     * n'arrête que la descente, et la roche les côtés : on peut toujours remonter, le bras ne reste jamais coincé.
     */
    private static BlockPos bute(ServerLevel l, EntityVehicleF_Physics v, double[] a, double[] n) {
        boolean place = total(v) < CAP_GODET;
        double[][] p = Bras.dents(a), q = Bras.dents(n);
        for (int i = 0; i < q.length; i++) {
            Point3D m = monde(v, q[i]);
            BlockPos b = BlockPos.containing(m.x, m.y, m.z);
            if (!plein(l, b, m)) continue;
            Point3D o = monde(v, p[i]);
            if (BlockPos.containing(o.x, o.y, o.z).equals(b) && plein(l, b, o)) continue;
            BlockState s = l.getBlockState(b);
            boolean meuble = Tas.est(s) || Vrac.de(s) != null;
            if (!(meuble && place) && m.y - o.y > (meuble ? -.03 : .002)) continue;
            return b;
        }
        return null;
    }

    private static boolean plein(ServerLevel l, BlockPos b, Point3D m) {
        BlockState s = l.getBlockState(b);
        if (s.isAir()) return false;
        VoxelShape f = s.getCollisionShape(l, b);
        if (f.isEmpty()) return false;
        for (AABB x : f.toAabbs()) if (x.contains(m.x - b.getX(), m.y - b.getY(), m.z - b.getZ())) return true;
        return false;
    }

    /** Un tick d'effort sur ce bloc. Vrai tant que le godet travaille dessus. */
    private static boolean creuse(ServerLevel l, EntityVehicleF_Physics v, Etat e, ServerPlayer j, BlockPos b) {
        BlockState s = l.getBlockState(b);
        boolean tas = Tas.est(s);
        Vrac m = tas ? null : Vrac.de(s);
        if (j == null || !tas && m == null) return false;
        if (total(v) >= CAP_GODET) {
            dit(j, "Godet plein : vide-le dans la benne ou au sol");
            return false;
        }
        if (!b.equals(e.creuse)) {
            if (e.creuse != null) l.destroyBlockProgress(v.uniqueUUID.hashCode(), e.creuse, -1);
            if (!permis(l, j, b)) {
                dit(j, "Cette zone est protégée");
                return false;
            }
            e.creuse = b;
            e.temps = 0;
        }
        if (++e.temps < (tas ? 2 : DUREE_BLOC)) {
            if (!tas) l.destroyBlockProgress(v.uniqueUUID.hashCode(), b, e.temps * 9 / DUREE_BLOC);
            return true;
        }
        e.creuse = null;
        l.destroyBlockProgress(v.uniqueUUID.hashCode(), b, -1);
        if (tas) {
            m = Tas.prend(l, b);
            if (m == null) return false;
        } else {
            l.removeBlock(b, false);
        }
        BlockState f = m.bloc.defaultBlockState();
        l.playSound(null, b, f.getSoundType().getBreakSound(), SoundSource.BLOCKS, 1, .7f + l.random.nextFloat() * .2f);
        l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, f), b.getX() + .5, b.getY() + .8, b.getZ() + .5, 24, .3, .25, .3, .08);
        charge(v, m, 1);
        dit(j, "Godet : " + total(v) + " / " + CAP_GODET);
        return true;
    }

    /** Le conducteur a-t-il le droit de casser ici ? Même question que pour un bloc cassé à la main : WorldGuard et les autres protections répondent. */
    static boolean permis(ServerLevel l, ServerPlayer j, BlockPos b) {
        return j != null && j.mayBuild() && l.mayInteract(j, b)
                && PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(l, j, b, l.getBlockState(b), l.getBlockEntity(b));
    }

    private static void verseGodet(ServerLevel l, EntityVehicleF_Physics v, ServerPlayer j, double[] a, List<EntityVehicleF_Physics> tous) {
        Point3D c = monde(v, Bras.centreGodet(a));
        Vrac m = Vrac.auHasard(quantites(v), l.random);
        for (EntityVehicleF_Physics b : tous) {
            if (!est(b, BENNE)) continue;
            Point3D p = local(b, c);
            if (Math.abs(p.x) > LARGE + .15 || p.z < ARRIERE - .2 || p.z > AVANT + .2 || p.y < FOND || p.y > BORD + 5) continue;
            if (var(b, "engin_levee").currentValue > 5) {
                dit(j, "Baisse la benne avant de la charger");
                return;
            }
            if (total(b) >= CAP_BENNE) {
                dit(j, "Benne pleine : " + CAP_BENNE + " blocs");
                return;
            }
            charge(v, m, -1);
            charge(b, m, 1);
            chute(l, c, m, 6);
            dit(j, "Benne : " + total(b) + " / " + CAP_BENNE);
            return;
        }
        BlockPos p = BlockPos.containing(c.x, c.y, c.z);
        if (!permis(l, j, p)) {
            dit(j, "Cette zone est protégée");
            return;
        }
        // Jamais sous les chenilles : l'engin se retrouverait soulevé.
        if (Tas.verse(l, p, c.x, c.z, m, q -> {
            Point3D o = local(v, new Point3D(q.getX() + .5, q.getY() + .5, q.getZ() + .5));
            return (Math.abs(o.x) > 2.1 || Math.abs(o.z) > 2.9) && horsBennes(tous, q);
        })) {
            charge(v, m, -1);
            chute(l, c, m, 6);
            dit(j, "Godet : " + total(v) + " / " + CAP_GODET);
        } else dit(j, "Pas de place ici pour vider le godet");
    }

    private static boolean horsBennes(List<EntityVehicleF_Physics> tous, BlockPos q) {
        for (EntityVehicleF_Physics b : tous) {
            if (!est(b, BENNE)) continue;
            Point3D o = local(b, new Point3D(q.getX() + .5, q.getY() + .5, q.getZ() + .5));
            if (Math.abs(o.x) < 2 && o.z > ARRIERE - .6 && o.z < AVANT + 1 && Math.abs(o.y) < 4) return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ Benne

    private static void benne(ServerLevel l, EntityVehicleF_Physics v) {
        Etat e = ETATS.computeIfAbsent(v, k -> new Etat());
        ServerPlayer j = null;
        EntityVehicleF_Physics tracteur = v;
        for (int i = 0; i < 5 && tracteur.towedByConnection != null && tracteur.towedByConnection.towingVehicle != null; i++) tracteur = tracteur.towedByConnection.towingVehicle;
        if (tracteur != v) j = conducteur(l, tracteur);
        Touches t = j == null ? null : TOUCHES.get(j.getUUID());
        ComputedVariable lv = var(v, "engin_levee");
        if (!e.pret) {
            e.ici[0] = lv.currentValue;
            brancheBenne(v, e);
            e.pret = true;
        }
        e.vBenne += (sens(t == null ? 0 : t.bits, FLECHE_H, FLECHE_B) * .8 - e.vBenne) * .15;
        if (Math.abs(e.vBenne) < .01) e.vBenne = 0;
        double n = Math.max(0, Math.min(LEVEE_MAX, lv.currentValue + e.vBenne));
        if (n != lv.currentValue) lv.setTo(n, true);
        else e.vBenne = 0;
        e.avant[0] = e.ici[0];
        e.ici[0] = n;

        int reste = total(v);
        if (n < 18 || reste == 0) return;
        // Au-dessus de 18° la matière glisse vers l'arrière, d'autant plus vite que la benne est haute.
        e.attente = Math.min(e.attente + (int) n, 60); // dixièmes de bloc : 2 à 5 par tick
        double r = Math.toRadians(n);
        Point3D sortie = monde(v, new double[]{0, CHARNIERE_Y + Math.cos(r) * .3 - Math.sin(r) * .5, CHARNIERE_Z - Math.cos(r) * .5 - .9});
        BlockPos p = BlockPos.containing(sortie.x, sortie.y, sortie.z);
        if (j == null || !permis(l, j, p)) {
            if (j != null) dit(j, "Cette zone est protégée");
            return;
        }
        int verses = 0;
        while (e.attente >= 10 && reste > 0) {
            e.attente -= 10;
            Vrac m = Vrac.auHasard(quantites(v), l.random);
            double x = sortie.x + (l.random.nextDouble() - .5), z = sortie.z + (l.random.nextDouble() - .5);
            if (!Tas.verse(l, p, x, z, m, q -> {
                Point3D o = local(v, new Point3D(q.getX() + .5, q.getY() + .5, q.getZ() + .5));
                return o.z < CHARNIERE_Z - 1 || Math.abs(o.x) > 2.2;
            })) {
                e.attente = 0;
                dit(j, "Avance un peu : le tas touche la benne");
                break;
            }
            charge(v, m, -1);
            reste--;
            verses++;
            chute(l, new Point3D(x, sortie.y + .3, z), m, 3);
        }
        if (verses > 0) dit(j, reste == 0 ? "Benne vide" : "Benne : " + reste + " / " + CAP_BENNE);
    }

    // ------------------------------------------------------------- Chargement

    static int[] quantites(EntityVehicleF_Physics v) {
        int[] q = new int[Vrac.TOUS.length];
        for (int i = 0; i < q.length; i++) q[i] = (int) Math.round(var(v, "vrac_" + (char) ('a' + i)).currentValue);
        return q;
    }

    public static int total(EntityVehicleF_Physics v) {
        return Vrac.total(quantites(v));
    }

    static void charge(EntityVehicleF_Physics v, Vrac m, int n) {
        ComputedVariable c = var(v, "vrac_" + (char) ('a' + m.ordinal()));
        c.setTo(Math.round(c.currentValue) + n, true);
        int[] q = quantites(v);
        Vrac p = Vrac.principale(q);
        var(v, "vrac_total").setTo(Vrac.total(q), true);
        if (p != null) var(v, "vrac_aspect").setTo(p.aspect, true);
    }

    private static void chute(ServerLevel l, Point3D c, Vrac m, int n) {
        BlockState s = m.bloc.defaultBlockState();
        l.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, s), c.x, c.y - .2, c.z, n, .35, .1, .35, 0);
        l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), c.x, c.y - .4, c.z, n, .35, .1, .35, .02);
        l.playSound(null, c.x, c.y, c.z, s.getSoundType().getPlaceSound(), SoundSource.BLOCKS, .7f, .7f + l.random.nextFloat() * .3f);
    }

    // ----------------------------------------------- Animations (deux côtés)

    /** Client, à chaque tick : garde la position d'avant pour lisser l'image. */
    public static void tickClient(Level l) {
        for (EntityVehicleF_Physics v : MtsBridge.vehiclesClient(l)) {
            boolean pelle = est(v, PELLETEUSE), benne = !pelle && est(v, BENNE);
            if (!pelle && !benne) continue;
            Etat e = ETATS_CLIENT.computeIfAbsent(v, k -> new Etat());
            double[] a = pelle ? angles(v) : new double[]{var(v, "engin_levee").currentValue, 0, 0, 0};
            System.arraycopy(e.pret ? e.ici : a, 0, e.avant, 0, 4);
            System.arraycopy(a, 0, e.ici, 0, 4);
            if (!e.pret) {
                if (pelle) brancheBras(v, e);
                else brancheBenne(v, e);
                e.pret = true;
            }
        }
    }

    private static double lisse(Etat e, int i, double p) {
        return p == 0 ? e.ici[i] : e.avant[i] + (e.ici[i] - e.avant[i]) * p;
    }

    private static void brancheBras(EntityVehicleF_Physics v, Etat e) {
        String[] n = {"vue_tourelle", "vue_fleche", "vue_bras", "vue_godet"};
        for (int i = 0; i < 4; i++) {
            int k = i;
            branche(v, n[i], p -> lisse(e, k, p));
        }
        double by = Bras.AY, bz = Bras.AZ + Bras.FLECHE, cz = bz + Bras.BRAS;
        verin(v, "vue_v1", p -> Bras.verin(by - .4, Bras.AZ + .6, by + .5, Bras.AZ + 1.9, by, Bras.AZ, lisse(e, 1, p)));
        verin(v, "vue_v2", p -> Bras.verin(by + .95, Bras.AZ + 2, by + .35, bz - .45, by, bz, lisse(e, 2, p)));
        verin(v, "vue_v3", p -> Bras.verin(by + .32, bz + .25, by + .3, cz - .05, by, cz, lisse(e, 3, p)));
    }

    private static void brancheBenne(EntityVehicleF_Physics v, Etat e) {
        branche(v, "vue_levee", p -> lisse(e, 0, p));
        // Le hayon pend à la verticale pendant que la benne monte.
        branche(v, "vue_hayon", p -> Math.max(0, lisse(e, 0, p) - 4));
        verin(v, "vue_v1", p -> Bras.verin(.85, 6.0, 2.6, 6.0, CHARNIERE_Y, CHARNIERE_Z, lisse(e, 0, p)));
    }

    private static void verin(EntityVehicleF_Physics v, String nom, java.util.function.DoubleFunction<double[]> f) {
        branche(v, nom + "_angle", p -> f.apply(p)[0]);
        branche(v, nom + "_sortie", p -> f.apply(p)[1]);
    }

    private static void branche(EntityVehicleF_Physics v, String nom, DoubleUnaryOperator f) {
        var(v, nom).setFunctionTo(new ComputedVariable(v, nom, p -> f.applyAsDouble(p), true));
    }

    // ----------------------------------------------------------------- Outils

    static ComputedVariable var(EntityVehicleF_Physics v, String nom) {
        return v.getOrCreateVariable(nom);
    }

    private static Point3D monde(EntityVehicleF_Physics v, double[] p) {
        return new Point3D(p[0], p[1], p[2]).multiply(v.scale).rotate(v.orientation).add(v.position);
    }

    private static Point3D local(EntityVehicleF_Physics v, Point3D p) {
        Point3D o = p.copy().subtract(v.position).reOrigin(v.orientation);
        return new Point3D(o.x / v.scale.x, o.y / v.scale.y, o.z / v.scale.z);
    }

    private static ServerPlayer conducteur(ServerLevel l, EntityVehicleF_Physics v) {
        UUID id = MtsBridge.driver(v);
        return id != null && l.getPlayerByUUID(id) instanceof ServerPlayer p ? p : null;
    }

    private static void dit(ServerPlayer j, String s) {
        if (j != null) j.displayClientMessage(Component.literal(s), true);
    }
}

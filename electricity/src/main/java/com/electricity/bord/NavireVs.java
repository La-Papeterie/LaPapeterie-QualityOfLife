package com.electricity.bord;

import com.electricity.ElectricityMod;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.primitives.AABBdc;
import org.valkyrienskies.core.api.ships.ClientShip;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.core.api.ships.PhysShip;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.api.ships.properties.ShipTransform;
import org.valkyrienskies.core.api.world.PhysLevel;
import org.valkyrienskies.mod.api.SeatedControllingPlayer;
import org.valkyrienskies.mod.api.ValkyrienSkies;
import org.valkyrienskies.mod.common.assembly.ShipAssembler;

/** Seule classe qui touche à Valkyrien Skies : chargée uniquement s'il est présent. */
final class NavireVs {
    /** Au-delà, la coque a sans doute pris le quai ou la berge avec elle. */
    private static final int MAX = 12_000;
    /** Ce qui ne fait jamais partie d'une coque : pack à compléter par étiquette. */
    private static final TagKey<Block> TERRAIN = TagKey.create(Registries.BLOCK, ElectricityMod.id("not_a_hull"));
    private static final Map<Long, Navire.Pousse> POUSSES = new ConcurrentHashMap<>();
    /** Portance donnée à chaque navire suivi, et navires quittés dont il faut rendre la portance (avec leur dimension). */
    private static final Map<Long, Double> FACTEURS = new ConcurrentHashMap<>();
    private static final Map<Long, String> QUITTES = new ConcurrentHashMap<>();
    private static final Map<Long, Trace> TRACES = new ConcurrentHashMap<>();
    private static final Vector3dc HAUT = new Vector3d(0, 1, 0);

    private NavireVs() {}

    static void init() { ValkyrienSkies.api().getPhysTickEvent().on(e -> physique(e.getWorld())); }

    static long id(Level l, BlockPos p) {
        Ship s = ValkyrienSkies.getShipManagingBlock(l, p);
        return s == null ? Navire.AUCUN : s.getId();
    }

    static String dimension(Level l) { return ValkyrienSkies.getDimensionId(l); }

    private static ShipTransform vue(Level l, BlockPos p) {
        Ship s = ValkyrienSkies.getShipManagingBlock(l, p);
        return s == null ? null : s instanceof ClientShip c ? c.getRenderTransform() : s.getTransform();
    }

    static Vec3 point(Level l, BlockPos repere, Vec3 p, boolean monde) {
        ShipTransform t = vue(l, repere);
        if (t == null) return p;
        Vector3d v = new Vector3d(p.x, p.y, p.z);
        (monde ? t.getShipToWorld() : t.getWorldToShip()).transformPosition(v);
        return new Vec3(v.x, v.y, v.z);
    }

    static Vec3 direction(Level l, BlockPos repere, Vec3 d, boolean monde) {
        ShipTransform t = vue(l, repere);
        if (t == null) return d;
        Vector3d v = new Vector3d(d.x, d.y, d.z);
        if (monde) t.getShipToWorldRotation().transform(v);
        else t.getShipToWorldRotation().transformInverse(v);
        return new Vec3(v.x, v.y, v.z);
    }

    private static Vec3 vec(Vector3dc v) { return new Vec3(v.x(), v.y(), v.z()); }

    static Navire.Mesure mesure(ServerLevel l, long id) {
        Ship s = ValkyrienSkies.getShipById(l, id);
        if (s == null) return null;
        var b = s.getShipAABB();
        double masse = s instanceof ServerShip x ? x.getInertiaData().getMass() : 0;
        return new Navire.Mesure(vec(s.getVelocity()), s.getAngularVelocity().y(), vec(s.getTransform().getPositionInWorld()), b == null ? 5 : Math.max(b.maxX() - b.minX(), b.maxZ() - b.minZ()), masse);
    }

    static int[] boite(ServerLevel l, long id) {
        Ship s = ValkyrienSkies.getShipById(l, id);
        var b = s == null ? null : s.getShipAABB();
        return b == null ? null : new int[]{b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()};
    }

    static double enfoncement(ServerLevel l, long id, double y) {
        Ship s = ValkyrienSkies.getShipById(l, id);
        return s == null ? Double.NaN : hauteur(s.getTransform(), y);
    }

    /** Hauteur du monde vers le repère des blocs, à l'aplomb du centre de gravité. */
    private static double hauteur(ShipTransform t, double y) {
        Vector3dc c = t.getPositionInWorld();
        return t.getWorldToShip().transformPosition(new Vector3d(c.x(), y, c.z())).y;
    }

    /** Neuf sondages sous la coque ; la valeur du milieu écarte un quai ou une cascade. */
    static double surface(ServerLevel l, long id) {
        Ship s = ValkyrienSkies.getShipById(l, id);
        if (s == null) return Double.NaN;
        AABBdc b = s.getWorldAABB();
        List<Double> h = new ArrayList<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 9; i++) {
            int x = (int) Math.floor(b.minX() + (b.maxX() - b.minX()) * (1 + 2 * (i % 3)) / 6), z = (int) Math.floor(b.minZ() + (b.maxZ() - b.minZ()) * (1 + 2 * (i / 3)) / 6);
            int y = (int) Math.floor(b.maxY()) + 1, bas = (int) Math.floor(b.minY()) - 2;
            if (!l.isLoaded(p.set(x, y, z))) continue;
            // Coque sous l'eau : la surface est plus haut.
            for (int k = 0; k < 64 && eau(l, p.set(x, y, z)); k++) y++;
            while (y >= bas && !eau(l, p.set(x, y, z))) y--;
            if (y >= bas) h.add(y + (double) l.getFluidState(p).getHeight(l, p));
        }
        java.util.Collections.sort(h);
        return h.isEmpty() ? Double.NaN : h.get(h.size() / 2);
    }

    private static boolean eau(ServerLevel l, BlockPos p) { return l.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER); }

    static double facteur(long id) { return FACTEURS.getOrDefault(id, Double.NaN); }

    static void oublie(long id) {
        Navire.Pousse p = POUSSES.remove(id);
        if (p != null) QUITTES.put(id, p.dimension());
    }

    static float[] siege(ServerLevel l, long id) {
        if (!(ValkyrienSkies.getShipById(l, id) instanceof LoadedServerShip s)) return null;
        SeatedControllingPlayer p = s.getAttachment(SeatedControllingPlayer.class);
        return p == null ? null : new float[]{p.getForwardImpulse(), p.getLeftImpulse()};
    }

    static List<double[]> autour(Level l, Vec3 c, double r, long sauf) {
        List<double[]> out = new ArrayList<>();
        for (Ship s : ValkyrienSkies.getShipsIntersecting(l, new org.joml.primitives.AABBd(c.x - r, c.y - 64, c.z - r, c.x + r, c.y + 64, c.z + r))) {
            if (s.getId() == sauf) continue;
            Vector3dc p = s.getTransform().getPositionInWorld();
            if (Math.hypot(p.x() - c.x, p.z() - c.z) > r) continue;
            AABBdc b = s.getWorldAABB();
            out.add(new double[]{p.x(), p.y(), p.z(), Math.max(b.maxX() - b.minX(), b.maxZ() - b.minZ()) / 2});
        }
        return out;
    }

    // ---------------------------------------------------------------- physique

    /** Fermeture du monde : un autre peut avoir des navires de mêmes numéros. */
    static void vide() {
        POUSSES.clear();
        FACTEURS.clear();
        QUITTES.clear();
        TRACES.clear();
    }

    static void publie(Navire.Pousse p) {
        QUITTES.remove(p.navire());
        POUSSES.put(p.navire(), p);
    }

    static boolean suivi(long id) { return POUSSES.containsKey(id); }

    static boolean pilote(long id) {
        Navire.Pousse p = POUSSES.get(id);
        return p != null && p.allume() && System.nanoTime() - p.instant() < 1_000_000_000L;
    }

    /** 60 fois par seconde, sur le fil de la physique. */
    private static void physique(PhysLevel monde) {
        long now = System.nanoTime();
        QUITTES.entrySet().removeIf(e -> {
            if (!e.getValue().equals(monde.getDimension())) return false;
            FACTEURS.remove(e.getKey());
            Trace t = TRACES.remove(e.getKey());
            PhysShip s = monde.getShipById(e.getKey());
            if (s != null) {
                s.setBuoyantFactor(1);
                s.setDoFluidDrag(true);
                if (t != null && t.retenu) s.setStatic(false);
            }
            return true;
        });
        for (Navire.Pousse p : POUSSES.values()) {
            // Un bord qui ne donne plus de nouvelles : bateau démonté ou déchargé.
            if (!p.dimension().equals(monde.getDimension())) continue;
            PhysShip s = monde.getShipById(p.navire());
            if (now - p.instant() > 1_000_000_000L) {
                POUSSES.remove(p.navire(), p);
                TRACES.remove(p.navire());
                if (s != null) s.setDoFluidDrag(true);
                continue;
            }
            if (s == null || !pret(s, p) || s.isStatic()) continue;
            porte(s, p);
            // La traînée du jeu freine autant dans tous les sens : la nôtre laisse filer la coque vers l'avant.
            s.setDoFluidDrag(false);
            if (avance(s)) pousse(s, p, now / 1e9);
        }
    }

    /** Air de la coque, flotteurs et ballast. C'est un réglage du navire, pas une force : il tient même quand le jeu rame. */
    private static void porte(PhysShip s, Navire.Pousse p) {
        Navire.Flot f = p.flot();
        if (f == null) return;
        double x = Double.isNaN(f.eau()) ? 1 : f.coque().facteur(hauteur(s.getTransform(), f.eau()) - f.quille(), f.lest(), f.porte(), f.ligne()) + f.eureka();
        FACTEURS.put(s.getId(), x);
        s.setBuoyantFactor(x);
    }

    private static final class Trace {
        final Vector3d position = new Vector3d(), vitesse = new Vector3d();
        int fige;
        boolean retenu, valide;
        final long debut = System.nanoTime();
    }

    /**
     * Juste après un assemblage, la physique connaît tous les blocs mais pas encore leur masse : la poussée de l'eau sur une coque
     * de quelques kilos la projetterait à des milliers de km/h. On la tient immobile jusqu'à ce que les deux masses soient égales, et l'air de
     * la coque compté : sans lui, elle coulerait.
     */
    private static boolean pret(PhysShip s, Navire.Pousse p) {
        Trace t = TRACES.computeIfAbsent(s.getId(), k -> new Trace());
        // Une fois la coque libérée, on n'y revient pas : poser un coffre à bord ne doit pas l'arrêter net.
        boolean ok = t.valide = t.valide || p.pret() && Math.abs(s.getMass() - p.masse()) < 1 + p.masse() * 0.05 || System.nanoTime() - t.debut > 10_000_000_000L;
        if (!ok && !s.isStatic()) {
            t.retenu = true;
            s.setStatic(true);
        } else if (ok && t.retenu) {
            t.retenu = false;
            s.setStatic(false);
        }
        return ok;
    }

    /**
     * Le navire a-t-il vraiment bougé depuis le dernier calcul ? Quand le jeu rame, les forces s'ajoutent sans être appliquées,
     * puis partent d'un coup et catapultent le bateau. Un navire endormi est quand même poussé de temps en temps, pour se réveiller.
     */
    private static boolean avance(PhysShip s) {
        Trace t = TRACES.computeIfAbsent(s.getId(), k -> new Trace());
        Vector3dc p = s.getTransform().getPositionInWorld(), v = s.getVelocity();
        boolean fige = t.position.equals(p) && t.vitesse.equals(v);
        t.position.set(p);
        t.vitesse.set(v);
        t.fige = fige ? t.fige + 1 : 0;
        // Au-delà de 360 km/h, ce n'est plus un bateau : on ne force plus rien.
        return t.fige % 20 == 0 && v.lengthSquared() < 1e4;
    }

    private static void pousse(PhysShip s, Navire.Pousse p, double t) {
        double m = s.getMass(), eau = Math.min(1, s.getLiquidOverlap() * 5);
        Quaterniondc r = s.getTransform().getShipToWorldRotation();
        Vector3dc c = s.getTransform().getPositionInWorld(), v = s.getVelocity(), w = s.getAngularVelocity();
        Vector3d av = r.transform(new Vector3d(p.avant().x, p.avant().y, p.avant().z));
        av.y = 0;
        if (av.lengthSquared() < 0.05) return; // chaviré sur le nez
        av.normalize();
        Vector3d droite = av.cross(HAUT, new Vector3d());
        double va = v.dot(av), force = 0;

        for (Navire.Helice h : p.helices()) {
            Vector3d d = r.transform(new Vector3d(h.direction().x, h.direction().y, h.direction().z));
            d.y = 0;
            if (d.lengthSquared() < 0.05) continue;
            d.normalize();
            double g = Math.abs(h.regime()), sens = Math.signum(h.regime()), long_ = v.dot(d) * sens;
            // Puissance constante : la poussée baisse avec la vitesse, et s'efface à l'approche de la vitesse voulue.
            double voulue = h.vmax() * g * (sens < 0 ? 0.4 : 1), marge = Math.max(0, Math.min(1, (voulue - long_) / Math.max(0.6, voulue * 0.12)));
            double f = GAIN * h.watts() * g * g / Math.max(2.5, long_) * marge * sens;
            // Un gros moteur sur une barque ne doit pas la retourner.
            f = Math.max(-3.4 * m, Math.min(3.4 * m, f));
            force += f;
            Vector3d ou = s.getTransform().getShipToWorld().transformPosition(new Vector3d(h.position().x, h.position().y, h.position().z));
            ou.y = c.y();
            s.applyWorldForce(d.mul(f), ou);
        }
        if (eau <= 0) return;

        // Quille : la coque glisse vers l'avant, presque pas de côté.
        // Tableau éteint : le bateau reste à Eureka ou à Clockwork, on ne fait que l'amortir.
        double derive = v.dot(droite), tient = p.allume() || p.ancre() != null ? 1 : 0.25;
        s.applyWorldForce(new Vector3d(droite).mul(-m * derive * 1.6 * tient * eau).add(new Vector3d(av).mul(-m * va * (0.03 + 0.0042 * Math.abs(va)) * eau)).add(0, -m * v.y() * 3 * eau, 0), c);

        // Ancre : le bateau évite autour d'elle.
        double lacet = 0;
        if (p.ancre() != null) {
            Vector3d l = new Vector3d(p.ancre().x - c.x(), 0, p.ancre().z - c.z());
            double d = l.length(), tire = Math.max(0, d - 1.5);
            Vector3d f = d < 0.01 ? new Vector3d() : l.mul(Math.min(4, tire * 1.2) / d);
            s.applyWorldForce(f.sub(v.x() * 1.4, 0, v.z() * 1.4).mul(m), c);
        } else if (p.allume()) {
            // Gouverne : l'eau qui défile sur le moteur braqué fait tourner la coque.
            double sens = Math.max(-1, Math.min(1, va / 2));
            lacet = -p.barre() * sens * Math.min(0.75, 0.18 + Math.abs(va) * 0.06);
        }

        // Assiette : la proue se lève à l'accélération puis retombe au planning, la coque penche dans le virage, la houle la berce.
        double k = p.vmax() <= 0 ? 0 : Math.max(0, va / p.vmax()), deg = Math.PI / 180;
        double cabre = deg * Math.min(6, 1.6 * force / m + 4 * k * Math.exp(1 - 2.2 * k)), gite = Math.max(-14 * deg, Math.min(14 * deg, -w.y() * va * 0.035));
        double a = p.houle() * deg;
        cabre += a * Math.sin(t * 1.35 + c.x() * 0.07) + a * 0.4 * Math.sin(t * 2.2 + 1);
        gite += a * 1.3 * Math.sin(t * 1.05 + c.z() * 0.09) + a * 0.4 * Math.sin(t * 1.9 + 2);
        Vector3d haut = r.transform(new Vector3d(0, 1, 0)), voulu = new Vector3d(HAUT).sub(new Vector3d(av).mul(Math.tan(cabre))).add(new Vector3d(droite).mul(Math.tan(gite))).normalize();
        Vector3d acc = haut.cross(voulu, new Vector3d()).mul(7 * eau).sub(w.x() * 2.6 * eau, 0, w.z() * 2.6 * eau);
        acc.y = (lacet - w.y()) * 2.2 * tient * eau;
        r.transformInverse(acc);
        s.getMomentOfInertia().transform(acc);
        s.applyWorldTorque(r.transform(acc));

        // Portance au planning et souffle de la houle.
        double vit = Math.min(1, Math.abs(va) / 14);
        s.applyWorldForce(new Vector3d(0, m * (1.1 * vit * vit + p.houle() * 0.10 * Math.sin(t * 1.5)) * eau, 0), c);
    }

    /** Un mètre cube de planches pèse ici une demi-tonne : une barque pèse vingt fois une vraie. La poussée est relevée d'autant. */
    private static final double GAIN = 20;

    // ---------------------------------------------------------------- assemblage

    private static boolean coque(BlockState s) {
        return !s.isAir() && !(s.getBlock() instanceof LiquidBlock) && !s.is(TERRAIN) && !s.is(BlockTags.DIRT) && !s.is(BlockTags.SAND) && !s.is(BlockTags.BASE_STONE_OVERWORLD) && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.ICE)
                && ShipAssembler.INSTANCE.isValidShipBlock(s);
    }

    static int assemble(ServerLevel l, BlockPos depart) {
        Set<BlockPos> vus = new HashSet<>();
        ArrayDeque<BlockPos> file = new ArrayDeque<>();
        vus.add(depart);
        file.add(depart);
        while (!file.isEmpty()) {
            BlockPos p = file.poll();
            // Les arêtes comptent, pas les coins.
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
                if (p.distManhattan(q) > 2 || vus.contains(q) || !l.isLoaded(q) || !coque(l.getBlockState(q))) continue;
                BlockPos i = q.immutable();
                vus.add(i);
                file.add(i);
                if (vus.size() > MAX) return -MAX;
            }
        }
        ShipAssembler.assembleToShip(l, vus, 1.0);
        return vus.size();
    }

    static boolean demonte(ServerLevel l, long id, BlockPos p) {
        if (!(ValkyrienSkies.getShipById(l, id) instanceof ServerShip s)) return false;
        Vector3d haut = s.getTransform().getShipToWorldRotation().transform(new Vector3d(0, 1, 0));
        if (haut.y < 0.97 || s.getVelocity().length() > 1) return false;
        POUSSES.remove(id);
        FACTEURS.remove(id);
        Vector3d m = s.getTransform().getShipToWorld().transformPosition(new Vector3d(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5));
        org.valkyrienskies.eureka.util.ShipAssembler.INSTANCE.unfillShip(l, s, p, BlockPos.containing(m.x, m.y, m.z));
        return true;
    }
}

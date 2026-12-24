package com.electricity.bord;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Bords d'une dimension. Rien n'est à relier à la main : tout ce qui est sur le même navire va ensemble. */
public final class Flotte {
    private static final Map<ServerLevel, Flotte> TOUTES = new WeakHashMap<>();
    /** À terre : écart maximal entre deux éléments d'un même bord, en blocs. */
    private static final double PORTEE = 6;

    private final ServerLevel level;
    private final Set<Piece> pieces = new LinkedHashSet<>();
    private final List<Bord> bords = new ArrayList<>();
    private int attente;

    private Flotte(ServerLevel level) { this.level = level; }

    static Flotte de(ServerLevel l) { return TOUTES.computeIfAbsent(l, Flotte::new); }

    public static void init() {
        Navire.init();
        ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((be, l) -> {
            if (!(be instanceof Piece p)) return;
            Flotte f = de(l);
            f.pieces.add(p);
            f.presse();
        });
        ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((be, l) -> {
            if (!(be instanceof Piece p)) return;
            Flotte f = de(l);
            f.pieces.remove(p);
            f.presse();
        });
        ServerTickEvents.END_WORLD_TICK.register(l -> {
            Flotte f = TOUTES.get(l);
            if (f != null) f.tick();
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
            TOUTES.clear();
            Navire.vide();
        });
    }

    void presse() { attente = Math.min(attente, 1); }

    /** Batterie la plus proche, à moins de {@code r}. */
    BatterieEntity proche(java.util.function.ToDoubleFunction<BlockPos> distance, double r) {
        BatterieEntity best = null;
        for (Piece p : pieces) if (p instanceof BatterieEntity b && !b.isRemoved()) {
            double d = distance.applyAsDouble(b.getBlockPos());
            if (d >= r) continue;
            r = d;
            best = b;
        }
        return best;
    }

    private void tick() {
        if (pieces.isEmpty() && bords.isEmpty()) return;
        // Un bloc déplacé par un assemblage ne prévient pas toujours : on regarde aussi de temps en temps.
        if (attente-- <= 0) {
            attente = 20;
            range();
        }
        for (Bord b : bords) if (b.pieces.stream().noneMatch(p -> p.entite().isRemoved())) b.tick();
        else presse();
    }

    private void range() {
        pieces.removeIf(p -> p.entite().isRemoved());
        Map<Long, List<Piece>> navires = new HashMap<>();
        List<Piece> terre = new ArrayList<>();
        for (Piece p : pieces) {
            long id = Navire.id(level, p.entite().getBlockPos());
            if (id == Navire.AUCUN) terre.add(p);
            else navires.computeIfAbsent(id, k -> new ArrayList<>()).add(p);
        }
        Set<Bord> pris = new HashSet<>();
        navires.forEach((id, l) -> pris.add(bord(l, id, pris)));
        while (!terre.isEmpty()) {
            List<Piece> g = new ArrayList<>(List.of(terre.remove(terre.size() - 1)));
            for (int i = 0; i < g.size(); i++) {
                BlockPos a = g.get(i).entite().getBlockPos();
                for (int k = terre.size() - 1; k >= 0; k--) if (terre.get(k).entite().getBlockPos().closerThan(a, PORTEE)) g.add(terre.remove(k));
            }
            pris.add(bord(g, Navire.AUCUN, pris));
        }
        for (Bord b : bords) if (pris.stream().noneMatch(x -> x.navire == b.navire && x.tient())) Navire.oublie(b.navire);
        bords.clear();
        bords.addAll(pris);
    }

    /** Garde le bord que ces pièces avaient déjà, sinon en crée un avec leurs réglages sauvegardés. */
    private Bord bord(List<Piece> l, long navire, Set<Bord> pris) {
        Bord b = null;
        for (Piece p : l) if (p.lien().bord != null && p.lien().bord.navire == navire && !pris.contains(p.lien().bord)) {
            b = p.lien().bord;
            break;
        }
        if (b == null) {
            b = new Bord(level);
            for (Piece p : l) {
                CompoundTag t = p.lien().bord != null ? p.lien().bord.etat() : p.lien().lu;
                if (t == null) continue;
                b.reprend(t);
                break;
            }
        }
        b.navire = navire;
        b.compose(l);
        return b;
    }

    /** Demande d'un joueur sur une commande de bord. */
    public static void handle(ServerPlayer p, CompoundTag t) {
        BlockPos pos = BlockPos.of(t.getLong("pos"));
        ServerLevel l = p.serverLevel();
        if (!l.isLoaded(pos) || !(l.getBlockEntity(pos) instanceof Piece q) || q.lien().bord == null) return;
        if (Navire.monde(l, pos, Vec3.atCenterOf(pos)).distanceTo(p.getEyePosition()) > 8) return;
        CommandeEntity c = q instanceof CommandeEntity x ? x : null;
        if (t.getString("op").equals("flot")) {
            if (q instanceof FlotteurEntity || q instanceof PompeEntity || c != null && c.element() == Element.ECRAN) q.lien().bord.flottaison(q.entite(), t);
        } else if (c != null) q.lien().bord.commande(p, c, t);
    }
}

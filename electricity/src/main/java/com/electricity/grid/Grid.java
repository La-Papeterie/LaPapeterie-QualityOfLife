package com.electricity.grid;

import com.electricity.ElectricityMod;
import com.electricity.block.CableBlock;
import com.electricity.block.PanelBlockEntity;
import com.electricity.compat.Furniture;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Réseau électrique d'une dimension. Il est sauvegardé à part des blocs : le courant continue de passer par des chunks déchargés.
 * Une source dans un chunk déchargé garde sa dernière puissance.
 */
public final class Grid extends SavedData implements Solver.Events {
    private static final int PERIOD = 4;
    public static final double SOLAR_WATTS = 220;

    private final ServerLevel level;
    private final Long2ObjectOpenHashMap<Node> nodes = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<LongOpenHashSet> chunks = new Long2ObjectOpenHashMap<>();
    private final Set<Net> nets = new LinkedHashSet<>();
    private final LinkedHashSet<Node> pending = new LinkedHashSet<>();
    private final Set<Node> furniture = new LinkedHashSet<>();
    /** Appareils dont l'alimentation a changé pendant que leur chunk était déchargé : à prévenir à son retour. */
    private final Set<Node> missed = new LinkedHashSet<>();
    private final List<Runnable> after = new ArrayList<>(), loaded = new ArrayList<>();
    private int ticks, last;
    private boolean hurry;
    private double sun = -1;

    private Grid(ServerLevel level) { this.level = level; }

    public static Grid of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(t -> load(level, t), () -> new Grid(level), "electricity_grid");
    }

    // ---------------------------------------------------------------- éléments

    public Node get(BlockPos pos) { return nodes.get(pos.asLong()); }

    public Node get(long pos) { return nodes.get(pos); }

    /** {@code in} : côtés de l'entrée. Un ancien tableau (entrée et sortie mêlées) garde les siens. */
    public Node put(BlockPos pos, Node.Kind kind, int faces, int in, CableType cable) {
        long k = pos.asLong();
        Node n = nodes.get(k);
        if (n != null && n.kind == kind) {
            if (n.in == 0 && kind == Node.Kind.PANEL) in = 0;
            if (n.faces == faces && n.cable == cable && n.in == in) return n;
            unlink(n);
            n.in = in;
            n.faces = faces;
            n.cable = cable;
        } else {
            if (n != null) remove(pos);
            n = new Node(k, kind, faces);
            n.cable = cable;
            n.in = in;
            add(n);
        }
        link(n);
        pending.add(n);
        hurry = true;
        setDirty();
        return n;
    }

    private void add(Node n) {
        nodes.put(n.pos, n);
        chunks.computeIfAbsent(ChunkPos.asLong(BlockPos.of(n.pos)), k -> new LongOpenHashSet()).add(n.pos);
        if (n.kind == Node.Kind.FURNITURE) furniture.add(n);
    }

    public void remove(BlockPos pos) {
        Node n = nodes.remove(pos.asLong());
        if (n == null) return;
        LongOpenHashSet c = chunks.get(ChunkPos.asLong(pos));
        if (c != null) c.remove(n.pos);
        if (furniture.remove(n)) later(() -> { if (level.isLoaded(pos) && get(pos) == null) Furniture.cable(level.getBlockEntity(pos), 0); });
        Node[] near = n.near.clone();
        for (long l : List.copyOf(n.lines)) {
            Node o = nodes.get(l);
            if (o == null) continue;
            o.lines.remove(n.pos);
            later(() -> { if (level.isLoaded(BlockPos.of(l)) && level.getBlockEntity(BlockPos.of(l)) instanceof com.electricity.block.PylonBlockEntity e) e.show(get(l)); });
        }
        unlink(n);
        pending.remove(n);
        for (Node o : near) if (o != null && o.kind == Node.Kind.FURNITURE && lonely(o)) remove(BlockPos.of(o.pos));
        hurry = true;
        setDirty();
    }

    private static boolean lonely(Node n) {
        for (Node o : n.near) if (o != null) return false;
        return true;
    }

    /** Un contact direct ne vaut qu'entre sources, batteries et tableaux, ou entre deux rubans lumineux ; tout le reste demande un câble. */
    private static boolean touch(Node a, Node b) {
        boolean strip = a.kind == Node.Kind.STRIP, other = b.kind == Node.Kind.STRIP;
        return a.kind == Node.Kind.CABLE || b.kind == Node.Kind.CABLE || strip == other && a.kind.conducts && b.kind.conducts;
    }

    private void link(Node n) {
        BlockPos p = BlockPos.of(n.pos);
        for (Direction d : Direction.values()) {
            Node o = nodes.get(p.relative(d).asLong());
            Direction back = d.getOpposite();
            boolean ok = o != null && (n.faces & GridBlock.bit(d)) != 0 && (o.faces & GridBlock.bit(back)) != 0 && touch(n, o)
                    // Deux compteurs côte à côte ne se mélangent pas : un départ touche une arrivée, jamais un autre départ.
                    && !(n.splits() && o.splits() && n.departs(d.ordinal()) == o.departs(back.ordinal()));
            n.near[d.ordinal()] = ok ? o : null;
            if (o != null) o.near[back.ordinal()] = ok ? n : null;
        }
        if (n.kind != Node.Kind.PYLON) return;
        wires(n);
        for (long l : n.lines) if (nodes.get(l) != null) wires(nodes.get(l));
    }

    /** Voisins lointains d'un support, d'après ses lignes. */
    private void wires(Node n) {
        Node[] near = java.util.Arrays.copyOf(n.near, 6 + n.lines.size());
        int i = 6;
        for (long l : n.lines) {
            Node o = nodes.get(l);
            near[i++] = o != null && o.kind == Node.Kind.PYLON && o.lines.contains(n.pos) ? o : null;
        }
        n.near = near;
    }

    /** Tend ou retire une ligne aérienne entre deux supports. */
    public void line(Node a, Node b, boolean on) {
        if (a.net != null) forget(a.net);
        if (b.net != null) forget(b.net);
        if (on) {
            a.lines.add(b.pos);
            b.lines.add(a.pos);
        } else {
            a.lines.remove(b.pos);
            b.lines.remove(a.pos);
        }
        wires(a);
        wires(b);
        pending.add(a);
        pending.add(b);
        changed();
    }

    private void unlink(Node n) {
        if (n.net != null) forget(n.net);
        for (Direction d : Direction.values()) {
            Node o = n.near[d.ordinal()];
            if (o != null) o.near[d.getOpposite().ordinal()] = null;
            n.near[d.ordinal()] = null;
        }
        for (int i = 6; i < n.near.length; i++) if (n.near[i] != null) {
            Node o = n.near[i];
            n.near[i] = null;
            for (int k = 6; k < o.near.length; k++) if (o.near[k] == n) o.near[k] = null;
        }
    }

    /** Le réseau change : ses éléments seront regroupés de nouveau au prochain tick. */
    private void forget(Net net) {
        nets.remove(net);
        for (Node n : net.nodes) if (n.net == net) {
            n.net = null;
            if (nodes.get(n.pos) == n) pending.add(n);
        }
    }

    private void rebuild() {
        while (!pending.isEmpty()) {
            Node n = pending.iterator().next();
            pending.remove(n);
            if (n.net != null || nodes.get(n.pos) != n) continue;
            Net net = Solver.build(n);
            nets.add(net);
            for (Net old : net.absorbed) forget(old);
            net.absorbed.clear();
        }
    }

    /** Change les côtés de l'entrée d'un tableau. */
    public void arrival(Node n, int in) {
        if (n.in == in) return;
        unlink(n);
        n.in = in;
        link(n);
        pending.add(n);
        changed();
    }

    /** Coupe ou remet un poste ou un tableau général : le réseau se sépare ou se rejoint là. */
    public void cut(Node n, boolean on) {
        n.board.main.set(on);
        split(n);
    }

    private void split(Node n) {
        if (n.net != null) forget(n.net);
        for (Node o : n.near) if (o != null && o.net != null) forget(o.net);
        pending.add(n);
        changed();
    }

    /** Postes, tableaux généraux, tableaux, sources, batteries et supports de ligne. */
    public List<Node> equipment() {
        List<Node> out = new ArrayList<>();
        for (Node n : nodes.values()) if (n.board != null || n.kind.source() || n.kind == Node.Kind.BATTERY || n.kind == Node.Kind.PYLON) out.add(n);
        return out;
    }

    /** Un appareil change de circuit ou de puissance : recalcul au prochain tick. */
    public void changed() {
        hurry = true;
        setDirty();
    }

    public void watts(BlockPos pos, double watts) {
        Node n = get(pos);
        if (n == null || Math.abs(n.watts - watts) < 0.5) return;
        n.watts = watts;
        changed();
    }

    public void assign(Node load, Node panel, int circuit) {
        load.panel = panel.pos;
        load.circuit = circuit;
        if (load.net != null) Solver.assign(load.net);
        changed();
    }

    /** Rubans lumineux qui se touchent, à partir de celui-ci ; tout autre appareil est seul. */
    public static List<Node> run(Node n) {
        List<Node> out = new ArrayList<>(List.of(n));
        if (n.kind == Node.Kind.STRIP) for (int i = 0; i < out.size(); i++) for (Node o : out.get(i).near) if (o != null && o.kind == Node.Kind.STRIP && !out.contains(o)) out.add(o);
        return out;
    }

    public boolean sameNet(BlockPos a, BlockPos b) {
        Node x = get(a), y = get(b);
        return x != null && y != null && x.net != null && x.net == y.net;
    }

    /** Meuble raccordé par contact : ajouté ou retiré selon ce qui se trouve là. */
    public void furniture(BlockPos pos, boolean present) {
        Node n = get(pos);
        if (present) put(pos, Node.Kind.FURNITURE, 63, 0, CableType.MM1_5);
        else if (n != null && n.kind == Node.Kind.FURNITURE) remove(pos);
    }

    // ---------------------------------------------------------------- temps

    /** Au prochain tick : pendant qu'un chunk se charge, lire le monde bloquerait le serveur. */
    public void later(Runnable r) { loaded.add(r); }

    public void tick() {
        ticks++;
        if (!loaded.isEmpty()) {
            List<Runnable> todo = List.copyOf(loaded);
            loaded.clear();
            todo.forEach(Runnable::run);
        }
        if (!pending.isEmpty()) rebuild();
        if (ticks % 20 == 1) solar();
        if (ticks % 10 == 0) {
            for (Node f : List.copyOf(furniture)) measure(f);
            if (!missed.isEmpty()) for (Node l : List.copyOf(missed)) if (nodes.get(l.pos) != l || tell(l)) missed.remove(l);
        }
        if (hurry || ticks - last >= PERIOD) {
            double t = ticks - last;
            last = ticks;
            hurry = false;
            for (Net net : nets) {
                if (net.sources.isEmpty() && net.batteries.isEmpty() && net.loads.stream().noneMatch(l -> l.volts > 0)) continue;
                // 1 tick = 3,6 s dans le monde.
                Solver.solve(net, t / 20, t / 1000, this);
                if (!net.batteries.isEmpty() || !net.panels.isEmpty()) setDirty();
                if (ticks % 12 < PERIOD) smoke(net);
                for (Node b : net.batteries) if (level.isLoaded(BlockPos.of(b.pos))) com.electricity.block.BatteryBlock.show(level, BlockPos.of(b.pos), b);
            }
            List<Runnable> todo = List.copyOf(after);
            after.clear();
            todo.forEach(Runnable::run);
        }
    }

    private void measure(Node f) {
        BlockPos p = BlockPos.of(f.pos);
        if (!level.isLoaded(p)) return;
        if (!Furniture.is(level, p)) remove(p);
        else watts(p, Furniture.watts(level.getBlockEntity(p)));
    }

    /** Production solaire : hauteur du soleil, pluie et orage. */
    private void solar() {
        double f = 0;
        if (level.dimensionType().hasSkyLight() && !level.dimensionType().hasCeiling()) {
            f = Math.max(0, Math.cos(level.getSunAngle(1))) * (1 - 0.75 * level.getRainLevel(1)) * (1 - 0.6 * level.getThunderLevel(1));
        }
        sun = f;
        for (Net net : nets) for (Node s : net.sources) if (s.kind == Node.Kind.SOLAR) {
            BlockPos p = BlockPos.of(s.pos);
            if (level.isLoaded(p)) s.sky = level.canSeeSky(p.above());
            s.watts = s.sky ? SOLAR_WATTS * f : 0;
        }
    }

    public double sun() { return Math.max(0, sun); }

    private void smoke(Net net) {
        for (Node c : net.nodes) if (c.kind == Node.Kind.CABLE && c.temp > Solver.SMOKE) {
            BlockPos p = BlockPos.of(c.pos);
            if (level.isLoaded(p)) level.sendParticles(c.temp > 130 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE, p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.01);
        }
    }

    // ---------------------------------------------------------------- événements du calcul

    @Override
    public void power(Node load) {
        after.add(() -> { if (!tell(load)) missed.add(load); });
    }

    /** Prévient l'appareil. Faux si son chunk est déchargé. */
    private boolean tell(Node load) {
        BlockPos p = BlockPos.of(load.pos);
        if (!level.isLoaded(p)) return false;
        if (level.getBlockEntity(p) instanceof PowerUser u) u.onPower(load);
        else if (load.kind == Node.Kind.FURNITURE) Furniture.cable(level.getBlockEntity(p), load.live ? load.volts : 0);
        return true;
    }

    @Override
    public void tripped(Node panel, int circuit) {
        CompoundTag incident = Incidents.trip(panel, circuit); // lu maintenant : les charges changent dès que ça coupe
        after.add(() -> {
            signal(incident);
            BlockPos p = BlockPos.of(panel.pos);
            if (panel.kind.distributes() && nodes.get(panel.pos) == panel) split(panel);
            if (!level.isLoaded(p)) return;
            level.playSound(null, p, ElectricityMod.BREAKER, SoundSource.BLOCKS, 0.9F, 0.8F);
            if (level.getBlockEntity(p) instanceof PanelBlockEntity b) b.tripped(circuit);
        });
    }

    @Override
    public void burned(Node cable) {
        after.add(() -> {
            BlockPos p = BlockPos.of(cable.pos);
            if (nodes.get(cable.pos) != cable) return;
            signal(Incidents.burned(cable));
            if (level.isLoaded(p)) CableBlock.burn(level, p);
            else cable.temp = Solver.BURN - 5;
        });
    }

    @Override
    public void quota(Node panel) {
        CompoundTag i = Incidents.of(panel, -1, "quota", "Limite de " + Math.round(panel.board.quota / 1000) + " kWh atteinte", "Un nouveau relevé ou une limite plus haute remet le courant.");
        after.add(() -> signal(i));
    }

    /** Dernières coupures, la plus récente en premier. */
    public final java.util.ArrayDeque<CompoundTag> incidents = new java.util.ArrayDeque<>();

    /** Facture impayée, puis payée : coupe ou remet le courant d'un compteur. Faux s'il l'était déjà. */
    public boolean impaye(Node n, boolean coupe) {
        if (n.board == null || n.board.remote == coupe) return false;
        n.board.remote = coupe;
        if (coupe) signal(Incidents.parMain(n, -1, "la compagnie (facture impayée)", true));
        setDirty();
        changed();
        return true;
    }

    /** Note une coupure et la signale aux gestionnaires du réseau. */
    public void signal(CompoundTag i) {
        incidents.addFirst(i);
        while (incidents.size() > 60) incidents.removeLast();
        setDirty();
        com.minephone.immo.Conso.courant(level, i);
        for (var p : level.getServer().getPlayerList().getPlayers()) if (Reseau.manages(p)) com.electricity.net.Net.toPlayer(p, "incident", i.copy());
    }

    // ---------------------------------------------------------------- vue du réseau, contrôle au chargement

    /** Éléments à moins de r blocs. */
    public List<Node> around(BlockPos c, int r) {
        List<Node> out = new ArrayList<>();
        for (int x = c.getX() - r >> 4; x <= c.getX() + r >> 4; x++) for (int z = c.getZ() - r >> 4; z <= c.getZ() + r >> 4; z++) {
            LongOpenHashSet set = chunks.get(ChunkPos.asLong(x, z));
            if (set == null) continue;
            for (long l : set) if (BlockPos.of(l).closerThan(c, r)) out.add(nodes.get(l));
        }
        return out;
    }

    /** Un bloc a pu disparaître sans prévenir (copie de monde, WorldEdit) : on oublie ce qui n'existe plus. */
    public void check(LevelChunk chunk) {
        LongOpenHashSet set = chunks.get(chunk.getPos().toLong());
        if (set == null || set.isEmpty()) return;
        for (long l : set.toLongArray()) {
            BlockPos p = BlockPos.of(l);
            Node n = nodes.get(l);
            var s = chunk.getBlockState(p);
            boolean ok = n.kind == Node.Kind.FURNITURE ? !s.isAir() : s.getBlock() instanceof GridBlock g && g.kind() == n.kind;
            if (!ok) remove(p);
        }
    }

    // ---------------------------------------------------------------- sauvegarde

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        List<Long> cables = new ArrayList<>();
        List<Byte> types = new ArrayList<>();
        for (Node n : nodes.values()) {
            if (n.kind == Node.Kind.CABLE) {
                cables.add(n.pos);
                types.add((byte) n.cable.ordinal());
                continue;
            }
            CompoundTag t = new CompoundTag();
            t.putLong("p", n.pos);
            t.putString("k", n.kind.name());
            t.putByte("f", (byte) n.faces);
            t.putDouble("w", n.watts);
            if (n.energy != 0) t.putDouble("e", n.energy);
            if (n.capacity != Solver.BATTERY_WH) t.putDouble("m", n.capacity);
            if (n.sky) t.putBoolean("s", true);
            if (n.panel != Node.NONE) {
                t.putLong("t", n.panel);
                t.putByte("c", (byte) n.circuit);
            }
            if (!n.lines.isEmpty()) t.putLongArray("l", new ArrayList<>(n.lines));
            if (!n.name.isEmpty()) t.putString("n", n.name);
            if (n.live) t.putDouble("v", n.volts);
            if (n.board != null) t.put("b", board(n.board));
            if (n.in != 0) t.putByte("i", (byte) n.in);
            list.add(t);
        }
        tag.put("nodes", list);
        ListTag log = new ListTag();
        log.addAll(incidents);
        tag.put("incidents", log);
        tag.putLongArray("cables", cables);
        tag.putByteArray("types", types);
        return tag;
    }

    private static CompoundTag board(Panel b) {
        CompoundTag t = new CompoundTag();
        t.put("main", breaker(b.main));
        ListTag l = new ListTag();
        for (Panel.Breaker c : b.circuits) l.add(breaker(c));
        t.put("circuits", l);
        t.putInt("price", b.price);
        t.putDouble("quota", b.quota);
        t.putDouble("index", b.index);
        t.putBoolean("remote", b.remote);
        return t;
    }

    private static CompoundTag breaker(Panel.Breaker b) {
        CompoundTag t = new CompoundTag();
        t.putString("n", b.name);
        t.putInt("a", b.amps);
        t.putBoolean("on", b.on);
        t.putBoolean("tr", b.tripped);
        if (b.tripped) t.putDouble("pk", b.peak);
        return t;
    }

    private static void breaker(Panel.Breaker b, CompoundTag t) {
        b.name = t.getString("n");
        b.amps = Math.max(1, t.getInt("a"));
        b.on = t.getBoolean("on");
        b.tripped = t.getBoolean("tr");
        b.peak = t.getDouble("pk");
    }

    private static Grid load(ServerLevel level, CompoundTag tag) {
        Grid g = new Grid(level);
        long[] cables = tag.getLongArray("cables");
        byte[] types = tag.getByteArray("types");
        for (int i = 0; i < cables.length; i++) {
            Node n = new Node(cables[i], Node.Kind.CABLE, 63);
            n.cable = CableType.values()[i < types.length ? Math.min(types[i], CableType.values().length - 1) : 0];
            g.add(n);
        }
        for (Tag x : tag.getList("nodes", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            Node n;
            try {
                n = new Node(t.getLong("p"), Node.Kind.valueOf(t.getString("k")), t.getByte("f") & 63);
            } catch (IllegalArgumentException e) {
                continue;
            }
            n.watts = t.getDouble("w");
            n.energy = t.getDouble("e");
            if (t.contains("m")) n.capacity = t.getDouble("m");
            n.sky = t.getBoolean("s");
            if (t.contains("t")) {
                n.panel = t.getLong("t");
                n.circuit = Math.max(0, Math.min(Panel.CIRCUITS - 1, t.getByte("c")));
            }
            for (long l : t.getLongArray("l")) n.lines.add(l);
            n.name = t.getString("n");
            n.in = t.getByte("i") & 63;
            if (t.contains("v")) {
                n.volts = t.getDouble("v");
                n.live = true;
            }
            if (n.board != null && t.contains("b")) {
                CompoundTag b = t.getCompound("b");
                breaker(n.board.main, b.getCompound("main"));
                if (b.contains("price")) n.board.price = b.getInt("price");
                n.board.quota = b.getDouble("quota");
                n.board.index = b.getDouble("index");
                n.board.remote = b.getBoolean("remote");
                ListTag l = b.getList("circuits", Tag.TAG_COMPOUND);
                for (int i = 0; i < Math.min(l.size(), Panel.CIRCUITS); i++) breaker(n.board.circuits[i], l.getCompound(i));
            }
            g.add(n);
        }
        for (Tag i : tag.getList("incidents", Tag.TAG_COMPOUND)) g.incidents.add((CompoundTag) i);
        for (Node n : g.nodes.values()) g.link(n);
        g.pending.addAll(g.nodes.values());
        return g;
    }
}

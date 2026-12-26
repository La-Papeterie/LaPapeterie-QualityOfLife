package com.electricity.block;

import com.electricity.ElectricityMod;
import com.electricity.grid.Grid;
import com.electricity.grid.Node;
import com.electricity.grid.PowerUser;
import com.electricity.grid.Solver;
import com.electricity.item.Bulb;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Luminaire : ampoule vissée, réglages, alimentation et connexion à la box. */
public class LampBlockEntity extends Synced implements PowerUser, com.electricity.maison.Connecte {
    /** Luminaires chargés côté serveur (recherche par le téléphone). */
    public static final Set<GlobalPos> LOADED = ConcurrentHashMap.newKeySet();
    public static final int MIN_K = 2000, MAX_K = 6500, MAX_FADE = 400;

    public Bulb bulb = Bulb.NONE;
    public boolean on = true, colored;
    public int bri = 100, rgb = 0xFF8A3C, kelvin = 2700;
    public String name = "", room = "";
    /** Durées d'allumage et d'extinction, en ticks (ampoule connectée). */
    public int fadeIn = 8, fadeOut = 8;
    /** Rampe en cours : flux au départ et à l'arrivée, début (heure du monde) et durée en ticks (0 : aucune). */
    private float from, to;
    private long start;
    private int ticks;
    /** Salle de cinéma qui commande la lampe : son ordinateur, la zone (0 salle, 1 allées) et le niveau demandé. */
    public BlockPos cinema;
    public int zone;
    public float dim = 1;
    /** Lampes dont la rampe avance (serveur). */
    private static final Set<LampBlockEntity> FADING = new java.util.LinkedHashSet<>();
    /** Box Wi-Fi à laquelle l'ampoule est associée (0 : aucune) et génération de sa clé. */
    public long box;
    public int gen;
    /** Prise où la lampe est branchée (0 : aucune). */
    public long outlet;
    private double cable, plug;
    /** Joueurs qui ont ouvert l'écran par un vrai clic : eux seuls peuvent régler la lampe (zones protégées). */
    private final Set<java.util.UUID> users = new java.util.HashSet<>();
    /** Tension reçue, connue du client. */
    public int volts;

    public LampBlockEntity(BlockPos pos, BlockState state) {
        this(ElectricityMod.LAMP_ENTITY, pos, state);
    }

    protected LampBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        if (style().strip()) bulb = Bulb.LED; // LED intégrées
        if (style() == LampStyle.LED_STEP) zone = 1;
    }

    public LampStyle style() { return ((LampBlock) getBlockState().getBlock()).style; }

    /** Nombre d'ampoules à visser. */
    public int bulbs() { return style().bulbs; }

    /** Apparence transmise au modèle du chunk. */
    public record Look(Bulb bulb, boolean lit, int rgb, float power) {}

    // ---------------------------------------------------------------- box
    @Override public boolean connectable() { return bulb.smart; }
    @Override public BlockPos place() { return worldPosition; }
    @Override public String genre() { return "lamp"; }
    @Override public long box() { return box; }
    @Override public int gen() { return gen; }
    @Override public String groupe() { return room; }
    @Override public boolean alimente() { return volts >= Solver.MIN_VOLTS; }
    @Override public boolean principal() { return first(); }
    @Override public void regle(CompoundTag t) { apply(t); }

    @Override
    public void associe(long box, int gen) {
        for (LampBlockEntity l : run()) {
            l.box = box;
            l.gen = gen;
            l.sync();
        }
    }

    @Override
    public CompoundTag info() {
        CompoundTag c = new CompoundTag();
        c.putString("style", style().id);
        c.putString("name", name);
        c.putString("room", room);
        c.putBoolean("on", on);
        c.putBoolean("colored", colored);
        c.putInt("bri", bri);
        c.putInt("rgb", rgb);
        c.putInt("k", kelvin);
        c.putInt("fi", fadeIn);
        c.putInt("fo", fadeOut);
        if (cinema != null) c.putInt("dim", Math.round(dim * 100));
        return c;
    }

    public boolean live() { return bulb != Bulb.NONE && volts >= Solver.MIN_VOLTS; }

    public boolean lit() { return power() > 0; }

    /** Couleur émise, sans l'intensité. */
    public int color() {
        if (bulb == Bulb.LED) return colored ? rgb : Bulb.white(kelvin);
        // Sous-alimenté ou baissé, un filament rougit.
        return Bulb.white((int) (bulb.kelvin * Math.min(1, (0.55 + 0.45 * volts / Solver.VOLTS) * (0.75 + 0.25 * flux(0)))));
    }

    /** Flux lumineux relatif, de 0 à 1. */
    public float power() { return power(0); }

    /** partial : avancement dans le tick, pour un fondu lisse à l'écran. */
    public float power(float partial) {
        if (!live()) return 0;
        float p = flux(partial);
        return bulb == Bulb.LED ? p : (float) (p * Math.min(1, Math.pow(volts / Solver.VOLTS, 3.4)));
    }

    /** Position dans la rampe. L'œil est logarithmique : on avance à pas égaux de clarté perçue, pas de flux. */
    private float flux(float partial) {
        if (ticks <= 0 || level == null) return to;
        double t = Math.max(0, Math.min(1, (level.getGameTime() - start + partial) / (double) ticks));
        t = t * t * (3 - 2 * t);
        return (float) Math.pow(Math.pow(from, 0.4) * (1 - t) + Math.pow(to, 0.4) * t, 2.5);
    }

    /** Flux voulu par les réglages, l'interrupteur et la salle de cinéma. */
    private float goal() {
        if (bulb == Bulb.NONE || !on) return 0;
        float p = bulb.smart ? bri / 100F : 1;
        return cinema == null ? p : p * (float) Math.pow(dim, 2.5);
    }

    /** Durée du fondu ; un filament met un instant à chauffer. */
    private int fade(boolean in) { return bulb.smart ? in ? fadeIn : fadeOut : in ? 3 : 4; }

    public Object getRenderData() { return new Look(bulb, lit(), color(), power()); }

    /** Puissance demandée (W). */
    public double watts() {
        float p = ticks > 0 ? Math.max(from, to) : to;
        if (bulb == Bulb.NONE || p <= 0) return 0;
        // Ruban : 5 W par mètre.
        double max = style().strip() ? 5 : bulb.watts;
        return (bulb == Bulb.LED ? 0.5 + (max - 0.5) * p : max * Math.pow(p, 0.6)) * bulbs();
    }

    @Override
    public void onPower(Node n) {
        cable = n.live ? n.volts : 0;
        refresh();
    }

    /** Tension venue de la prise. */
    public void plugged(double v) {
        if (Math.abs(plug - v) < 2 && (v == 0) == (plug == 0)) return;
        plug = v;
        refresh();
    }

    /** Lampe à poser : sa prise a pu être enlevée pendant qu'elle était déchargée. */
    public void checkOutlet() {
        BlockPos o = BlockPos.of(outlet);
        if (outlet == 0 || !level.isLoaded(o) || level.getBlockEntity(o) instanceof OutletBlockEntity be && be.lamps.contains(worldPosition.asLong())) return;
        outlet = 0;
        plug = 0;
        refresh();
    }

    /** À appeler après tout changement : demande de puissance, lumière du bloc, joueurs. */
    public void refresh() { refresh(4); }

    /** duration : temps, en ticks, pour rejoindre le nouveau niveau. */
    public void refresh(int duration) {
        if (!(level instanceof ServerLevel)) return;
        boolean was = live();
        volts = (int) Math.round(Math.max(cable, plug));
        float goal = goal();
        if (!live() || duration <= 0 && goal != to) {
            from = to = goal;
            ticks = 0;
        } else if (goal != to || !was) {
            // Le courant revient : l'ampoule s'allume avec son propre fondu.
            from = was ? flux(0) : 0;
            to = goal;
            start = level.getGameTime();
            ticks = was ? duration : fade(true);
            if (ticks > 0) FADING.add(this);
        }
        show();
        sync();
    }

    /** Demande de puissance et lumière du bloc, au point où en est la rampe. */
    private void show() {
        Grid.of((ServerLevel) level).watts(worldPosition, outlet == 0 ? watts() : 0);
        float p = power();
        int light = p <= 0 ? 0 : Math.max(1, Math.round(15 * (float) Math.pow(p, 0.4)));
        BlockState s = getBlockState(), now = shown(s, light);
        if (s != now) level.setBlock(worldPosition, now, 2 | 16);
    }

    /** État du bloc pour cette lumière. */
    protected BlockState shown(BlockState s, int light) { return s.setValue(LampBlock.LEVEL, light); }

    /** Fait avancer les fondus : la lumière du bloc suit par paliers, l'écran des joueurs calcule le reste. */
    public static void tick(ServerLevel sl) {
        for (LampBlockEntity l : FADING.toArray(LampBlockEntity[]::new)) if (l.level == sl) {
            long t = sl.getGameTime() - l.start;
            // Heure du monde reculée (commande time ou copie) : on finit tout de suite.
            boolean end = l.isRemoved() || l.ticks <= 0 || t >= l.ticks || t < 0;
            if (end) {
                FADING.remove(l);
                l.ticks = 0;
                l.from = l.to;
            }
            if (l.isRemoved() || !end && t % 3 != 0) continue;
            l.show();
            if (end) l.sync();
        }
    }

    public static void clear() {
        LOADED.clear();
        com.electricity.maison.Connecte.LOADED.clear();
        FADING.clear();
    }

    /** Niveau demandé par la salle de cinéma. */
    public void follow(float level, int duration) {
        if (dim == level) return;
        dim = level;
        refresh(duration);
    }

    /** Rattache la lampe à une salle, ou la libère (null). */
    public void join(BlockPos pc) {
        cinema = pc;
        dim = 1;
        refresh(10);
    }

    /** Ligne d'un ruban : lui et ceux qui se touchent ; une autre lampe est seule. */
    public java.util.List<LampBlockEntity> run() {
        java.util.List<LampBlockEntity> out = new java.util.ArrayList<>(java.util.List.of(this));
        if (!style().strip()) return out;
        for (int i = 0; i < out.size() && out.size() < 256; i++) for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
            BlockPos p = out.get(i).worldPosition.relative(d);
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof LampBlockEntity l && l.style() == style() && !out.contains(l)) out.add(l);
        }
        return out;
    }

    /** Un seul ruban parle pour sa ligne : celui de plus petite position. */
    public boolean first() {
        if (!style().strip()) return true;
        for (LampBlockEntity l : run()) if (l.worldPosition.asLong() < worldPosition.asLong()) return false;
        return true;
    }

    /** Un ruban posé au bout d'une ligne en prend les réglages. */
    public void copy(LampBlockEntity o) {
        CompoundTag t = new CompoundTag();
        o.saveAdditional(t);
        for (String k : new String[]{"volts", "cable", "plug", "from", "to", "start", "ticks"}) t.remove(k);
        load(t);
        refresh();
    }

    public void open(net.minecraft.server.level.ServerPlayer p) {
        users.add(p.getUUID());
        CompoundTag t = new CompoundTag();
        t.putLong("pos", worldPosition.asLong());
        com.electricity.net.Net.toPlayer(p, "lamp", t);
    }

    public boolean allows(net.minecraft.server.level.ServerPlayer p) { return users.contains(p.getUUID()) && p.distanceToSqr(worldPosition.getCenter()) < 64; }

    public void setOn(boolean on) {
        for (LampBlockEntity l : run()) if (l.on != on) {
            l.on = on;
            l.refresh(l.fade(on));
        }
    }

    /** Réglages venus d'un écran ou du téléphone ; seuls les champs présents changent. Une ligne de rubans change d'un bloc. */
    public void apply(CompoundTag t) { for (LampBlockEntity l : run()) l.applyOne(t); }

    private void applyOne(CompoundTag t) {
        boolean was = on;
        if (t.contains("on")) on = t.getBoolean("on");
        if (bulb.smart) {
            if (t.contains("fi")) fadeIn = Math.max(0, Math.min(MAX_FADE, t.getInt("fi")));
            if (t.contains("fo")) fadeOut = Math.max(0, Math.min(MAX_FADE, t.getInt("fo")));
            if (t.contains("bri")) bri = Math.max(1, Math.min(100, t.getInt("bri")));
            if (t.contains("rgb")) {
                rgb = t.getInt("rgb") & 0xFFFFFF;
                colored = true;
            }
            if (t.contains("k")) {
                kelvin = Math.max(MIN_K, Math.min(MAX_K, t.getInt("k")));
                colored = false;
            }
        }
        if (t.contains("name")) name = cut(t.getString("name"));
        if (t.contains("room")) room = cut(t.getString("room"));
        refresh(was == on ? 4 : fade(on));
    }

    private static String cut(String s) {
        s = s.strip();
        return s.length() > 24 ? s.substring(0, 24) : s;
    }

    /** Position de la source lumineuse dans le monde. */
    public net.minecraft.world.phys.Vec3 focus() {
        LampStyle st = style();
        double x = st.lx - 0.5, z = st.lz - 0.5, t;
        for (int i = getBlockState().getValue(DeviceBlock.FACING).get2DDataValue(); i != 2; i = (i + 3) % 4) { // nord = 2
            t = x;
            x = -z;
            z = t;
        }
        // Sur une dalle ou un escalier, la bande de marche éclaire sous le niveau de son bloc.
        double down = st == LampStyle.LED_STEP && getBlockState().getValue(StripBlock.BASE) > 0 ? 0.45 : 0;
        return new net.minecraft.world.phys.Vec3(worldPosition.getX() + 0.5 + x, worldPosition.getY() + st.ly - down, worldPosition.getZ() + 0.5 + z);
    }

    @Override
    public void setLevel(Level l) {
        super.setLevel(l);
        if (l.isClientSide) return;
        LOADED.add(GlobalPos.of(l.dimension(), worldPosition));
        com.electricity.maison.Connecte.LOADED.add(GlobalPos.of(l.dimension(), worldPosition));
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level == null || level.isClientSide) return;
        LOADED.remove(GlobalPos.of(level.dimension(), worldPosition));
        com.electricity.maison.Connecte.LOADED.remove(GlobalPos.of(level.dimension(), worldPosition));
    }

    /** Au chargement : reprend la tension du réseau, qui a pu changer entre-temps. */
    public void loaded(Node n) {
        double v = n.live ? n.volts : 0;
        if ((v > 0) != (cable > 0) || Math.abs(v - cable) > 4) {
            cable = v;
            refresh();
        }
        if (ticks > 0) FADING.add(this);
        if (cinema != null && !com.electricity.compat.Cinema.exists(level, cinema)) join(null);
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putInt("bulb", bulb.ordinal());
        t.putBoolean("on", on);
        t.putBoolean("colored", colored);
        t.putInt("bri", bri);
        t.putInt("rgb", rgb);
        t.putInt("k", kelvin);
        t.putString("name", name);
        t.putString("room", room);
        t.putLong("box", box);
        t.putInt("gen", gen);
        t.putLong("outlet", outlet);
        t.putInt("fi", fadeIn);
        t.putInt("fo", fadeOut);
        t.putFloat("from", from);
        t.putFloat("to", to);
        t.putLong("start", start);
        t.putInt("ticks", ticks);
        if (cinema != null) t.putLong("cine", cinema.asLong());
        t.putInt("zone", zone);
        t.putFloat("dim", dim);
        t.putInt("volts", volts);
        t.putDouble("cable", cable);
        t.putDouble("plug", plug);
    }

    @Override
    public void load(CompoundTag t) {
        bulb = style().strip() ? Bulb.LED : Bulb.of(t.getInt("bulb"));
        on = !t.contains("on") || t.getBoolean("on");
        colored = t.getBoolean("colored");
        bri = t.contains("bri") ? t.getInt("bri") : 100;
        if (t.contains("rgb")) rgb = t.getInt("rgb");
        if (t.contains("k")) kelvin = t.getInt("k");
        name = t.getString("name");
        room = t.getString("room");
        box = t.getLong("box");
        gen = t.getInt("gen");
        outlet = t.getLong("outlet");
        if (t.contains("fi")) fadeIn = t.getInt("fi");
        if (t.contains("fo")) fadeOut = t.getInt("fo");
        cinema = t.contains("cine") ? BlockPos.of(t.getLong("cine")) : null;
        if (t.contains("zone")) zone = t.getInt("zone");
        dim = t.contains("dim") ? t.getFloat("dim") : 1;
        start = t.getLong("start");
        ticks = t.getInt("ticks");
        // Lampe d'avant les fondus : déjà à son niveau.
        to = t.contains("to") ? t.getFloat("to") : goal();
        from = t.contains("to") ? t.getFloat("from") : to;
        volts = t.getInt("volts");
        cable = t.getDouble("cable");
        plug = t.getDouble("plug");
        super.load(t);
    }
}

package com.electricity.compat;

import com.electricity.ElectricityMod;
import com.electricity.block.DeviceBlock;
import com.electricity.block.LampBlockEntity;
import com.electricity.block.LampStyle;
import com.electricity.block.StripBlock;
import com.electricity.grid.Solver;
import com.electricity.item.Bulb;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Salles de cinéma de Quality of Life : nos luminaires suivent la régie (séance, pause, générique), en restant alimentés par le réseau.
 * Leur ordinateur les montre dans son logiciel de gestion comme ses propres lampes de cinéma.
 */
public final class Cinema {
    public static final boolean LOADED = true;
    /** Lampes de cinéma de Quality of Life et le luminaire qui peut remplacer chacune. */
    private static final Map<String, LampStyle> OLD = Map.of("cinema_led_step", LampStyle.LED_STEP, "cinema_led_cornice", LampStyle.LED_CORNICE, "cinema_sconce", LampStyle.WALL_CYLINDER, "cinema_downlight", LampStyle.CEILING_SPOT);

    private Cinema() {}

    private static boolean old(ResourceLocation id) { return id.getNamespace().equals("multimedia") && OLD.containsKey(id.getPath()); }

    /** Cet ordinateur gère-t-il une salle ? Vrai aussi si son chunk n'est pas chargé : dans le doute, la lampe garde sa salle. */
    public static boolean exists(Level level, BlockPos pc) { return LOADED && (!level.isLoaded(pc) || Room.of(level.getBlockEntity(pc)) != null); }

    public static boolean computer(BlockEntity be) { return LOADED && Room.of(be) != null; }

    /** Lampe qu'on vient de poser : elle rejoint la salle où elle est. Un ruban suffit près de l'ordinateur, une autre lampe doit être devant l'écran. */
    public static void placed(Level level, LampBlockEntity lamp) {
        BlockPos pc = LOADED ? Room.at(level, lamp.getBlockPos(), !lamp.style().strip()) : null;
        if (pc != null) link(level, pc, lamp);
    }

    public static boolean near(BlockPos pc, BlockPos p) { return LOADED && Room.near(pc, p); }

    /** Relie à la salle une lampe, ou toute sa ligne de rubans. */
    public static void link(Level level, BlockPos pc, LampBlockEntity lamp) {
        for (LampBlockEntity l : lamp.run()) l.join(pc.immutable());
        Room.follow(level, pc, lamp.run());
    }

    private static List<LampBlockEntity> lamps(Level level, BlockPos pc) {
        List<LampBlockEntity> out = new ArrayList<>();
        for (GlobalPos g : LampBlockEntity.LOADED) if (g.dimension() == level.dimension() && Room.near(pc, g.pos()) && level.isLoaded(g.pos()) && level.getBlockEntity(g.pos()) instanceof LampBlockEntity l) out.add(l);
        return out;
    }

    // ---------------------------------------------------------------- appelé par la régie (compat.mixin.CinemaServerMixin)

    /** Toutes les 8 ticks : les lampes de la salle prennent le niveau de l'étape en cours. */
    public static void follow(ServerLevel level, BlockPos pc) { Room.follow(level, pc, lamps(level, pc)); }

    /** L'ordinateur est retiré : ses lampes redeviennent libres. */
    public static void release(Level level, BlockPos pc) { for (LampBlockEntity l : lamps(level, pc)) if (pc.equals(l.cinema)) l.join(null); }

    /** Bouton « Relier toutes les lampes de la salle » : celles posées dedans, et celles que la mauvaise salle commandait. */
    public static int detect(Level level, BlockPos pc) {
        int n = 0;
        for (LampBlockEntity l : lamps(level, pc)) {
            BlockPos to = Room.wanted(level, pc, l);
            if (to == null) continue;
            link(level, to, l);
            n++;
        }
        return n;
    }

    /** Demande du logiciel de gestion, déjà autorisée. Faux si elle ne concerne pas un de nos luminaires. */
    public static boolean device(Level level, BlockPos pc, String action, JsonObject j) {
        BlockPos p = BlockPos.of(j.get("d").getAsLong());
        if (!Room.near(pc, p) || !level.isLoaded(p) || !(level.getBlockEntity(p) instanceof LampBlockEntity lamp)) return false;
        var t = new net.minecraft.nbt.CompoundTag();
        switch (action) {
            case "link" -> {
                if (j.get("on").getAsBoolean()) link(level, pc, lamp);
                else for (LampBlockEntity l : lamp.run()) l.join(null);
            }
            case "dname" -> t.putString("name", j.get("v").getAsString());
            case "light" -> {
                // Réglage d'un groupe : seul ce qui change est envoyé.
                if (j.has("z")) {
                    for (LampBlockEntity l : lamp.run()) {
                        l.zone = Math.max(0, Math.min(Room.GROUPS - 1, j.get("z").getAsInt()));
                        l.refresh();
                    }
                    if (pc.equals(lamp.cinema)) Room.follow(level, pc, lamp.run());
                }
                if (j.has("t")) t.putInt("bri", j.get("t").getAsInt());
                if (j.has("rgb")) {
                    int rgb = j.get("rgb").getAsInt() & 0xFFFFFF, k = Bulb.kelvin(rgb);
                    // Pour une seule lampe, la page renvoie toujours la couleur, même quand on ne touche qu'à l'intensité.
                    if (rgb != lamp.color()) t.putInt(k > 0 ? "k" : "rgb", k > 0 ? k : rgb);
                }
            }
            default -> {}
        }
        if (!t.isEmpty()) lamp.apply(t);
        return true;
    }

    // ---------------------------------------------------------------- logiciel de gestion, côté joueur

    /** Ajoute nos luminaires à la liste « Lampes » : ceux de la salle, et les quarante plus proches hors de toute salle. Jamais ceux d'une autre. */
    public static void list(Iterable<LampBlockEntity> loaded, BlockPos pc, JsonArray lights) {
        List<LampBlockEntity> all = new ArrayList<>();
        for (LampBlockEntity l : loaded) if (!l.isRemoved() && Room.near(pc, l.getBlockPos()) && l.first()) all.add(l);
        // Ordre fixe : une ligne ne bouge pas sous la souris quand on relie ou retire une lampe.
        all.sort(Comparator.comparingDouble((LampBlockEntity l) -> l.getBlockPos().distSqr(pc)).thenComparingLong(l -> l.getBlockPos().asLong()));
        int free = 0;
        for (LampBlockEntity l : all) {
            int place = Room.place(l, pc);
            if (place == Room.ELSEWHERE || place == Room.AWAY && ++free > 40) continue;
            BlockPos p = l.getBlockPos();
            String name = l.name.isEmpty() ? l.getBlockState().getBlock().getName().getString() : l.name;
            if (l.bulb == Bulb.NONE) name += " · sans ampoule";
            else if (l.volts < Solver.MIN_VOLTS) name += " · pas de courant";
            JsonObject o = new JsonObject();
            o.addProperty("d", Long.toString(p.asLong()));
            o.addProperty("at", p.getX() + ", " + p.getY() + ", " + p.getZ());
            o.addProperty("in", pc.equals(l.cinema));
            o.addProperty("out", place == Room.AWAY);
            o.addProperty("other", Room.other(pc, l.cinema));
            o.addProperty("k", "LAMP");
            o.addProperty("z", l.zone);
            o.addProperty("t", l.bulb.smart ? l.bri : 100);
            o.addProperty("rgb", l.color());
            o.addProperty("n", name);
            lights.add(o);
        }
    }

    // ---------------------------------------------------------------- anciennes lampes posées

    /** La mallette change une ancienne lampe de cinéma en notre luminaire, avec sa salle, sa zone et sa couleur. */
    public static boolean convert(ServerLevel level, BlockPos pos, BlockState s) {
        LampStyle style = LOADED ? OLD.get(BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath()) : null;
        if (style == null || !old(BuiltInRegistries.BLOCK.getKey(s.getBlock()))) return false;
        Room.convert(level, pos, s, style);
        return true;
    }

    public static boolean isOld(BlockState s) { return LOADED && old(BuiltInRegistries.BLOCK.getKey(s.getBlock())); }

    /** Seul endroit qui touche aux classes du cinéma. */
    private static final class Room {
        static com.cinematv.cinema.CinemaRoom of(BlockEntity be) { return be instanceof com.cinematv.block.ClubDeviceBlockEntity c && c.cinema != null && c.cinema.enabled ? c.cinema : null; }

        static boolean near(BlockPos pc, BlockPos p) {
            int r = com.cinematv.cinema.CinemaServer.RANGE;
            return Math.abs(p.getX() - pc.getX()) <= r && Math.abs(p.getZ() - pc.getZ()) <= r && Math.abs(p.getY() - pc.getY()) <= com.cinematv.cinema.CinemaServer.RANGE_Y;
        }

        static final int GROUPS = com.cinematv.cinema.CinemaRoom.GROUPS, AWAY = 1, ELSEWHERE = 2;

        static BlockPos at(Level level, BlockPos p, boolean hall) { return com.cinematv.cinema.CinemaServer.roomAt(level, p, hall); }

        /** Salle que devrait avoir la lampe, ou null si rien ne change. */
        static BlockPos wanted(Level level, BlockPos pc, LampBlockEntity l) { return com.cinematv.cinema.CinemaServer.wanted(level, pc, l.getBlockPos(), l.cinema); }

        // Côté joueur seulement
        static int place(LampBlockEntity l, BlockPos pc) { return com.cinematv.client.gui.CinemaScreen.place(l.getLevel(), pc, l.getBlockPos(), l.cinema); }

        static String other(BlockPos pc, BlockPos cinema) { return com.cinematv.client.gui.CinemaScreen.other(pc, cinema); }

        static void follow(Level level, BlockPos pc, List<LampBlockEntity> lamps) {
            var r = of(level.getBlockEntity(pc));
            if (r == null) return;
            // Même arrivée que le fondu de la salle : la lampe ne reçoit qu'un ordre par étape.
            int left = (int) Math.max(4, (r.fadeAt + r.fadeMs - System.currentTimeMillis()) / 50);
            for (LampBlockEntity l : lamps) if (pc.equals(l.cinema)) {
                l.zone = r.group(l.zone); // son groupe a pu être supprimé
                l.follow(r.to[l.zone] / 100F, left);
            }
        }

        static void convert(ServerLevel level, BlockPos pos, BlockState s, LampStyle style) {
            if (!(level.getBlockEntity(pos) instanceof com.cinematv.block.CinemaDeviceBlockEntity d)) return;
            BlockPos room = d.room;
            int zone = d.zone, trim = d.trim, rgb = d.rgb;
            BlockState n = ElectricityMod.LAMPS.get(style).defaultBlockState().setValue(DeviceBlock.FACING, s.getValue(com.cinematv.block.CinemaDeviceBlock.FACING));
            if (n.hasProperty(StripBlock.BASE)) n = n.setValue(StripBlock.BASE, s.getValue(com.cinematv.block.CinemaDeviceBlock.BASE));
            level.setBlock(pos, n, 3);
            if (!(level.getBlockEntity(pos) instanceof LampBlockEntity l)) return;
            l.bulb = Bulb.LED;
            l.zone = zone;
            l.bri = Math.max(1, trim);
            int k = Bulb.kelvin(rgb);
            l.colored = k == 0;
            if (k > 0) l.kelvin = k;
            else l.rgb = rgb;
            if (room != null && exists(level, room)) link(level, room, l);
            else l.refresh();
        }
    }
}

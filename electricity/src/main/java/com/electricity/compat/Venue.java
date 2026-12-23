package com.electricity.compat;

import com.cinematv.block.ClubDeviceBlock;
import com.cinematv.block.ClubDeviceBlockEntity;
import com.cinematv.block.NamedDevice;
import com.cinematv.block.StageLightBlock;
import com.cinematv.cinema.CinemaRoom;
import com.cinematv.cinema.CinemaServer;
import com.cinematv.client.cinema.CinemaClient;
import com.cinematv.network.ConfigureDevicePacket;
import com.cinematv.network.ModNetwork;
import com.google.gson.JsonObject;
import com.minephone.client.ClientBiz;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Salles de cinéma et éclairage de boîte de nuit autour de la box, pour le téléphone de leur gérant.
 * Les ordres passent par les paquets de l'ordinateur de gestion : c'est le serveur du cinéma qui les autorise.
 */
final class Venue {
    static final String[] PHASES = {"Ouverte", "Avant film", "Film", "Générique", "Pause"}, MODES = {"Basses", "Rythme", "Fixe", "Voix"};
    private static final int RANGE = 48;

    static final class Room {
        final BlockPos pos;
        final String name;
        final int phase;
        final int[] level;
        final boolean curtain, auto;

        Room(ClubDeviceBlockEntity c) {
            CinemaRoom r = c.cinema;
            pos = c.getBlockPos();
            name = CinemaClient.roomName(c);
            phase = r.phase.ordinal();
            // Le temps d'un glissement, la valeur du doigt ; ensuite celle de la salle.
            level = pos.equals(held) && System.currentTimeMillis() - sent < 900 ? wanted.clone() : r.to.clone();
            curtain = r.curtain;
            auto = r.auto;
        }
    }

    record Device(BlockPos pos, String name, boolean on, int color, int mode) {}

    private static BlockPos held;
    private static int[] wanted = {0, 0};
    private static long sent, seenAt;
    private static List<Device> seen = List.of();

    private Venue() {}

    static void open() {
        ClientBiz.request();
        seenAt = 0;
    }

    private static boolean near(BlockPos p, BlockPos box) {
        var me = Minecraft.getInstance().player;
        return me != null && p.distSqr(box) <= RANGE * RANGE && p.distToCenterSqr(me.position()) < 90 * 90;
    }

    /** Salles dont le joueur est l'un des gérants. */
    static List<Room> rooms(long box) {
        List<Room> out = new ArrayList<>();
        var level = Minecraft.getInstance().level;
        if (level == null) return out;
        for (BlockPos p : ClubDeviceBlockEntity.CLIENT_CINEMA)
            if (near(p, BlockPos.of(box)) && level.getBlockEntity(p) instanceof ClubDeviceBlockEntity c && c.cinema != null && c.cinema.enabled
                    && ClientBiz.of("cinema").stream().anyMatch(b -> b.getString("id").equals(c.cinema.company))) out.add(new Room(c));
        out.sort(Comparator.comparing(r -> r.pos.asLong()));
        return out;
    }

    /** Projecteurs, lasers, néons... si le joueur a une entreprise de boîte de nuit. */
    static List<Device> lights(long box) {
        var level = Minecraft.getInstance().level;
        if (level == null || ClientBiz.of("club").isEmpty()) return List.of();
        long now = System.currentTimeMillis();
        if (now < seenAt) return seen;
        seenAt = now + 400;
        List<Device> out = new ArrayList<>();
        for (var be : CinemaServer.around(level, BlockPos.of(box))) {
            BlockPos p = be.getBlockPos();
            BlockState s = be.getBlockState();
            boolean light = s.getBlock() instanceof StageLightBlock || s.getBlock() instanceof ClubDeviceBlock b && switch (b.kind) {
                case MOVING_HEAD, LASER, STROBE, DISCO_BALL, LED_FLOOR, NEON_SIGN, NEON_LOGO, NEON_TUBE, BAR_COUNTER, BAR_SHELF, GLASS_SHELF, UV_CANNON, DERBY_LIGHT, CEILING_LASER -> true;
                default -> false;
            };
            if (light && near(p, BlockPos.of(box))) out.add(new Device(p, NamedDevice.displayName(level, p), s.getValue(StageLightBlock.POWERED), s.getValue(StageLightBlock.COLOR), s.getValue(StageLightBlock.MODE).ordinal()));
        }
        out.sort(Comparator.comparing(Device::name).thenComparing(d -> d.pos.asLong()));
        return seen = out;
    }

    static int color(int dye) { return DyeColor.byId(dye).getFireworkColor(); }

    // ---------------------------------------------------------------- ordres

    /** Un curseur envoie au plus huit valeurs par seconde. */
    static boolean ready() { return System.currentTimeMillis() - sent > 125; }

    private static void send(Room r, String action, JsonObject j) {
        j.addProperty("a", action);
        CinemaClient.send(r.pos, j);
    }

    static void dim(Room r, int zone, int v) {
        wanted = r.level.clone();
        wanted[zone] = v;
        held = r.pos;
        sent = System.currentTimeMillis();
        JsonObject j = new JsonObject();
        j.addProperty("h", wanted[0]);
        j.addProperty("l", wanted[1]);
        j.addProperty("ms", 400);
        send(r, "dim", j);
    }

    static void flag(Room r, String action, boolean on) {
        JsonObject j = new JsonObject();
        j.addProperty("on", on);
        send(r, action, j);
    }

    static void scene(Room r, int phase) {
        held = null;
        JsonObject j = new JsonObject();
        j.addProperty("p", phase);
        send(r, "scene", j);
    }

    /** color ou mode négatif : inchangé. */
    static void set(List<Device> devices, int color, int mode, boolean on) {
        var level = Minecraft.getInstance().level;
        for (Device d : devices) {
            BlockState s = level.getBlockState(d.pos);
            if (!s.hasProperty(StageLightBlock.COLOR)) continue;
            ModNetwork.CHANNEL.sendToServer(new ConfigureDevicePacket(d.pos, color < 0 ? d.color : color, mode < 0 ? d.mode : mode, !s.hasProperty(ClubDeviceBlock.SYNC) || s.getValue(ClubDeviceBlock.SYNC), on));
        }
        seenAt = System.currentTimeMillis() + 250;
    }
}

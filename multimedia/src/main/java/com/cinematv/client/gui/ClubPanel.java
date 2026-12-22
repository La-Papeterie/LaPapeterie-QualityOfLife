package com.cinematv.client.gui;

import com.cinematv.block.ClubDeviceBlock;
import com.cinematv.block.ClubDeviceBlockEntity;
import com.cinematv.block.NamedDevice;
import com.cinematv.block.ScreenBlockEntity;
import com.cinematv.block.ShopBlockEntity;
import com.cinematv.block.StageLightBlock;
import com.cinematv.block.VideoScreenBlockEntity;
import com.cinematv.client.ClientHooks;
import com.cinematv.compat.EcoBar;
import com.cinematv.network.ConfigureDevicePacket;
import com.cinematv.network.ConfigureSpeakerPacket;
import com.cinematv.network.ModNetwork;
import com.cinematv.network.RenameDevicePacket;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Côté boîte de nuit du logiciel de gestion : appareils du lieu envoyés à la page, et réglages demandés par elle. */
final class ClubPanel {
    /** Rubrique d'un appareil : light, sound, screen, fx, cam, ticket, bar ; null = pas montré. */
    private static String group(BlockEntity be) {
        if (be instanceof ScreenBlockEntity || be instanceof VideoScreenBlockEntity) return "screen";
        if (EcoBar.isClub(be)) return "bar";
        if (be instanceof ShopBlockEntity) return "ticket";
        if (be.getBlockState().getBlock() instanceof StageLightBlock) return "light";
        if (!(be.getBlockState().getBlock() instanceof ClubDeviceBlock b)) return null;
        return switch (b.kind) {
            case SPEAKER, LINE_ARRAY, STAGE_MONITOR, ATMOS_SPEAKER, ATMOS_SUB, DJ_BOOTH -> "sound";
            case SMOKE_MACHINE, CONFETTI_CANNON, FLAME_MACHINE, PYRO_FOUNTAIN, CO2_JET -> "fx";
            case CAMERA, MONITOR -> "cam";
            case COMPUTER, CINEMA_COMPUTER -> null;
            default -> "light";
        };
    }

    /** Fenêtre de réglage détaillé de l'appareil, s'il en a une. */
    private static String detail(BlockEntity be) {
        if (be instanceof ScreenBlockEntity) return "Ouvrir l'écran";
        if (be instanceof VideoScreenBlockEntity) return "Taille et source";
        if (EcoBar.isClub(be)) return "Prix du bar";
        if (be instanceof ShopBlockEntity) return "Prix et entreprise";
        if (!(be.getBlockState().getBlock() instanceof ClubDeviceBlock b)) return "";
        return switch (b.kind) {
            case LASER, CEILING_LASER -> "Dessiner le laser";
            case SPEAKER, LINE_ARRAY, STAGE_MONITOR, ATMOS_SPEAKER, ATMOS_SUB -> "Égaliseur et effets";
            case DJ_BOOTH -> "Micro de la table";
            case NEON_SIGN, NEON_LOGO -> "Texte et logo";
            case CAMERA -> "Voir et orienter";
            case MONITOR -> "Choisir la caméra";
            default -> "";
        };
    }

    static JsonArray devices(Level level, BlockPos pc) {
        JsonArray out = new JsonArray();
        var all = com.cinematv.cinema.CinemaServer.around(level, pc);
        all.sort(java.util.Comparator.comparingLong(b -> b.getBlockPos().asLong()));
        for (BlockEntity be : all) {
            String g = group(be);
            if (g == null) continue;
            BlockPos p = be.getBlockPos();
            BlockState st = be.getBlockState();
            JsonObject o = new JsonObject();
            o.addProperty("d", Long.toString(p.asLong()));
            o.addProperty("g", g);
            o.addProperty("n", NamedDevice.displayName(level, p));
            o.addProperty("k", st.getBlock().getName().getString());
            o.addProperty("x", p.getX() - pc.getX());
            o.addProperty("z", p.getZ() - pc.getZ());
            o.addProperty("y", p.getY() - pc.getY());
            o.addProperty("open", detail(be));
            o.addProperty("ren", be instanceof NamedDevice);
            o.addProperty("on", be instanceof ScreenBlockEntity s ? s.isPowered() : !st.hasProperty(StageLightBlock.POWERED) || st.getValue(StageLightBlock.POWERED));
            o.addProperty("sw", be instanceof ScreenBlockEntity || st.hasProperty(StageLightBlock.POWERED));
            boolean speaker = be instanceof ClubDeviceBlockEntity c && c.kind().isSpeaker();
            if (st.hasProperty(StageLightBlock.COLOR) && !speaker) {
                o.addProperty("c", st.getValue(StageLightBlock.COLOR));
                o.addProperty("m", st.getValue(StageLightBlock.MODE).ordinal());
                if (st.hasProperty(ClubDeviceBlock.SYNC)) o.addProperty("s", st.getValue(ClubDeviceBlock.SYNC));
            }
            if (speaker) {
                ClubDeviceBlockEntity c = (ClubDeviceBlockEntity) be;
                o.addProperty("v", c.spkVolume);
                o.addProperty("f", c.fadeDist);
                JsonArray z = new JsonArray();
                for (int i : c.zone()) z.add(i);
                o.add("zone", z);
            }
            out.add(o);
        }
        return out;
    }

    static void handle(CinemaScreen screen, JsonObject j) {
        Minecraft mc = Minecraft.getInstance();
        for (JsonElement e : j.getAsJsonArray("d")) {
            BlockPos p = BlockPos.of(Long.parseLong(e.getAsString()));
            BlockEntity be = mc.level.getBlockEntity(p);
            if (be == null || group(be) == null) continue;
            switch (j.get("a").getAsString()) {
                case "c_cfg" -> configure(p, be, j);
                case "c_name" -> ModNetwork.CHANNEL.sendToServer(new RenameDevicePacket(p, NamedDevice.clean(j.get("v").getAsString())));
                case "c_spk" -> {
                    if (!(be instanceof ClubDeviceBlockEntity c) || !c.kind().isSpeaker()) break;
                    int[] z = c.zone();
                    if (j.has("zone")) for (int i = 0; i < 6; i++) z[i] = j.getAsJsonArray("zone").get(i).getAsInt();
                    ModNetwork.CHANNEL.sendToServer(new ConfigureSpeakerPacket(p, j.has("v") ? j.get("v").getAsInt() : c.spkVolume, z,
                            j.has("f") ? j.get("f").getAsInt() : c.fadeDist, c.speakerFx));
                }
                case "c_open" -> {
                    open(screen, p, be);
                    return;
                }
                default -> {}
            }
        }
    }

    private static void configure(BlockPos p, BlockEntity be, JsonObject j) {
        BlockState st = be.getBlockState();
        if (be instanceof ScreenBlockEntity s) {
            if (j.has("on")) ClientHooks.send(s, s.getUrl().isEmpty() && j.get("on").getAsBoolean() ? "https://www.youtube.com" : s.getUrl(),
                    s.getWidth(), s.getHeight(), s.getVolume(), j.get("on").getAsBoolean());
            return;
        }
        if (!st.hasProperty(StageLightBlock.COLOR)) return;
        ModNetwork.CHANNEL.sendToServer(new ConfigureDevicePacket(p,
                j.has("c") ? j.get("c").getAsInt() : st.getValue(StageLightBlock.COLOR),
                j.has("m") ? j.get("m").getAsInt() : st.getValue(StageLightBlock.MODE).ordinal(),
                j.has("s") ? j.get("s").getAsBoolean() : !st.hasProperty(ClubDeviceBlock.SYNC) || st.getValue(ClubDeviceBlock.SYNC),
                j.has("on") ? j.get("on").getAsBoolean() : st.getValue(StageLightBlock.POWERED)));
    }

    private static void open(CinemaScreen screen, BlockPos p, BlockEntity be) {
        Minecraft mc = Minecraft.getInstance();
        if (be instanceof ScreenBlockEntity) ClientHooks.openOs(p);
        else if (be instanceof VideoScreenBlockEntity) ClientHooks.openVideoScreen(p);
        else if (EcoBar.isClub(be) || be instanceof ShopBlockEntity) ClientHooks.openShopSettings(p);
        else if (be instanceof ClubDeviceBlockEntity c) switch (c.kind()) {
            case LASER, CEILING_LASER -> mc.setScreen(new LaserEditorScreen(screen, java.util.List.of(p)));
            case SPEAKER, LINE_ARRAY, STAGE_MONITOR, ATMOS_SPEAKER, ATMOS_SUB -> mc.setScreen(new SpeakerSoundScreen(screen, p));
            case DJ_BOOTH -> mc.setScreen(new MicSettingsScreen(screen, p));
            case NEON_SIGN, NEON_LOGO -> mc.setScreen(new NeonSignScreen(screen, p));
            case CAMERA -> mc.setScreen(new CameraViewScreen(java.util.List.of(p), 0));
            case MONITOR -> ClientHooks.openMonitor(p);
            default -> {}
        }
    }

    private ClubPanel() {}
}

package com.cinematv.block;

import com.cinematv.CinemaTV;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Réglages d'un équipement de salle : ordinateur qui le pilote, zone, intensité, couleur, taille du rideau. */
public class CinemaDeviceBlockEntity extends BlockEntity implements NamedDevice {
    public static final int WARM = 0xFFB870, MAX_SIZE = 34;

    /** Ordinateur de la salle, ou null (la lumière reste comme on l'a laissée). */
    public BlockPos room;
    /** Groupe de la salle : 0 = salle, 1 = allées, puis ceux du gérant. */
    public int zone;
    public int trim = 100, rgb = WARM;
    /** Rideau : largeur et hauteur ; 0 = celles de l'écran de la salle. */
    public int width, height;
    private String name = "";

    /** Côté client : niveau affiché (0..1), lissé d'une image à l'autre. */
    public float shown = -1;
    public long shownAt;
    /** Côté client : écran visé (projecteur, rideau), recherché de temps en temps. */
    public BlockPos screen;
    public long nextScreenCheck;

    public CinemaDeviceBlockEntity(BlockPos pos, BlockState st) {
        super(CinemaTV.CINEMA_BE.get(), pos, st);
        if (kind() == CinemaDeviceBlock.Kind.LED_STEP) zone = 1;
    }

    public CinemaDeviceBlock.Kind kind() {
        return getBlockState().getBlock() instanceof CinemaDeviceBlock b ? b.kind : CinemaDeviceBlock.Kind.DOWNLIGHT;
    }

    public void setRoom(BlockPos p) {
        room = p == null ? null : p.immutable();
        changed();
    }

    public void setLight(int zone, int trim, int rgb) {
        this.zone = zone;
        this.trim = trim;
        this.rgb = rgb;
        changed();
    }

    public void setSize(int w, int h) {
        width = Mth.clamp(w, 0, MAX_SIZE);
        height = Mth.clamp(h, 0, MAX_SIZE);
        changed();
    }

    @Override
    public String getDeviceName() {
        return name;
    }

    @Override
    public void setDeviceName(String n) {
        name = NamedDevice.clean(n);
        changed();
    }

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        if (room != null) t.putLong("Room", room.asLong());
        t.putInt("Zone", zone);
        t.putInt("Trim", trim);
        t.putInt("Rgb", rgb);
        t.putInt("W", width);
        t.putInt("H", height);
        if (!name.isEmpty()) t.putString("DevName", name);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        room = t.contains("Room") ? BlockPos.of(t.getLong("Room")) : null;
        zone = Mth.clamp(t.getInt("Zone"), 0, com.cinematv.cinema.CinemaRoom.GROUPS - 1);
        trim = Mth.clamp(t.getInt("Trim"), 0, 100);
        rgb = t.getInt("Rgb") & 0xFFFFFF;
        width = Mth.clamp(t.getInt("W"), 0, MAX_SIZE);
        height = Mth.clamp(t.getInt("H"), 0, MAX_SIZE);
        name = NamedDevice.clean(t.getString("DevName"));
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

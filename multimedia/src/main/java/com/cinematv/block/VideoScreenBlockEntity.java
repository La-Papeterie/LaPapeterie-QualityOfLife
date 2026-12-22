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
import net.minecraft.world.phys.AABB;

/** Données d'un "Screen" : taille de l'image et table DJ source (null = la plus proche). */
public class VideoScreenBlockEntity extends BlockEntity implements NamedDevice {
    public static final int MAX_SIZE = 32, IMAX_SIZE = 48;

    public int width = 6, height = 3;
    /** Courbure, 0 (plat) à 100 : les bords avancent vers le public. */
    public int curve;
    /** Rendu de l'image : noirs OLED, couleurs, netteté, fluidité, lueur. */
    public com.minephone.client.web.Look look = com.minephone.client.web.Look.PLAIN;

    public boolean imax() {
        return getBlockState().getBlock() instanceof ImaxScreenBlock;
    }

    public int maxSize() {
        return imax() ? IMAX_SIZE : MAX_SIZE;
    }

    /** Angle total de l'arc (rad) ; 0 : écran plat. */
    public float arc() {
        return (float) Math.toRadians(curve * 0.7);
    }

    public void setPicture(int curve, int oled, int vivid, int sharp, int glow, boolean smooth) {
        this.curve = Mth.clamp(curve, 0, 100);
        look = new com.minephone.client.web.Look(Mth.clamp(oled, 0, 100), Mth.clamp(vivid, 0, 100), Mth.clamp(sharp, 0, 100), smooth, Mth.clamp(glow, 0, 100));
        changed();
    }
    public BlockPos booth;
    private String deviceName = "";
    /** Côté client : table trouvée automatiquement (revérifiée de temps en temps). */
    public BlockPos autoBooth;
    public long nextAutoCheck;

    public VideoScreenBlockEntity(BlockPos pos, BlockState state) {
        super(CinemaTV.VIDEO_SCREEN_BE.get(), pos, state);
        if (imax()) {
            width = 24;
            height = 13;
            curve = 45;
            look = com.minephone.client.web.Look.IMAX;
        }
    }

    @Override
    public String getDeviceName() {
        return deviceName;
    }

    @Override
    public void setDeviceName(String name) {
        deviceName = NamedDevice.clean(name);
        changed();
    }

    public void configure(int w, int h, BlockPos booth) {
        width = Mth.clamp(w, 1, maxSize());
        height = Mth.clamp(h, 1, maxSize());
        this.booth = booth == null ? null : booth.immutable();
        changed();
    }

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("W", width);
        tag.putInt("H", height);
        tag.putInt("Curve", curve);
        tag.putIntArray("Look", new int[]{look.oled(), look.vivid(), look.sharp(), look.smooth() ? 1 : 0, look.glow()});
        if (booth != null) tag.putLong("Booth", booth.asLong());
        if (!deviceName.isEmpty()) tag.putString("DevName", deviceName);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        width = tag.contains("W") ? Mth.clamp(tag.getInt("W"), 1, maxSize()) : 6;
        height = tag.contains("H") ? Mth.clamp(tag.getInt("H"), 1, maxSize()) : 3;
        booth = tag.contains("Booth") ? BlockPos.of(tag.getLong("Booth")) : null;
        deviceName = NamedDevice.clean(tag.getString("DevName"));
        int[] l = tag.getIntArray("Look");
        if (l.length == 5) { // sinon : écran d'avant, ou à peine posé
            curve = Mth.clamp(tag.getInt("Curve"), 0, 100);
            look = new com.minephone.client.web.Look(Mth.clamp(l[0], 0, 100), Mth.clamp(l[1], 0, 100), Mth.clamp(l[2], 0, 100), l[3] != 0, Mth.clamp(l[4], 0, 100));
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(IMAX_SIZE / 2.0 + 1, 0, IMAX_SIZE / 2.0 + 1).expandTowards(0, IMAX_SIZE, 0);
    }
}

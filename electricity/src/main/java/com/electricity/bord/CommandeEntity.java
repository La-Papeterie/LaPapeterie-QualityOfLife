package com.electricity.bord;

import com.electricity.ElectricityMod;
import com.electricity.block.Synced;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Commande de bord. {@link Clearable} : Valkyrien Skies vide ainsi le pupitre avant de le déplacer, au lieu de répandre son contenu. */
public class CommandeEntity extends Synced implements Piece, Clearable {
    private final Lien lien = new Lien();
    /** Rangement du pupitre ; null pour les autres commandes. */
    final SimpleContainer coffre;
    private int regards;
    public boolean ouvert;

    public CommandeEntity(BlockPos p, BlockState s) {
        super(ElectricityMod.COMMANDE_ENTITY, p, s);
        coffre = element() != Element.PUPITRE ? null : new SimpleContainer(27) {
            @Override public boolean stillValid(Player q) { return !isRemoved() && Navire.monde(level, worldPosition, Vec3.atCenterOf(worldPosition)).distanceTo(q.getEyePosition()) < 8; }
            @Override public void startOpen(Player q) { regarde(1); }
            @Override public void stopOpen(Player q) { regarde(-1); }
        };
        if (coffre != null) coffre.addListener(c -> setChanged());
    }

    public Element element() { return ((CommandeBlock) getBlockState().getBlock()).element; }

    private void regarde(int n) {
        regards = Math.max(0, regards + n);
        if (ouvert == regards > 0) return;
        ouvert = regards > 0;
        Vec3 c = Navire.monde(level, worldPosition, Vec3.atCenterOf(worldPosition));
        level.playSound(null, c.x, c.y, c.z, ouvert ? SoundEvents.CHERRY_WOOD_DOOR_OPEN : SoundEvents.CHERRY_WOOD_DOOR_CLOSE, SoundSource.BLOCKS, 0.5F, 1.1F);
        sync();
    }

    @Override public void clearContent() { if (coffre != null) coffre.clearContent(); }
    @Override public Lien lien() { return lien; }
    @Override public void montre() { sync(); }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        lien.save(t);
        if (coffre == null) return;
        ListTag l = new ListTag();
        for (int i = 0; i < coffre.getContainerSize(); i++) if (!coffre.getItem(i).isEmpty()) {
            CompoundTag c = new CompoundTag();
            c.putByte("Slot", (byte) i);
            l.add(coffre.getItem(i).save(c));
        }
        t.put("Items", l);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = super.getUpdateTag();
        t.remove("Items");
        t.putBoolean("Ouvert", ouvert);
        return t;
    }

    @Override
    public void load(CompoundTag t) {
        lien.load(t);
        ouvert = t.getBoolean("Ouvert");
        if (coffre != null && (level == null || !level.isClientSide)) {
            coffre.clearContent();
            for (var x : t.getList("Items", 10)) {
                int i = ((CompoundTag) x).getByte("Slot") & 255;
                if (i < coffre.getContainerSize()) coffre.setItem(i, ItemStack.of((CompoundTag) x));
            }
        }
        super.load(t);
    }
}

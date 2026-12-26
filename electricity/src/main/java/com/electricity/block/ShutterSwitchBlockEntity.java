package com.electricity.block;

import com.electricity.ElectricityMod;
import com.electricity.grid.Grid;
import com.electricity.maison.Connecte;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Volets commandés par ce bouton. */
public class ShutterSwitchBlockEntity extends Synced implements Connecte {
    public final LongLinkedOpenHashSet links = new LongLinkedOpenHashSet();
    private final Lien lien = new Lien();

    public ShutterSwitchBlockEntity(BlockPos pos, BlockState state) { super(ElectricityMod.SHUTTER_SWITCH_ENTITY, pos, state); }

    private boolean smart() { return getBlockState().getBlock() instanceof ShutterSwitchBlock b && b.smart; }

    /** Un bouton simple commande par le câble ; un bouton connecté, par radio. */
    public boolean reaches(ServerLevel sl, ShutterBlockEntity s) { return smart() ? s.getBlockPos().distSqr(worldPosition) <= RANGE * RANGE : Grid.of(sl).sameNet(worldPosition, s.getBlockPos()); }

    /** Volets reliés, chargés et à portée. */
    public List<ShutterBlockEntity> shutters() {
        List<ShutterBlockEntity> out = new ArrayList<>();
        if (!(level instanceof ServerLevel sl)) return out;
        for (long l : links.toLongArray()) {
            BlockPos p = BlockPos.of(l);
            if (!sl.isLoaded(p)) continue;
            if (sl.getBlockEntity(p) instanceof ShutterBlockEntity s) {
                if (reaches(sl, s)) out.add(s);
            } else {
                links.remove(l);
                sync();
            }
        }
        return out;
    }

    /** Faux si rien n'a bougé. */
    boolean press(boolean up) {
        List<ShutterBlockEntity> l = shutters();
        if (l.stream().anyMatch(ShutterBlockEntity::moving)) {
            l.forEach(ShutterBlockEntity::stop);
            return true;
        }
        return go(l, up ? 1 : 0);
    }

    private static boolean go(List<ShutterBlockEntity> l, float open) {
        boolean any = false;
        for (ShutterBlockEntity s : l) any |= s.go(open);
        return any;
    }

    // ---------------------------------------------------------------- box

    @Override public boolean connectable() { return smart(); }
    @Override public BlockPos place() { return worldPosition; }
    @Override public String genre() { return "shutter"; }
    @Override public long box() { return lien.box; }
    @Override public int gen() { return lien.gen; }
    @Override public String groupe() { return lien.room; }
    @Override public boolean alimente() { return shutters().stream().anyMatch(ShutterBlockEntity::powered); }

    @Override
    public void associe(long box, int gen) {
        lien.box = box;
        lien.gen = gen;
        sync();
    }

    @Override
    public CompoundTag info() {
        CompoundTag c = new CompoundTag();
        List<ShutterBlockEntity> l = shutters();
        c.putInt("open", l.isEmpty() ? 100 : Math.round(100 * l.get(0).open(0)));
        c.putInt("goal", l.isEmpty() ? 100 : Math.round(100 * l.get(0).goal()));
        c.putInt("n", l.size());
        lien.save(c);
        return c;
    }

    @Override
    public void regle(CompoundTag t) {
        lien.regle(t);
        if (t.getBoolean("stop")) shutters().forEach(ShutterBlockEntity::stop);
        else if (t.contains("open")) go(shutters(), Math.max(0, Math.min(100, t.getInt("open"))) / 100F);
        sync();
    }

    @Override
    public void setLevel(Level l) {
        super.setLevel(l);
        if (!l.isClientSide && smart()) LOADED.add(GlobalPos.of(l.dimension(), worldPosition));
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide) LOADED.remove(GlobalPos.of(level.dimension(), worldPosition));
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putLongArray("links", links.toLongArray());
        lien.save(t);
    }

    @Override
    public void load(CompoundTag t) {
        links.clear();
        for (long l : t.getLongArray("links")) links.add(l);
        lien.load(t);
        super.load(t);
    }
}

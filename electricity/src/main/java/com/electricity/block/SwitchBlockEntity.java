package com.electricity.block;

import com.electricity.ElectricityMod;
import com.electricity.grid.Grid;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Lampes commandées par chaque touche. */
public class SwitchBlockEntity extends Synced {
    public final LongLinkedOpenHashSet[] links = {new LongLinkedOpenHashSet(), new LongLinkedOpenHashSet()};

    public SwitchBlockEntity(BlockPos pos, BlockState state) { super(ElectricityMod.SWITCH_ENTITY, pos, state); }

    /** Une lampe au moins est allumée : tout éteindre. Sinon tout allumer. Marche donc aussi en va-et-vient et après le téléphone. */
    void press(int key) {
        if (!(level instanceof ServerLevel sl)) return;
        List<LampBlockEntity> lamps = new ArrayList<>();
        for (long l : links[key].toLongArray()) {
            BlockPos p = BlockPos.of(l);
            if (!sl.isLoaded(p)) continue;
            if (sl.getBlockEntity(p) instanceof LampBlockEntity lamp) {
                if (wired(sl, lamp)) lamps.add(lamp);
            } else {
                links[key].remove(l);
                sync();
            }
        }
        boolean on = lamps.stream().noneMatch(l -> l.on);
        lamps.forEach(l -> l.setOn(on));
    }

    /** L'interrupteur n'agit que sur les lampes de son installation. */
    public boolean wired(ServerLevel sl, LampBlockEntity lamp) {
        return Grid.of(sl).sameNet(worldPosition, lamp.outlet == 0 ? lamp.getBlockPos() : BlockPos.of(lamp.outlet));
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putLongArray("a", links[0].toLongArray());
        t.putLongArray("b", links[1].toLongArray());
    }

    @Override
    public void load(CompoundTag t) {
        links[0].clear();
        links[1].clear();
        for (long l : t.getLongArray("a")) links[0].add(l);
        for (long l : t.getLongArray("b")) links[1].add(l);
        super.load(t);
    }
}

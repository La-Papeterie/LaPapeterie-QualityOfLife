package com.electricity.block;

import com.electricity.ElectricityMod;
import com.electricity.grid.Grid;
import com.electricity.grid.Node;
import com.electricity.grid.PowerUser;
import com.electricity.grid.Solver;
import com.electricity.maison.Course;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;

/** Position du volet, de 0 (fermé) à 1 (ouvert). Les volets côte à côte de même hauteur bougent ensemble. */
public class ShutterBlockEntity extends Synced implements PowerUser {
    private static final int WATTS = 180;
    /** Nombre de cases, coffre compris. */
    public int rows = 1;
    private float from = 1, to = 1;
    private long start;
    private int ticks;
    private double volts;

    public ShutterBlockEntity(BlockPos pos, BlockState state) { super(ElectricityMod.SHUTTER_ENTITY, pos, state); }

    public boolean live() { return volts >= Solver.MIN_VOLTS; }
    /** Un seul câble suffit pour toute la rangée. */
    public boolean powered() { return run().stream().anyMatch(ShutterBlockEntity::live); }
    public boolean moving() { return ticks > 0; }
    /** Ouverture demandée. */
    public float goal() { return to; }

    /** Ouverture en ce moment ; {@code partial} : avancement dans le tick. */
    public float open(float partial) {
        if (ticks <= 0 || level == null) return to;
        return Course.position(from, to, (level.getGameTime() - start + partial) / ticks);
    }

    /** Ce volet et ceux qui le prolongent, de gauche à droite. */
    public List<ShutterBlockEntity> run() {
        List<ShutterBlockEntity> out = new ArrayList<>(List.of(this));
        Direction f = getBlockState().getValue(DeviceBlock.FACING);
        for (Direction side : new Direction[]{f.getClockWise(), f.getCounterClockWise()}) for (int i = 1; i < 32; i++) {
            ShutterBlockEntity o = beside(side, i);
            if (o == null) break;
            out.add(o);
        }
        return out;
    }

    /** Volet voisin qui prolonge celui-ci, ou null. */
    public ShutterBlockEntity beside(Direction side, int distance) {
        BlockPos p = worldPosition.relative(side, distance);
        return level.isLoaded(p) && level.getBlockEntity(p) instanceof ShutterBlockEntity o && o.rows == rows && o.getBlockState().getValue(DeviceBlock.FACING) == getBlockState().getValue(DeviceBlock.FACING) ? o : null;
    }

    /** Posé au bout d'un volet : prend sa position. */
    void join() {
        for (ShutterBlockEntity o : run()) if (o != this) {
            from = to = o.to;
            ticks = 0;
            cover();
            return;
        }
    }

    /** Va à cette ouverture, avec le moteur. Faux si rien n'a de courant. */
    public boolean go(float open) {
        List<ShutterBlockEntity> l = run();
        if (l.stream().noneMatch(ShutterBlockEntity::live)) return false;
        for (ShutterBlockEntity s : l) s.move(open, Course.duree(s.open(0), open, s.rows));
        return true;
    }

    public void stop() { for (ShutterBlockEntity s : run()) if (s.moving()) s.move(s.open(0), 0); }

    /** Manivelle : trois fois plus lent que le moteur. */
    void crank() {
        boolean was = moving();
        float goal = to > 0.5F ? 0 : 1;
        for (ShutterBlockEntity s : run()) s.move(was ? s.open(0) : goal, was ? 0 : 3 * Course.duree(s.open(0), goal, s.rows));
    }

    private void move(float open, int duration) {
        from = open(0);
        to = Math.max(0, Math.min(1, open));
        ticks = Math.abs(to - from) < 0.002F ? 0 : duration;
        if (ticks == 0) from = to;
        start = level.getGameTime();
        Grid.of((ServerLevel) level).watts(worldPosition, ticks > 0 && live() ? WATTS : 0);
        cover();
        sync();
    }

    void tick() {
        if (ticks <= 0) return;
        long t = level.getGameTime() - start;
        if (t % 20 == 0 && first()) level.playSound(null, worldPosition, powered() ? ElectricityMod.VOLET : net.minecraft.sounds.SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 0.5F, to > from ? 1.04F : 0.96F);
        if (t >= ticks || t < 0) {
            from = to;
            ticks = 0;
            Grid.of((ServerLevel) level).watts(worldPosition, 0);
            if (first() && (to == 0 || to == 1)) level.playSound(null, worldPosition.below(to == 0 ? rows - 1 : 0), net.minecraft.sounds.SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 0.35F, 0.7F);
            sync();
        } else if (t % 4 != 0) return;
        cover();
    }

    /** Un seul fait du bruit pour tous. */
    private boolean first() { return beside(getBlockState().getValue(DeviceBlock.FACING).getClockWise(), 1) == null; }

    /** Les cases cachées par les lames arrêtent la lumière. */
    private void cover() {
        float o = open(0);
        for (int i = 0; i < rows; i++) {
            BlockPos p = worldPosition.below(i);
            BlockState s = level.getBlockState(p);
            if (!s.hasProperty(ShutterBlock.CLOSED)) continue;
            boolean c = Course.couverte(o, rows, i);
            if (s.getValue(ShutterBlock.CLOSED) != c) level.setBlock(p, s.setValue(ShutterBlock.CLOSED, c), 3);
        }
    }

    @Override
    public void onPower(Node n) {
        boolean was = live();
        volts = n.live ? n.volts : 0;
        if (was == live()) return;
        if (was && moving() && !powered()) stop(); // coupure en pleine course : il s'arrête là
        else sync();
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putInt("rows", rows);
        t.putFloat("from", from);
        t.putFloat("to", to);
        t.putLong("start", start);
        t.putInt("ticks", ticks);
        t.putDouble("volts", volts);
    }

    @Override
    public void load(CompoundTag t) {
        rows = Math.max(1, Math.min(ShutterBlock.MAX, t.getInt("rows")));
        from = t.getFloat("from");
        to = t.getFloat("to");
        start = t.getLong("start");
        ticks = t.getInt("ticks");
        volts = t.getDouble("volts");
        super.load(t);
    }
}

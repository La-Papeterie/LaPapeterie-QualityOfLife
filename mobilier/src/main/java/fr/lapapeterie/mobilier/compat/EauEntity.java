package fr.lapapeterie.mobilier.compat;

import com.flowcraft.Settings;
import com.flowcraft.block.JetReach;
import com.flowcraft.block.PipeNet;
import com.flowcraft.block.SiphonFlow;
import com.flowcraft.game.Runtime;
import com.flowcraft.liquid.Liquid;
import fr.lapapeterie.mobilier.MeubleBlock;
import fr.lapapeterie.mobilier.MeubleEntity;
import fr.lapapeterie.mobilier.Mobilier;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Jets et évacuation d'un meuble à eau. L'eau est simulée par chaque client ; le serveur ne crédite que l'eau envoyée dans une boîte ou une centrale. */
final class EauEntity extends MeubleEntity implements SiphonFlow.Owner {
    private static Method tick;
    private static boolean casse;
    private final SiphonFlow siphon = new SiphonFlow();
    private Object jets;
    private int age, eau = -1000;
    private float debit, credit;
    private PipeNet.WasteEnd bout;
    private Liquid.Tap sortie;
    private boolean verifie;

    EauEntity(BlockPos p, BlockState s) {
        super(p, s);
    }

    @Override
    public SiphonFlow siphon() {
        return siphon;
    }

    /** Serveur, une fois par chargement : un meuble posé avant les cuves n'a pas la bonne forme d'eau à côté de lui. */
    void verifie(BlockPos p, BlockState s, EauBlock b) {
        if (verifie) return;
        verifie = true;
        for (int[] o : b.def.parties) {
            BlockPos q = MeubleBlock.partie(p, o, s.getValue(MeubleBlock.FACING));
            BlockState v = b.partie(o, s);
            if (level.isLoaded(q) && level.getBlockState(q).is(Mobilier.PARTIE) && level.getBlockState(q) != v) level.setBlock(q, v, 3);
        }
    }

    void coule(BlockPos p, BlockState s, EauBlock b) {
        if (!Liquid.hasRenderer || !Settings.WATER.on()) return;
        jets(p, s);
        if (age == 0) age = Math.floorMod(p.hashCode(), 20); // pas tous les éviers au même tick
        boolean mouille = s.getValue(MeubleBlock.LIT) || s.getValue(EauBlock.LIT2) || age - eau < 200;
        if (age++ % 20 == 0) bout = mouille || age % 100 < 20 ? PipeNet.wasteEnd(level, p) : bout;
        float pris = 0;
        if (bout != null && b.drains(s)) for (BlockPos c : b.cuves(s, p)) pris += Runtime.drainTick(level, c, .05f, 0);
        if (pris > 0) eau = age;
        debit = debit * .9f + pris * 2000; // même lissage que SiphonFlow
        if (bout == null || debit < 2) return;
        if (bout.sink() != null) {
            credit += pris;
            if (credit >= .2f) {
                credit = 0;
                SiphonFlow.report.accept(p);
            }
            return;
        }
        Direction o = bout.out();
        BlockPos t = bout.pipe();
        double[] a = {t.getX() + .5 + o.getStepX() * .52, t.getY() + .5 + o.getStepY() * .52, t.getZ() + .5 + o.getStepZ() * .52};
        float portee = sortie != null && age % 4 != 0 ? sortie.reach : 0;
        sortie = new Liquid.Tap(a, new float[]{o.getStepX(), o.getStepY() - .15f, o.getStepZ()}, debit, 1, portee).thin(Math.min(.1f, .02f + (float) Math.sqrt(debit) * .0035f), 0);
        if (portee <= 0) sortie.reach = JetReach.of(level, a, sortie.dir, sortie.speed, t, java.util.List.of());
        Liquid.holdTap(p, sortie);
    }

    /** Les jets de Flowcraft ne sont pas publics : on passe par la réflexion plutôt que de recopier leur calcul. */
    private void jets(BlockPos p, BlockState s) {
        if (casse) return;
        try {
            if (jets == null) {
                Class<?> c = Class.forName("com.flowcraft.block.OutletJets");
                var k = c.getDeclaredConstructor();
                k.setAccessible(true);
                jets = k.newInstance();
                if (tick == null) {
                    tick = c.getDeclaredMethod("tick", Level.class, BlockPos.class, BlockState.class);
                    tick.setAccessible(true);
                }
            }
            tick.invoke(jets, level, p, s);
        } catch (ReflectiveOperationException e) {
            casse = true;
            Mobilier.LOG.error("Jets d'eau de Flowcraft introuvables", e);
        }
    }
}

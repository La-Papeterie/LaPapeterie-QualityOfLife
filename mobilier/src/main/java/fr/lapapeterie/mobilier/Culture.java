package fr.lapapeterie.mobilier;

import com.minephone.skills.Mental;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Planter, arroser, récolter. La terre a quatre états : 0 fanée, 1 sèche, 2 humide, 3 bien arrosée. Une plante ne pousse que dans une terre humide,
 * et se fane sans mourir : un joueur absent ne perd rien.
 */
public final class Culture {
    public static final int TREMPE = 3;

    private Culture() {}

    /** Place la plus proche du point visé (repère du meuble, en pixels). */
    public static int place(Def d, Vec3 v) {
        int m = 0;
        double r = 1e9;
        for (int i = 0; i < d.trous.length; i++) {
            double q = Math.hypot(d.trous[i][0] - v.x, d.trous[i][2] - v.z);
            if (q < r) {
                r = q;
                m = i;
            }
        }
        return m;
    }

    /** Clic sur un bac, un pot ou une plante. PASS : ce clic concerne autre chose. */
    static InteractionResult clic(MeubleEntity e, Player pl, ItemStack it, Vec3 v) {
        Def d = e.def();
        Plante g = d.trous.length == 0 ? null : Plante.graine(it);
        boolean eau = Gestes.eau(it);
        if (g == null && !eau && (it.getItem() instanceof BlockItem || d.trous.length == 0 && d.geste.equals("fleurs"))) return InteractionResult.PASS;
        if (!(pl instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (eau) {
            Gestes.boit(p, it);
            e.humide(TREMPE);
            soin(p, p.serverLevel(), e.getBlockPos());
        } else if (d.trous.length == 0) Gestes.dit(p, etat(e.humide));
        else {
            int i = place(d, v);
            Plante a = Plante.de(e.plants[i]);
            if (a == null) {
                if (g == null) Gestes.dit(p, "Tiens une graine, un légume ou une fleur pour planter ici");
                else {
                    if (!p.getAbilities().instabuild) it.shrink(1);
                    e.plante(i, g.id, 0);
                    Gestes.son(e, SoundEvents.CROP_PLANTED, 1, 1);
                    if (e.humide < 2) Gestes.dit(p, "Planté. Arrose pour que ça pousse");
                }
            } else if (p.isShiftKeyDown() && it.isEmpty()) {
                Gestes.donne(p, a.recolte(1));
                e.plante(i, "", 0);
                Gestes.son(e, SoundEvents.CROP_BREAK, 1, .9f);
            } else if (e.ages[i] >= Plante.MURE && e.humide > 0) {
                Gestes.donne(p, a.recolte(a.n));
                e.plante(i, a.vivace ? a.id : "", a.vivace ? 1 : 0);
                Gestes.son(e, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, .8f, 1);
            } else p.displayClientMessage(texte(a, e.ages[i], e.humide), true);
        }
        return InteractionResult.CONSUME;
    }

    public static String etat(int humide) {
        return switch (humide) {
            case 0 -> "Fanée : arrose-la";
            case 1 -> "Elle a soif";
            case 2 -> "Elle va bien";
            default -> "Bien arrosée";
        };
    }

    public static Component texte(Plante a, int age, int humide) {
        return a.nom().copy().append(age >= Plante.MURE ? " · à maturité" : " · pousse " + age + "/" + Plante.MURE).append(humide == 0 ? " · fané, à arroser" : humide == 1 ? " · a soif" : "");
    }

    static void soin(ServerPlayer p, ServerLevel l, BlockPos b) {
        if (Gestes.pret(p, "plante", 1200)) Mental.change(p, 2);
        l.playSound(null, b, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, .7f, 1);
    }

    // ------------------------------------------------------------------ arrosoir

    public static BlockPos labour(Level l, BlockPos p) {
        return l.getBlockState(p).hasProperty(FarmBlock.MOISTURE) ? p : l.getBlockState(p.below()).hasProperty(FarmBlock.MOISTURE) ? p.below() : null;
    }

    public static boolean arrosable(Level l, BlockPos p) {
        BlockState s = l.getBlockState(p);
        return s.getBlock() instanceof MeubleBlock m ? m.def.vivant() : s.getBlock() instanceof FleurBlock || labour(l, p) != null;
    }

    /** Doses que la terre peut encore boire. */
    static int manque(Level l, BlockPos p) {
        if (l.getBlockEntity(p) instanceof MeubleEntity e) return TREMPE - e.humide;
        BlockState s = l.getBlockState(p);
        if (s.getBlock() instanceof FleurBlock) return TREMPE - s.getValue(FleurBlock.HUMIDE);
        BlockPos t = labour(l, p);
        if (t != null) for (BlockPos q : BlockPos.betweenClosed(t.offset(-1, 0, -1), t.offset(1, 0, 1))) if (sec(l.getBlockState(q))) return 1;
        return 0;
    }

    private static boolean sec(BlockState s) {
        return s.hasProperty(FarmBlock.MOISTURE) && s.getValue(FarmBlock.MOISTURE) < 7;
    }

    /** Point où tombe l'eau : le pied de la plante visée. */
    static Vec3 vise(Level l, BlockPos p, Vec3 v) {
        BlockState s = l.getBlockState(p);
        if (s.getBlock() instanceof MeubleBlock m) {
            double bas = s.getValue(MeubleBlock.BAISSE) ? MeubleBlock.descente(l, p) : 0;
            if (m.def.trous.length == 0) return new Vec3(p.getX() + .5, Math.max(v.y, p.getY() + bas + .35), p.getZ() + .5);
            double[] t = m.def.trous[place(m.def, MeubleBlock.local(s, p, v))], q = Def.tourne(t[0] / 16 - .5, t[2] / 16 - .5, s.getValue(MeubleBlock.FACING));
            return new Vec3(p.getX() + .5 + q[0], p.getY() + bas + t[1] / 16, p.getZ() + .5 + q[1]);
        }
        BlockPos t = labour(l, p);
        return t == null ? new Vec3(p.getX() + .5, p.getY(), p.getZ() + .5) : new Vec3(t.getX() + .5, t.getY() + .9375, t.getZ() + .5);
    }

    static void arrose(ServerLevel l, BlockPos p, ServerPlayer pl, int doses) {
        BlockState s = l.getBlockState(p);
        if (l.getBlockEntity(p) instanceof MeubleEntity e) {
            e.humide(Math.min(TREMPE, e.humide + doses));
            if (e.humide == TREMPE) soin(pl, l, p);
        } else if (s.getBlock() instanceof FleurBlock) {
            int h = Math.min(TREMPE, s.getValue(FleurBlock.HUMIDE) + doses);
            l.setBlock(p, s.setValue(FleurBlock.HUMIDE, h), 2);
            if (h == TREMPE) soin(pl, l, p);
        } else if (labour(l, p) != null) for (BlockPos q : BlockPos.betweenClosed(labour(l, p).offset(-1, 0, -1), labour(l, p).offset(1, 0, 1))) {
            BlockState o = l.getBlockState(q);
            if (sec(o)) l.setBlock(q, o.setValue(FarmBlock.MOISTURE, 7), 2);
        }
    }
}

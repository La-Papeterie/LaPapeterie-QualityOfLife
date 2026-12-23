package fr.lapapeterie.mobilier.compat;

import com.flowcraft.block.BathtubBlock;
import com.flowcraft.block.Outlet;
import com.flowcraft.block.PipeBlock;
import com.flowcraft.block.PipeNet;
import com.flowcraft.block.Siphon;
import com.flowcraft.block.WaterShape;
import fr.lapapeterie.mobilier.Def;
import fr.lapapeterie.mobilier.MeubleBlock;
import fr.lapapeterie.mobilier.MeubleEntity;
import fr.lapapeterie.mobilier.Mobilier;
import fr.lapapeterie.mobilier.PartieBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Meuble à eau, avec les règles de Flowcraft : un tuyau d'arrivée (cuivre ou PER) et un tuyau d'évacuation (PVC gris), dessous, derrière ou sur
 * les côtés. L'eau est celle de la simulation : elle coule du robinet, remplit la cuve et repart par la bonde. À ne charger qu'avec Flowcraft.
 */
public final class EauBlock extends MeubleBlock implements Outlet, Siphon, WaterShape {
    /** Bonde ôtée : l'eau part. */
    public static final BooleanProperty BONDE = BathtubBlock.PLUG_OUT;
    private static final String ARRIVEE = "Pas d'arrivée d'eau : raccorde un tuyau de cuivre ou PER relié à de l'eau", SORTIE = "Pas d'évacuation : raccorde un tuyau d'évacuation en PVC";

    /** Second robinet et seconde bonde (double vasque) : chaque côté a les siens. */
    public static final BooleanProperty LIT2 = BooleanProperty.create("lit2"), BONDE2 = BooleanProperty.create("plug_out2");

    /**
     * Eau d'un meuble, en pixels, face au nord. {@code cuves} : cases (dx, dz) qui retiennent l'eau. Ce qu'on vise : {@code robinets} et
     * {@code bassins}, en boîtes x0 y0 z0 x1 y1 z1, un par côté ; {@code plan} : hauteur au-dessus de laquelle ce n'est plus le rangement.
     */
    private record Plan(List<Spout> jets, VoxelShape forme, double trop, int[][] cuves, double[][] robinets, double[][] bassins, double plan) {}

    /** Point visé sur un meuble à eau. {@code cote} : 0 à gauche ou seul, 1 à droite. */
    public enum Zone { ROBINET, BONDE, RANGEMENT }

    public record Vise(Zone zone, int cote, double[] boite) {}

    private static final VoxelShape PLEIN = Shapes.block();
    private static final Map<String, Plan> PLANS = Map.of(
            "kitchen_sink", new Plan(List.of(jet(8, 19.6, 8.8, 30, .013f)), creux(2, 10, 2, 14, 12), 14.8 / 16, new int[][]{{0, 0}}, new double[][]{{5.5, 16, 8, 10.5, 23.5, 15}}, new double[][]{{2.4, 10.9, 2.6, 13.6, 16.2, 12.2}}, 14.4),
            "lavabo", new Plan(List.of(jet(8, 16.9, 10.9, 30, .013f)), creux(2, 11.5, 4, 14, 12), 13.8 / 16, new int[][]{{0, 0}}, new double[][]{{5.5, 14.4, 10, 10.5, 20, 15.6}}, new double[][]{{1.8, 11.6, 3.8, 14.2, 14.6, 13.2}}, 9.8),
            "double_vasque", new Plan(List.of(jet(-4, 13.7, 10.65, 25, .012f), jet(20, 13.7, 10.65, 25, .012f)), PLEIN, 13.4 / 16, new int[][]{{-1, 0}, {1, 0}},
                    new double[][]{{-6.5, 11, 10, -1.5, 17.5, 15.6}, {17.5, 11, 10, 22.5, 17.5, 15.6}}, new double[][]{{-9.3, 11, 3.3, 1.3, 14.2, 13.9}, {14.7, 11, 3.3, 25.3, 14.2, 13.9}}, 9.8),
            "baignoire", new Plan(List.of(jet(8, 13.8, 10.9, 70, .02f)), Shapes.or(boite(0, 0, 0, 16, 2, 16), boite(0, 0, 0, 2, 16, 16), boite(14, 0, 0, 16, 16, 16), boite(0, 0, 14, 16, 16, 16)), 8.6 / 16,
                    new int[][]{{0, 0}, {0, -1}}, new double[][]{{5, 10.6, 10, 11, 18, 16}}, new double[][]{{5.5, 2.4, 7, 10.5, 4.4, 12}}, 0),
            "douche", new Plan(pomme(), Shapes.or(boite(0, 0, 0, 16, 1, 16), boite(0, 0, 0, 16, 2.5, 2), boite(0, 0, 14, 16, 2.5, 16), boite(0, 0, 0, 2, 2.5, 16), boite(14, 0, 0, 16, 2.5, 16)), 2.2 / 16, new int[][]{{0, 0}}, new double[0][], new double[0][], 0));
    private static final Plan SANS = new Plan(List.of(), PLEIN, 1, new int[0][], new double[0][], new double[0][], 0);

    private final Plan plan;
    private final Map<Direction, VoxelShape> eau = new ConcurrentHashMap<>();
    private final Map<Long, VoxelShape> contours = new ConcurrentHashMap<>();

    private EauBlock(Def d) {
        super(d, props(d));
        plan = PLANS.getOrDefault(d.id, SANS);
        registerDefaultState(defaultBlockState().setValue(BONDE, !d.bain).setValue(LIT2, false).setValue(BONDE2, true));
    }

    public static MeubleBlock cree(Def d) {
        return new EauBlock(d);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(BONDE, LIT2, BONDE2);
    }

    private static Spout jet(double x, double y, double z, float debit, float filet) {
        return new Spout((float) x / 16, (float) y / 16, (float) z / 16, 0, -1, 0, 1, debit, filet, 0);
    }

    private static List<Spout> pomme() {
        List<Spout> l = new ArrayList<>();
        for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) if (a * a + b * b <= 5)
            l.add(new Spout(.5f + a * .075f, 1.87f, .525f + b * .075f, a * .01f, -1, b * .01f, 1.6f, 30 / 21f, .0042f, .16f));
        return l;
    }

    private static VoxelShape boite(double x0, double y0, double z0, double x1, double y1, double z1) {
        return Block.box(x0, y0, z0, x1, y1, z1);
    }

    /** Bloc plein creusé d'une cuve ouverte vers le haut. */
    private static VoxelShape creux(double x0, double y0, double z0, double x1, double z1) {
        return Shapes.or(boite(0, 0, 0, 16, y0, 16), boite(0, y0, 0, x0, 16, 16), boite(x1, y0, 0, 16, 16, 16), boite(x0, y0, 0, x1, 16, z0), boite(x0, y0, z1, x1, 16, 16));
    }

    private static VoxelShape tourne(VoxelShape s, Direction f) {
        VoxelShape[] o = {Shapes.empty()};
        s.forAllBoxes((x0, y0, z0, x1, y1, z1) -> {
            double[] p = Def.tourne(x0 - .5, z0 - .5, f), q = Def.tourne(x1 - .5, z1 - .5, f);
            o[0] = Shapes.or(o[0], Shapes.create(Math.min(p[0], q[0]) + .5, y0, Math.min(p[1], q[1]) + .5, Math.max(p[0], q[0]) + .5, y1, Math.max(p[1], q[1]) + .5));
        });
        return o[0].optimize();
    }

    // ------------------------------------------------------------------ formes

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return contour(s.getValue(FACING), 0, 0, 0);
    }

    /** Le meuble et ses robinets, vus depuis une de ses cases. */
    private VoxelShape contour(Direction f, int dx, int dy, int dz) {
        VoxelShape base = def.forme(f, dx, dy, dz);
        if (plan.robinets.length == 0) return base;
        return contours.computeIfAbsent((long) f.get2DDataValue() << 12 | (dx + 8) << 8 | (dy + 8) << 4 | dz + 8, k -> {
            VoxelShape o = base;
            for (double[] r : plan.robinets) o = Shapes.or(o, tourne(Shapes.create(r[0] / 16, r[1] / 16, r[2] / 16, r[3] / 16, r[4] / 16, r[5] / 16), f).move(-dx, -dy, -dz));
            return o.optimize();
        });
    }

    /** Ce que touche ce point (repère du meuble, en pixels). Au-dessus du plan de travail, ce n'est jamais le tiroir. */
    public Vise vise(Vec3 v) {
        for (int i = 0; i < plan.robinets.length; i++) if (dans(plan.robinets[i], v, .15)) return new Vise(Zone.ROBINET, i, plan.robinets[i]);
        for (int i = 0; i < plan.bassins.length; i++) if (dans(plan.bassins[i], v, .15)) return new Vise(Zone.BONDE, i, plan.bassins[i]); // le fond de la cuve est plus bas que le plan
        if (v.y < plan.plan + .05 || plan.bassins.length == 0) return new Vise(Zone.RANGEMENT, 0, null);
        int c = plan.bassins.length > 1 && v.x > 8 ? 1 : 0;
        // le bord arrière, autour du robinet, compte pour le robinet
        return !def.bain && v.z > plan.robinets[c][5] - 2.5 ? new Vise(Zone.ROBINET, c, plan.robinets[c]) : new Vise(Zone.BONDE, c, plan.bassins[c]);
    }

    /** Baignoire : seul le tour de la bonde la débouche, le reste de la cuve sert à s'allonger. */
    public boolean surBonde(Vec3 v) {
        return dans(plan.bassins[0], v, .15);
    }

    private static boolean dans(double[] b, Vec3 v, double m) {
        return v.x > b[0] - m && v.x < b[3] + m && v.y > b[1] - m && v.y < b[4] + m && v.z > b[2] - m && v.z < b[5] + m;
    }

    @Override
    protected boolean eauVisee(Vec3 v, boolean dessus) {
        return vise(v).zone != Zone.RANGEMENT;
    }

    public static BooleanProperty robinet(int cote) { return cote == 0 ? LIT : LIT2; }

    public static BooleanProperty bonde(int cote) { return cote == 0 ? BONDE : BONDE2; }

    @Override
    public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return def.forme(s.getValue(FACING), 0, 0, 0);
    }

    @Override
    public VoxelShape waterShape(BlockState s) {
        return eau.computeIfAbsent(s.getValue(FACING), f -> plan == SANS ? def.forme(f, 0, 0, 0) : tourne(plan.forme, f));
    }

    // ------------------------------------------------------------------ règles de Flowcraft

    private static boolean cote(BlockState s, Direction d) {
        return d != Direction.UP && d != s.getValue(FACING);
    }

    @Override public boolean isOpen(BlockState s) { return s.getValue(LIT) || s.getValue(LIT2); }
    @Override public boolean fedFrom(BlockState s, Direction d) { return cote(s, d); }
    @Override public boolean wasteSide(BlockState s, Direction d) { return cote(s, d); }
    @Override public boolean drains(BlockState s) { return s.getValue(BONDE) || plan.bassins.length > 1 && s.getValue(BONDE2); }
    @Override public double brim() { return plan.trop; }

    @Override
    public List<Spout> spouts(BlockState s) {
        return plan.robinets.length < 2 || s.getValue(LIT) && s.getValue(LIT2) ? plan.jets : List.of(plan.jets.get(s.getValue(LIT) ? 0 : 1));
    }

    @Override
    public List<BlockPos> feeds(BlockState s, BlockPos p) {
        List<BlockPos> l = new ArrayList<>();
        for (Direction d : Direction.values()) if (cote(s, d)) l.add(p.relative(d));
        return l;
    }

    /** Cuves dont la bonde est ôtée. */
    List<BlockPos> cuves(BlockState s, BlockPos p) {
        List<BlockPos> l = new ArrayList<>();
        for (int i = 0; i < plan.cuves.length; i++) if (plan.bassins.length < 2 ? s.getValue(BONDE) : s.getValue(bonde(i))) l.add(cuve(i, s, p));
        return l;
    }

    private BlockPos cuve(int i, BlockState s, BlockPos p) {
        int[] c = plan.cuves[i];
        return partie(p, new int[]{c[0], 0, c[1]}, s.getValue(FACING));
    }

    @Override
    public BlockPos basin(BlockState s, BlockPos p) {
        return plan.cuves.length == 0 ? p : cuve(plan.robinets.length > 1 && !s.getValue(LIT) ? 1 : 0, s, p);
    }

    private BlockPos source(Level l, BlockPos p, BlockState s) {
        for (BlockPos q : feeds(s, p)) if (l.getBlockState(q).getBlock() instanceof PipeBlock t && !t.isWaste()) {
            BlockPos o = PipeNet.source(l, q);
            if (o != null) return o;
        }
        return null;
    }

    @Override
    public String manque(Level l, BlockPos p, BlockState s) {
        return source(l, p, s) == null ? ARRIVEE : PipeNet.wasteEnd(l, p) == null ? SORTIE : null;
    }

    @Override
    protected void evacue(Level l, BlockPos p, int litres) {
        BlockPos o = source(l, p, l.getBlockState(p));
        if (o != null) PipeNet.draw(l, o);
        PipeNet.deliverWaste(l, p, FluidConstants.BUCKET * litres / 1000);
    }

    // ------------------------------------------------------------------ gestes

    /** Le robinet s'ouvre et se ferme ; la bonde s'ôte d'un clic au fond de la cuve (dans la baignoire, un clic ailleurs allonge). */
    @Override
    protected InteractionResult eau(Level l, BlockPos p, Player pl, InteractionHand hand, ItemStack it, MeubleEntity e, boolean dessus, Vec3 v) {
        BlockState s = l.getBlockState(p);
        Vise z = def.douche ? null : vise(v);
        if (!it.isEmpty()) {
            boolean puise = it.is(net.minecraft.world.item.Items.BUCKET) || it.is(net.minecraft.world.item.Items.GLASS_BOTTLE);
            if (!puise) return InteractionResult.PASS;
            BlockPos o = source(l, p, s);
            if (o != null) {
                if (!l.isClientSide) PipeNet.draw(l, o);
                return super.eau(l, p, pl, hand, it, e, dessus, v);
            }
            if (!l.isClientSide) refuse(l, p, pl, ARRIVEE);
            return InteractionResult.CONSUME;
        }
        if (z == null || z.zone == Zone.RANGEMENT && !def.bain) return InteractionResult.PASS;
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (z.zone == Zone.ROBINET) {
            BooleanProperty r = robinet(z.cote);
            if (pl.isShiftKeyDown() && s.getValue(r) && source(l, p, s) != null) return super.eau(l, p, pl, hand, it, e, true, v); // boire au jet
            boolean on = !s.getValue(r);
            String non = on ? manque(l, p, s) : null;
            l.setBlock(p, s.setValue(r, on), 3);
            l.playSound(null, p, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, .5f, on ? .7f : .5f);
            if (non != null) pl.displayClientMessage(net.minecraft.network.chat.Component.literal(non), true);
            return InteractionResult.CONSUME;
        }
        if (def.bain && !surBonde(v)) return super.eau(l, p, pl, hand, it, e, true, v); // s'allonger
        BooleanProperty b = bonde(z.cote);
        boolean ote = !s.getValue(b);
        l.setBlock(p, s.setValue(b, ote), 3);
        l.playSound(null, p, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, .6f, ote ? .8f : 1.2f);
        pl.displayClientMessage(net.minecraft.network.chat.Component.translatable(ote ? "message.flowcraft.plug.out" : "message.flowcraft.plug.in"), true);
        return InteractionResult.CONSUME;
    }

    // ------------------------------------------------------------------ entités et cases voisines

    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return new EauEntity(p, s);
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        if (t != Mobilier.MEUBLE_ENTITE || plan == SANS) return super.getTicker(l, s, t);
        BlockEntityTicker<T> base = super.getTicker(l, s, t);
        return (a, b, c, e) -> {
            if (a.isClientSide) ((EauEntity) e).coule(b, c, this);
            else {
                ((EauEntity) e).verifie(b, c, this);
                if (base != null) base.tick(a, b, c, e);
            }
        };
    }

    @Override
    protected BlockState partie(int[] o, BlockState s) {
        int n = def.bain ? 1 : def.id.equals("double_vasque") ? o[0] < 0 ? 2 : 3 : 0;
        return Mobilier.PARTIE.defaultBlockState().setValue(FACING, s.getValue(FACING)).setValue(Partie.CUVE, n);
    }

    public static PartieBlock partie() {
        return new Partie();
    }

    /** Case voisine d'un meuble : elle garde sa part de la cuve dans son état, car la simulation d'eau ne lit pas les entités. */
    private static final class Partie extends PartieBlock implements WaterShape {
        /** 0 : rien ; 1 : bout de la baignoire ; 2 et 3 : vasque de gauche et de droite. */
        static final IntegerProperty CUVE = IntegerProperty.create("cuve", 0, 3);
        private static final VoxelShape[] FORMES = {Shapes.empty(),
                Shapes.or(boite(0, 0, 0, 16, 2, 16), boite(0, 0, 0, 2, 16, 16), boite(14, 0, 0, 16, 16, 16), boite(0, 0, 0, 16, 16, 2)), vasque(12), vasque(4)};
        private final Map<BlockState, VoxelShape> formes = new ConcurrentHashMap<>();

        /** Vasque ronde de centre x : le fond, puis un cercle plus large, colonne par colonne comme la grille d'eau. */
        private static VoxelShape vasque(double x) {
            VoxelShape o = boite(0, 0, 0, 16, 11.5, 16);
            for (int i = 0; i < 16; i++) for (int k = 0; k < 16; k++) {
                double r = Math.hypot(i + .5 - x, k + .5 - 8.6);
                if (r > 3.3) o = Shapes.joinUnoptimized(o, boite(i, 11.5, k, i + 1, r > 4.5 ? 16 : 12.6, k + 1), net.minecraft.world.phys.shapes.BooleanOp.OR);
            }
            return o.optimize();
        }

        Partie() {
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(CUVE, 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACING, CUVE);
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            BlockPos m = maitre(l, p);
            return m != null && l.getBlockState(m).getBlock() instanceof EauBlock b ? b.contour(l.getBlockState(m).getValue(FACING), p.getX() - m.getX(), p.getY() - m.getY(), p.getZ() - m.getZ()) : super.getShape(s, l, p, c);
        }

        @Override
        public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            BlockPos m = maitre(l, p);
            return m != null && l.getBlockState(m).getBlock() instanceof EauBlock b ? b.def.forme(l.getBlockState(m).getValue(FACING), p.getX() - m.getX(), p.getY() - m.getY(), p.getZ() - m.getZ()) : super.getCollisionShape(s, l, p, c);
        }

        @Override
        public VoxelShape waterShape(BlockState s) {
            return formes.computeIfAbsent(s, k -> tourne(FORMES[k.getValue(CUVE)], k.getValue(FACING)));
        }
    }
}

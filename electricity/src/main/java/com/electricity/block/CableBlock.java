package com.electricity.block;

import com.electricity.ElectricityMod;
import com.electricity.compat.Furniture;
import com.electricity.grid.CableType;
import com.electricity.grid.Grid;
import com.electricity.grid.GridBlock;
import com.electricity.grid.Node;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Câble électrique, posé sur le sol, un mur ou le plafond. Un clic avec un bloc plein le cache : il en prend l'apparence, comme les tuyaux de Liquids+. */
public class CableBlock extends Block implements EntityBlock, GridBlock {
    public static final BooleanProperty COVERED = BooleanProperty.create("covered");
    /** Surface sur laquelle le câble est posé. */
    public static final DirectionProperty REST = DirectionProperty.create("rest");
    private final CableType type;

    public CableBlock(Properties p, CableType type) {
        super(p);
        this.type = type;
        BlockState s = stateDefinition.any().setValue(COVERED, false).setValue(REST, Direction.DOWN);
        for (Direction d : Direction.values()) s = s.setValue(prop(d), false);
        registerDefaultState(s);
    }

    public static BooleanProperty prop(Direction d) { return PipeBlock.PROPERTY_BY_DIRECTION.get(d); }

    public static int mask(BlockState s) {
        int m = 0;
        for (Direction d : Direction.values()) if (s.getValue(prop(d))) m |= GridBlock.bit(d);
        return m;
    }

    /** Bloc plein : arrête la lumière et ferme une pièce. Un câble caché vaut le bloc dont il a pris l'apparence. */
    public static boolean wall(BlockState s, BlockGetter level, BlockPos pos) { return s.canOcclude() && s.isSolidRender(level, pos) || s.getBlock() instanceof CableBlock && s.getValue(COVERED); }

    @Override public Node.Kind kind() { return Node.Kind.CABLE; }
    @Override public int faces(BlockState s) { return 63; }
    @Override public CableType cable() { return type; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(COVERED, REST);
        for (Direction d : Direction.values()) b.add(prop(d));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Direction against = ctx.getClickedFace().getOpposite();
        BlockState clicked = level.getBlockState(pos.relative(against));
        Direction rest = against;
        // Posé au bout d'un autre câble, il continue sur la même surface.
        if (clicked.getBlock() instanceof CableBlock && !clicked.getValue(COVERED)) rest = clicked.getValue(REST);
        return joined(defaultBlockState().setValue(REST, holds(level, pos, rest) ? rest : surface(level, pos)), level, pos);
    }

    private static BlockState joined(BlockState s, BlockGetter level, BlockPos pos) {
        for (Direction d : Direction.values()) s = s.setValue(prop(d), GridBlock.accepts(level, pos, d));
        return s;
    }

    private static boolean holds(BlockGetter level, BlockPos pos, Direction d) {
        BlockPos p = pos.relative(d);
        return level.getBlockState(p).isFaceSturdy(level, p, d.getOpposite());
    }

    /** Meilleure surface autour : le sol, puis un mur, puis le plafond. */
    private static Direction surface(BlockGetter level, BlockPos pos) {
        for (Direction d : new Direction[]{Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP}) if (holds(level, pos, d)) return d;
        return Direction.DOWN;
    }

    /** Câble enregistré par une version plus ancienne : retrouve sa surface et ses raccords. */
    public static void refresh(Level level, BlockPos pos) {
        for (Direction d : Direction.values()) if (!level.isLoaded(pos.relative(d))) return;
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof CableBlock)) return;
        BlockState now = joined(s.getValue(COVERED) || holds(level, pos, s.getValue(REST)) ? s : s.setValue(REST, surface(level, pos)), level, pos);
        if (now != s) level.setBlock(pos, now, 2);
    }

    @Override
    public BlockState updateShape(BlockState s, Direction d, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        furniture(level, otherPos);
        if (d == s.getValue(REST) && !holds(level, pos, d)) s = s.setValue(REST, surface(level, pos));
        return s.setValue(prop(d), GridBlock.accepts(level, pos, d));
    }

    private static void furniture(LevelAccessor level, BlockPos p) {
        if (level instanceof ServerLevel sl) Grid.of(sl).furniture(p, Furniture.is(level, p));
    }

    @Override
    public void neighborChanged(BlockState s, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
        // L'entité de bloc d'un meuble n'existe qu'après sa pose : on revérifie ici.
        BlockState now = s;
        for (Direction d : Direction.values()) if (pos.relative(d).equals(from)) {
            furniture(level, from);
            now = now.setValue(prop(d), GridBlock.accepts(level, pos, d));
        }
        if (now != s) level.setBlock(pos, now, 2);
    }

    @Override
    public void onPlace(BlockState s, Level level, BlockPos pos, BlockState old, boolean moved) {
        GridBlock.placed(s, level, pos);
        if (!old.is(this)) for (Direction d : Direction.values()) furniture(level, pos.relative(d));
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (s.getValue(COVERED)) return Shapes.block();
        // Un peu plus large que le câble, pour le viser sans peine.
        double r = Math.max(1.3, type.radius + 0.5);
        float[] c = CablePath.rest(s);
        VoxelShape out = around(c, c, r + 0.4);
        for (CablePath.Arm a : CablePath.arms(level, pos, s)) for (int i = 0; i < a.face(); i++) out = Shapes.or(out, around(a.points().get(i), a.points().get(i + 1), r));
        return out;
    }

    private static VoxelShape around(float[] a, float[] b, double r) {
        double[] lo = new double[3], hi = new double[3];
        for (int i = 0; i < 3; i++) {
            lo[i] = Math.max(0, Math.min(a[i], b[i]) - r);
            hi[i] = Math.min(16, Math.max(a[i], b[i]) + r);
        }
        return Block.box(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]);
    }

    /** On marche sur un câble apparent sans buter dessus. */
    @Override
    public VoxelShape getCollisionShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) { return s.getValue(COVERED) ? Shapes.block() : Shapes.empty(); }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new CableBlockEntity(pos, s); }

    /** Bloc plein sans entité de bloc : peut servir d'apparence. */
    public static boolean plain(BlockState s) {
        return !(s.getBlock() instanceof EntityBlock) && s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    // Caché, il arrête la lumière comme un mur.
    @Override
    public int getLightBlock(BlockState s, BlockGetter level, BlockPos pos) { return s.getValue(COVERED) ? level.getMaxLightLevel() : 0; }

    @Override
    public boolean propagatesSkylightDown(BlockState s, BlockGetter level, BlockPos pos) { return !s.getValue(COVERED); }

    @Override
    public float getShadeBrightness(BlockState s, BlockGetter level, BlockPos pos) { return s.getValue(COVERED) ? 0.2F : 1; }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        boolean covered = s.getValue(COVERED);
        if (!covered && held.getItem() instanceof BlockItem bi && plain(bi.getBlock().defaultBlockState())) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof CableBlockEntity be) {
                BlockState look = bi.getBlock().getStateForPlacement(new BlockPlaceContext(player, hand, held, hit));
                be.setCover(look != null && plain(look) ? look : bi.getBlock().defaultBlockState());
                level.setBlock(pos, s.setValue(COVERED, true), 3);
                be.sync();
                var sound = be.getCover().getSoundType();
                level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, 0.8F, 0.9F);
                if (!player.getAbilities().instabuild) held.shrink(1);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (covered && held.isEmpty() && player.isShiftKeyDown()) {
            uncover(level, pos, s);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    /** Dévoile le câble et rend le bloc qui le cachait. Les appareils posés dessus restent en place. */
    public static void uncover(Level level, BlockPos pos, BlockState s) {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof CableBlockEntity be)) return;
        dropCover(level, pos, be);
        level.setBlock(pos, (holds(level, pos, s.getValue(REST)) ? s : s.setValue(REST, surface(level, pos))).setValue(COVERED, false), 3);
        be.sync();
    }

    private static void dropCover(Level level, BlockPos pos, CableBlockEntity be) {
        if (be.getCover() == null) return;
        popResource(level, pos, new ItemStack(be.getCover().getBlock()));
        be.setCover(null);
    }

    @Override
    public void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!s.is(now.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof CableBlockEntity be) dropCover(level, pos, be);
        GridBlock.removed(s, now, level, pos);
        super.onRemove(s, level, pos, now, moved);
    }

    /** Le câble fond. Le mur qui le cachait reste en place. */
    public static void burn(ServerLevel level, BlockPos p) {
        BlockState left = Blocks.AIR.defaultBlockState();
        if (level.getBlockEntity(p) instanceof CableBlockEntity be && be.getCover() != null) {
            left = be.getCover();
            be.setCover(null);
        }
        level.setBlock(p, left, 3);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 16, 0.35, 0.35, 0.35, 0.02);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 24, 0.4, 0.4, 0.4, 0.3);
        level.playSound(null, p, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 0.8F);
        level.playSound(null, p, ElectricityMod.BREAKER, SoundSource.BLOCKS, 0.8F, 0.5F);
    }
}

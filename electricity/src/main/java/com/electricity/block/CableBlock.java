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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Câble électrique, posé sur le sol, un mur ou le plafond. Un clic avec un bloc le cache : il en prend l'apparence, comme les tuyaux de Liquids+. {@link Encastre} le pose dans un bloc déjà là. */
public class CableBlock extends Block implements EntityBlock, GridBlock {
    public static final BooleanProperty COVERED = BooleanProperty.create("covered");
    /** Caché sans remplir son bloc : dalle, barrière, verre… ou rien du tout (câble invisible). Laisse passer la lumière. */
    public static final BooleanProperty LOOSE = BooleanProperty.create("loose");
    /** Surface sur laquelle le câble est posé. */
    public static final DirectionProperty REST = DirectionProperty.create("rest");
    private final CableType type;

    public CableBlock(Properties p, CableType type) {
        super(p);
        this.type = type;
        BlockState s = stateDefinition.any().setValue(COVERED, false).setValue(LOOSE, false).setValue(REST, Direction.DOWN);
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
    public static boolean wall(BlockState s, BlockGetter level, BlockPos pos) { return s.canOcclude() && s.isSolidRender(level, pos) || solid(s); }

    /** Câble caché dans un bloc plein. */
    public static boolean solid(BlockState s) { return s.getBlock() instanceof CableBlock && s.getValue(COVERED) && !s.getValue(LOOSE); }

    @Override
    public void appendHoverText(ItemStack s, BlockGetter l, java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag f) { tip.add(net.minecraft.network.chat.Component.translatable("tooltip.electricity.cable").withStyle(net.minecraft.ChatFormatting.GRAY)); }

    @Override public Node.Kind kind() { return Node.Kind.CABLE; }
    @Override public int faces(BlockState s) { return 63; }
    @Override public CableType cable() { return type; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(COVERED, LOOSE, REST);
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

    static BlockState joined(BlockState s, BlockGetter level, BlockPos pos) {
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

    static void furniture(LevelAccessor level, BlockPos p) {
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
        if (solid(s)) return Shapes.block();
        if (s.getValue(COVERED)) {
            BlockState look = shown(level, pos);
            if (look != null) return look.getShape(level, pos, ctx);
            // Invisible : seul un électricien, outil ou câble en main, peut le viser.
            if (!(ctx instanceof EntityCollisionContext e && e.getEntity() instanceof Player p && (ElectricityMod.seesGrid(p) || p.getMainHandItem().getItem() instanceof BlockItem b && b.getBlock() instanceof CableBlock))) return Shapes.empty();
        }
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
    public VoxelShape getCollisionShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (solid(s)) return Shapes.block();
        BlockState look = s.getValue(COVERED) ? shown(level, pos) : null;
        return look == null ? Shapes.empty() : look.getCollisionShape(level, pos, ctx);
    }

    /** Bloc dont le câble a pris l'apparence, ou null. */
    public static BlockState shown(BlockGetter level, BlockPos pos) { return level.getBlockEntity(pos) instanceof CableBlockEntity be ? be.getCover() : null; }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new CableBlockEntity(pos, s); }

    /** Bloc plein et opaque : le câble caché vaut un mur. */
    public static boolean plain(BlockState s) { return s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) && s.getLightBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) >= 15; }

    /** Peut servir d'apparence : tout bloc dessiné par un modèle, quelle que soit sa forme. Pas un bloc double, qui éclaire ou qui a une fonction. */
    public static boolean looks(BlockState s) {
        if (s.getRenderShape() != RenderShape.MODEL || s.getLightEmission() > 0 || s.isSignalSource() || !s.getFluidState().isEmpty() && s.getBlock() instanceof LiquidBlock) return false;
        // Un câble ne doit pas avaler un tuyau, un robinet… de Liquids+.
        if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("flowcraft")) return false;
        if (s.getBlock() instanceof GridBlock || s.is(BlockTags.DOORS) || s.is(BlockTags.TRAPDOORS) || s.is(BlockTags.FENCE_GATES) || s.is(BlockTags.BEDS) || s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) return false;
        return !(s.getBlock() instanceof EntityBlock e) || !works(e, s);
    }

    /** Coffre, machine… : un bloc qui contient ou qui tourne ne se remplace pas. Un bloc décoratif dont l'entité ne garde que l'aspect, si. */
    private static boolean works(EntityBlock e, BlockState s) {
        try {
            BlockEntity be = e.newBlockEntity(BlockPos.ZERO, s);
            return be == null || be instanceof Container || be instanceof MenuProvider || be instanceof Covered;
        } catch (RuntimeException ex) {
            return true;
        }
    }

    // Caché, il arrête la lumière comme un mur.
    @Override
    public int getLightBlock(BlockState s, BlockGetter level, BlockPos pos) { return solid(s) ? level.getMaxLightLevel() : 0; }

    @Override
    public boolean propagatesSkylightDown(BlockState s, BlockGetter level, BlockPos pos) { return !solid(s); }

    @Override
    public float getShadeBrightness(BlockState s, BlockGetter level, BlockPos pos) { return solid(s) ? 0.2F : 1; }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        boolean covered = s.getValue(COVERED);
        if (!covered && held.getItem() instanceof BlockItem bi && looks(bi.getBlock().defaultBlockState())) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof CableBlockEntity be) {
                BlockState look = bi.getBlock().getStateForPlacement(new BlockPlaceContext(player, hand, held, hit));
                cover(level, pos, s, be, look != null && looks(look) ? look : bi.getBlock().defaultBlockState(), BlockItem.getBlockEntityData(held));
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

    /** Cache le câble sous ce bloc (null : invisible). {@code data} : ce que garde son entité de bloc, pour les blocs décoratifs des mods. */
    static void cover(Level level, BlockPos pos, BlockState s, CableBlockEntity be, BlockState look, CompoundTag data) {
        be.setCover(look, data);
        level.setBlock(pos, s.setValue(COVERED, true).setValue(LOOSE, look == null || !plain(look)), 3);
        be.sync();
        var sound = look == null ? SoundType.WOOL : look.getSoundType();
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, 0.8F, 0.9F);
    }

    /** Dévoile le câble et rend le bloc qui le cachait. Les appareils posés dessus restent en place. */
    public static void uncover(Level level, BlockPos pos, BlockState s) {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof CableBlockEntity be)) return;
        dropCover(level, pos, be);
        level.setBlock(pos, (holds(level, pos, s.getValue(REST)) ? s : s.setValue(REST, surface(level, pos))).setValue(COVERED, false).setValue(LOOSE, false), 3);
        be.sync();
    }

    private static void dropCover(Level level, BlockPos pos, CableBlockEntity be) {
        if (be.getCover() == null) return;
        ItemStack back = new ItemStack(be.getCover().getBlock());
        if (be.data() != null) back.addTagElement("BlockEntityTag", be.data().copy());
        popResource(level, pos, back);
        be.setCover(null, null);
    }

    @Override
    public void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!s.is(now.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof CableBlockEntity be) dropCover(level, pos, be);
        GridBlock.removed(s, now, level, pos);
        super.onRemove(s, level, pos, now, moved);
    }

    /** Le câble fond. Le mur qui le cachait reste en place. */
    public static void burn(ServerLevel level, BlockPos p) {
        Encastre.restore(level, p);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 16, 0.35, 0.35, 0.35, 0.02);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 24, 0.4, 0.4, 0.4, 0.3);
        level.playSound(null, p, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 0.8F);
        level.playSound(null, p, ElectricityMod.BREAKER, SoundSource.BLOCKS, 0.8F, 0.5F);
    }
}

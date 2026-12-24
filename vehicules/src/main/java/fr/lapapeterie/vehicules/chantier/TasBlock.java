package fr.lapapeterie.vehicules.chantier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Case d'un tas en vrac : une couche = un bloc de matière. Le contenu exact est dans {@link TasBlockEntity}, la répartition dans {@link Tas}. */
public class TasBlock extends BaseEntityBlock {
    public static final IntegerProperty COUCHES = BlockStateProperties.LAYERS;
    public static final int MAX = 8;
    private static final VoxelShape[] FORMES = new VoxelShape[MAX + 1];

    static {
        for (int i = 0; i <= MAX; i++) FORMES[i] = Block.box(0, 0, 0, 16, Math.max(1, i * 2), 16);
    }

    public TasBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(COUCHES, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(COUCHES);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return FORMES[s.getValue(COUCHES)];
    }

    @Override
    public RenderShape getRenderShape(BlockState s) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return new TasBlockEntity(p, s);
    }

    @Override
    public boolean isPathfindable(BlockState s, BlockGetter l, BlockPos p, PathComputationType t) {
        return s.getValue(COUCHES) < 5;
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter l, BlockPos p, BlockState s) {
        return l.getBlockEntity(p) instanceof TasBlockEntity t && t.dessus() != null ? new ItemStack(t.dessus().item()) : ItemStack.EMPTY;
    }

    /** Un clic : un bloc dans l'inventaire, pris au sommet du tas. */
    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player j, InteractionHand h, BlockHitResult hit) {
        if (h != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (l instanceof ServerLevel sl && j.mayBuild() && l.mayInteract(j, p)) {
            Vrac v = Tas.prend(sl, p);
            if (v != null) {
                ItemStack st = new ItemStack(v.item());
                if (!j.getInventory().add(st)) j.drop(st, false);
                l.playSound(null, p, v.bloc.defaultBlockState().getSoundType().getHitSound(), net.minecraft.sounds.SoundSource.BLOCKS, .8f, .9f);
            }
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    /** Cassé, soufflé ou remplacé : tout le contenu tombe, rien ne se perd. */
    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        if (!s.is(n.getBlock()) && l.getBlockEntity(p) instanceof TasBlockEntity t) {
            for (Vrac v : Vrac.TOUS) if (t.contenu[v.ordinal()] > 0) popResource(l, p, new ItemStack(v.item(), t.contenu[v.ordinal()]));
            t.vide();
        }
        super.onRemove(s, l, p, n, moved);
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState s, Direction d, BlockState v, LevelAccessor l, BlockPos p, BlockPos vp) {
        if (d == Direction.DOWN && !Tas.porte(l, vp)) l.scheduleTick(p, this, 2);
        return s;
    }

    /** Plus rien dessous : le tas s'écoule plus bas. */
    @Override
    @SuppressWarnings("deprecation")
    public void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
        if (!Tas.porte(l, p.below())) Tas.tombe(l, p);
    }
}

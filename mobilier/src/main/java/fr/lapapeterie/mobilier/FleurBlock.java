package fr.lapapeterie.mobilier;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Fleur plantée en pleine terre. Tout tient dans son état : pas d'entité, un parterre ne coûte que son dessin. */
public final class FleurBlock extends BushBlock {
    public static final String[] TOUTES = {"rose", "tulipe", "lavande", "marguerite", "hortensia", "tournesol", "lys", "pensee"};
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3, HUMIDE = IntegerProperty.create("humide", 0, 3);
    private static final VoxelShape FORME = Block.box(3, 0, 3, 13, 12, 13), HAUTE = Block.box(3, 0, 3, 13, 23, 13);
    private final boolean haute;

    FleurBlock(boolean haute) {
        super(Properties.of().noCollission().instabreak().randomTicks().sound(SoundType.GRASS).pushReaction(PushReaction.DESTROY));
        this.haute = haute;
        registerDefaultState(stateDefinition.any().setValue(AGE, 0).setValue(HUMIDE, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(AGE, HUMIDE);
    }

    @Override
    public boolean mayPlaceOn(BlockState s, BlockGetter l, BlockPos p) {
        return super.mayPlaceOn(s, l, p) || s.hasProperty(net.minecraft.world.level.block.FarmBlock.MOISTURE);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return haute && s.getValue(AGE) > 1 ? HAUTE : FORME;
    }

    @Override
    public void randomTick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
        int h = l.isRainingAt(p.above()) ? Culture.TREMPE : seche(s.getValue(HUMIDE), 6, r), a = s.getValue(AGE);
        if (h >= 2 && a < Plante.MURE && r.nextInt(3) == 0) a++;
        BlockState n = s.setValue(HUMIDE, h).setValue(AGE, a);
        if (n != s) l.setBlock(p, n, 2);
    }

    /** Un cran de moins, une fois sur {@code sur}. Un bloc est tiré toutes les 70 secondes environ. */
    static int seche(int h, int sur, RandomSource r) {
        return h > 0 && r.nextInt(sur) == 0 ? h - 1 : h;
    }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand hand, BlockHitResult hit) {
        ItemStack it = pl.getItemInHand(hand);
        boolean eau = Gestes.eau(it), mure = s.getValue(AGE) >= Plante.MURE && s.getValue(HUMIDE) > 0;
        if (hand != InteractionHand.MAIN_HAND || !eau && !it.isEmpty()) return InteractionResult.PASS;
        if (!(pl instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (eau) {
            Gestes.boit(sp, it);
            l.setBlock(p, s.setValue(HUMIDE, Culture.TREMPE), 2);
            Culture.soin(sp, sp.serverLevel(), p);
        } else if (mure) {
            Gestes.donne(sp, new ItemStack(this));
            l.setBlock(p, s.setValue(AGE, 1), 2);
            l.playSound(null, p, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, .8f, 1);
        } else sp.displayClientMessage(Culture.texte(Plante.graine(new ItemStack(this)), s.getValue(AGE), s.getValue(HUMIDE)), true);
        return InteractionResult.CONSUME;
    }

    /** Une fleur dans un pot en terre cuite du jeu : il devient l'un des nôtres. */
    static boolean empote(ServerPlayer p, BlockPos b, ItemStack it) {
        Level l = p.level();
        Plante g = Plante.graine(it);
        if (g == null || !l.getBlockState(b).is(Blocks.FLOWER_POT)) return false;
        l.setBlock(b, Mobilier.BLOCS.get("pot_fleur").defaultBlockState().setValue(MeubleBlock.BAISSE, MeubleBlock.descente(l, b) < 0), 3);
        if (l.getBlockEntity(b) instanceof MeubleEntity e) e.plante(0, g.id, 0);
        if (!p.getAbilities().instabuild) it.shrink(1);
        l.playSound(null, b, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1, 1);
        return true;
    }
}

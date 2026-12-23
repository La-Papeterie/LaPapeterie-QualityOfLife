package com.electricity.block;

import com.electricity.ElectricityMod;
import com.electricity.grid.Node;
import com.electricity.grid.Port;
import com.electricity.item.Bulb;
import com.electricity.item.BulbItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Luminaire. L'ampoule se visse par un clic. */
public class LampBlock extends DeviceBlock implements EntityBlock {
    public static final IntegerProperty LEVEL = BlockStateProperties.LEVEL;
    public final LampStyle style;

    public LampBlock(Properties p, LampStyle style) {
        super(p, style.strip() ? Node.Kind.STRIP : Node.Kind.LAMP, style.mount, style.shape);
        this.style = style;
        registerDefaultState(defaultBlockState().setValue(LEVEL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(LEVEL);
    }

    @Override protected Port port(Direction face) { return style.port(face); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new LampBlockEntity(pos, s); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
        return level.isClientSide || !style.plugged() || type != ElectricityMod.LAMP_ENTITY ? null : (l, p, st, be) -> { if (l.getGameTime() % 40 == 0) ((LampBlockEntity) be).checkOutlet(); };
    }

    @Override
    public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        // On passe sous un plafonnier et devant une applique sans se cogner.
        return style.plugged() ? super.getCollisionShape(s, l, p, c) : Shapes.empty();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState s, net.minecraft.world.entity.LivingEntity by, ItemStack stack) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof LampBlockEntity lamp) placed(level, lamp);
    }

    public static void placed(Level level, LampBlockEntity lamp) {
        var run = lamp.run();
        if (run.size() > 1) lamp.copy(run.get(1));
        else com.electricity.compat.Cinema.placed(level, lamp);
    }

    @Override public VoxelShape getOcclusionShape(BlockState s, BlockGetter l, BlockPos p) { return Shapes.empty(); }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return level.getBlockEntity(pos) instanceof LampBlockEntity lamp ? click(level, pos, lamp, player, hand) : InteractionResult.PASS;
    }

    /** Visser une ampoule, ou main vide : la régler (une lampe à poser a son propre interrupteur). */
    public static InteractionResult click(Level level, BlockPos pos, LampBlockEntity lamp, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        LampStyle style = lamp.style();
        int bulbs = lamp.bulbs();
        if (held.getItem() instanceof BulbItem bi && !style.strip()) {
            if (lamp.bulb == bi.bulb) return InteractionResult.CONSUME;
            if (!player.getAbilities().instabuild && held.getCount() < bulbs) {
                if (!level.isClientSide) player.displayClientMessage(Component.translatable("msg.electricity.need_bulbs", bulbs), true);
                return InteractionResult.CONSUME;
            }
            if (!level.isClientSide) {
                unscrew(level, pos, lamp, player);
                lamp.bulb = bi.bulb;
                if (!player.getAbilities().instabuild) held.shrink(bulbs);
                level.playSound(null, pos, SoundEvents.LANTERN_PLACE, SoundSource.BLOCKS, 0.5F, 1.4F);
                lamp.refresh();
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!held.isEmpty() || hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (style.plugged() && !player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                lamp.setOn(!lamp.on);
                level.playSound(null, pos, ElectricityMod.CLICK, SoundSource.BLOCKS, 0.5F, lamp.on ? 1.1F : 0.95F);
            }
        } else if (player instanceof ServerPlayer sp) lamp.open(sp);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Rend l'ampoule en place au joueur (ou au sol). */
    public static void unscrew(Level level, BlockPos pos, LampBlockEntity lamp, Player player) {
        if (lamp.bulb == Bulb.NONE || lamp.style().strip()) return;
        ItemStack old = new ItemStack(ElectricityMod.BULBS.get(lamp.bulb), lamp.bulbs());
        lamp.bulb = Bulb.NONE;
        // Une autre ampoule devra être associée de nouveau.
        lamp.box = 0;
        if (player == null) popResource(level, pos, old);
        else if (!player.getAbilities().instabuild && !player.getInventory().add(old)) player.drop(old, false);
    }

    @Override
    public void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!s.is(now.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof LampBlockEntity lamp) unscrew(level, pos, lamp, null);
        super.onRemove(s, level, pos, now, moved);
    }
}

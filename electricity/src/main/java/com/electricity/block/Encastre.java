package com.electricity.block;

import com.electricity.ElectricityMod;
import com.electricity.grid.GridBlock;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Câble en main droite et multimètre en main gauche : le câble se pose dans le bloc visé, sans rien creuser. Accroupi, il se pose dans le vide
 * devant, invisible. Casser un câble caché avec le multimètre en main ne retire que le câble.
 */
public final class Encastre {
    /** Sans prévenir les voisins : une barrière ou un mur garde ses raccords avec le bloc remplacé. */
    private static final int QUIET = 2 | 16;

    private Encastre() {}

    public static boolean ready(Player p) { return p.getOffhandItem().is(ElectricityMod.MULTIMETER) && p.getMainHandItem().getItem() instanceof BlockItem i && i.getBlock() instanceof CableBlock; }

    /** Clic droit ; PASS : le jeu continue comme d'habitude. */
    public static InteractionResult use(Player p, Level level, InteractionHand hand, BlockHitResult hit) {
        if (p.isSpectator()) return InteractionResult.PASS;
        InteractionResult hidden = fill(p, level, hand, hit);
        if (hidden != InteractionResult.PASS || !ready(p)) return hidden;
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.FAIL; // la main gauche ne mesure pas pendant la pose
        BlockPos pos = hit.getBlockPos();
        BlockState s = level.getBlockState(pos);
        CableBlock cable = (CableBlock) ((BlockItem) p.getMainHandItem().getItem()).getBlock();
        if (p.isSecondaryUseActive()) {
            // Câble apparent : il disparaît. Sinon, câble invisible dans le vide devant la face visée.
            if (s.getBlock() instanceof CableBlock && !s.getValue(CableBlock.COVERED)) {
                if (!level.isClientSide && allowed(p, level, pos, s) && level.getBlockEntity(pos) instanceof CableBlockEntity be) CableBlock.cover(level, pos, s, be, null, null);
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            BlockPos front = pos.relative(hit.getDirection());
            return level.getBlockState(front).isAir() ? insert(p, level, front, cable) : InteractionResult.FAIL;
        }
        if (s.getBlock() instanceof CableBlock) return s.getValue(CableBlock.COVERED) ? InteractionResult.FAIL : InteractionResult.PASS;
        return insert(p, level, pos, cable);
    }

    private static boolean allowed(Player p, Level level, BlockPos pos, BlockState s) {
        return p.mayBuild() && level.mayInteract(p, pos) && PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, p, pos, s, level.getBlockEntity(pos)); // zones protégées comprises
    }

    private static InteractionResult insert(Player p, Level level, BlockPos pos, CableBlock cable) {
        BlockState old = level.getBlockState(pos);
        BlockEntity be = level.getBlockEntity(pos);
        // Une entité qui travaille à chaque tick est une machine.
        boolean fits = old.isAir() || CableBlock.looks(old) && old.getDestroySpeed(level, pos) >= 0 && (be == null || old.getTicker(level, be.getType()) == null);
        if (!fits) {
            p.displayClientMessage(Component.translatable("msg.electricity.inside.no").withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        if (!allowed(p, level, pos, old)) return InteractionResult.FAIL;
        CompoundTag data = be == null ? null : be.saveWithoutMetadata();
        if (be != null) level.removeBlockEntity(pos);
        BlockState look = old.isAir() ? null : old, s = CableBlock.joined(cable.defaultBlockState(), level, pos).setValue(CableBlock.COVERED, true).setValue(CableBlock.LOOSE, look == null || !CableBlock.plain(look));
        level.setBlock(pos, s, QUIET);
        if (level.getBlockEntity(pos) instanceof CableBlockEntity c) {
            c.setCover(look, data);
            c.sync();
        }
        around(sl, pos);
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_CHAIN, SoundSource.BLOCKS, 0.7F, 1.1F);
        if (!p.getAbilities().instabuild) p.getMainHandItem().shrink(1);
        return InteractionResult.CONSUME;
    }

    /** Les câbles voisins se raccordent ou se détachent ; les autres blocs ne bougent pas. */
    private static void around(ServerLevel level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            BlockPos p = pos.relative(d);
            BlockState n = level.getBlockState(p);
            CableBlock.furniture(level, p);
            if (!(n.getBlock() instanceof CableBlock)) continue;
            BlockState now = n.setValue(CableBlock.prop(d.getOpposite()), GridBlock.accepts(level, p, d.getOpposite()));
            if (now != n) level.setBlock(p, now, QUIET);
        }
    }

    /** Bloc posé dans la case d'un câble invisible : le câble en prend l'apparence, au lieu de gêner la construction. */
    private static InteractionResult fill(Player p, Level level, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = p.getItemInHand(hand);
        if (!(held.getItem() instanceof BlockItem i) || i.getBlock() instanceof CableBlock) return InteractionResult.PASS;
        BlockPos pos = level.getBlockState(hit.getBlockPos()).canBeReplaced() ? hit.getBlockPos() : hit.getBlockPos().relative(hit.getDirection());
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof CableBlock) || !s.getValue(CableBlock.LOOSE) || CableBlock.shown(level, pos) != null) return InteractionResult.PASS;
        // Le clic sert d'abord au bloc visé (porte, coffre…).
        if (!p.isSecondaryUseActive() && level.getBlockState(hit.getBlockPos()).getMenuProvider(level, hit.getBlockPos()) != null) return InteractionResult.PASS;
        BlockState look = i.getBlock().getStateForPlacement(new BlockPlaceContext(p, hand, held, hit));
        if (look == null || !CableBlock.looks(look)) return InteractionResult.PASS;
        if (!level.isClientSide && allowed(p, level, pos, s) && level.getBlockEntity(pos) instanceof CableBlockEntity be) {
            CableBlock.cover(level, pos, s, be, look, BlockItem.getBlockEntityData(held));
            if (!p.getAbilities().instabuild) held.shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Retire le câble et remet le bloc qui le cachait, avec ses données. */
    public static void restore(ServerLevel level, BlockPos pos) {
        BlockState back = Blocks.AIR.defaultBlockState();
        CompoundTag data = null;
        if (level.getBlockEntity(pos) instanceof CableBlockEntity be && be.getCover() != null) {
            back = be.getCover();
            data = be.data();
            be.setCover(null, null);
        }
        level.setBlock(pos, back, back.isAir() ? 3 : QUIET);
        BlockEntity b = data == null ? null : level.getBlockEntity(pos);
        if (b != null) {
            b.load(data);
            b.setChanged();
            level.sendBlockUpdated(pos, back, back, 2);
        }
        around(level, pos);
    }

    /** Avant de casser ; faux : c'est fait, ne casse rien. */
    public static boolean breaks(Level level, Player p, BlockPos pos, BlockState s) {
        if (!(level instanceof ServerLevel sl) || !(s.getBlock() instanceof CableBlock) || !s.getValue(CableBlock.COVERED) || !p.getMainHandItem().is(ElectricityMod.MULTIMETER) && !p.getOffhandItem().is(ElectricityMod.MULTIMETER)) return true;
        restore(sl, pos);
        if (!p.getAbilities().instabuild) Block.popResource(level, pos, new ItemStack(s.getBlock()));
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_CHAIN, SoundSource.BLOCKS, 0.7F, 0.8F);
        return false;
    }
}

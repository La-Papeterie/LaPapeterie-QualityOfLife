package com.electricity.block;

import com.electricity.ElectricityMod;
import com.electricity.grid.Node;
import com.electricity.grid.Port;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Bouton de volet : touche du haut pour monter, touche du bas pour descendre, un appui pendant la course arrête. Le modèle connecté se commande aussi par la box. */
public class ShutterSwitchBlock extends DeviceBlock implements EntityBlock {
    public final boolean smart;

    public ShutterSwitchBlock(Properties p, boolean smart) {
        super(p, Node.Kind.SWITCH, Mount.WALL, Block.box(5, 5, 14.9, 11, 11, 16));
        this.smart = smart;
    }

    @Override protected Port port(Direction face) { return plate(face, 8, 3, 3); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new ShutterSwitchBlockEntity(pos, s); }
    @Override public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return Shapes.empty(); }

    public static boolean up(BlockPos pos, BlockHitResult hit) { return hit.getLocation().y - pos.getY() > 0.5; }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.getItemInHand(hand).is(ElectricityMod.TOOL_CASE)) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ShutterSwitchBlockEntity be) {
            boolean up = up(pos, hit);
            level.playSound(null, pos, ElectricityMod.CLICK, SoundSource.BLOCKS, 0.6F, up ? 1.08F : 0.94F);
            if (!be.press(up)) player.displayClientMessage(Component.translatable(be.shutters().isEmpty() ? "msg.electricity.shutter.none" : "msg.electricity.shutter.dead"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

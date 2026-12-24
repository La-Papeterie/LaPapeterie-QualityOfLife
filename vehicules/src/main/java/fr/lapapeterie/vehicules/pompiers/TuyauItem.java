package fr.lapapeterie.vehicules.pompiers;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/**
 * Tuyau de remplissage ou lance. Un clic sur une borne, une cuve ou un camion le branche ; la lance coule tant qu'on garde le clic,
 * le tuyau remplit le camion sur lequel on clique ensuite. Accroupi et clic en l'air : débrancher. Tout se passe dans {@link Pompiers}.
 */
public class TuyauItem extends Item {
    public final boolean lance;
    /** Posé par le client : cherche l'eau simulée visée, que le serveur ne connaît pas. */
    public static java.util.function.Consumer<Player> cherche = j -> {};

    public TuyauItem(Properties p, boolean lance) {
        super(p);
        this.lance = lance;
    }

    public static Source source(ItemStack s) {
        return Source.lit(s.getTagElement("source"));
    }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        Player j = c.getPlayer();
        if (j == null) return InteractionResult.PASS;
        // Branchée, la lance arrose aussi quand on vise un bloc ; accroupi, on la rebranche.
        if (lance && source(c.getItemInHand()) != null && !j.isShiftKeyDown()) return InteractionResult.PASS;
        if (j instanceof ServerPlayer s) return Pompiers.branche(s, c.getItemInHand(), c.getClickedPos(), c.getClickedFace()) ? InteractionResult.CONSUME : InteractionResult.PASS;
        // Le client continue vers use(), qui cherche l'eau simulée.
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level l, Player j, InteractionHand h) {
        ItemStack s = j.getItemInHand(h);
        BlockHitResult eau = getPlayerPOVHitResult(l, j, ClipContext.Fluid.ANY);
        boolean dansEau = eau.getType() == HitResult.Type.BLOCK && !l.getFluidState(eau.getBlockPos()).isEmpty();
        if (j.isShiftKeyDown() || source(s) == null) {
            if (l.isClientSide) cherche.accept(j);
            if (j instanceof ServerPlayer p) {
                if (dansEau) Pompiers.branche(p, s, eau.getBlockPos(), eau.getDirection());
                else if (source(s) != null) Pompiers.debranche(p, s);
                else if (eau.getType() == HitResult.Type.MISS) Pompiers.dit(p, "Clique sur une borne, un camion-citerne ou une cuve d'eau pour brancher");
            }
            return InteractionResultHolder.consume(s);
        }
        if (!lance) return InteractionResultHolder.pass(s);
        j.startUsingItem(h);
        return InteractionResultHolder.consume(s);
    }

    @Override
    public void onUseTick(Level l, LivingEntity e, ItemStack s, int reste) {
        if (lance && e instanceof ServerPlayer j) Pompiers.lance(j, s);
    }

    @Override
    public void releaseUsing(ItemStack s, Level l, LivingEntity e, int reste) {
        if (e instanceof ServerPlayer) Pompiers.coule(s, false);
    }

    /** Changer l'état « coule » ne doit pas faire sauter l'objet dans la main. */
    @Override
    public boolean allowNbtUpdateAnimation(Player j, InteractionHand h, ItemStack a, ItemStack b) {
        return false;
    }

    @Override
    public int getUseDuration(ItemStack s) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack s) {
        return UseAnim.NONE;
    }

    @Override
    public void appendHoverText(ItemStack s, Level l, List<Component> t, TooltipFlag f) {
        for (String x : lance ? new String[]{"Clic sur une borne ou un camion-citerne : brancher", "Clic maintenu : arroser", "Accroupi + clic : débrancher ou rebrancher"}
                : new String[]{"Clic sur une borne ou une cuve d'eau, puis sur le camion", "Accroupi + clic : débrancher"}) t.add(Component.literal(x).withStyle(ChatFormatting.GRAY));
    }
}

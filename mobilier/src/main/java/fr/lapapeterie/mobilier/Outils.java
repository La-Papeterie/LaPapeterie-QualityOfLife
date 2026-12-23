package fr.lapapeterie.mobilier;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Pot de peinture, rouleau et catalogue. */
public final class Outils {
    /** Faces peintes par un pot, et par un trempage du rouleau. */
    public static final int POT_FACES = 128, ROULEAU_FACES = 24;

    public static final Item CATALOGUE = new Item(new Item.Properties().stacksTo(1)) {
        @Override
        public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
            if (l.isClientSide) fr.lapapeterie.mobilier.client.MobilierClient.catalogue();
            return InteractionResultHolder.sidedSuccess(p.getItemInHand(h), l.isClientSide);
        }
    };

    private Outils() {}

    static boolean outil(ItemStack s) {
        return s.getItem() instanceof Pot || s.getItem() instanceof Rouleau;
    }

    public static ItemStack pot(int c) {
        ItemStack s = new ItemStack(Mobilier.POT);
        s.getOrCreateTag().putInt("Couleur", c & 0xFFFFFF);
        return s;
    }

    public static int couleur(ItemStack s) {
        return s.hasTag() && s.getTag().contains("Couleur") ? s.getTag().getInt("Couleur") : 0xF2F0EB;
    }

    private static void nom(ItemStack s, List<Component> t) {
        t.add(Component.literal(String.format("■ #%06X", couleur(s))).withStyle(x -> x.withColor(couleur(s))));
    }

    static final class Pot extends Item {
        Pot() {
            super(new Item.Properties().stacksTo(16));
        }

        @Override
        public InteractionResult useOn(UseOnContext c) {
            if (!(c.getLevel().getBlockEntity(c.getClickedPos()) instanceof MeubleEntity e) || !e.def().bac) return InteractionResult.PASS;
            if (c.getLevel().isClientSide) return InteractionResult.SUCCESS;
            if (e.peinture > POT_FACES) {
                c.getPlayer().displayClientMessage(Component.literal("Le bac est déjà plein"), true);
                return InteractionResult.CONSUME;
            }
            int n = couleur(c.getItemInHand()), a = e.couleur(), k = e.peinture;
            e.peinture += POT_FACES;
            if (k > 0) { // deux couleurs dans le bac se mélangent
                int m = 0;
                for (int s = 0; s <= 16; s += 8) m |= ((a >> s & 255) * k + (n >> s & 255) * POT_FACES) / e.peinture << s;
                n = m;
            }
            e.couleur(n);
            c.getLevel().playSound(null, c.getClickedPos(), SoundEvents.HONEY_BLOCK_PLACE, SoundSource.BLOCKS, 1, .8f);
            if (!c.getPlayer().getAbilities().instabuild) {
                c.getItemInHand().shrink(1);
                c.getPlayer().getInventory().placeItemBackInInventory(new ItemStack(Mobilier.POT_VIDE));
            }
            return InteractionResult.CONSUME;
        }

        @Override
        public void appendHoverText(ItemStack s, Level l, List<Component> t, TooltipFlag f) {
            nom(s, t);
            t.add(Component.literal("À verser dans un bac à peinture").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }

    static final class Rouleau extends Item {
        Rouleau() {
            super(new Item.Properties().stacksTo(1));
        }

        private static int reste(ItemStack s) {
            return s.hasTag() ? s.getTag().getInt("Reste") : 0;
        }

        @Override
        public InteractionResult useOn(UseOnContext c) {
            Level l = c.getLevel();
            Player p = c.getPlayer();
            if (p == null) return InteractionResult.PASS;
            if (l.isClientSide) return InteractionResult.SUCCESS;
            ItemStack s = c.getItemInHand();
            BlockPos b = c.getClickedPos();
            if (l.getBlockEntity(b) instanceof PartieBlock.Entite x && x.maitre() != null) b = x.maitre();
            MeubleEntity e = l.getBlockEntity(b) instanceof MeubleEntity m ? m : null;
            if (e != null && e.def().bac) {
                if (e.peinture <= 0) {
                    p.displayClientMessage(Component.literal("Le bac est vide : verse un pot de peinture"), true);
                    return InteractionResult.CONSUME;
                }
                int meme = couleur(s) == e.couleur() ? reste(s) : 0, n = Math.min(ROULEAU_FACES - meme, e.peinture);
                s.getOrCreateTag().putInt("Couleur", e.couleur());
                s.getOrCreateTag().putInt("Reste", meme + n);
                e.peinture -= n;
                e.couleur(e.peinture == 0 ? e.def().teinte : e.couleur());
                l.playSound(null, b, SoundEvents.HONEY_BLOCK_STEP, SoundSource.PLAYERS, 1, 1.2f);
                p.displayClientMessage(Component.literal("Rouleau chargé : " + (meme + n) + " faces"), true);
                return InteractionResult.CONSUME;
            }
            if (p.isShiftKeyDown() && e == null) { // accroupi : on enlève la peinture
                if (l instanceof ServerLevel sl && Peinture.of(sl).peint(sl, b, c.getClickedFace(), 0)) l.playSound(null, b, SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, .7f, 1);
                return InteractionResult.CONSUME;
            }
            if (reste(s) <= 0) {
                p.displayClientMessage(Component.literal("Rouleau sec : trempe-le dans un bac à peinture"), true);
                return InteractionResult.CONSUME;
            }
            if (!p.mayUseItemAt(b, c.getClickedFace(), s)) return InteractionResult.FAIL;
            if (e == null && l.getBlockState(b).getRenderShape() != net.minecraft.world.level.block.RenderShape.MODEL) {
                p.displayClientMessage(Component.literal("Ce bloc ne se peint pas"), true);
                return InteractionResult.CONSUME;
            }
            if (e != null) {
                if (e.def().teinte < 0 || e.couleur() == couleur(s)) return InteractionResult.CONSUME;
                e.couleur(couleur(s));
            } else if (!Peinture.of((ServerLevel) l).peint((ServerLevel) l, b, c.getClickedFace(), 0xFF000000 | couleur(s))) return InteractionResult.CONSUME;
            if (!p.getAbilities().instabuild) s.getTag().putInt("Reste", reste(s) - 1);
            l.playSound(null, b, SoundEvents.SLIME_BLOCK_STEP, SoundSource.PLAYERS, .5f, 1.3f + l.random.nextFloat() * .2f);
            return InteractionResult.CONSUME;
        }

        @Override public boolean isBarVisible(ItemStack s) { return reste(s) > 0; }
        @Override public int getBarWidth(ItemStack s) { return Math.round(13f * reste(s) / ROULEAU_FACES); }
        @Override public int getBarColor(ItemStack s) { return couleur(s); }

        @Override
        public void appendHoverText(ItemStack s, Level l, List<Component> t, TooltipFlag f) {
            if (reste(s) > 0) nom(s, t);
            t.add(Component.literal(reste(s) > 0 ? reste(s) + " faces restantes · accroupi : enlever la peinture" : "À tremper dans un bac à peinture").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }
}

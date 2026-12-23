package fr.lapapeterie.mobilier;

import java.util.Map;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;

/** Fabrication demandée depuis les établis. Le serveur vérifie tout : distance, matériaux. */
public final class Reseau {
    public static final ResourceLocation MEUBLE = Mobilier.id("fabrique"), COULEUR = Mobilier.id("melange");

    private Reseau() {}

    static void init() {
        ServerPlayNetworking.registerGlobalReceiver(MEUBLE, (srv, p, h, b, r) -> {
            BlockPos pos = b.readBlockPos();
            String id = b.readUtf(64);
            srv.execute(() -> fabrique(p, pos, id));
        });
        ServerPlayNetworking.registerGlobalReceiver(COULEUR, (srv, p, h, b, r) -> {
            BlockPos pos = b.readBlockPos();
            int c = b.readInt();
            srv.execute(() -> melange(p, pos, c));
        });
    }

    private static boolean pres(ServerPlayer p, BlockPos pos, String atelier) {
        return p.isAlive() && !p.isSpectator() && p.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) < 64 && p.level().getBlockState(pos).getBlock() instanceof MeubleBlock m && atelier.equals(m.def.atelier);
    }

    public static boolean va(ItemStack s, String cle) {
        return cle.startsWith("#") ? s.is(TagKey.create(Registries.ITEM, new ResourceLocation(cle.substring(1)))) : BuiltInRegistries.ITEM.getKey(s.getItem()).toString().equals(cle);
    }

    public static int possede(Inventory inv, String cle) {
        int n = 0;
        for (ItemStack s : inv.items) if (va(s, cle)) n += s.getCount();
        return n;
    }

    private static void prend(Inventory inv, String cle, int n) {
        for (ItemStack s : inv.items) {
            if (n <= 0) return;
            if (!va(s, cle)) continue;
            int k = Math.min(n, s.getCount());
            s.shrink(k);
            n -= k;
        }
    }

    private static void fabrique(ServerPlayer p, BlockPos pos, String id) {
        MeubleBlock b = Mobilier.BLOCS.get(id);
        if (b == null || !pres(p, pos, "meubles")) return;
        Inventory inv = p.getInventory();
        if (!p.getAbilities().instabuild) {
            for (Map.Entry<String, Integer> c : b.def.cout.entrySet()) if (possede(inv, c.getKey()) < c.getValue()) return;
            b.def.cout.forEach((k, n) -> prend(inv, k, n));
        }
        inv.placeItemBackInInventory(new ItemStack(b));
        p.level().playSound(null, pos, SoundEvents.UI_STONECUTTER_TAKE_RESULT, SoundSource.BLOCKS, .8f, 1);
    }

    private static void melange(ServerPlayer p, BlockPos pos, int c) {
        if (!pres(p, pos, "couleur")) return;
        if (!p.getAbilities().instabuild) {
            ItemStack pot = null, dye = null;
            for (ItemStack s : p.getInventory().items) {
                if (s.is(Mobilier.POT_VIDE)) pot = s;
                if (s.getItem() instanceof DyeItem) dye = s;
            }
            if (pot == null || dye == null) return;
            pot.shrink(1);
            dye.shrink(1);
        }
        p.getInventory().placeItemBackInInventory(Outils.pot(c));
        p.level().playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1, .9f);
    }

    public static FriendlyByteBuf meuble(BlockPos p, String id) {
        FriendlyByteBuf b = PacketByteBufs.create();
        b.writeBlockPos(p);
        b.writeUtf(id, 64);
        return b;
    }

    public static FriendlyByteBuf couleur(BlockPos p, int c) {
        FriendlyByteBuf b = PacketByteBufs.create();
        b.writeBlockPos(p);
        b.writeInt(c);
        return b;
    }
}

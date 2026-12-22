package com.cinematv.shop;

import com.cinematv.CinemaTV;
import com.cinematv.block.ShopBlockEntity;
import com.cinematv.block.SnackMachineBlockEntity;
import com.cinematv.block.TicketMachineBlockEntity;
import com.cinematv.cinema.CinemaBook;
import com.cinematv.cinema.Snack;
import com.cinematv.compat.Eco;
import com.cinematv.compat.EcoBar;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Point de vente d'un cinéma : caisse Économie réglée sur « Cinéma » (places et snacks), distributeur de tickets
 * en mode cinéma (places), machine à pop-corn et distributeur de snacks. Les ventes vont à l'entreprise.
 */
public final class CineShop {
    /** Vend les places des séances. */
    public static boolean tickets(BlockEntity be) {
        return EcoBar.isCinema(be) || be instanceof TicketMachineBlockEntity m && m.cinema;
    }

    public static boolean snacks(BlockEntity be) {
        return EcoBar.isCinema(be) || be instanceof SnackMachineBlockEntity;
    }

    public static boolean is(BlockEntity be) {
        return tickets(be) || snacks(be);
    }

    public static String company(BlockEntity be) {
        return be instanceof ShopBlockEntity s ? s.bizId : EcoBar.biz(be);
    }

    public static String name(BlockEntity be) {
        String n = be instanceof ShopBlockEntity s ? s.company() : (String) EcoBar.who(be)[0];
        return n.isEmpty() ? "Cinéma" : n;
    }

    /** Prix d'un snack ici (centimes), 0 s'il n'est pas vendu. */
    public static long price(BlockEntity be, Snack s) {
        return be instanceof SnackMachineBlockEntity m ? m.price[s.ordinal()] : EcoBar.isCinema(be) ? EcoBar.snackPrice(be, s) : 0;
    }

    /** Prix d'une place ici, ou -1 : celui de la séance. */
    public static long seatPrice(BlockEntity be) {
        return be instanceof TicketMachineBlockEntity m ? m.seatPrice : -1;
    }

    private static void say(ServerPlayer p, String s) {
        p.displayClientMessage(Component.literal(s), true);
    }

    public static void handle(ServerPlayer p, BlockPos pos, JsonObject j, boolean settings) {
        if (!p.level().isLoaded(pos)) return;
        BlockEntity be = p.level().getBlockEntity(pos);
        if (!is(be)) return;
        double d = p.distanceToSqr(pos.getCenter());
        if (settings) {
            // Prix des snacks d'une caisse (les distributeurs passent par ShopPacket)
            if (d > 64 * 64 || !EcoBar.isCinema(be) || !EcoBar.canManage(p, be)) return;
            EcoBar.snackPrices(be, s -> j.has(s.key()) ? j.get(s.key()).getAsLong() : 0);
            say(p, "§aPrix enregistrés");
            return;
        }
        if (d > 10 * 10) return;
        boolean card = j.has("pin");
        String pin = card ? j.get("pin").getAsString() : "";
        if (j.has("snack")) {
            int i = j.get("snack").getAsInt();
            if (i < 0 || i >= Snack.ALL.length) return;
            Snack s = Snack.ALL[i];
            long price = price(be, s);
            if (price <= 0) return;
            Object[] who = be instanceof ShopBlockEntity m ? new Object[]{m.company(), m.owner, m.ownerName} : EcoBar.who(be);
            if (!Sales.pay(p, pos, (String) who[0], company(be), "cinema:Snacks", (java.util.UUID) who[1], (String) who[2], price, card, pin, s.label)) return;
            Sales.give(p, new ItemStack(CinemaTV.SNACKS.get(s).get()));
            say(p, "§a" + s.label + " · " + Eco.format(price));
        } else if (j.has("print")) {
            int n = CinemaBook.printMine(p, company(be));
            say(p, n == 0 ? "§7Aucune réservation à imprimer" : "§a" + n + (n > 1 ? " billets imprimés" : " billet imprimé"));
        } else if (tickets(be)) {
            if (company(be).isEmpty()) {
                say(p, "§cCe point de vente n'est relié à aucune entreprise");
                return;
            }
            var a = j.getAsJsonArray("seats");
            int[] seats = new int[Math.min(a.size(), 16)];
            for (int i = 0; i < seats.length; i++) seats[i] = a.get(i).getAsInt();
            String err = CinemaBook.buy(p, company(be), j.get("room").getAsString(), j.get("show").getAsInt(), j.get("at").getAsLong(), seats,
                    seatPrice(be), true, (cents, label) -> Eco.pay(p, cents, card, pin, name(be) + " · " + label));
            say(p, err != null ? "§c✖ " + err : "§aBon film !");
        }
    }

    private CineShop() {}
}

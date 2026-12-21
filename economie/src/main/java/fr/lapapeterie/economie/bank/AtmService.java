package fr.lapapeterie.economie.bank;

import fr.lapapeterie.economie.LaPapeterieEconomie;
import fr.lapapeterie.economie.block.AtmBlock;
import fr.lapapeterie.economie.config.EconomyConfig;
import fr.lapapeterie.economie.item.BankCardItem;
import fr.lapapeterie.economie.money.CashHelper;
import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.economie.network.AtmActionPacket;
import fr.lapapeterie.economie.network.AtmStatePacket;
import fr.lapapeterie.economie.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Logique serveur des distributeurs automatiques. */
public final class AtmService {
    private static final double MAX_DISTANCE_SQ = 8 * 8;
    private static final int HISTORY_LINES = 6;

    private AtmService() {}

    public static void open(ServerPlayer player, BlockPos pos) {
        EconomyAPI.ensureAccount(player.getUUID(), fr.lapapeterie.economie.util.RpNames.of(player));
        sendState(player, pos, false, "", false);
    }

    public static void handle(ServerPlayer player, AtmActionPacket packet) {
        BlockPos pos = packet.pos;
        if (player.distanceToSqr(Vec3.atCenterOf(pos)) > MAX_DISTANCE_SQ
                || !(player.level().getBlockState(pos).getBlock() instanceof AtmBlock)) {
            return;
        }
        String name = fr.lapapeterie.economie.util.RpNames.of(player);
        EconomyAPI.ensureAccount(player.getUUID(), name);

        if (packet.action == AtmActionPacket.Action.ORDER_CARD) {
            if (!EconomyAPI.isPinFormatValid(packet.pin)) {
                sendState(player, pos, false, "Le code doit comporter exactement 4 chiffres.", true);
                return;
            }
            long price = MoneyFormat.toCents(EconomyConfig.CARD_PRICE.get());
            if (!EconomyAPI.withdraw(player.getUUID(), price, "Frais de carte bancaire")) {
                sendState(player, pos, false, "Solde insuffisant pour commander une carte.", true);
                return;
            }
            ItemStack card = EconomyAPI.issueCard(player, packet.pin);
            if (!player.getInventory().add(card)) {
                player.drop(card, false);
            }
            LaPapeterieEconomie.LOGGER.info("[Banque] Nouvelle carte émise pour {}", name);
            sendState(player, pos, false, "Voici votre carte. Gardez votre code secret ! Les anciennes cartes sont en opposition.", false);
            return;
        }

        // Toutes les autres opérations exigent une carte et son code.
        EconomyAPI.CardInfo card = EconomyAPI.findCard(player);
        if (card == null) {
            sendState(player, pos, false, "Insérez une carte bancaire.", true);
            return;
        }
        EconomyAPI.PaymentResult pinResult = EconomyAPI.checkPin(card, packet.pin);
        if (pinResult != EconomyAPI.PaymentResult.OK) {
            if (pinResult == EconomyAPI.PaymentResult.CARD_BLOCKED) {
                LaPapeterieEconomie.LOGGER.info("[Banque] Carte de {} bloquée au DAB (utilisée par {})", card.ownerName(), name);
            }
            sendState(player, pos, false, EconomyAPI.describe(pinResult, player), true);
            return;
        }

        switch (packet.action) {
            case UNLOCK -> sendState(player, pos, true, "Code correct.", false);
            case WITHDRAW -> {
                long cents = packet.cents;
                long max = MoneyFormat.toCents(EconomyConfig.MAX_WITHDRAW.get());
                boolean billsOnly = EconomyConfig.ATM_BILLS_ONLY.get();
                if (cents <= 0) {
                    sendState(player, pos, true, "Montant invalide.", true);
                    return;
                }
                if (billsOnly && cents % 500 != 0) {
                    sendState(player, pos, true, "Le distributeur ne délivre que des billets (multiples de 5 €).", true);
                    return;
                }
                if (cents > max) {
                    sendState(player, pos, true, "Plafond de retrait : " + MoneyFormat.format(max) + ".", true);
                    return;
                }
                String label = card.owner().equals(player.getUUID()) ? "Retrait DAB" : "Retrait DAB (par " + name + ")";
                if (!EconomyAPI.withdraw(card.owner(), cents, label)) {
                    sendState(player, pos, true, "Solde insuffisant.", true);
                    return;
                }
                CashHelper.giveCash(player, cents, true);
                playSound(player, pos);
                sendState(player, pos, true, "Retrait de " + MoneyFormat.format(cents) + " effectué. N'oubliez pas vos billets !", false);
            }
            case DEPOSIT_ALL -> {
                long cents = CashHelper.removeAllCash(player);
                if (cents <= 0) {
                    sendState(player, pos, true, "Vous n'avez pas d'argent liquide sur vous.", true);
                    return;
                }
                String label = card.owner().equals(player.getUUID()) ? "Dépôt DAB" : "Dépôt DAB (par " + name + ")";
                EconomyAPI.deposit(card.owner(), cents, label);
                playSound(player, pos);
                sendState(player, pos, true, "Dépôt de " + MoneyFormat.format(cents) + " effectué.", false);
            }
            default -> {
            }
        }
    }

    private static void playSound(ServerPlayer player, BlockPos pos) {
        player.level().playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 0.8F, 1.2F);
    }

    /**
     * @param unlocked le code vient d'être validé : on peut afficher le solde et l'historique du compte de la carte.
     */
    public static void sendState(ServerPlayer player, BlockPos pos, boolean unlocked, String message, boolean error) {
        EconomyAPI.CardInfo card = EconomyAPI.findCard(player);
        boolean show = unlocked && card != null && !card.blocked();
        List<String> history = new ArrayList<>();
        long balance = 0;
        if (show) {
            SimpleDateFormat format = new SimpleDateFormat("dd/MM HH:mm");
            for (BankData.Transaction transaction : EconomyAPI.getHistory(card.owner())) {
                if (history.size() >= HISTORY_LINES) {
                    break;
                }
                String amount = (transaction.delta() > 0 ? "+" : "") + MoneyFormat.format(transaction.delta());
                history.add(format.format(new Date(transaction.time())) + "  " + amount + "  " + transaction.label());
            }
            balance = EconomyAPI.getBalance(card.owner());
        }
        ModNetwork.sendTo(player, new AtmStatePacket(
                pos,
                card != null,
                card != null && card.blocked(),
                show,
                card == null ? 0 : EconomyAPI.pinAttemptsLeft(card.owner()),
                card == null ? fr.lapapeterie.economie.util.RpNames.of(player) : card.ownerName(),
                card == null ? "" : BankCardItem.mask(BankCardItem.getNumber(card.stack())),
                balance,
                CashHelper.countCash(player),
                MoneyFormat.toCents(EconomyConfig.CARD_PRICE.get()),
                EconomyConfig.ATM_BILLS_ONLY.get(),
                history,
                message,
                error));
    }
}

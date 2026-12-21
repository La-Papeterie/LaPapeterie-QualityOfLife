package fr.lapapeterie.economie.bank;

import fr.lapapeterie.economie.LaPapeterieEconomie;
import fr.lapapeterie.economie.config.EconomyConfig;
import fr.lapapeterie.economie.item.BankCardItem;
import fr.lapapeterie.economie.money.CashHelper;
import fr.lapapeterie.economie.money.MoneyFormat;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * API publique de « La Papeterie - Économie ».
 * <p>
 * Tous les montants sont en <b>centimes</b> (1 € = 100). Les méthodes doivent être
 * appelées côté serveur, sur le thread principal.
 */
public final class EconomyAPI {
    private static final SecureRandom RANDOM = new SecureRandom();

    private EconomyAPI() {}

    /** Résultat d'un paiement. */
    public enum PaymentResult {
        OK,
        NO_CARD,
        WRONG_PIN,
        CARD_BLOCKED,
        INSUFFICIENT_FUNDS
    }

    private static BankData data() {
        MinecraftServer server = fr.lapapeterie.economie.LaPapeterieEconomie.server();
        if (server == null) {
            throw new IllegalStateException("L'API économie ne peut être utilisée que lorsqu'un serveur tourne.");
        }
        return BankData.get(server);
    }

    // ------------------------------------------------------------------ Comptes

    public static boolean hasAccount(UUID player) {
        return data().get(player) != null;
    }

    /**
     * Ouvre un compte avec un solde initial choisi (ex. 0 pour une entreprise), ou met à jour le nom s'il existe.
     */
    public static BankData.Account openAccount(UUID id, String name, long initialCents) {
        BankData data = data();
        BankData.Account account = data.get(id);
        if (account == null) {
            return data.create(id, name, initialCents);
        }
        return ensureAccount(id, name);
    }

    /** Renvoie le compte du joueur, en l'ouvrant (avec le solde de départ) s'il n'existe pas. */
    public static BankData.Account ensureAccount(UUID player, String name) {
        BankData data = data();
        BankData.Account account = data.get(player);
        if (account == null) {
            account = data.create(player, name, MoneyFormat.toCents(EconomyConfig.STARTING_BALANCE.get()));
            LaPapeterieEconomie.LOGGER.info("[Banque] Compte ouvert pour {} ({})", name, player);
        } else if (name != null && !name.isEmpty() && !name.equals(account.name)) {
            account.name = name;
            data.setDirty();
        }
        return account;
    }

    /** Change l'intitulé d'un compte existant (ex. changement de nom du personnage). */
    public static boolean renameAccount(UUID id, String name) {
        BankData data = data();
        BankData.Account account = data.get(id);
        if (account == null || name == null || name.isBlank()) return false;
        account.name = name.trim();
        data.setDirty();
        return true;
    }

    /**
     * Ferme définitivement un compte : solde, historique et carte disparaissent (ex. identité révoquée).
     * Un joueur retrouvera un compte neuf, avec le solde de départ, à sa prochaine connexion.
     */
    public static boolean closeAccount(UUID id) {
        boolean ok = data().remove(id);
        if (ok) LaPapeterieEconomie.LOGGER.info("[Banque] Compte {} fermé", id);
        return ok;
    }

    /** Pseudo connu pour ce compte (ou l'UUID si inconnu). */
    public static String getName(UUID player) {
        BankData.Account account = data().get(player);
        return account != null && account.name != null && !account.name.isEmpty() ? account.name : player.toString();
    }

    public static long getBalance(UUID player) {
        BankData.Account account = data().get(player);
        return account == null ? 0 : account.balance;
    }

    public static List<BankData.Transaction> getHistory(UUID player) {
        BankData.Account account = data().get(player);
        return account == null ? List.of() : account.getHistory();
    }

    /** Les comptes les plus riches, du plus riche au moins riche. */
    public static List<Map.Entry<UUID, BankData.Account>> getRichest(int limit) {
        List<Map.Entry<UUID, BankData.Account>> entries = new ArrayList<>(data().all().entrySet());
        entries.sort(Comparator.comparingLong((Map.Entry<UUID, BankData.Account> e) -> e.getValue().balance).reversed());
        return entries.subList(0, Math.min(limit, entries.size()));
    }

    // -------------------------------------------------------------- Opérations

    /** Crédite le compte. */
    public static void deposit(UUID player, long cents, String label) {
        if (cents <= 0) {
            return;
        }
        BankData data = data();
        BankData.Account account = ensureAccount(player, null);
        account.balance += cents;
        account.record(cents, label);
        data.setDirty();
    }

    /**
     * Débite le compte si le solde est suffisant.
     * @return false si le solde est insuffisant (rien n'est débité).
     */
    public static boolean withdraw(UUID player, long cents, String label) {
        if (cents < 0) {
            return false;
        }
        BankData data = data();
        BankData.Account account = ensureAccount(player, null);
        if (account.balance < cents) {
            return false;
        }
        if (cents > 0) {
            account.balance -= cents;
            account.record(-cents, label);
            data.setDirty();
        }
        return true;
    }

    /** Débite le compte même si le solde devient négatif (amendes, taxes...). */
    public static void forceWithdraw(UUID player, long cents, String label) {
        if (cents <= 0) {
            return;
        }
        BankData data = data();
        BankData.Account account = ensureAccount(player, null);
        account.balance -= cents;
        account.record(-cents, label);
        data.setDirty();
    }

    /** Fixe le solde (administration). */
    public static void setBalance(UUID player, long cents, String label) {
        BankData data = data();
        BankData.Account account = ensureAccount(player, null);
        long delta = cents - account.balance;
        account.balance = cents;
        account.record(delta, label);
        data.setDirty();
    }

    /** Virement de compte à compte. */
    public static boolean transfer(UUID from, UUID to, long cents, String label) {
        if (cents <= 0 || from.equals(to)) {
            return false;
        }
        if (!withdraw(from, cents, label + " → " + getName(to))) {
            return false;
        }
        deposit(to, cents, label + " ← " + getName(from));
        return true;
    }

    // ------------------------------------------------------------------ Cartes

    /** Génère un numéro de carte au format « 4973 1234 5678 9012 ». */
    public static String newCardNumber() {
        StringBuilder sb = new StringBuilder("4973");
        for (int i = 0; i < 12; i++) {
            if (i % 4 == 0) {
                sb.append(' ');
            }
            sb.append(RANDOM.nextInt(10));
        }
        return sb.toString();
    }

    /** Nombre de codes faux avant blocage de la carte. */
    public static final int MAX_PIN_ATTEMPTS = 3;

    /** Un code de carte valide : exactement 4 chiffres. */
    public static boolean isPinFormatValid(String pin) {
        return pin != null && pin.matches("\\d{4}");
    }

    private static String hashPin(String cardNumber, String pin) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(("lapapeterie:" + cardNumber + ":" + pin).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Émet une nouvelle carte pour le joueur, protégée par le code choisi.
     * L'ancienne carte (s'il y en avait une) est mise en opposition et ne fonctionnera plus.
     */
    public static ItemStack issueCard(ServerPlayer player, String pin) {
        if (!isPinFormatValid(pin)) {
            throw new IllegalArgumentException("Le code doit faire 4 chiffres");
        }
        BankData data = data();
        BankData.Account account = ensureAccount(player.getUUID(), fr.lapapeterie.economie.util.RpNames.of(player));
        account.cardNumber = newCardNumber();
        account.pinHash = hashPin(account.cardNumber, pin);
        account.pinAttempts = 0;
        account.cardBlocked = false;
        data.setDirty();
        return BankCardItem.create(player.getUUID(), fr.lapapeterie.economie.util.RpNames.of(player), account.cardNumber);
    }

    /** Carte trouvée dans un inventaire : l'objet et le titulaire du compte débité. */
    public record CardInfo(ItemStack stack, UUID owner, String ownerName, boolean blocked) {}

    /**
     * Carte encore active (pas en opposition), quel que soit le joueur qui la porte :
     * comme une vraie carte, elle fonctionne pour quiconque connaît le code.
     */
    @Nullable
    public static CardInfo cardInfo(ItemStack stack) {
        if (!(stack.getItem() instanceof BankCardItem)) {
            return null;
        }
        UUID owner = BankCardItem.getOwner(stack);
        String number = BankCardItem.getNumber(stack);
        if (owner == null || number == null) {
            return null;
        }
        BankData.Account account = data().get(owner);
        if (account == null || !number.equals(account.cardNumber)) {
            return null;
        }
        return new CardInfo(stack, owner, getName(owner), account.cardBlocked);
    }

    /**
     * Carte utilisable portée par le joueur : en priorité la sienne, sinon la première carte active trouvée.
     */
    @Nullable
    public static CardInfo findCard(ServerPlayer player) {
        CardInfo fallback = null;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            CardInfo info = cardInfo(inventory.getItem(i));
            if (info != null) {
                if (info.owner().equals(player.getUUID())) {
                    return info;
                }
                if (fallback == null) {
                    fallback = info;
                }
            }
        }
        return fallback;
    }

    /** Vrai si le joueur porte une carte active et non bloquée. */
    public static boolean hasValidCard(ServerPlayer player) {
        CardInfo info = findCard(player);
        return info != null && !info.blocked();
    }

    /**
     * Vérifie le code d'une carte. Après {@link #MAX_PIN_ATTEMPTS} codes faux, la carte est bloquée.
     * @return OK, WRONG_PIN ou CARD_BLOCKED.
     */
    public static PaymentResult checkPin(CardInfo card, String pin) {
        BankData data = data();
        BankData.Account account = data.get(card.owner());
        if (account == null || account.cardBlocked) {
            return PaymentResult.CARD_BLOCKED;
        }
        if (account.pinHash != null && isPinFormatValid(pin)
                && account.pinHash.equals(hashPin(account.cardNumber, pin))) {
            if (account.pinAttempts != 0) {
                account.pinAttempts = 0;
                data.setDirty();
            }
            return PaymentResult.OK;
        }
        account.pinAttempts++;
        if (account.pinAttempts >= MAX_PIN_ATTEMPTS) {
            account.cardBlocked = true;
            account.record(0, "Carte bloquée (3 codes faux)");
        }
        data.setDirty();
        return account.cardBlocked ? PaymentResult.CARD_BLOCKED : PaymentResult.WRONG_PIN;
    }

    /** Essais de code restants avant blocage. */
    public static int pinAttemptsLeft(UUID owner) {
        BankData.Account account = data().get(owner);
        return account == null ? 0 : Math.max(0, MAX_PIN_ATTEMPTS - account.pinAttempts);
    }

    // -------------------------------------------------------------- Paiements

    /**
     * Paiement par carte bancaire avec code. Le compte débité est celui du titulaire de la carte.
     */
    public static PaymentResult payByCard(ServerPlayer player, long cents, String label, String pin) {
        CardInfo card = findCard(player);
        if (card == null) {
            return PaymentResult.NO_CARD;
        }
        PaymentResult pinResult = checkPin(card, pin);
        if (pinResult != PaymentResult.OK) {
            return pinResult;
        }
        String fullLabel = card.owner().equals(player.getUUID()) ? label : label + " (par " + fr.lapapeterie.economie.util.RpNames.of(player) + ")";
        return withdraw(card.owner(), cents, fullLabel) ? PaymentResult.OK : PaymentResult.INSUFFICIENT_FUNDS;
    }

    /** Paiement en liquide, la monnaie est rendue automatiquement. */
    public static PaymentResult payInCash(ServerPlayer player, long cents) {
        return CashHelper.takeCash(player, cents) ? PaymentResult.OK : PaymentResult.INSUFFICIENT_FUNDS;
    }

    /** Message lisible pour un échec de paiement. */
    public static String describe(PaymentResult result, @Nullable ServerPlayer player) {
        return switch (result) {
            case OK -> "Paiement accepté.";
            case NO_CARD -> "Aucune carte bancaire valide sur vous.";
            case WRONG_PIN -> {
                CardInfo card = player == null ? null : findCard(player);
                int left = card == null ? 0 : pinAttemptsLeft(card.owner());
                yield "Code faux. Encore " + left + " essai" + (left > 1 ? "s" : "") + " avant blocage.";
            }
            case CARD_BLOCKED -> "Carte bloquée : commandez une nouvelle carte au distributeur.";
            case INSUFFICIENT_FUNDS -> "Paiement refusé : solde insuffisant.";
        };
    }

    public static String format(long cents) {
        return MoneyFormat.format(cents);
    }
}

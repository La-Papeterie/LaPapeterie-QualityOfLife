package fr.lapapeterie.economie.command;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.lapapeterie.economie.LaPapeterieEconomie;
import fr.lapapeterie.economie.bank.BankData;
import fr.lapapeterie.economie.bank.EconomyAPI;
import fr.lapapeterie.economie.money.CashHelper;
import fr.lapapeterie.economie.money.MoneyFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.text.SimpleDateFormat;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Commandes joueurs : /solde, /virement.
 * Commandes administrateur (permission 2) : /eco ...
 */
public final class EconomyCommands {
    private EconomyCommands() {}

    private enum AdminOp { ADD, REMOVE, SET }

    /** Avec MinePhone, les joueurs passent par le téléphone : les commandes joueurs sont désactivées. */
    public static boolean playerCommandsEnabled() {
        return !net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("minephone");
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        if (playerCommandsEnabled()) {
            dispatcher.register(Commands.literal("solde").executes(EconomyCommands::balance));

            dispatcher.register(Commands.literal("virement")
                    .then(Commands.argument("joueur", EntityArgument.player())
                            .then(Commands.argument("montant", DoubleArgumentType.doubleArg(0.01))
                                    .executes(EconomyCommands::transfer))));
        }

        dispatcher.register(Commands.literal("eco")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("ajouter")
                        .then(Commands.argument("joueurs", GameProfileArgument.gameProfile())
                                .then(Commands.argument("montant", DoubleArgumentType.doubleArg(0.01))
                                        .executes(ctx -> admin(ctx, AdminOp.ADD)))))
                .then(Commands.literal("retirer")
                        .then(Commands.argument("joueurs", GameProfileArgument.gameProfile())
                                .then(Commands.argument("montant", DoubleArgumentType.doubleArg(0.01))
                                        .executes(ctx -> admin(ctx, AdminOp.REMOVE)))))
                .then(Commands.literal("definir")
                        .then(Commands.argument("joueurs", GameProfileArgument.gameProfile())
                                .then(Commands.argument("montant", DoubleArgumentType.doubleArg())
                                        .executes(ctx -> admin(ctx, AdminOp.SET)))))
                .then(Commands.literal("voir")
                        .then(Commands.argument("joueur", GameProfileArgument.gameProfile())
                                .executes(EconomyCommands::view)))
                .then(Commands.literal("classement").executes(EconomyCommands::top))
                .then(Commands.literal("rsa")
                        .executes(EconomyCommands::rsaInfo)
                        .then(Commands.argument("montant", DoubleArgumentType.doubleArg(0))
                                .executes(EconomyCommands::rsaSet)))
                .then(Commands.literal("carte")
                        .then(Commands.argument("joueur", EntityArgument.player())
                                .then(Commands.argument("code", StringArgumentType.word())
                                        .executes(EconomyCommands::giveCard))))
                .then(Commands.literal("liquide")
                        .then(Commands.argument("joueur", EntityArgument.player())
                                .then(Commands.argument("montant", DoubleArgumentType.doubleArg(0.01))
                                        .executes(EconomyCommands::giveCash)))));
    }

    private static Component money(long cents) {
        return Component.literal(MoneyFormat.format(cents)).withStyle(cents < 0 ? ChatFormatting.RED : ChatFormatting.GOLD);
    }

    private static int balance(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        EconomyAPI.ensureAccount(player.getUUID(), fr.lapapeterie.economie.util.RpNames.of(player));
        long balance = EconomyAPI.getBalance(player.getUUID());
        long cash = CashHelper.countCash(player);
        ctx.getSource().sendSuccess(() -> Component.literal("Compte en banque : ").withStyle(ChatFormatting.GRAY)
                .append(money(balance))
                .append(Component.literal("  |  Liquide : ").withStyle(ChatFormatting.GRAY))
                .append(money(cash)), false);
        return 1;
    }

    private static int transfer(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer from = ctx.getSource().getPlayerOrException();
        ServerPlayer to = EntityArgument.getPlayer(ctx, "joueur");
        long cents = MoneyFormat.toCents(DoubleArgumentType.getDouble(ctx, "montant"));
        if (from.getUUID().equals(to.getUUID())) {
            ctx.getSource().sendFailure(Component.literal("Vous ne pouvez pas vous faire un virement à vous-même."));
            return 0;
        }
        EconomyAPI.ensureAccount(to.getUUID(), fr.lapapeterie.economie.util.RpNames.of(to));
        if (!EconomyAPI.transfer(from.getUUID(), to.getUUID(), cents, "Virement")) {
            ctx.getSource().sendFailure(Component.literal("Solde insuffisant pour ce virement."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Virement de ").withStyle(ChatFormatting.GREEN)
                .append(money(cents)).append(" envoyé à " + fr.lapapeterie.economie.util.RpNames.of(to) + "."), false);
        to.sendSystemMessage(Component.literal("Vous avez reçu un virement de ").withStyle(ChatFormatting.GREEN)
                .append(money(cents)).append(" de la part de " + fr.lapapeterie.economie.util.RpNames.of(from) + "."));
        return 1;
    }

    private static int admin(CommandContext<CommandSourceStack> ctx, AdminOp op) throws CommandSyntaxException {
        Collection<GameProfile> profiles = GameProfileArgument.getGameProfiles(ctx, "joueurs");
        long cents = MoneyFormat.toCents(DoubleArgumentType.getDouble(ctx, "montant"));
        String adminName = ctx.getSource().getTextName();
        for (GameProfile profile : profiles) {
            UUID id = profile.getId();
            EconomyAPI.ensureAccount(id, profile.getName());
            String label;
            switch (op) {
                case ADD -> {
                    label = "Crédit administrateur";
                    EconomyAPI.deposit(id, cents, label);
                }
                case REMOVE -> {
                    label = "Débit administrateur";
                    EconomyAPI.forceWithdraw(id, cents, label);
                }
                default -> {
                    label = "Solde fixé par l'administration";
                    EconomyAPI.setBalance(id, cents, label);
                }
            }
            long newBalance = EconomyAPI.getBalance(id);
            LaPapeterieEconomie.LOGGER.info("[Banque] {} : {} {} pour {} (nouveau solde {})",
                    adminName, op, MoneyFormat.format(cents), profile.getName(), MoneyFormat.format(newBalance));
            ctx.getSource().sendSuccess(() -> Component.literal(profile.getName() + " — nouveau solde : ")
                    .withStyle(ChatFormatting.GRAY).append(money(newBalance)), true);
            ServerPlayer online = ctx.getSource().getServer().getPlayerList().getPlayer(id);
            if (online != null) {
                online.sendSystemMessage(Component.literal("[Banque] " + label + " — nouveau solde : ")
                        .withStyle(ChatFormatting.AQUA).append(money(newBalance)));
            }
        }
        return profiles.size();
    }

    private static int view(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Collection<GameProfile> profiles = GameProfileArgument.getGameProfiles(ctx, "joueur");
        SimpleDateFormat format = new SimpleDateFormat("dd/MM/yyyy HH:mm");
        for (GameProfile profile : profiles) {
            if (!EconomyAPI.hasAccount(profile.getId())) {
                ctx.getSource().sendFailure(Component.literal(profile.getName() + " n'a pas encore de compte."));
                continue;
            }
            long balance = EconomyAPI.getBalance(profile.getId());
            ctx.getSource().sendSuccess(() -> Component.literal("— Compte de " + profile.getName() + " : ")
                    .withStyle(ChatFormatting.AQUA).append(money(balance)), false);
            List<BankData.Transaction> history = EconomyAPI.getHistory(profile.getId());
            for (int i = 0; i < Math.min(10, history.size()); i++) {
                BankData.Transaction t = history.get(i);
                ctx.getSource().sendSuccess(() -> Component.literal("  " + format.format(new Date(t.time())) + "  ")
                        .withStyle(ChatFormatting.DARK_GRAY)
                        .append(Component.literal((t.delta() > 0 ? "+" : "") + MoneyFormat.format(t.delta()))
                                .withStyle(t.delta() >= 0 ? ChatFormatting.GREEN : ChatFormatting.RED))
                        .append(Component.literal("  " + t.label()).withStyle(ChatFormatting.GRAY)), false);
            }
        }
        return 1;
    }

    private static int top(CommandContext<CommandSourceStack> ctx) {
        List<Map.Entry<UUID, BankData.Account>> richest = EconomyAPI.getRichest(10);
        ctx.getSource().sendSuccess(() -> Component.literal("— Classement des fortunes —").withStyle(ChatFormatting.AQUA), false);
        int rank = 1;
        for (Map.Entry<UUID, BankData.Account> entry : richest) {
            int position = rank++;
            ctx.getSource().sendSuccess(() -> Component.literal(position + ". " + entry.getValue().getName() + " : ")
                    .withStyle(ChatFormatting.GRAY).append(money(entry.getValue().getBalance())), false);
        }
        return richest.size();
    }

    private static int giveCard(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "joueur");
        String code = StringArgumentType.getString(ctx, "code");
        if (!EconomyAPI.isPinFormatValid(code)) {
            ctx.getSource().sendFailure(Component.literal("Le code doit comporter exactement 4 chiffres."));
            return 0;
        }
        ItemStack card = EconomyAPI.issueCard(player, code);
        if (!player.getInventory().add(card)) {
            player.drop(card, false);
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Nouvelle carte bancaire remise à "
                + fr.lapapeterie.economie.util.RpNames.of(player) + " (les anciennes sont en opposition)."), true);
        return 1;
    }

    private static int giveCash(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "joueur");
        long cents = MoneyFormat.toCents(DoubleArgumentType.getDouble(ctx, "montant"));
        CashHelper.giveCash(player, cents, false);
        LaPapeterieEconomie.LOGGER.info("[Banque] {} a donné {} en liquide à {}",
                ctx.getSource().getTextName(), MoneyFormat.format(cents), fr.lapapeterie.economie.util.RpNames.of(player));
        ctx.getSource().sendSuccess(() -> Component.literal(MoneyFormat.format(cents) + " en liquide donnés à "
                + fr.lapapeterie.economie.util.RpNames.of(player) + "."), true);
        return 1;
    }

    private static int rsaInfo(CommandContext<CommandSourceStack> ctx) {
        long cents = BankData.get(ctx.getSource().getServer()).rsaCents;
        ctx.getSource().sendSuccess(() -> Component.literal(cents > 0
                ? "RSA : " + EconomyAPI.format(cents) + " versé le " + fr.lapapeterie.economie.bank.Rsa.PAY_DAY + " de chaque mois."
                : "RSA désactivé (/eco rsa <montant>).").withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    private static int rsaSet(CommandContext<CommandSourceStack> ctx) {
        BankData data = BankData.get(ctx.getSource().getServer());
        data.rsaCents = Math.round(DoubleArgumentType.getDouble(ctx, "montant") * 100);
        data.setDirty();
        return rsaInfo(ctx);
    }
}

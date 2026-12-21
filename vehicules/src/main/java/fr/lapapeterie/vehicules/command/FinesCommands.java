package fr.lapapeterie.vehicules.command;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.vehicules.fines.Fine;
import fr.lapapeterie.vehicules.fines.FineData;
import fr.lapapeterie.vehicules.fines.FineService;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * /amendes                         : ouvrir ses avis de contravention (sans téléphone)
 * /amendes impayees                : (police/admin) liste des impayés avec leur ancienneté
 * /amendes voir &lt;n°&gt;              : (police/admin) détail d'un avis, conducteur réel compris
 * /amendes attribuer &lt;n°&gt; &lt;joueur&gt; : (police/admin) attribuer un avis « à identifier »
 * /amendes delai &lt;n°&gt; &lt;heures&gt;     : (admin) ajouter du délai à l'échéance
 * /amendes annuler &lt;n°&gt;           : (admin) annuler un avis
 * /amendes police ajouter|retirer &lt;joueur&gt; / liste : (admin) gérer les policiers
 */
public final class FinesCommands {
    private FinesCommands() {}

    /** Avec MinePhone, les joueurs passent par l'appli du téléphone : seules les commandes admin restent. */
    public static boolean playerCommandsEnabled() {
        return !net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("minephone");
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("amendes")
                .requires(s -> playerCommandsEnabled() || s.hasPermission(2))
                .executes(ctx -> {
                    FineService.sendList(ctx.getSource().getPlayerOrException(), true, "", false);
                    return 1;
                })
                .then(Commands.literal("impayees").requires(FinesCommands::police).executes(FinesCommands::unpaid))
                .then(Commands.literal("voir").requires(FinesCommands::police)
                        .then(Commands.argument("numero", LongArgumentType.longArg(1)).executes(FinesCommands::show)))
                .then(Commands.literal("attribuer").requires(FinesCommands::police)
                        .then(Commands.argument("numero", LongArgumentType.longArg(1))
                                .then(Commands.argument("joueur", GameProfileArgument.gameProfile())
                                        .executes(FinesCommands::assign))))
                .then(Commands.literal("delai").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("numero", LongArgumentType.longArg(1))
                                .then(Commands.argument("heures", IntegerArgumentType.integer(1, 24 * 365))
                                        .executes(FinesCommands::extend))))
                .then(Commands.literal("annuler").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("numero", LongArgumentType.longArg(1)).executes(FinesCommands::cancel)))
                .then(Commands.literal("police").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("ajouter").then(Commands.argument("joueurs", GameProfileArgument.gameProfile())
                                .executes(ctx -> setPolice(ctx, true))))
                        .then(Commands.literal("retirer").then(Commands.argument("joueurs", GameProfileArgument.gameProfile())
                                .executes(ctx -> setPolice(ctx, false))))
                        .then(Commands.literal("liste").executes(FinesCommands::listPolice))));
    }

    private static boolean police(CommandSourceStack source) {
        if (source.hasPermission(2)) {
            return true;
        }
        if (!playerCommandsEnabled()) {
            return false;
        }
        return source.getEntity() instanceof ServerPlayer player && FineService.isPolice(player);
    }

    private static Fine fine(CommandContext<CommandSourceStack> ctx) {
        Fine fine = FineData.get(ctx.getSource().getServer()).get(LongArgumentType.getLong(ctx, "numero"));
        if (fine == null) {
            ctx.getSource().sendFailure(Component.literal("Avis introuvable."));
        }
        return fine;
    }

    private static int unpaid(CommandContext<CommandSourceStack> ctx) {
        long now = System.currentTimeMillis();
        List<Fine> open = new ArrayList<>();
        for (Fine fine : FineData.get(ctx.getSource().getServer()).all()) {
            if (fine.status.isOpen()) {
                open.add(fine);
            }
        }
        open.sort(Comparator.comparingLong(f -> f.time));
        ctx.getSource().sendSuccess(() -> Component.literal("— Avis non réglés (" + open.size() + ") —").withStyle(ChatFormatting.AQUA), false);
        for (Fine fine : open) {
            String who = fine.status == Fine.Status.A_IDENTIFIER ? "À identifier" : fine.holderName;
            String due = fine.dueAt == 0 ? "" : (fine.dueAt > now
                    ? " — échéance dans " + FineService.formatDuration(fine.dueAt - now)
                    : " — échéance dépassée");
            ctx.getSource().sendSuccess(() -> Component.literal("n° " + fine.id + "  ").withStyle(ChatFormatting.WHITE)
                    .append(Component.literal(who + "  ").withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal(MoneyFormat.format(fine.amount) + " (" + fine.status.label + ")")
                            .withStyle(fine.status == Fine.Status.MAJOREE ? ChatFormatting.RED : ChatFormatting.GOLD))
                    .append(Component.literal("  émis il y a " + FineService.formatDuration(now - fine.time) + due)
                            .withStyle(ChatFormatting.GRAY)), false);
        }
        return open.size();
    }

    private static int show(CommandContext<CommandSourceStack> ctx) {
        Fine fine = fine(ctx);
        if (fine == null) {
            return 0;
        }
        List<String> lines = List.of(
                "— Avis n° " + fine.id + " (" + fine.status.label + ") —",
                "Date : " + FineService.formatDate(fine.time) + "  —  Radar " + fine.radarPos.toShortString(),
                "Véhicule : " + fine.model + "  —  " + (fine.isRegistered() ? fine.plate : "sans carte grise"),
                "Vitesse : " + fine.measured + " km/h (retenue " + fine.retained + ") pour " + fine.limit,
                "Montant : " + MoneyFormat.format(fine.amount) + " (majoré : " + MoneyFormat.format(fine.majoredAmount) + ")",
                "Destinataire : " + (fine.holderName.isEmpty() ? "à identifier" : fine.holderName) + (fine.designated ? " (désigné)" : ""),
                "Conducteur réel : " + (fine.driverName.isEmpty() ? "inconnu" : fine.driverName),
                "Photo : " + (fine.hasPhoto ? "oui (ouvrez /amendes, onglet Police)" : "non"));
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            ChatFormatting color = i == 0 ? ChatFormatting.AQUA : ChatFormatting.GRAY;
            ctx.getSource().sendSuccess(() -> Component.literal(line).withStyle(color), false);
        }
        return 1;
    }

    private static int assign(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Fine fine = fine(ctx);
        if (fine == null) {
            return 0;
        }
        Collection<GameProfile> profiles = GameProfileArgument.getGameProfiles(ctx, "joueur");
        if (profiles.size() != 1) {
            ctx.getSource().sendFailure(Component.literal("Indiquez un seul joueur."));
            return 0;
        }
        if (fine.status != Fine.Status.A_IDENTIFIER) {
            ctx.getSource().sendFailure(Component.literal("Cet avis est déjà attribué."));
            return 0;
        }
        GameProfile profile = profiles.iterator().next();
        FineService.address(ctx.getSource().getServer(), fine, profile.getId(), profile.getName());
        ctx.getSource().sendSuccess(() -> Component.literal("Avis n° " + fine.id + " attribué à " + profile.getName() + "."), true);
        return 1;
    }

    private static int extend(CommandContext<CommandSourceStack> ctx) {
        Fine fine = fine(ctx);
        if (fine == null) {
            return 0;
        }
        int hours = IntegerArgumentType.getInteger(ctx, "heures");
        if (!FineService.extend(ctx.getSource().getServer(), fine, hours)) {
            ctx.getSource().sendFailure(Component.literal("Cet avis n'a pas d'échéance en cours."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Avis n° " + fine.id + " : " + hours + " h de délai ajoutées (échéance dans "
                + FineService.formatDuration(fine.dueAt - System.currentTimeMillis()) + ")."), true);
        return 1;
    }

    private static int cancel(CommandContext<CommandSourceStack> ctx) {
        Fine fine = fine(ctx);
        if (fine == null) {
            return 0;
        }
        if (!FineService.cancel(ctx.getSource().getServer(), fine)) {
            ctx.getSource().sendFailure(Component.literal("Cet avis est déjà clos."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Avis n° " + fine.id + " annulé."), true);
        return 1;
    }

    private static int setPolice(CommandContext<CommandSourceStack> ctx, boolean value) throws CommandSyntaxException {
        FineData data = FineData.get(ctx.getSource().getServer());
        for (GameProfile profile : GameProfileArgument.getGameProfiles(ctx, "joueurs")) {
            data.setPolice(profile.getId(), value);
            ctx.getSource().sendSuccess(() -> Component.literal(profile.getName() + (value ? " fait maintenant partie" : " ne fait plus partie")
                    + " de la police."), true);
        }
        return 1;
    }

    private static int listPolice(CommandContext<CommandSourceStack> ctx) {
        FineData data = FineData.get(ctx.getSource().getServer());
        List<String> names = new ArrayList<>();
        for (UUID id : data.police()) {
            names.add(ctx.getSource().getServer().getProfileCache() == null ? id.toString()
                    : ctx.getSource().getServer().getProfileCache().get(id).map(GameProfile::getName).orElse(id.toString()));
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Police : " + (names.isEmpty() ? "personne (les opérateurs ont tous les droits)" : String.join(", ", names))), false);
        return names.size();
    }
}

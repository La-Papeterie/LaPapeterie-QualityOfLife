package fr.lapapeterie.vehicules.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.lapapeterie.vehicules.item.CarteGriseItem;
import fr.lapapeterie.vehicules.registration.RegistrationData;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

/**
 * /immat &lt;plaque&gt;           (police / admin) : consulter le fichier des cartes grises
 * /immat supprimer &lt;plaque&gt; (admin) : annuler une immatriculation
 * /mescartesgrises            : liste de ses véhicules
 */
public final class ImmatCommands {
    private ImmatCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("immat")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("supprimer")
                        .then(Commands.argument("plaque", StringArgumentType.greedyString())
                                .executes(ImmatCommands::remove)))
                .then(Commands.literal("duplicata")
                        .then(Commands.argument("plaque", StringArgumentType.greedyString())
                                .executes(ImmatCommands::duplicate)))
                .then(Commands.argument("plaque", StringArgumentType.greedyString())
                        .executes(ImmatCommands::lookup)));

        if (FinesCommands.playerCommandsEnabled()) {
            dispatcher.register(Commands.literal("mescartesgrises").executes(ImmatCommands::mine));
        }
    }

    private static int lookup(CommandContext<CommandSourceStack> ctx) {
        String plate = StringArgumentType.getString(ctx, "plaque");
        RegistrationData.Registration r = RegistrationData.get(ctx.getSource().getServer()).byPlate(plate);
        if (r == null) {
            ctx.getSource().sendFailure(Component.literal("Aucun véhicule immatriculé " + RegistrationData.normalize(plate) + "."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("— Fichier des immatriculations : " + r.plate + " —").withStyle(ChatFormatting.AQUA), false);
        ctx.getSource().sendSuccess(() -> Component.literal("Modèle : " + r.model).withStyle(ChatFormatting.GRAY), false);
        ctx.getSource().sendSuccess(() -> Component.literal("Titulaire : " + r.ownerName).withStyle(ChatFormatting.GRAY), false);
        ctx.getSource().sendSuccess(() -> Component.literal("Depuis le : " + fr.lapapeterie.vehicules.util.GameDate.format(r.date, true)
                + "  (formule n° " + r.serial + ")").withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> ctx) {
        String plate = StringArgumentType.getString(ctx, "plaque");
        if (!RegistrationData.get(ctx.getSource().getServer()).remove(plate)) {
            ctx.getSource().sendFailure(Component.literal("Plaque inconnue."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Immatriculation " + RegistrationData.normalize(plate) + " annulée."), true);
        return 1;
    }

    private static int duplicate(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        RegistrationData.Registration r = RegistrationData.get(ctx.getSource().getServer())
                .byPlate(StringArgumentType.getString(ctx, "plaque"));
        if (r == null) {
            ctx.getSource().sendFailure(Component.literal("Plaque inconnue."));
            return 0;
        }
        ItemStack stack = CarteGriseItem.create(r);
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Duplicata de " + r.plate + " délivré."), true);
        return 1;
    }

    private static int mine(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        List<RegistrationData.Registration> list = RegistrationData.get(ctx.getSource().getServer()).byOwner(player.getUUID());
        if (list.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal("Vous n'avez aucun véhicule immatriculé.").withStyle(ChatFormatting.GRAY), false);
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("— Vos véhicules —").withStyle(ChatFormatting.AQUA), false);
        for (RegistrationData.Registration r : list) {
            ctx.getSource().sendSuccess(() -> Component.literal(r.plate + "  ").withStyle(ChatFormatting.WHITE)
                    .append(Component.literal(r.model).withStyle(ChatFormatting.GRAY)), false);
        }
        return list.size();
    }
}

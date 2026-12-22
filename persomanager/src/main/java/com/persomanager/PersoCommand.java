package com.persomanager;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.BiConsumer;

/**
 * /perso                        -> ouvre l'éditeur si un admin l'a autorisé
 * /perso autoriser <joueur>     -> autorise UNE modification (le joueur tape /perso)
 * /perso retirer <joueur>       -> retire l'autorisation
 * /perso ouvrir <joueur>        -> ouvre directement l'éditeur chez le joueur, avec le choix du sexe
 * /perso reset <joueur>         -> remet à zéro, l'éditeur de création se rouvre
 * /perso voir <joueur>          -> affiche l'apparence
 */
public final class PersoCommand {
    private PersoCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("perso")
                .executes(PersoCommand::self)
                .then(admin("autoriser", (src, p) -> {
                    CharacterData c = CharacterStore.get(p);
                    c.editAllowed = true;
                    CharacterStore.save(p, c);
                    p.sendSystemMessage(Component.literal("Un admin t'autorise à modifier ton personnage : tape /perso").withStyle(ChatFormatting.GREEN));
                    ok(src, "Autorisation donnée à " + p.getGameProfile().getName());
                }))
                .then(admin("retirer", (src, p) -> {
                    CharacterData c = CharacterStore.get(p);
                    c.editAllowed = false;
                    ServerLogic.endAdminEdit(p);
                    CharacterStore.save(p, c);
                    ok(src, "Autorisation retirée à " + p.getGameProfile().getName());
                }))
                .then(admin("ouvrir", (src, p) -> {
                    CharacterData c = CharacterStore.get(p);
                    c.editAllowed = true;
                    CharacterStore.save(p, c);
                    ServerLogic.openByAdmin(p);
                    ok(src, "Éditeur ouvert pour " + p.getGameProfile().getName());
                }))
                .then(admin("reset", (src, p) -> {
                    CharacterStore.save(p, new CharacterData());
                    ServerLogic.refresh(p);
                    ServerLogic.openEditor(p);
                    ok(src, "Personnage de " + p.getGameProfile().getName() + " réinitialisé");
                }))
                .then(admin("voir", (src, p) -> {
                    CharacterData c = CharacterStore.get(p);
                    ok(src, String.format("%s : nom RP \"%s\", taille %d%%, carrure %d%%, tête %d%%, couleur #%06X, créé=%s, autorisé=%s",
                            p.getGameProfile().getName(), c.rpName(), Math.round(c.height * 100), Math.round(c.width * 100),
                            Math.round(c.head * 100), c.skinColor, c.created ? "oui" : "non", c.editAllowed ? "oui" : "non"));
                })));
    }

    private static int self(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        if (!ServerLogic.canEdit(CharacterStore.get(p))) {
            ctx.getSource().sendFailure(Component.literal("Tu dois demander à un admin l'autorisation de modifier ton personnage."));
            return 0;
        }
        ServerLogic.openEditor(p);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> admin(String name, BiConsumer<CommandSourceStack, ServerPlayer> action) {
        return Commands.literal(name).requires(s -> s.hasPermission(2))
                .then(Commands.argument("joueur", EntityArgument.players()).executes(ctx -> {
                    int n = 0;
                    for (ServerPlayer p : EntityArgument.getPlayers(ctx, "joueur")) { action.accept(ctx.getSource(), p); n++; }
                    return n;
                }));
    }

    private static void ok(CommandSourceStack src, String msg) {
        src.sendSuccess(() -> Component.literal(msg).withStyle(ChatFormatting.YELLOW), true);
    }
}

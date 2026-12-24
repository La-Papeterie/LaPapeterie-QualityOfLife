package com.minephone.skills;

import com.minephone.MinePhone;
import com.minephone.network.Net;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.lapapeterie.qualityoflife.Musculature.Zone;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.storage.LevelResource;

import java.util.UUID;

/**
 * {@code /stats <joueur>} : menu d'admin pour changer compétences, muscles, soif, envie pressante et hygiène. Le serveur revérifie
 * tout (permission, joueur, bornes) et n'applique que les valeurs changées ; la limite du jour n'est ni appliquée ni consommée.
 */
public final class AdminStats {
    private AdminStats() {}

    public static final String THIRST = "thirst", BLADDER = "bladder", HYGIENE = "hygiene";

    public static void command(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("stats").requires(s -> s.hasPermission(2))
                .then(Commands.argument("joueur", GameProfileArgument.gameProfile()).executes(AdminStats::open)));
    }

    private static int open(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer admin = c.getSource().getPlayerOrException();
        var profiles = GameProfileArgument.getGameProfiles(c, "joueur");
        if (profiles.size() != 1) {
            c.getSource().sendFailure(Component.literal("Choisis un seul joueur"));
            return 0;
        }
        var gp = profiles.iterator().next();
        if (!known(admin.server, gp.getId())) {
            c.getSource().sendFailure(Component.literal(gp.getName() + " n'est jamais venu sur ce serveur"));
            return 0;
        }
        send(admin, gp.getId(), gp.getName(), false);
        return 1;
    }

    /** Connecté, ou déjà venu : ses stats sont dans la sauvegarde du monde. */
    private static boolean known(MinecraftServer s, UUID id) {
        return s.getPlayerList().getPlayer(id) != null || s.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id + ".dat").toFile().isFile();
    }

    private static String pseudo(MinecraftServer s, UUID id) {
        ServerPlayer on = s.getPlayerList().getPlayer(id);
        if (on != null) return on.getGameProfile().getName();
        var cache = s.getProfileCache();
        return cache == null ? id.toString() : cache.get(id).map(com.mojang.authlib.GameProfile::getName).orElse(id.toString());
    }

    private static CompoundTag today(MinecraftServer s, UUID id) {
        return SkillData.get(s).today(id, fr.lapapeterie.temps.WorldCalendar.today(s.overworld()).index());
    }

    private static void send(ServerPlayer admin, UUID id, String pseudo, boolean saved) {
        MinecraftServer s = admin.server;
        SkillData d = SkillData.get(s);
        CompoundTag t = new CompoundTag(), v = new CompoundTag(), day = new CompoundTag(), done = today(s, id);
        t.putString("a", "stats_open");
        t.putUUID("id", id);
        t.putString("pseudo", pseudo);
        t.putString("name", com.minephone.compat.Names.of(s, id, pseudo));
        t.putBoolean("online", s.getPlayerList().getPlayer(id) != null);
        t.putBoolean("saved", saved);
        for (Skill k : Skill.values()) {
            v.putInt(k.key(), Skill.level(d.xp(id, k)));
            if (k.sport()) day.putInt(k.key(), percent(done.getDouble(k.key()) / ServerSkills.DAY_XP));
        }
        for (Zone z : Zone.values()) {
            String k = SkillData.key(z);
            v.putInt(k, percent(d.muscle(id, z)));
            day.putInt(k, percent(done.getDouble(k) / ServerSkills.DAY_POINTS));
        }
        v.putInt(THIRST, percent(d.of(id).getFloat(THIRST) / 100));
        v.putInt(BLADDER, percent(d.of(id).getFloat(BLADDER) / 100));
        v.putInt(HYGIENE, percent(Proprete.hygiene(d.of(id).getFloat(Hygiene.JOURS)) / 100));
        t.put("v", v);
        t.put("day", day);
        Net.toPlayer(admin, t);
    }

    private static int percent(double v) {
        return (int) Math.round(Mth.clamp(v, 0, 1) * 100);
    }

    /** « Enregistrer » dans le menu. Rien de ce que dit le client n'est cru : ni ses droits, ni le joueur, ni les valeurs. */
    public static void save(ServerPlayer admin, CompoundTag t) {
        if (!admin.hasPermissions(2)) {
            MinePhone.LOGGER.warn("[Stats] Refusé : {} n'est pas admin", admin.getGameProfile().getName());
            return;
        }
        if (!t.hasUUID("id") || !known(admin.server, t.getUUID("id"))) return;
        UUID id = t.getUUID("id");
        MinecraftServer s = admin.server;
        SkillData d = SkillData.get(s);
        CompoundTag v = t.getCompound("v");
        String pseudo = pseudo(s, id), who = pseudo + " (" + id + ")";
        for (Skill k : Skill.values()) {
            if (!v.contains(k.key(), Tag.TAG_INT)) continue;
            int before = Skill.level(d.xp(id, k)), after = Mth.clamp(v.getInt(k.key()), 0, Skill.MAX);
            d.setXp(id, k, Skill.xpFor(after));
            log(admin, who, k.label, before, after);
        }
        for (Zone z : Zone.values()) {
            String k = SkillData.key(z);
            if (!v.contains(k, Tag.TAG_INT)) continue;
            int before = percent(d.muscle(id, z)), after = Mth.clamp(v.getInt(k), 0, 100);
            d.setMuscle(id, z, after / 100.0);
            log(admin, who, "Muscles " + ServerSkills.label(z) + " (%)", before, after);
        }
        CompoundTag data = d.of(id);
        for (String k : new String[]{THIRST, BLADDER}) {
            if (!v.contains(k, Tag.TAG_INT)) continue;
            int before = percent(data.getFloat(k) / 100), after = Mth.clamp(v.getInt(k), 0, 100);
            data.putFloat(k, after);
            log(admin, who, k.equals(THIRST) ? "Hydratation (%)" : "Envie pressante (%)", before, after);
        }
        if (v.contains(HYGIENE, Tag.TAG_INT)) {
            int before = percent(Proprete.hygiene(data.getFloat(Hygiene.JOURS)) / 100), after = Mth.clamp(v.getInt(HYGIENE), 0, 100);
            data.putFloat(Hygiene.JOURS, Proprete.jours(after));
            log(admin, who, "Hygiène (%)", before, after);
        }
        if (t.getBoolean("day_reset")) {
            CompoundTag done = today(s, id), old = done.copy();
            old.remove("day");
            for (String k : old.getAllKeys()) done.remove(k);
            log(admin, who, "Sport du jour", old, "remis à zéro");
        }
        ServerPlayer on = s.getPlayerList().getPlayer(id);
        if (on != null) ServerSkills.changed(on);
        send(admin, id, pseudo, true);
    }

    private static void log(ServerPlayer admin, String who, String what, Object before, Object after) {
        MinePhone.LOGGER.info("[Stats] {} a modifié {} : {} {} -> {}", admin.getGameProfile().getName(), who, what, before, after);
    }
}

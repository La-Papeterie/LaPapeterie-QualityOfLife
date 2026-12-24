package com.minephone.skills;

import fr.lapapeterie.qualityoflife.Musculature.Zone;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

/** Compétences, soif, envie d'aller aux toilettes, hygiène et livres lus de chaque joueur (sauvegarde du monde). */
public class SkillData extends SavedData {
    private static final String NAME = "multimedia_skills";
    private CompoundTag players = new CompoundTag();

    public static SkillData get(MinecraftServer s) {
        return s.overworld().getDataStorage().computeIfAbsent(SkillData::load, SkillData::new, NAME);
    }

    static SkillData load(CompoundTag t) {
        SkillData d = new SkillData();
        d.players = t.getCompound("players");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.put("players", players);
        return t;
    }

    public CompoundTag of(UUID id) {
        String k = id.toString();
        if (!players.contains(k)) {
            CompoundTag p = new CompoundTag();
            p.putFloat("thirst", 100);
            p.putFloat("bladder", 0);
            players.put(k, p);
        }
        setDirty();
        return players.getCompound(k);
    }

    public double xp(UUID id, Skill s) {
        return of(id).getCompound("xp").getDouble(s.key());
    }

    // ------------------------------------------------ muscles et limite du jour

    /** Développement d'une zone du corps, 0 (départ) à 1 (maximum). */
    public float muscle(UUID id, Zone z) {
        return (float) Math.min(1, of(id).getCompound("muscles").getDouble(key(z)));
    }

    public void addMuscle(UUID id, Zone z, double v) {
        CompoundTag p = of(id), m = p.getCompound("muscles");
        m.putDouble(key(z), Math.min(1, m.getDouble(key(z)) + v));
        p.put("muscles", m);
    }

    /** Valeurs fixées par un admin. */
    public void setXp(UUID id, Skill s, double v) {
        CompoundTag p = of(id), xp = p.getCompound("xp");
        xp.putDouble(s.key(), v);
        p.put("xp", xp);
    }

    public void setMuscle(UUID id, Zone z, double v) {
        CompoundTag p = of(id), m = p.getCompound("muscles");
        m.putDouble(key(z), v);
        p.put("muscles", m);
    }

    public static String key(Zone z) {
        return z.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Déjà gagné aujourd'hui, par compétence ({@link Skill#key}) et par zone ; remis à zéro dès que la date du monde change. */
    public CompoundTag today(UUID id, long day) {
        CompoundTag p = of(id);
        if (!p.contains("sport_day") || p.getCompound("sport_day").getLong("day") != day) {
            CompoundTag t = new CompoundTag();
            t.putLong("day", day);
            p.put("sport_day", t);
        }
        return p.getCompound("sport_day");
    }

    /** Ajoute de l'XP ; renvoie le nouveau niveau si on vient de monter, sinon -1. */
    public int add(UUID id, Skill s, double amount) {
        CompoundTag p = of(id), xp = p.getCompound("xp");
        double before = xp.getDouble(s.key()), after = before + amount;
        xp.putDouble(s.key(), after);
        p.put("xp", xp);
        int l0 = Skill.level(before), l1 = Skill.level(after);
        return l1 > l0 ? l1 : -1;
    }
}

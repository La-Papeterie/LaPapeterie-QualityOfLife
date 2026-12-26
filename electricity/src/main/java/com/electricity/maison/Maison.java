package com.electricity.maison;

import com.electricity.ElectricityMod;
import fr.lapapeterie.temps.Horloge;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Groupes (chambre, salon…) et programmations de chaque box, par dimension. */
public final class Maison extends SavedData {
    private static final int GROUPES = 24, PROGRAMMES = 40;
    private final CompoundTag boxes;
    private int minute = -1;

    private Maison(CompoundTag t) { boxes = t; }

    public static Maison de(ServerLevel l) { return l.getDataStorage().computeIfAbsent(t -> new Maison(t.getCompound("boxes")), () -> new Maison(new CompoundTag()), "electricity_maison"); }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.put("boxes", boxes);
        return t;
    }

    private CompoundTag box(long pos) {
        String k = Long.toString(pos);
        if (!boxes.contains(k)) boxes.put(k, new CompoundTag());
        return boxes.getCompound(k);
    }

    private static ListTag liste(CompoundTag b, String k) {
        if (!b.contains(k)) b.put(k, new ListTag());
        return b.getList(k, Tag.TAG_COMPOUND);
    }

    public ListTag groupes(long box) { return liste(box(box), "groupes"); }
    public ListTag programmes(long box) { return liste(box(box), "programmes"); }

    /** Modifie les groupes ou les programmes. Faux : ce n'est pas une de ses commandes. */
    public boolean commande(ServerLevel level, BlockPos pos, int gen, CompoundTag t) {
        ListTag g = groupes(pos.asLong()), p = programmes(pos.asLong());
        String n = Connecte.coupe(t.getString("n"));
        switch (t.getString("op")) {
            case "groupe" -> {
                if (!n.isEmpty() && g.size() < GROUPES && g.stream().noneMatch(x -> ((CompoundTag) x).getString("n").equalsIgnoreCase(n))) {
                    CompoundTag c = new CompoundTag();
                    c.putString("n", n);
                    g.add(c);
                }
            }
            case "groupe_nom", "groupe_fin" -> {
                String neuf = t.getString("op").equals("groupe_fin") ? "" : Connecte.coupe(t.getString("vers"));
                if (neuf.isEmpty() && !t.getString("op").equals("groupe_fin")) return true;
                for (int i = g.size() - 1; i >= 0; i--) if (g.getCompound(i).getString("n").equals(n)) {
                    if (neuf.isEmpty()) g.remove(i);
                    else g.getCompound(i).putString("n", neuf);
                }
                CompoundTag r = new CompoundTag();
                r.putString("room", neuf);
                for (Connecte c : Connecte.autour(level, pos)) if (c.box() == pos.asLong() && c.gen() == gen && c.groupe().equals(n)) c.regle(r);
                for (int i = p.size() - 1; i >= 0; i--) if (p.getCompound(i).getString("room").equals(n)) {
                    if (neuf.isEmpty()) p.remove(i); // sans son groupe, un programme viserait toute la maison
                    else p.getCompound(i).putString("room", neuf);
                }
            }
            case "prog" -> {
                CompoundTag c = Programme.propre(t.getCompound("p"));
                if (c == null) return true;
                long id = t.getCompound("p").getLong("id");
                int at = -1;
                long max = 0;
                for (int i = 0; i < p.size(); i++) {
                    if (p.getCompound(i).getLong("id") == id) at = i;
                    max = Math.max(max, p.getCompound(i).getLong("id"));
                }
                c.putLong("id", at >= 0 ? id : max + 1);
                if (at >= 0) p.set(at, c);
                else if (p.size() < PROGRAMMES) p.add(c);
            }
            case "prog_fin" -> p.removeIf(x -> ((CompoundTag) x).getLong("id") == t.getLong("id"));
            default -> { return false; }
        }
        setDirty();
        return true;
    }

    /** Applique une action aux appareils d'une box ; groupe vide : toute la maison. */
    private static void agir(ServerLevel level, BlockPos box, String genre, String groupe, CompoundTag a) {
        for (Connecte c : Connecte.autour(level, box)) if (c.box() == box.asLong() && c.genre().equals(genre) && c.principal() && (groupe.isEmpty() || c.groupe().equalsIgnoreCase(groupe))) c.regle(a.copy());
    }

    /** Une fois par seconde. shortcut: un appareil dont le chunk est déchargé à l'heure dite manque son programme ; le rattraper à son chargement si on en a besoin. */
    public void tick(ServerLevel level) {
        long jour = level.getDayTime();
        int now = Horloge.minuteOfDay(jour), avant = minute;
        minute = now;
        if (avant < 0 || avant == now) return;
        int lever = Horloge.sunriseMinute(jour), coucher = Horloge.sunsetMinute(jour);
        for (String k : java.util.List.copyOf(boxes.getAllKeys())) {
            BlockPos box = BlockPos.of(Long.parseLong(k));
            ListTag l = programmes(box.asLong());
            for (int i = l.size() - 1; i >= 0; i--) {
                CompoundTag p = l.getCompound(i);
                if (!p.getBoolean("en") || !Programme.passe(avant, now, Programme.minute(p, lever, coucher)) || !level.isLoaded(box)) continue;
                try {
                    agir(level, box, p.getString("k"), p.getString("room"), p.getCompound("a"));
                } catch (RuntimeException e) {
                    ElectricityMod.LOGGER.warn("Programme de maison impossible", e);
                }
                if (p.getBoolean("once")) {
                    l.remove(i);
                    setDirty();
                }
            }
        }
    }
}

package com.minephone.client;

import com.minephone.client.gui.PhoneScreen;
import com.minephone.client.gui.Icons;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.minephone.network.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.*;
import java.util.function.Function;

/** Groupes de discussion côté client (iMessage « msg », MineChats « snap », MineGram « gram »). */
public final class Groups {
    private static final Map<String, List<CompoundTag>> BY_APP = new HashMap<>();

    private Groups() {}

    public static boolean is(String id) {
        return id != null && id.startsWith("grp:");
    }

    public static List<CompoundTag> of(String app) {
        return BY_APP.getOrDefault(app, List.of());
    }

    public static CompoundTag get(String app, String id) {
        for (CompoundTag g : of(app)) if (g.getString("id").equals(id)) return g;
        return null;
    }

    public static String name(String app, String id) {
        CompoundTag g = get(app, id);
        return g == null ? "Groupe" : g.getString("n");
    }

    public static List<String> members(String app, String id) {
        List<String> l = new ArrayList<>();
        CompoundTag g = get(app, id);
        if (g != null) for (Tag x : g.getList("m", Tag.TAG_STRING)) l.add(x.getAsString());
        return l;
    }

    /** Paquets serveur : « grp » (liste) et « grp_open » (groupe créé : on l'ouvre). */
    public static void handle(String action, CompoundTag t) {
        String app = t.getString("app");
        if (action.equals("grp")) {
            List<CompoundTag> l = new ArrayList<>();
            for (Tag x : t.getList("l", Tag.TAG_COMPOUND)) l.add((CompoundTag) x);
            BY_APP.put(app, l);
        } else if (action.equals("grp_open") && Minecraft.getInstance().screen instanceof PhoneScreen ps) {
            String appId = switch (app) {
                case "msg" -> "messages";
                case "snap" -> "minechats";
                default -> "minegram";
            };
            ps.launch(appId, t.getString("id"));
        }
    }

    public static void create(String app, String name, Collection<String> members) {
        CompoundTag t = ClientPhone.action("grp_create");
        t.putString("app", app);
        t.putString("n", name);
        ListTag m = new ListTag();
        for (String s : members) m.add(StringTag.valueOf(s));
        t.put("m", m);
        Net.toServer(t);
    }

    public static void leave(String app, String id) {
        CompoundTag t = ClientPhone.action("grp_leave");
        t.putString("app", app);
        t.putString("id", id);
        Net.toServer(t);
    }

    public static void rename(String app, String id, String name) {
        CompoundTag t = ClientPhone.action("grp_rename");
        t.putString("app", app);
        t.putString("id", id);
        t.putString("n", name);
        Net.toServer(t);
    }

    public static void add(String app, String id, Collection<String> who) {
        CompoundTag t = ClientPhone.action("grp_add");
        t.putString("app", app);
        t.putString("id", id);
        ListTag m = new ListTag();
        for (String s : who) m.add(StringTag.valueOf(s));
        t.put("m", m);
        Net.toServer(t);
    }

    /** Lance (ou rejoint) l'appel de groupe. */
    public static void call(String app, String id) {
        CompoundTag t = ClientPhone.action("grp_call");
        t.putString("app", app);
        t.putString("id", id);
        Net.toServer(t);
    }

    /** Photo du groupe : une photo de la galerie (0 = retirer). */
    public static void pic(String app, String id, long pid) {
        CompoundTag t = ClientPhone.action("grp_pic");
        t.putString("app", app);
        t.putString("id", id);
        t.putLong("pid", pid);
        Net.toServer(t);
        CompoundTag g = get(app, id);
        if (g != null) g.putLong("pic", pid);
    }

    /** Dessine la photo du groupe (ou rien) ; true si une photo a été dessinée. */
    public static boolean drawPic(GuiGraphics g, String app, String id, int ax, int ay, int s) {
        CompoundTag gr = get(app, id);
        long pid = gr == null ? 0 : gr.getLong("pic");
        var ph = pid > 0 ? com.minephone.client.PhotoCache.get(pid) : null;
        if (ph == null) return false;
        int side = Math.min(ph.w(), ph.h());
        g.blit(ph.tex(), ax, ay, s, s, (ph.w() - side) / 2f, (ph.h() - side) / 2f, side, side, ph.w(), ph.h());
        Ui.cornerMask(g, ax, ay, s, s, s / 2, Ui.bg());
        return true;
    }

    public static void kick(String app, String id, String who) {
        CompoundTag t = ClientPhone.action("grp_kick");
        t.putString("app", app);
        t.putString("id", id);
        t.putString("who", who);
        Net.toServer(t);
    }

    public static String owner(String app, String id) {
        CompoundTag g = get(app, id);
        return g == null ? "" : g.getString("o");
    }

    /**
     * Écran « Infos du groupe » commun aux trois messageries : renommer, membres (le créateur peut retirer),
     * ajouter des membres, quitter.
     */
    public static final class Manager {
        public final TextField name = new TextField("Nom du groupe");
        private final Set<String> picked = new LinkedHashSet<>();
        private boolean adding, picking;
        private String gid = "";
        private int scroll;

        public Manager() {
            name.maxLen = 30;
            name.emoji = true;
        }

        public void open(String app, String id) {
            gid = id;
            name.value = Groups.name(app, id);
            picked.clear();
            adding = false;
            picking = false;
            scroll = 0;
        }

        public void scroll(double d) {
            scroll = Math.max(0, scroll - (int) (d * 14));
        }

        /**
         * @param me         ma clé dans cette appli (numéro ou adresse du compte)
         * @param candidates personnes que je peux ajouter (contacts, amis, abonnements)
         * @param onLeave    appelé quand je quitte le groupe
         */
        public void render(PhoneScreen os, GuiGraphics g, String app, int x, int y, int w, int h, String me,
                           List<String> candidates, Function<String, String> label, int accent, Runnable onLeave) {
            var font = Ui.font();
            int field = Ui.field();
            if (get(app, gid) == null) {
                Ui.fit(g, "Tu ne fais plus partie de ce groupe", x + w / 2f, y + 30, w - 16, Ui.SMALL, Ui.sub(), true);
                return;
            }
            List<String> members = members(app, gid);
            if (picking) {
                // Choix de la photo du groupe dans la galerie
                Icons.draw(g, "left", x + 9, y + 9, 10, accent);
                Ui.small(g, "Photo du groupe", x + 16, y + 6, w - 60, accent);
                os.hit(x, y, w / 2, 18, () -> picking = false);
                if (get(app, gid).getLong("pic") > 0) {
                    Ui.smallRight(g, "Retirer", x + w - 8, y + 6, Ui.RED);
                    os.hit(x + w - 50, y, 50, 18, () -> {
                        pic(app, gid, 0);
                        picking = false;
                    });
                }
                com.minephone.client.gui.apps.PhotosApp.grid(null, os, g, x, y + 22, w, h - 24, scroll, pid -> {
                    pic(app, gid, pid);
                    picking = false;
                });
                if (ClientPhone.gallery.length == 0) Ui.fit(g, "Galerie vide : prends une photo d'abord", x + w / 2f, y + h / 2f, w - 16, Ui.SMALL, Ui.sub(), true);
                return;
            }
            // Photo du groupe
            int ps = 22;
            if (!drawPic(g, app, gid, x + 8, y + 2, ps)) {
                Ui.circle(g, x + 8 + ps / 2, y + 2 + ps / 2, ps / 2, accent);
                Icons.draw(g, "camera", x + 8 + ps / 2, y + 2 + ps / 2 - 4 + 4, 10, 0xFFFFFFFF);
            }
            os.hit(x + 8, y + 2, ps, ps, () -> {
                picking = true;
                scroll = 0;
            });
            // Nom
            name.onEnter = v -> saveName(app);
            name.render(os, g, x + 8 + ps + 4, y + 4, w - 56 - ps - 4, 16, field);
            boolean changed = !name.value.trim().isEmpty() && !name.value.trim().equals(Groups.name(app, gid));
            Ui.pill(g, "OK", x + w - 46, y + 4, 38, 16, changed ? accent : 0xFF8E8E93, 0xFFFFFFFF);
            if (changed) os.hit(x + w - 46, y + 4, 38, 16, () -> saveName(app));
            int top = y + 26, bot = y + h - 28;
            os.pushClip(g, x, top, x + w, bot);
            int ry = top - scroll;
            if (!adding) {
                Ui.scaled(g, "MEMBRES (" + members.size() + ")", x + 10, ry + 2, 0.7f, Ui.sub(), false);
                ry += 12;
                for (String k : members) {
                    if (ry + 20 > top && ry < bot) {
                        String n = k.equals(me) ? "Toi" : label.apply(k);
                        if (k.equals(owner(app, gid))) n += " · créateur";
                        Ui.label(g, n, x + 12, ry + 6, w - 70, Ui.fg());
                        if (!k.equals(me)) {
                            Ui.smallRight(g, "Retirer", x + w - 8, ry + 6, Ui.RED);
                            os.hit(x + w - 50, Math.max(ry, top), 46, 18, () -> kick(app, gid, k));
                        }
                    }
                    ry += 20;
                }
                int addY = ry;
                if (members.size() < 16) {
                    Icons.draw(g, "plus", x + 16, addY + 9, 9, accent);
                    Ui.small(g, "Ajouter des membres", x + 24, addY + 6, w - 32, accent);
                    os.hit(x, Math.max(addY, top), w, 18, () -> {
                        adding = true;
                        picked.clear();
                        scroll = 0;
                    });
                    ry += 22;
                }
            } else {
                Ui.scaled(g, "AJOUTER (" + picked.size() + ")", x + 10, ry + 2, 0.7f, Ui.sub(), false);
                ry += 12;
                List<String> who = new ArrayList<>();
                for (String c : candidates) if (!members.contains(c) && !c.equals(me)) who.add(c);
                for (String k : who) {
                    if (ry + 20 > top && ry < bot) {
                        boolean on = picked.contains(k);
                        Ui.circle(g, x + 16, ry + 9, 6, on ? accent : Ui.field());
                        if (on) Icons.draw(g, "check", x + 16, ry + 9, 10, 0xFFFFFFFF);
                        Ui.label(g, label.apply(k), x + 28, ry + 6, w - 40, Ui.fg());
                        os.hit(x, Math.max(ry, top), w, 20, () -> {
                            if (!picked.remove(k)) picked.add(k);
                        });
                    }
                    ry += 20;
                }
                if (who.isEmpty()) {
                    Ui.fit(g, "Personne d'autre à ajouter", x + w / 2f, ry + 10, w - 16, Ui.SMALL, Ui.sub(), true);
                    ry += 24;
                }
            }
            int content = ry + scroll - top;
            os.popClip(g);
            scroll = Math.max(0, Math.min(scroll, content - (bot - top)));
            if (adding) {
                int half = (w - 22) / 2;
                Ui.pill(g, "Annuler", x + 8, bot + 6, half, 18, 0xFF8E8E93, 0xFFFFFFFF);
                os.hit(x + 8, bot + 6, half, 18, () -> adding = false);
                boolean ok = !picked.isEmpty();
                Ui.pill(g, "Ajouter", x + 14 + half, bot + 6, half, 18, ok ? accent : 0xFF8E8E93, 0xFFFFFFFF);
                if (ok) os.hit(x + 14 + half, bot + 6, half, 18, () -> {
                    add(app, gid, picked);
                    adding = false;
                });
            } else {
                Ui.pill(g, "Quitter le groupe", x + 8, bot + 6, w - 16, 18, Ui.RED, 0xFFFFFFFF);
                os.hit(x + 8, bot + 6, w - 16, 18, () -> {
                    leave(app, gid);
                    onLeave.run();
                });
            }
        }

        private void saveName(String app) {
            String n = name.value.trim();
            if (!n.isEmpty()) rename(app, gid, n);
        }
    }

    /** Écran « Nouveau groupe » commun aux trois messageries. */
    public static final class Picker {
        public final TextField name = new TextField("Nom du groupe");
        public final Set<String> picked = new LinkedHashSet<>();
        private int scroll;

        public Picker() {
            name.maxLen = 30;
        }

        public void reset() {
            name.value = "";
            picked.clear();
            scroll = 0;
        }

        public void scroll(double d) {
            scroll = Math.max(0, scroll - (int) (d * 14));
        }

        /**
         * @param who    candidats (clé → nom affiché)
         * @param accent couleur de l'appli
         * @param onDone appelé après la création
         */
        public void render(PhoneScreen os, GuiGraphics g, String app, int x, int y, int w, int h,
                           List<String> who, Function<String, String> label, int accent, Runnable onDone) {
            var font = Ui.font();
            int field = Ui.field();
            name.render(os, g, x + 8, y + 4, w - 16, 16, field);
            Ui.scaled(g, "MEMBRES (" + picked.size() + ")", x + 10, y + 26, 0.7f, Ui.sub(), false);
            int top = y + 36, bot = y + h - 28;
            os.pushClip(g, x, top, x + w, bot);
            int ry = top - scroll;
            for (String k : who) {
                if (ry + 20 > top && ry < bot) {
                    boolean on = picked.contains(k);
                    Ui.circle(g, x + 16, ry + 9, 6, on ? accent : Ui.field());
                    if (on) Icons.draw(g, "check", x + 16, ry + 9, 10, 0xFFFFFFFF);
                    Ui.label(g, label.apply(k), x + 28, ry + 6, w - 40, Ui.fg());
                    os.hit(x, Math.max(ry, top), w, 20, () -> {
                        if (!picked.remove(k)) picked.add(k);
                    });
                }
                ry += 20;
            }
            if (who.isEmpty()) Ui.fit(g, "Personne à ajouter", x + w / 2f, top + 20, w - 16, Ui.SMALL, Ui.sub(), true);
            os.popClip(g);
            scroll = Math.max(0, Math.min(scroll, who.size() * 20 - (bot - top)));
            boolean ok = !picked.isEmpty();
            Ui.pill(g, "Créer le groupe", x + 8, bot + 6, w - 16, 18, ok ? accent : 0xFF8E8E93, 0xFFFFFFFF);
            if (ok) os.hit(x + 8, bot + 6, w - 16, 18, () -> {
                create(app, name.value.trim(), picked);
                os.focused = null;
                onDone.run();
            });
        }
    }
}

package com.cinematv.client.gui;

import com.cinematv.CinemaTV;
import com.cinematv.block.CineSignBlock;
import com.cinematv.block.CineSignBlockEntity;
import com.cinematv.cinema.CinemaBook;
import com.cinematv.cinema.CinemaRoom;
import com.cinematv.client.cinema.CinemaClient;
import com.cinematv.client.cinema.SignView;
import com.cinematv.client.cinema.WebImages;
import com.cinematv.network.CineSignPacket;
import com.cinematv.network.ModNetwork;
import fr.lapapeterie.qualityoflife.client.menu.Rendu;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Réglages d'une affiche ou d'un panneau de cinéma : colonne à droite, le panneau change en direct dans le monde à gauche. */
public class CineSignScreen extends Screen {
    private final CineSignBlockEntity e;
    /** Réglages en cours, appliqués tout de suite ici puis envoyés au serveur. */
    private final CompoundTag c;
    private final Map<String, EditBox> fields = new HashMap<>();
    private final Ui.Defile scroll = new Ui.Defile();
    private EditBox typing;
    private Ui ui;
    private Toile t;
    private long frame, sent;
    private boolean dirty;
    private float x, y, w, total;

    public CineSignScreen(CineSignBlockEntity e) {
        super(Component.literal("Panneau de cinéma"));
        this.e = e;
        c = e.config();
    }

    private boolean board() {
        return e.kind() == CineSignBlock.Kind.BOARD;
    }

    // ------------------------------------------------------------------ réglages

    private void changed() {
        e.configure(c);
        dirty = true;
    }

    private void set(String k, int v) {
        if (c.getInt(k) == v) return;
        c.putInt(k, v);
        changed();
    }

    private void set(String k, boolean v) {
        c.putBoolean(k, v);
        changed();
    }

    private void send(boolean now) {
        long t = System.currentTimeMillis();
        if (!dirty || !now && (t - sent < 250 || typing != null)) return;
        dirty = false;
        sent = t;
        ModNetwork.CHANNEL.sendToServer(new CineSignPacket(e.getBlockPos(), c.copy()));
    }

    private ListTag urls() {
        return c.getList("Urls", Tag.TAG_STRING);
    }

    private void url(int i, String v) {
        ListTag l = urls();
        v = v.strip();
        v = CineSignBlockEntity.url(v.contains("://") || !v.contains(".") ? v : "https://" + v);
        if (i < l.size()) {
            if (v.isEmpty()) l.remove(i);
            else l.set(i, StringTag.valueOf(v));
        } else if (!v.isEmpty()) l.add(StringTag.valueOf(v));
        c.put("Urls", l);
        changed();
    }

    // ------------------------------------------------------------------ éléments de la colonne

    private void title(String s) {
        y += 20;
        t.texte(s, x, y + 14, 21, 600, Ui.OR);
        y += 40;
    }

    private void note(String s, int color) {
        for (String l : t.lignes(s, 17, 400, w)) {
            t.texte(l, x, y + 10, 17, 400, color);
            y += 24;
        }
        y += 6;
    }

    private void choice(String id, String[] names, int at, java.util.function.IntConsumer pick) {
        float gap = 8, bw = (w - gap * (names.length - 1)) / names.length;
        for (int i = 0; i < names.length; i++) {
            int k = i;
            ui.bouton(id + i, names[i], x + i * (bw + gap), y, bw, 46, i == at, () -> pick.accept(k));
        }
        y += 58;
    }

    private void slider(String k, String name, int min, int max, java.util.function.IntFunction<String> label) {
        int v = c.getInt(k);
        t.texte(name, x, y + 14, 19, 400, Ui.CLAIR);
        t.droite(label.apply(v), x + w, y + 14, 19, 600, Ui.BLANC);
        float a = ui.anim(k, ui.curseur(k, x - 6, y + 28, w + 12, 26, f -> set(k, min + (int) Math.round(Math.max(0, Math.min(1, f)) * (max - min))), () -> {})), p = (v - min) / (float) (max - min);
        t.rond(x, y + 38, w, 6, 3, Toile.voile(0xFFFFFFFF, .16f));
        if (p > 0.01f) t.rond(x, y + 38, Math.max(6, w * p), 6, 3, Ui.OR);
        t.disque(x + w * p, y + 41, 9 + 2 * a, Ui.BLANC);
        y += 66;
    }

    private void toggle(String k, String name) {
        boolean on = c.getBoolean(k);
        ui.zone(k, x, y, w, 42, () -> set(k, !c.getBoolean(k)));
        t.texte(name, x, y + 21, 19, 400, Ui.CLAIR);
        float a = ui.anim(k + "/o", on);
        t.rond(x + w - 54, y + 7, 54, 28, 14, Toile.melange(Toile.voile(0xFFFFFFFF, .18f), Ui.OR, a));
        t.disque(x + w - 40 + 26 * a, y + 21, 10, Ui.BLANC);
        y += 52;
    }

    /** Champ de texte ; {@code done} reçoit la valeur quand on valide ou qu'on clique ailleurs. */
    private void field(String id, String value, String hint, int max, float right, java.util.function.Consumer<String> done) {
        EditBox b = fields.computeIfAbsent(id, k -> {
            EditBox n = new EditBox(font, 0, 0, 4000, 20, Component.literal(hint)); // jamais dessiné lui-même
            n.setMaxLength(max);
            return n;
        });
        boolean on = typing == b;
        if (!on && !b.getValue().equals(value)) b.setValue(value);
        validate.put(b, done);
        float fw = w - right;
        ui.zone(id, x, y, fw, 46, () -> {
            leave();
            typing = b;
            b.setFocused(true);
            b.moveCursorToEnd();
            b.setHighlightPos(0);
        });
        t.rond(x, y, fw, 46, 12, on ? Ui.OR : Toile.voile(0xFFFFFFFF, .16f));
        t.rond(x + 1.5f, y + 1.5f, fw - 3, 43, 11, 0xFF0B0E14);
        t.entre(x + 12, y, fw - 24, 46);
        String s = b.getValue();
        if (s.isEmpty() && !on) t.texte(hint, x + 14, y + 23, 18, 400, Ui.GRIS);
        else {
            float at = t.largeur(s.substring(0, on ? Math.min(b.getCursorPosition(), s.length()) : 0), 18, 400), slide = Math.max(0, at - fw + 40);
            if (on && !b.getHighlighted().isEmpty()) t.rect(x + 12, y + 8, t.largeur(b.getHighlighted(), 18, 400) + 4, 30, 0x66E3AE4F);
            t.texte(s, x + 14 - slide, y + 23, 18, 400, Ui.BLANC);
            if (on && System.currentTimeMillis() % 1000 < 500) t.rect(x + 15 + at - slide, y + 11, 2, 24, Ui.BLANC);
        }
        t.sort();
    }

    private final Map<EditBox, java.util.function.Consumer<String>> validate = new HashMap<>();

    private void leave() {
        if (typing == null) return;
        EditBox b = typing;
        typing = null;
        b.setFocused(false);
        var done = validate.get(b);
        if (done != null) done.accept(b.getValue());
    }

    private static String blocks(int half) {
        return half % 2 == 0 ? half / 2 + (Math.abs(half) > 2 ? " blocs" : " bloc") : String.format(Locale.FRENCH, "%.1f", half / 2f) + (Math.abs(half) > 3 ? " blocs" : " bloc");
    }

    // ------------------------------------------------------------------ contenu

    private void posters() {
        title("Images");
        ListTag l = urls();
        for (int i = 0; i < Math.min(l.size() + 1, CineSignBlockEntity.MAX_IMAGES); i++) {
            int k = i;
            boolean has = i < l.size();
            field("url" + i, has ? l.getString(i) : "", has ? "" : i == 0 ? "Colle ici le lien d'une image ou d'une fiche de film" : "Ajouter une autre image", CineSignBlockEntity.MAX_URL, has ? 56 : 0, v -> url(k, v));
            if (has) ui.rondIcone("sup" + i, "croix", x + w - 22, y + 23, 20, Ui.ROUGE, () -> {
                typing = null;
                url(k, "");
            });
            y += 52;
            if (!has) continue;
            WebImages.Entry img = WebImages.get(l.getString(i));
            String s = img.error() != null ? img.error() : img.texture() == null ? "Chargement…" : img.width() + " × " + img.height();
            t.texte(t.coupe(s, 16, 400, w), x + 4, y + 6, 16, 400, img.error() != null ? Ui.ROUGE : img.texture() == null ? Ui.GRIS : Ui.VERT);
            y += 26;
        }
        note("Un lien AlloCiné ou TMDB donne l'affiche du film. IMDb refuse. Le lien est lu par le PC de chaque joueur proche.", Ui.GRIS);
        if (l.size() > 1) {
            choice("cote", new String[]{"Défilent", "Côte à côte"}, c.getBoolean("Side") ? 1 : 0, i -> set("Side", i == 1));
            if (!c.getBoolean("Side")) slider("Every", "Durée de chaque image", 3, 60, v -> v + " s");
        }
        choice("remplir", new String[]{"Remplir le cadre", "Image entière"}, c.getBoolean("Cover") ? 0 : 1, i -> set("Cover", i == 0));
        title("Bandeau au-dessus");
        field("Text", c.getString("Text"), "Prochainement, À l'affiche…", CineSignBlockEntity.MAX_TEXT, 0, v -> {
            c.putString("Text", v);
            changed();
        });
        y += 58;
        title("Cadre");
        choice("style", new String[]{"Aucun", "Noir", "Doré", "Lumineux"}, c.getInt("Style"), i -> set("Style", i));
    }

    private void room() {
        title("Contenu");
        choice("mode", new String[]{"Séance", "Numéro", "Programme"}, c.getInt("Mode"), i -> set("Mode", i));
        ListTag rooms = e.board.getList("rooms", Tag.TAG_COMPOUND);
        title(c.getInt("Mode") == CineSignBlockEntity.PROGRAMME ? "Cinéma de la salle" : "Salle");
        if (rooms.isEmpty()) note("Aucune salle à moins de 256 blocs. Il faut une régie de cinéma, avec son entreprise.", Ui.ROUGE);
        for (int i = 0; i < rooms.size(); i += 2) {
            for (int k = i; k < Math.min(i + 2, rooms.size()); k++) {
                CompoundTag r = rooms.getCompound(k);
                String key = r.getString("k");
                ui.bouton("salle" + k, r.getString("n"), x + (k - i) * (w + 8) / 2, y, (w - 8) / 2, 46, key.equals(c.getString("Room")), () -> {
                    c.putString("Room", key);
                    changed();
                });
            }
            y += 54;
        }
        CompoundTag web = e.board.getCompound("web");
        if (!web.isEmpty() && c.getInt("Mode") != CineSignBlockEntity.PROGRAMME) {
            title("Film projeté depuis Internet");
            web(web, "webname", "Titre du film", CinemaRoom.MAX_NAME);
            web(web, "webimage", "Lien de l'affiche ou d'une fiche de film", CineSignBlockEntity.MAX_URL);
            String img = web.getString("webimage");
            if (!img.isEmpty()) {
                WebImages.Entry i = WebImages.get(img);
                note(i.error() != null ? i.error() : i.texture() == null ? "Chargement…" : i.width() + " × " + i.height(), i.error() != null ? Ui.ROUGE : i.texture() == null ? Ui.GRIS : Ui.VERT);
            }
            note("Pour tous les panneaux de la salle, jusqu'à la fermeture de la page. Réservé à l'entreprise du cinéma, à moins de 96 blocs de la régie.", Ui.GRIS);
        }
        if (c.getInt("Mode") != CineSignBlockEntity.PROGRAMME) {
            title("Numéro affiché");
            field("Label", c.getString("Label"), "Automatique, d'après le nom de la salle", CineSignBlockEntity.MAX_TEXT, 0, v -> {
                c.putString("Label", v);
                changed();
            });
            y += 58;
        }
        title("Couleur");
        int[] colors = SignView.colors();
        for (int i = 0; i < colors.length; i++) {
            int k = i;
            float cx = x + 24 + i * (w - 48) / (colors.length - 1);
            float a = ui.anim("c" + i, ui.zone("couleur" + i, cx - 24, y, 48, 48, () -> set("Color", k)));
            if (c.getInt("Color") == i) t.disque(cx, y + 24, 24, Ui.BLANC);
            t.disque(cx, y + 24, 19 + 2 * a, 0xFF000000 | colors[i]);
        }
        y += 60;
    }

    /** Champ gardé par la salle, pas par ce panneau. */
    private void web(CompoundTag web, String k, String hint, int max) {
        field(k, web.getString(k), hint, max, 0, v -> {
            String s = v.strip();
            if (k.equals("webimage") && s.contains(".") && !s.contains("://")) s = "https://" + s;
            if (s.equals(web.getString(k))) return;
            web.putString(k, s); // sans attendre la réponse du serveur
            CinemaClient.web(CinemaBook.at(c.getString("Room")), k, "v", s);
        });
        y += 56;
    }

    private void place() {
        title("Taille");
        slider("W", "Largeur", 1, CineSignBlockEntity.MAX_SIZE, CineSignScreen::blocks);
        slider("H", "Hauteur", 1, CineSignBlockEntity.MAX_SIZE, CineSignScreen::blocks);
        if (!board()) {
            WebImages.Entry img = urls().isEmpty() ? null : WebImages.get(urls().getString(0));
            boolean ok = img != null && img.width() > 0;
            ui.bouton("affiche", "Format affiche", x, y, (w - 8) / 2, 46, false, () -> set("H", Math.min(CineSignBlockEntity.MAX_SIZE, Math.round(c.getInt("W") * 1.5f))));
            ui.bouton("image", "Format de l'image", x + (w + 8) / 2, y, (w - 8) / 2, 46, false, !ok ? null
                    : () -> set("H", Math.max(1, Math.min(CineSignBlockEntity.MAX_SIZE, Math.round(c.getInt("W") * img.height() / (float) img.width())))));
            y += 58;
        }
        title("Position");
        slider("Dx", "Décalage à droite", -CineSignBlockEntity.MAX_SHIFT, CineSignBlockEntity.MAX_SHIFT, CineSignScreen::blocks);
        slider("Dy", "Décalage en hauteur", -CineSignBlockEntity.MAX_SHIFT, CineSignBlockEntity.MAX_SHIFT, CineSignScreen::blocks);
        slider("Legs", "Pieds", 0, CineSignBlockEntity.MAX_LEGS, v -> v == 0 ? "au mur" : blocks(v));
        toggle("Both", "Recto verso");
    }

    // ------------------------------------------------------------------ dessin

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        try {
            if (dirty) e.configure(c); // une réponse du serveur plus ancienne que ce réglage a pu passer
            t = Rendu.toile();
            if (ui == null) ui = new Ui(t);
            long now = System.nanoTime();
            var win = minecraft.getWindow();
            ui.debut(win.getWidth(), win.getHeight(), (float) (mouseX * win.getGuiScale()), (float) (mouseY * win.getGuiScale()), frame == 0 ? 0 : (now - frame) / 1e9f);
            frame = now;
            column();
            Rendu.envoie(g, t);
        } catch (Exception ex) {
            CinemaTV.LOGGER.error("Panneau de cinéma", ex);
            minecraft.execute(this::onClose);
        }
    }

    private void column() {
        float pw = 560, px = t.w - pw - 24, py = 24, ph = t.h - 48;
        t.ombre(px, py + 8, pw, ph, 26, 30, 0x90000000);
        t.rond(px, py, pw, ph, 26, 0xF2161B26, 0xF20A0D14);
        t.texte(board() ? "Panneau de salle" : e.kind() == CineSignBlock.Kind.BILLBOARD ? "Panneau d'affiches" : "Affiche de cinéma", px + 32, py + 46, 32, 600, Ui.BLANC);
        float bottom = 84;
        x = px + 32;
        w = pw - 64;
        t.entre(px, py + 80, pw, ph - 80 - bottom);
        ui.defile("defile", scroll, px + pw - 16, py + 84, ph - 88 - bottom, total);
        float top = py + 72 - scroll.pos;
        y = top;
        if (board()) room();
        else posters();
        place();
        total = y - top + 20;
        t.sort();
        ui.bouton("fin", "Terminé", x, py + ph - bottom + 18, w, 50, true, this::onClose);
    }

    @Override
    public void tick() {
        if (e.isRemoved()) onClose();
        else send(false);
    }

    private double scale() {
        return minecraft.getWindow().getGuiScale();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0 || ui == null) return false;
        EditBox before = typing;
        boolean used = ui.clic((float) (mx * scale()), (float) (my * scale()));
        if (typing == before) leave(); // clic ailleurs : la saisie est prise
        return used;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return ui != null && ui.glisse((float) (mx * scale()));
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (ui == null) return false;
        ui.relache();
        return ui.lache();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        return scroll.molette(delta);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (typing != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) leave();
            else typing.keyPressed(key, scan, mods);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char ch, int mods) {
        return typing != null && typing.charTyped(ch, mods);
    }

    @Override
    public void removed() {
        leave();
        send(true);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

package com.minephone.skills.client;

import com.minephone.MinePhone;
import com.mojang.blaze3d.platform.Window;
import fr.lapapeterie.qualityoflife.client.menu.Feuille;
import fr.lapapeterie.qualityoflife.client.menu.Rendu;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.io.BufferedReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Livre de formation : couverture et programme, une double page par chapitre, puis ce qu'il faut retenir.
 * Fichier : « # titre | objet | couleur », « > sous-titre », « == chapitre », texte, « @ objet | objet », « 1. objet | étape » (objet facultatif, « [touche] » possible),
 * « ! attention », « ? astuce », et pour finir « == À retenir » avec des lignes « * ».
 */
public class FormationScreen extends Screen {
    private static final int PAPIER = 0xFFF7F4EC, ENCRE = 0xFF1C2230, SOURD = 0xFF5C6370, SOLEIL = 0xFFF0B429;
    private static final float DUREE = .6f, MARGE = 58;
    /** Dernière double page lue, par métier. */
    private static final Map<String, Integer> SIGNETS = new HashMap<>();

    private record Etape(ItemStack objet, String touche, String texte) {}

    private static final class Chapitre {
        String titre, texte = "", attention, astuce;
        final List<ItemStack> images = new ArrayList<>();
        final List<Etape> etapes = new ArrayList<>();
        final List<String> retenir = new ArrayList<>();
    }

    /** Voix du livre : une piste par double page, écrite par tools/formations/voix.py. Coupée une fois, elle le reste pour les livres suivants. */
    private static boolean avecVoix = true;
    private SoundInstance voix;
    private int parlee = -1;

    private final String metier;
    private String titre = "", sous = "";
    private ItemStack embleme = ItemStack.EMPTY;
    private int couleur = 0xFF1F4E79;
    private final List<Chapitre> chapitres = new ArrayList<>();
    private final Feuille feuille = new Feuille();
    private int vue, vers = -1;
    private float tourne, entree, lx, ly, pw, ph;
    private long image;
    private Toile t;
    private Ui ui;
    private boolean arrete;

    public FormationScreen(String metier) {
        super(Component.literal("Formation"));
        this.metier = metier;
        try (BufferedReader r = Minecraft.getInstance().getResourceManager().openAsReader(new ResourceLocation("multimedia", "formations/" + metier + ".txt"))) {
            r.lines().forEach(this::lit);
        } catch (Exception e) {
            MinePhone.LOGGER.error("Formation {}", metier, e);
            arrete = true;
        }
        vue = Math.min(SIGNETS.getOrDefault(metier, 0), chapitres.size());
    }

    private static ItemStack objet(String id) {
        ResourceLocation l = ResourceLocation.tryParse(id.trim());
        return l == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(l)); // mod absent : rien
    }

    private void lit(String l) {
        if (l.isBlank()) return;
        l = l.replaceAll("(?<=[\\p{L}\\d»)]) (?=[:;!?%€°»])|(?<=«) ", "\u00A0"); // pas de « : » ni de « % » seul en début de ligne
        String s = l.substring(Math.min(l.length(), 2)).trim();
        Chapitre c = chapitres.isEmpty() ? null : chapitres.get(chapitres.size() - 1);
        if (l.startsWith("# ")) {
            String[] a = s.split("\\|");
            titre = a[0].trim();
            embleme = objet(a[1]);
            couleur = 0xFF000000 | Integer.parseInt(a[2].trim(), 16);
        } else if (l.startsWith("> ")) sous = s;
        else if (l.startsWith("==")) {
            c = new Chapitre();
            c.titre = s;
            chapitres.add(c);
        } else if (l.startsWith("@ ")) for (String i : s.split("\\|")) {
            ItemStack o = objet(i);
            if (!o.isEmpty()) c.images.add(o);
        }
        else if (l.startsWith("! ")) c.attention = s;
        else if (l.startsWith("? ")) c.astuce = s;
        else if (l.startsWith("* ")) c.retenir.add(s);
        else if (l.matches("\\d+\\. .*")) {
            s = l.substring(l.indexOf('.') + 1).trim();
            ItemStack o = ItemStack.EMPTY;
            String k = null;
            int b = s.indexOf(" | ");
            if (b > 0) {
                o = objet(s.substring(0, b));
                s = s.substring(b + 3);
            }
            if (s.startsWith("[")) {
                k = s.substring(1, s.indexOf(']'));
                s = s.substring(s.indexOf(']') + 1).trim();
            }
            c.etapes.add(new Etape(o, k, s));
        } else c.texte = (c.texte + " " + l.trim()).trim();
    }

    // ------------------------------------------------------------------ navigation

    private void va(int v) {
        v = Math.max(0, Math.min(chapitres.size(), v));
        if (vers >= 0 || v == vue) return;
        vers = v;
        tourne = 0;
        tais();
        feuille.recommence();
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, .92f + (float) Math.random() * .12f, 1));
    }

    private ResourceLocation piste(int v) {
        return new ResourceLocation("multimedia", "formation." + metier + "." + v);
    }

    private void tais() {
        if (voix != null) minecraft.getSoundManager().stop(voix);
        voix = null;
    }

    /** Lit la page affichée, une seule fois par arrivée sur la page. */
    private void parle() {
        if (parlee == vue) return;
        parlee = vue;
        tais();
        if (!avecVoix || minecraft.getSoundManager().getSoundEvent(piste(vue)) == null) return;
        minecraft.getMusicManager().stopPlaying();
        voix = new SimpleSoundInstance(piste(vue), SoundSource.MASTER, 1, 1, SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        minecraft.getSoundManager().play(voix);
    }

    private void coupe() {
        avecVoix = !avecVoix;
        parlee = -1;
        tais();
    }

    private void termine() {
        CompoundTag c = new CompoundTag();
        c.putString("a", "formation_fin");
        com.minephone.network.Net.toServer(c);
        onClose(); // la réponse s'affiche au-dessus de la barre d'objets
    }

    @Override
    public boolean keyPressed(int k, int scan, int mods) {
        if (k == GLFW.GLFW_KEY_RIGHT || k == GLFW.GLFW_KEY_PAGE_DOWN) va(vue + 1);
        else if (k == GLFW.GLFW_KEY_LEFT || k == GLFW.GLFW_KEY_PAGE_UP) va(vue - 1);
        else if (minecraft.options.keyInventory.matches(k, scan)) onClose();
        else return super.keyPressed(k, scan, mods);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        va(vue + (d < 0 ? 1 : -1));
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        double k = minecraft.getWindow().getGuiScale();
        return b == 0 && ui != null && vers < 0 && ui.clic((float) (mx * k), (float) (my * k));
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        return ui != null && ui.lache();
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void removed() {
        tais();
        SIGNETS.put(metier, vue);
        feuille.libere();
    }

    // ------------------------------------------------------------------ dessin

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        if (arrete) {
            minecraft.execute(this::onClose);
            return;
        }
        try {
            t = Rendu.toile();
            if (ui == null) ui = new Ui(t);
            long n = System.nanoTime();
            float dt = image == 0 ? 0 : Math.min(.05f, (n - image) / 1e9f);
            image = n;
            entree = Math.min(1, entree + dt / .5f);
            Window w = minecraft.getWindow();
            ui.debut(w.getWidth(), w.getHeight(), (float) (mouseX * w.getGuiScale()), (float) (mouseY * w.getGuiScale()), dt);
            ph = Math.min(t.h - 90, (t.w - 200) / 2 * 1.32f);
            pw = ph / 1.32f;
            lx = t.w / 2;
            float e = 1 - entree;
            ly = (t.h - ph) / 2 + 50 * e * e;
            t.rect(0, 0, t.w + 1, t.h + 1, 0xB0080A10);
            t.ombre(lx - pw, ly + 14, pw * 2, ph, 10, 46, 0xC0000000);
            t.rond(lx - pw - 9, ly - 7, pw * 2 + 18, ph + 14, 8, couleur);
            envoie(g);
            if (vers >= 0 && (tourne += dt / DUREE) >= 1) {
                vue = vers;
                vers = -1;
            }
            if (vers < 0) {
                parle();
                deux(g, vue, true);
            }
            else feuille.dessine(g, t, lx, ly, pw, ph, vue, vers, tourne, v -> deux(g, v, false));
        } catch (Exception x) {
            arrete = true;
            MinePhone.LOGGER.error("Formation {}", metier, x);
        }
    }

    private void envoie(GuiGraphics g) {
        Rendu.envoie(g, t);
        t.debut(minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight());
    }

    private void deux(GuiGraphics g, int v, boolean actif) {
        t.rect(lx - pw, ly, pw * 2, ph, PAPIER);
        if (v == 0) couverture(g, actif);
        else {
            Chapitre c = chapitres.get(v - 1);
            if (c.retenir.isEmpty()) chapitre(g, c, v);
            else retenir(g, c, actif);
        }
        t.degrade(lx - 46, ly, 46, ph, 0, 0, 0x40000000, 0x40000000);
        t.degrade(lx, ly, 46, ph, 0x38000000, 0x38000000, 0, 0);
        if (v > 0) t.texte(String.valueOf(v * 2), lx - pw + MARGE, ly + ph - 34, 17, 600, SOURD);
        t.droite(String.valueOf(v * 2 + 1), lx + pw - MARGE, ly + ph - 34, 17, 600, SOURD);
        if (actif) {
            if (v > 0) ui.rondIcone("moins", "gauche", lx - pw - 46, ly + ph / 2, 26, Ui.BLANC, () -> va(vue - 1));
            if (minecraft.getSoundManager().getSoundEvent(piste(v)) != null) {
                ui.rondIcone("voix", "son", lx + pw + 46, ly + 40, 26, avecVoix ? SOLEIL : 0x70FFFFFF, this::coupe);
                if (!avecVoix) t.icone("croix", lx + pw + 62, ly + 56, 14, 2.6f, Ui.BLANC);
            }
            if (v < chapitres.size()) ui.rondIcone("plus", "droite", lx + pw + 46, ly + ph / 2, 26, Ui.BLANC, () -> va(vue + 1));
        }
        envoie(g);
    }

    /** Objet en grand, centré. */
    private void objet(GuiGraphics g, ItemStack s, float cx, float cy, float taille) {
        float e = t.u / (float) minecraft.getWindow().getGuiScale();
        g.pose().pushPose();
        g.pose().translate(cx * e, cy * e, 0);
        g.pose().scale(taille * e / 16, taille * e / 16, 1);
        g.renderItem(s, -8, -8);
        g.pose().popPose();
        g.flush();
    }

    private float flotte(int i) {
        return (float) Math.sin(image / 1e9 * 1.4 + i * 1.3) * 5;
    }

    /** Texte sur plusieurs lignes, ou seulement mesuré ; rend sa hauteur. */
    private float pave(String s, float x, float y, float taille, float max, int c, boolean trace) {
        List<String> l = t.lignes(s, taille, 400, max);
        if (trace) for (int i = 0; i < l.size(); i++) t.texte(l.get(i), x, y + taille * .72f + i * taille * 1.42f, taille, 400, c);
        return l.size() * taille * 1.42f;
    }

    private void couverture(GuiGraphics g, boolean actif) {
        float x = lx - pw, c = x + pw / 2;
        t.degrade(x, ly, pw, ph, couleur, Toile.melange(couleur, 0xFF000000, .45f), Toile.melange(couleur, 0xFF000000, .45f), couleur);
        t.ombre(c - 150, ly + ph * .36f - 150, 300, 300, 150, 150, 0x50FFFFFF);
        t.rond(c - 32, ly + ph * .62f, 64, 6, 3, SOLEIL);
        t.centre("LIVRE DE FORMATION", c, ly + ph * .62f + 46, 19, 600, SOLEIL);
        t.centre(titre, c, ly + ph * .62f + 104, Math.min(62, 62 * (pw - 110) / t.largeur(titre, 62, 600)), 600, Ui.BLANC);
        t.centre(sous, c, ly + ph * .62f + 166, Math.min(24, 24 * (pw - 90) / t.largeur(sous, 24, 400)), 400, 0xD8FFFFFF);
        envoie(g);
        objet(g, embleme, c, ly + ph * .36f + flotte(0), 300);
        float dx = lx + MARGE, w = pw - MARGE * 2, y = ly + 96;
        t.texte("Au programme", dx, y, 42, 600, ENCRE);
        y += 58;
        float h = Math.min(82, (ph - 330) / chapitres.size());
        for (int i = 0; i < chapitres.size(); i++, y += h) {
            int k = i + 1;
            float a = actif ? ui.anim("c" + i, ui.zone("c" + i, dx, y, w, h - 10, () -> va(k))) : 0;
            t.rond(dx, y, w, h - 10, 14, Toile.melange(0xFFEDE8DB, 0xFFE2DAC6, a));
            t.disque(dx + 36, y + (h - 10) / 2, 19, couleur);
            t.centre(String.valueOf(k), dx + 36, y + (h - 10) / 2, 21, 600, Ui.BLANC);
            t.texte(chapitres.get(i).titre, dx + 74 + a * 6, y + (h - 10) / 2, 25, 600, ENCRE);
        }
        pave("Garde ce livre sur toi : il se lit partout. Lis-le jusqu'au bout à l'école, à côté d'un pupitre, pour valider ta formation.", dx, ly + ph - 150, 21, w, SOURD, true);
    }

    private void chapitre(GuiGraphics g, Chapitre c, int n) {
        // à gauche : le sujet et les objets
        float x = lx - pw + MARGE, w = pw - MARGE * 2, y = ly + 76;
        t.texte("CHAPITRE " + n, x, y, 18, 600, Toile.melange(couleur, SOLEIL, .25f));
        y += 48;
        t.texte(c.titre, x, y, Math.min(48, 48 * w / t.largeur(c.titre, 48, 600)), 600, ENCRE);
        t.rond(x, y + 40, 64, 5, 2.5f, SOLEIL);
        y += 72;
        y += pave(c.texte, x, y, 25, w, SOURD, true) + 34;
        float h = ly + ph - 70 - y;
        t.rond(x, y, w, h, 24, Toile.melange(couleur, 0xFFFFFFFF, .82f), Toile.melange(couleur, 0xFFFFFFFF, .68f));
        int k = c.images.size(), col = k == 1 ? 1 : 2, lig = Math.max(1, (k + 1) / 2);
        float cw = w / col, ch = h / lig, s = Math.min(cw * .62f, ch - 96);
        for (int i = 0; i < k; i++) {
            float cx = k == 3 && i == 2 ? x + w / 2 : x + cw * (i % col + .5f), cy = y + ch * (i / col) + (ch - 46) / 2;
            t.ombre(cx - s * .32f, cy + s * .46f, s * .64f, 12, 6, 16, 0x48000000);
            String nom = c.images.get(i).getHoverName().getString();
            float max = cw - 34;
            t.centre(t.coupe(nom, 19, 600, max), cx, y + ch * (i / col) + ch - 32, 19, 600, ENCRE);
        }
        envoie(g);
        for (int i = 0; i < k; i++) objet(g, c.images.get(i), k == 3 && i == 2 ? x + w / 2 : x + cw * (i % col + .5f), y + ch * (i / col) + (ch - 46) / 2 + flotte(i), s);
        // à droite : les gestes, réduits s'il le faut pour tenir dans la page
        float dx = lx + MARGE, dy = ly + 70, dispo = ph - 140, e = 1;
        while (e > .6f && gestes(null, c, dx, dy, w, e) > dispo) e -= .04f;
        gestes(g, c, dx, dy + Math.max(0, (dispo - gestes(null, c, dx, dy, w, e)) * .25f), w, e);
    }

    /** {@code g} nul : mesure seulement. */
    private float gestes(GuiGraphics g, Chapitre c, float x, float y0, float w, float e) {
        boolean trace = g != null;
        float y = y0, corps = 24 * e;
        List<Runnable> objets = new ArrayList<>();
        for (int i = 0; i < c.etapes.size(); i++) {
            Etape p = c.etapes.get(i);
            boolean o = !p.objet.isEmpty();
            float tx = x + 62 * e, max = w - 62 * e - (o ? 84 * e : 0);
            String touche = p.touche == null ? null : nom(p.touche);
            float bas = touche == null ? 0 : 50 * e, h = Math.max(pave(p.texte, tx, y, corps, max, ENCRE, false) + bas, o ? 66 * e : 40 * e);
            if (trace) {
                t.disque(x + 20 * e, y + 20 * e, 20 * e, couleur);
                t.centre(String.valueOf(i + 1), x + 20 * e, y + 20 * e, 21 * e, 600, Ui.BLANC);
                if (touche != null) {
                    float tw = Math.max(42 * e, t.largeur(touche, 20 * e, 600) + 26 * e);
                    t.rond(tx, y + 2, tw, 38 * e, 9, 0xFFB9B2A2);
                    t.rond(tx, y, tw, 36 * e, 9, 0xFFFFFFFF);
                    t.centre(touche, tx + tw / 2, y + 18 * e, 20 * e, 600, ENCRE);
                }
                pave(p.texte, tx, y + bas + 3 * e, corps, max, ENCRE, true);
                if (o) {
                    float ox = x + w - 33 * e, oy = y + 33 * e;
                    t.rond(ox - 33 * e, oy - 33 * e, 66 * e, 66 * e, 14, 0xFFEBE6DA);
                    objets.add(() -> objet(g, p.objet, ox, oy, 48 * e));
                }
            }
            y += h + 26 * e;
        }
        if (c.attention != null) y += encart("Attention", c.attention, 0xFFC2410C, 0xFFFBE4D5, x, y, w, e, trace) + 18 * e;
        if (c.astuce != null) y += encart("Astuce", c.astuce, 0xFF1D6A8A, 0xFFDCEEF4, x, y, w, e, trace) + 18 * e;
        if (trace) {
            envoie(g);
            objets.forEach(Runnable::run);
        }
        return y - y0;
    }

    private float encart(String nom, String s, int trait, int fond, float x, float y, float w, float e, boolean trace) {
        float h = pave(s, x, y, 22 * e, w - 52 * e, ENCRE, false) + 66 * e;
        if (!trace) return h;
        t.rond(x, y, w, h, 14, fond);
        t.rond(x, y, 7, h, 3.5f, trait);
        t.texte(nom, x + 28 * e, y + 28 * e, 20 * e, 600, trait);
        pave(s, x + 28 * e, y + 46 * e, 22 * e, w - 52 * e, ENCRE, true);
        return h;
    }

    private String nom(String touche) {
        for (KeyMapping m : minecraft.options.keyMappings) if (m.getName().equals(touche)) return m.getTranslatedKeyMessage().getString().toUpperCase(Locale.FRENCH);
        return "?";
    }

    private void retenir(GuiGraphics g, Chapitre c, boolean actif) {
        float x = lx - pw + MARGE, w = pw - MARGE * 2, y = ly + 120;
        t.texte(c.titre, x, y, 48, 600, ENCRE);
        t.rond(x, y + 40, 64, 5, 2.5f, SOLEIL);
        y += 100;
        for (String s : c.retenir) {
            t.disque(x + 20, y + 22, 20, 0xFF3B8F5A);
            t.icone("coche", x + 20, y + 22, 24, 2.6f, Ui.BLANC);
            y += Math.max(44, pave(s, x + 62, y + 4, 27, w - 62, ENCRE, true)) + 36;
        }
        float dx = lx + pw / 2;
        t.ombre(dx - 130, ly + ph * .3f - 130, 260, 260, 130, 120, Toile.voile(couleur, .3f));
        t.centre("Tu connais le métier", dx, ly + ph * .53f, 40, 600, ENCRE);
        pave("À l'école, à côté d'un pupitre, termine ta formation : elle compte pour ton intelligence. Garde le livre pour y revenir sur le terrain.", lx + MARGE, ly + ph * .53f + 46, 24, w, SOURD, true);
        if (actif) ui.bouton("fin", "Terminer la formation", dx - 170, ly + ph * .53f + 220, 340, 66, true, this::termine);
        envoie(g);
        objet(g, embleme, dx, ly + ph * .3f + flotte(0), 230);
    }
}

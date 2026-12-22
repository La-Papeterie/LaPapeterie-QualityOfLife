package fr.lapapeterie.qualityoflife.client.menu;

import fr.lapapeterie.qualityoflife.client.menu.ui.Page;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

import java.util.function.BooleanSupplier;

/** Relie une page à un écran du jeu : dessin, souris et clavier. */
final class Surface {
    /** Ce qu'il y a derrière la page. */
    /** RIEN : l'écran d'origine reste visible. JEU : la partie en cours, floue (la ville hors partie). VILLE : toujours la photo. */
    enum Fond { RIEN, JEU, VILLE }

    private static final ResourceLocation VILLE = new ResourceLocation("lapapeterie_qualityoflife", "textures/menu/ville.png");
    private static final float VILLE_FORME = 480f / 270;

    final Page page;
    private final Fond fond;
    private Ui ui;
    private long avant;

    Surface(Page page, Fond fond) { this.page = page; this.fond = fond; }

    private static double echelle() { return Minecraft.getInstance().getWindow().getGuiScale(); }

    void dessine(GuiGraphics g, double mx, double my) {
        Minecraft mc = Minecraft.getInstance();
        try {
            Toile t = Rendu.toile();
            if (ui == null) {
                ui = new Ui(t);
                ui.son = () -> mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.6f, .12f));
            }
            long n = System.nanoTime();
            float dt = avant == 0 ? 0 : (n - avant) / 1e9f;
            avant = n;
            double e = echelle();
            g.flush();
            int flou = fond == Fond.JEU && mc.level != null ? Flou.monde() : -1;
            ui.debut(mc.getWindow().getWidth(), mc.getWindow().getHeight(), (float) (mx * e), (float) (my * e), dt);
            if (fond != Fond.RIEN) {
                if (flou >= 0) t.image(flou, true, 0, 0, t.w + 1, t.h + 1, 0, 1, 1, 0, 0xFFFFFFFF);
                else if (fond == Fond.VILLE || mc.level == null) {
                    mc.getTextureManager().getTexture(VILLE).setFilter(true, false);
                    float f = t.w / t.h, a = f > VILLE_FORME ? .5f : .5f * f / VILLE_FORME, b = f > VILLE_FORME ? .5f * VILLE_FORME / f : .5f;
                    t.image(VILLE, true, 0, 0, t.w + 1, t.h + 1, .5f - a, .5f - b, .5f + a, .5f + b, 0xFFFFFFFF);
                } else t.rect(0, 0, t.w + 1, t.h + 1, 0x99090C12);
            }
            page.dessine(ui);
            Rendu.envoie(g, t);
        } catch (Throwable x) {
            Menus.echec(x);
        }
    }

    /** Vrai si l'écran d'origine est entièrement caché : il ne doit alors recevoir ni clic ni touche. */
    boolean opaque() { return fond != Fond.RIEN; }

    /** Une erreur au clic ou au clavier rend aussi la main aux menus de Minecraft, au lieu de fermer le jeu. */
    private boolean sur(BooleanSupplier a) {
        if (ui == null) return false;
        try {
            return a.getAsBoolean();
        } catch (RuntimeException | LinkageError x) {
            Menus.echec(x);
            return true;
        }
    }

    boolean clic(double x, double y, int bouton) {
        return sur(() -> page.souris(bouton) || bouton == 0 && ui.clic((float) (x * echelle()), (float) (y * echelle())));
    }

    boolean glisse(double x) { return sur(() -> ui.glisse((float) (x * echelle()))); }

    boolean lache() {
        return sur(() -> {
            ui.relache();
            return ui.lache();
        });
    }

    boolean molette(double d) { return sur(() -> page.molette(d)); }

    boolean touche(int code, int scan, int mods) {
        return sur(() -> {
            if (page.touche(code, scan, (mods & 1) != 0)) return true;
            switch (code) {
                case 264 -> ui.avance(1);
                case 265 -> ui.avance(-1);
                case 258 -> ui.avance((mods & 1) != 0 ? -1 : 1);
                case 257, 335 -> { return ui.entrer(); }
                default -> { return false; }
            }
            return true;
        });
    }

    boolean caractere(char c) { return sur(() -> page.caractere(c)); }

    void ferme() {
        sur(() -> {
            page.ferme();
            return true;
        });
    }
}

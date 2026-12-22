package fr.lapapeterie.qualityoflife.client.menu;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;

/** Image floue du jeu en cours, pour le fond du menu Échap : réduite cinq fois de moitié, puis agrandie de même. */
final class Flou {
    private Flou() {}

    private static final int LIT = 36008, ECRIT = 36009, COULEUR = 16384, LISSE = 9729;
    private static RenderTarget[] etages;
    private static boolean casse;

    /** Numéro de la texture (à l'envers en hauteur), ou -1 si la carte graphique refuse. */
    static int monde() {
        if (casse) return -1;
        RenderTarget jeu = Minecraft.getInstance().getMainRenderTarget();
        try {
            int w = jeu.width, h = jeu.height;
            if (w < 64 || h < 64) return -1;
            if (etages == null || etages[0].width != Math.max(1, w / 2) || etages[0].height != Math.max(1, h / 2)) {
                libere();
                etages = new RenderTarget[5];
                for (int i = 0; i < 5; i++) {
                    etages[i] = new TextureTarget(Math.max(1, w >> i + 1), Math.max(1, h >> i + 1), false, Minecraft.ON_OSX);
                    etages[i].setFilterMode(LISSE);
                }
            }
            RenderSystem.disableScissor();
            copie(jeu, etages[0]);
            for (int i = 0; i < 4; i++) copie(etages[i], etages[i + 1]);
            for (int i = 4; i > 0; i--) copie(etages[i], etages[i - 1]);
            return etages[0].getColorTextureId();
        } catch (Throwable e) {
            casse = true;
            LogUtils.getLogger().warn("Fond flou du menu désactivé", e);
            return -1;
        } finally {
            jeu.bindWrite(true);
        }
    }

    private static void copie(RenderTarget a, RenderTarget b) {
        GlStateManager._glBindFramebuffer(LIT, a.frameBufferId);
        GlStateManager._glBindFramebuffer(ECRIT, b.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, a.width, a.height, 0, 0, b.width, b.height, COULEUR, LISSE);
    }

    /** Rend la mémoire de la carte graphique quand le menu se ferme. */
    static void libere() {
        if (etages != null) for (RenderTarget t : etages) if (t != null) t.destroyBuffers();
        etages = null;
    }
}

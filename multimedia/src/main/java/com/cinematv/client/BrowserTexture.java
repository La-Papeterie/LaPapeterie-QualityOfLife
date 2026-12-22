package com.cinematv.client;

import com.minephone.client.web.WebBrowser;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Expose la texture OpenGL de MCEF à Minecraft sous un ResourceLocation, pour la dessiner
 * avec les RenderType normaux. MCEF crée la texture un peu plus tard (tâche différée),
 * donc on lit son id à chaque utilisation. MCEF reste propriétaire de la texture.
 */
public class BrowserTexture extends AbstractTexture {
    private final WebBrowser.Renderer renderer;

    public BrowserTexture(WebBrowser.Renderer renderer) {
        this.renderer = renderer;
    }

    @Override
    public int getId() {
        return renderer.getTextureID();
    }

    /** Le rendu des blocs demande une lecture sans lissage, qui pixelisait les écrans : l'image reste lissée. */
    @Override
    public void setFilter(boolean blur, boolean mipmap) {
    }

    @Override
    public void load(ResourceManager manager) {}

    @Override
    public void releaseId() {
        // Ne pas supprimer : MCEF libère sa texture quand le navigateur est fermé.
    }

    /** La lueur autour de l'écran, noire (donc invisible) quand l'écran n'en veut pas. */
    public static final class Glow extends BrowserTexture {
        private final WebBrowser.Renderer from;

        public Glow(WebBrowser.Renderer renderer) {
            super(renderer);
            from = renderer;
        }

        @Override
        public int getId() {
            return from.glowId();
        }
    }
}

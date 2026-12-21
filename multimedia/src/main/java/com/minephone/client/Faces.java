package com.minephone.client;

import com.minephone.MinePhone;
import com.minephone.network.Net;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.persomanager.CharacterData;
import com.persomanager.CharacterStore;
import com.persomanager.client.PersoClientApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Tête du personnage PersoManager (visage et coiffure) en texture, pour le HUD, le chat et les cartes. L'apparence d'un
 * joueur jamais croisé ou déconnecté est demandée au serveur. Le skin Minecraft ne sert qu'aux joueurs sans personnage.
 */
public final class Faces {
    private Faces() {}

    private static final int SIZE = 128, MAX = 64;
    /** Part de la texture occupée par la tête : le reste est pour les cheveux. */
    private static final float HEAD = 0.62f;
    /** Avant de redemander : sans réponse, joueur sans personnage, apparence reçue. */
    private static final long LOST = 5_000, NONE = 60_000, KNOWN = 300_000;

    private static final class Face {
        final ResourceLocation id;
        TextureTarget target;
        String key = "";
        boolean asked;

        Face(ResourceLocation id) {
            this.id = id;
        }
    }

    private static final Map<UUID, Face> FACES = new LinkedHashMap<>(16, 0.75f, true);
    /** Heure à partir de laquelle on peut (re)demander l'apparence d'un joueur. */
    private static final Map<UUID, Long> NEXT = new HashMap<>();
    /** Apparences posées ici (et non par PersoManager) : elles peuvent être remplacées par une plus récente. */
    private static final Map<UUID, CharacterData> MINE = new HashMap<>();
    private static final Map<UUID, ResourceLocation> SKINS = new HashMap<>();
    private static long lastAsk;
    /** Change à chaque apparence reçue : le chat refait ses correspondances de noms. */
    static int version;

    public static int version() {
        return version;
    }

    // ------------------------------------------------ apparence

    /** Demande l'apparence si elle est inconnue (ou ancienne) ; au plus une demande tous les quarts de seconde. */
    private static void want(UUID id) {
        CharacterData d = CharacterStore.getClient(id);
        if (d != null && MINE.get(id) != d) return;
        long now = System.currentTimeMillis();
        if (now < NEXT.getOrDefault(id, 0L) || now - lastAsk < 250) return;
        if (Minecraft.getInstance().getConnection() == null) return;
        lastAsk = now;
        NEXT.put(id, now + LOST);
        CompoundTag t = new CompoundTag();
        t.putString("a", "look_get");
        t.putUUID("id", id);
        Net.toServer(t);
    }

    static void receive(CompoundTag t) {
        UUID id = t.getUUID("id");
        CharacterData old = CharacterStore.getClient(id), d = CharacterData.load(t.getCompound("look"));
        NEXT.put(id, System.currentTimeMillis() + (d.created ? KNOWN : NONE));
        if (!d.created || old != null && MINE.get(id) != old) return;
        CharacterStore.putClient(id, d);
        MINE.put(id, d);
        version++;
    }

    /** Joueurs connectés pas encore croisés : leur nom de personnage sert à retrouver l'auteur d'un message. */
    static void tick() {
        var net = Minecraft.getInstance().getConnection();
        if (net == null) return;
        for (PlayerInfo p : net.getOnlinePlayers()) want(p.getProfile().getId());
    }

    static void reset() {
        NEXT.clear();
        MINE.clear();
        SKINS.clear();
    }

    /** Skin Minecraft, gardé en mémoire tant qu'on a vu le joueur connecté. */
    public static ResourceLocation vanilla(UUID id) {
        var net = Minecraft.getInstance().getConnection();
        PlayerInfo info = net == null ? null : net.getPlayerInfo(id);
        if (info != null) SKINS.put(id, info.getSkinLocation());
        return SKINS.getOrDefault(id, DefaultPlayerSkin.getDefaultSkin(id));
    }

    // ------------------------------------------------ dessin

    /** Texture de la tête (à dessiner avec {@link #SCALE}, image retournée : v = 1 en haut), ou null : pas de personnage ou pas encore prête. */
    public static ResourceLocation head(UUID id) {
        want(id);
        CharacterData d = CharacterStore.getClient(id);
        if (d == null || !d.created) return null;
        Face f = FACES.computeIfAbsent(id, k -> new Face(new ResourceLocation(MinePhone.MODID, "dynamic/face/" + k)));
        f.asked = true;
        return f.target == null ? null : f.id;
    }

    /** Côté de la texture pour une tête de largeur 1. */
    public static final float SCALE = 1 / HEAD;

    /** Tête centrée en (cx, cy), {@code w} = largeur du visage ; skin Minecraft pour un joueur sans personnage. */
    public static void draw(GuiGraphics g, UUID id, float cx, float cy, float w) {
        if (drawPerso(g, id, cx, cy, w)) return;
        PlayerFaceRenderer.draw(g, vanilla(id), Math.round(cx - w / 2), Math.round(cy - w / 2), Math.round(w));
    }

    /** false si le joueur n'a pas de personnage connu : rien n'est dessiné. */
    public static boolean drawPerso(GuiGraphics g, UUID id, float cx, float cy, float w) {
        ResourceLocation tex = head(id);
        if (tex == null) return false;
        float r = w * SCALE / 2;
        quad(g, tex, cx - r, cy - r, r * 2, r * 2, 0, 1, 1, 0);
        return true;
    }

    /** Texture entière ou en partie, à des coordonnées non entières ; (u0, v0) = coin haut gauche. */
    static void quad(GuiGraphics g, ResourceLocation tex, float x, float y, float w, float h, float u0, float v0, float u1, float v1) {
        g.flush();
        RenderSystem.setShaderTexture(0, tex);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        Matrix4f m = g.pose().last().pose();
        var b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        b.vertex(m, x, y, 0).uv(u0, v0).endVertex();
        b.vertex(m, x, y + h, 0).uv(u0, v1).endVertex();
        b.vertex(m, x + w, y + h, 0).uv(u1, v1).endVertex();
        b.vertex(m, x + w, y, 0).uv(u1, v0).endVertex();
        BufferUploader.drawWithShader(b.end());
    }

    /** Fin d'image : (re)dessine au plus une tête, hors écran, seulement si l'apparence a changé. */
    public static void refresh() {
        for (var e : FACES.entrySet()) {
            Face f = e.getValue();
            if (!f.asked) continue;
            f.asked = false;
            CharacterData d = CharacterStore.getClient(e.getKey());
            ResourceLocation skin = d == null ? null : PersoClientApi.skin(e.getKey());
            if (skin == null) continue;
            String key = skin + "|" + d.looksKey() + "|" + d.hairStyle;
            if (key.equals(f.key)) continue;
            f.key = key;
            render(e.getKey(), f);
            break;
        }
        if (FACES.size() <= MAX) return;
        var it = FACES.values().iterator(); // la moins utilisée
        Face old = it.next();
        it.remove();
        if (old.target == null) return;
        Minecraft.getInstance().getTextureManager().release(old.id);
        old.target.destroyBuffers();
    }

    private static void render(UUID id, Face f) {
        Minecraft mc = Minecraft.getInstance();
        boolean fresh = f.target == null;
        TextureTarget t = fresh ? new TextureTarget(SIZE, SIZE, true, Minecraft.ON_OSX) : f.target;
        t.setClearColor(0, 0, 0, 0);
        t.clear(Minecraft.ON_OSX);
        t.bindWrite(true);
        Matrix4f proj = RenderSystem.getProjectionMatrix();
        VertexSorting sort = RenderSystem.getVertexSorting();
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, SIZE, SIZE, 0, 1000, 3000), VertexSorting.ORTHOGRAPHIC_Z);
        PoseStack mv = RenderSystem.getModelViewStack();
        mv.pushPose();
        mv.setIdentity();
        mv.translate(0, 0, -2000);
        RenderSystem.applyModelViewMatrix();
        boolean ok = false;
        try {
            GuiGraphics g = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
            ok = PersoClientApi.portrait(g, id, SIZE / 2f, SIZE / 2f, SIZE * HEAD);
            g.flush();
        } catch (Exception e) {
            MinePhone.LOGGER.warn("Portrait impossible", e);
        } finally {
            mv.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(proj, sort);
            mc.getMainRenderTarget().bindWrite(true);
        }
        if (!ok) {
            f.key = ""; // nouvel essai plus tard
            if (fresh) t.destroyBuffers();
            return;
        }
        RenderSystem.bindTexture(t.getColorTextureId());
        GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        smooth();
        if (!fresh) return;
        f.target = t;
        mc.getTextureManager().register(f.id, new AbstractTexture() {
            @Override public void load(ResourceManager rm) {}
            @Override public int getId() { return t.getColorTextureId(); }
            @Override public void releaseId() {}
            @Override public void setFilter(boolean blur, boolean mipmap) { bind(); smooth(); }
        });
    }

    private static void smooth() {
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
    }
}

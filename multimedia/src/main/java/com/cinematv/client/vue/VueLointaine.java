package com.cinematv.client.vue;

import com.cinematv.CinemaTV;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * L'image d'une caméra, dessinée à part avec les blocs et les personnes envoyés par le serveur ({@code Vues}) : les vrais blocs,
 * leurs textures, mais pas de meubles animés ni d'effets. Le monde du joueur n'est jamais dessiné deux fois, donc ni Sodium ni les shaders ne s'en mêlent.
 */
public final class VueLointaine {
    private static final RenderType[] COUCHES = {RenderType.solid(), RenderType.cutoutMipped(), RenderType.cutout(), RenderType.translucent()};
    private static final BufferBuilder[] TAMPONS = new BufferBuilder[COUCHES.length];
    private static final int LOIN = 32, LENT = 500;
    private static int suite;

    VueClient.Source source;
    long demandee, dessinee;
    private long sourceA, vifA;
    boolean vif, annoncee;

    private final ResourceLocation id = new ResourceLocation(CinemaTV.MODID, "dynamic/vue_" + suite++);
    private TextureTarget cible;
    private final VertexBuffer[] formes = new VertexBuffer[COUCHES.length];
    private Long2ObjectOpenHashMap<BlockState> blocs;
    private BlockPos cam = BlockPos.ZERO;
    private boolean neufs, nouvelle, casse, recu;
    private double[] oeil, vise;
    private int lum;
    private ListTag gens = new ListTag();
    private final Map<Integer, Personne> connus = new HashMap<>();
    private long recuA, ecart = LENT;
    /** Zoom demandé (champ de vision vertical). */
    public float fov = 70;

    private static final class Personne {
        LivingEntity e;
        double x, y, z, ax, ay, az;
        float yaw, ayaw, tete, atete;
        boolean vue;
    }

    void demande(VueClient.Source s, boolean vif) {
        long now = demandee = System.currentTimeMillis();
        if (!s.equals(source)) { // deux moniteurs peuvent montrer la même caméra : on garde le premier tant qu'il sert
            if (source != null && now - sourceA < 1000) return;
            source = s;
            annoncee = false;
        }
        sourceA = now;
        if (vif) vifA = now;
        if (this.vif == now - vifA < 500) return;
        this.vif = !this.vif;
        annoncee = false;
    }

    boolean sansBlocs() { return blocs == null; }

    /** Le serveur a répondu et la caméra ne filme pas : éteinte ou retirée. */
    public boolean eteinte() { return recu && oeil == null; }

    /** Texture à dessiner tête en bas (v de 1 à 0), ou null si l'image n'est pas prête. */
    public ResourceLocation texture() { return cible == null || oeil == null || dessinee == 0 ? null : id; }

    /** Réglage actuel de la caméra : lacet et tangage par rapport à sa pose, ou null. */
    public double[] vise() { return vise; }

    void recoit(CompoundTag t, BlockPos cam) {
        long now = System.currentTimeMillis();
        recu = true;
        this.cam = cam;
        nouvelle = true;
        if (recuA > 0) ecart = Math.max(50, Math.min(700, now - recuA));
        recuA = now;
        if (!t.contains("oeil")) {
            oeil = null;
            return;
        }
        ListTag o = t.getList("oeil", Tag.TAG_DOUBLE);
        oeil = new double[5];
        for (int i = 0; i < 5; i++) oeil[i] = o.getDouble(i);
        vise = new double[]{t.getFloat("yaw"), t.getFloat("pitch")};
        lum = t.getInt("lum");
        gens = t.getList("gens", Tag.TAG_COMPOUND);
        personnes();
        if (!t.contains("blocs")) return;
        int[] pal = t.getIntArray("etats");
        FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.wrappedBuffer(t.getByteArray("blocs")));
        BlockPos c = BlockPos.containing(oeil[0], oeil[1], oeil[2]).offset(-LOIN, -LOIN, -LOIN);
        blocs = new Long2ObjectOpenHashMap<>(b.readableBytes() / 5);
        while (b.readableBytes() >= 5) {
            int x = b.readUnsignedByte(), y = b.readUnsignedByte(), z = b.readUnsignedByte(), k = b.readUnsignedShort();
            if (k < pal.length) blocs.put(BlockPos.asLong(c.getX() + x, c.getY() + y, c.getZ() + z), Block.stateById(pal[k]));
        }
        neufs = true;
    }

    // ------------------------------------------------ personnes

    private void personnes() {
        ClientLevel w = Minecraft.getInstance().level;
        if (w == null) return;
        connus.values().forEach(p -> p.vue = false);
        for (Tag x : gens) {
            CompoundTag t = (CompoundTag) x;
            if (!t.contains("t")) continue;
            Personne p = connus.get(t.getInt("i"));
            boolean neuf = p == null;
            try {
                if (neuf) {
                    LivingEntity e = cree(w, t);
                    if (e == null) continue;
                    connus.put(t.getInt("i"), p = new Personne());
                    p.e = e;
                }
                habille(p.e, t);
            } catch (RuntimeException e) { // un mod qui refuse une entité hors du monde : cette personne manque à l'image, pas le reste
                CinemaTV.LOGGER.debug("Caméra : {} pas dessiné", t.getString("t"), e);
                connus.remove(t.getInt("i"));
                continue;
            }
            p.vue = true;
            p.ax = neuf ? t.getFloat("x") : p.x;
            p.ay = neuf ? t.getFloat("y") : p.y;
            p.az = neuf ? t.getFloat("z") : p.z;
            p.x = t.getFloat("x");
            p.y = t.getFloat("y");
            p.z = t.getFloat("z");
            p.ayaw = neuf ? t.getFloat("c") : p.yaw;
            p.yaw = t.getFloat("c");
            p.atete = neuf ? t.getFloat("h") : p.tete;
            p.tete = t.getFloat("h");
            p.e.setXRot(p.e.xRotO = t.getFloat("p"));
            double pas = Math.hypot(p.x - p.ax, p.z - p.az) * 50 / ecart; // blocs par tick
            p.e.walkAnimation.setSpeed((float) Math.min(1, pas * 4));
        }
        connus.values().removeIf(p -> !p.vue);
    }

    private static LivingEntity cree(ClientLevel w, CompoundTag t) {
        if (t.hasUUID("u")) return new RemotePlayer(w, new GameProfile(t.getUUID("u"), t.getString("n")));
        ResourceLocation r = ResourceLocation.tryParse(t.getString("t"));
        return r != null && BuiltInRegistries.ENTITY_TYPE.get(r).create(w) instanceof LivingEntity e ? e : null;
    }

    private static void habille(LivingEntity e, CompoundTag t) {
        if (t.contains("d")) {
            FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.wrappedBuffer(t.getByteArray("d")));
            List<SynchedEntityData.DataValue<?>> l = new ArrayList<>();
            for (int i; (i = b.readUnsignedByte()) != 255; ) l.add(SynchedEntityData.DataValue.read(b, i));
            e.getEntityData().assignValues(l);
        }
        boolean[] mis = new boolean[EquipmentSlot.values().length];
        for (Tag x : t.getList("eq", Tag.TAG_COMPOUND)) {
            CompoundTag q = (CompoundTag) x;
            int s = q.getInt("s");
            if (s < 0 || s >= mis.length) continue;
            mis[s] = true;
            var item = BuiltInRegistries.ITEM.get(new ResourceLocation(q.getString("id")));
            if (!e.getItemBySlot(EquipmentSlot.values()[s]).is(item)) e.setItemSlot(EquipmentSlot.values()[s], new ItemStack(item));
        }
        for (int s = 0; s < mis.length; s++) if (!mis[s]) e.setItemSlot(EquipmentSlot.values()[s], ItemStack.EMPTY);
    }

    // ------------------------------------------------ dessin

    boolean attend(long now) {
        return !casse && oeil != null && blocs != null && (nouvelle || vif);
    }

    void dessine(long now) {
        dessinee = now;
        nouvelle = false;
        Minecraft mc = Minecraft.getInstance();
        int w = vif ? 1280 : 384, h = w * 9 / 16;
        try {
            if (neufs) {
                neufs = false;
                formes();
            }
            if (cible == null || cible.width != w) {
                if (cible != null) cible.destroyBuffers();
                cible = new TextureTarget(w, h, true, Minecraft.ON_OSX);
                cible.setFilterMode(org.lwjgl.opengl.GL11.GL_LINEAR);
                mc.getTextureManager().register(id, new Image());
            }
            rendu(mc, now);
        } catch (RuntimeException e) {
            casse = true;
            CinemaTV.LOGGER.warn("Image de caméra impossible", e);
        } finally {
            mc.getMainRenderTarget().bindWrite(true);
        }
    }

    private void rendu(Minecraft mc, long now) {
        // Caméra de nuit : l'image s'assombrit mais reste lisible
        float l = 0.4f + 0.6f * lum / 15f, vert = l < 0.65f ? 1.12f : 1;
        Vec3 ciel = mc.level.getSkyColor(new Vec3(oeil[0], oeil[1], oeil[2]), 1);
        float[] fog = {RenderSystem.getShaderFogStart(), RenderSystem.getShaderFogEnd()}, teinte = RenderSystem.getShaderFogColor().clone();
        Matrix4f proj = RenderSystem.getProjectionMatrix();
        VertexSorting tri = RenderSystem.getVertexSorting();
        PoseStack mv = RenderSystem.getModelViewStack();
        cible.setClearColor((float) ciel.x, (float) ciel.y, (float) ciel.z, 1);
        cible.clear(Minecraft.ON_OSX);
        cible.bindWrite(true);
        mv.pushPose();
        mv.setIdentity();
        RenderSystem.applyModelViewMatrix();
        var gens = mc.getEntityRenderDispatcher();
        try {
            Matrix4f p = new Matrix4f().setPerspective(fov * Mth.DEG_TO_RAD, 16 / 9f, 0.05f, 80);
            RenderSystem.setProjectionMatrix(p, VertexSorting.DISTANCE_TO_ORIGIN);
            RenderSystem.setShaderFogStart(LOIN * 0.7f);
            RenderSystem.setShaderFogEnd(LOIN);
            RenderSystem.setShaderFogColor((float) ciel.x, (float) ciel.y, (float) ciel.z);
            RenderSystem.enableDepthTest();
            PoseStack ps = new PoseStack();
            ps.mulPose(Axis.XP.rotationDegrees((float) oeil[4]));
            ps.mulPose(Axis.YP.rotationDegrees((float) oeil[3] + 180));
            Matrix4f vue = new Matrix4f(ps.last().pose()).translate((float) (cam.getX() - oeil[0]), (float) (cam.getY() - oeil[1]), (float) (cam.getZ() - oeil[2]));
            RenderSystem.setShaderColor(l, l * vert, l, 1);
            for (int i = 0; i < 3; i++) couche(i, vue, p);
            Lighting.setupLevel(ps.last().pose());
            var buffers = mc.renderBuffers().bufferSource();
            buffers.endBatch();
            gens.setRenderShadow(false);
            float pt = Mth.clamp((now - recuA) / (float) ecart, 0, 1);
            for (Personne q : connus.values()) personne(mc, q, vif ? pt : 1, ps, buffers);
            boites(ps, buffers);
            buffers.endBatch();
            cible.bindWrite(true);
            couche(3, vue, p);
            cible.bindWrite(true);
            // l'eau et les vitres ont laissé des trous dans la transparence de l'image
            GlStateManager._colorMask(false, false, false, true);
            RenderSystem.clearColor(0, 0, 0, 1);
            RenderSystem.clear(org.lwjgl.opengl.GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
            GlStateManager._colorMask(true, true, true, true);
        } finally {
            gens.setRenderShadow(true);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.setShaderFogStart(fog[0]);
            RenderSystem.setShaderFogEnd(fog[1]);
            RenderSystem.setShaderFogColor(teinte[0], teinte[1], teinte[2], teinte[3]);
            mv.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(proj, tri);
            Lighting.setupFor3DItems();
        }
    }

    private void personne(Minecraft mc, Personne q, float pt, PoseStack ps, net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers) {
        LivingEntity e = q.e;
        if (e == null) return;
        // Loin du joueur, exprès : le nom au-dessus de la tête ne s'écrit pas sur l'image
        e.setPos(oeil[0] + q.x, oeil[1] + q.y + 5000, oeil[2] + q.z);
        e.setOldPosAndRot();
        e.yBodyRot = e.yBodyRotO = Mth.rotLerp(pt, q.ayaw, q.yaw);
        e.setYRot(e.yRotO = e.yBodyRot);
        e.yHeadRot = e.yHeadRotO = Mth.rotLerp(pt, q.atete, q.tete);
        if (e.walkAnimation.speed() > 0.02f) e.walkAnimation.update(e.walkAnimation.speed(), vif ? 0.15f : 1);
        ps.pushPose();
        try {
            mc.getEntityRenderDispatcher().render(e, Mth.lerp(pt, q.ax, q.x), Mth.lerp(pt, q.ay, q.y), Mth.lerp(pt, q.az, q.z), e.getYRot(), 1, ps, buffers, LightTexture.FULL_BRIGHT);
        } catch (RuntimeException x) {
            q.e = null;
            CinemaTV.LOGGER.debug("Caméra : {} pas dessiné", e.getType(), x);
        }
        ps.popPose();
    }

    /** Véhicules et autres objets : leur volume. shortcut: leur vrai modèle demande leur mod côté client, à reprendre si on veut lire une plaque. */
    private void boites(PoseStack ps, net.minecraft.client.renderer.MultiBufferSource buffers) {
        VertexConsumer c = null;
        for (Tag x : gens) {
            CompoundTag t = (CompoundTag) x;
            if (t.contains("t") || t.getFloat("w") < 0.9f) continue;
            if (c == null) c = buffers.getBuffer(RenderType.solid());
            float w = t.getFloat("w") / 2;
            ps.pushPose();
            ps.translate(t.getFloat("x"), t.getFloat("y"), t.getFloat("z"));
            boite(c, ps, -w, 0.15f, -w, w, Math.max(0.4f, t.getFloat("H")), w, 0x59606A);
            ps.popPose();
        }
    }

    private void couche(int i, Matrix4f vue, Matrix4f proj) {
        VertexBuffer b = formes[i];
        if (b == null) return;
        COUCHES[i].setupRenderState();
        cible.bindWrite(true);
        var s = RenderSystem.getShader();
        if (s.CHUNK_OFFSET != null) s.CHUNK_OFFSET.set(0f, 0f, 0f);
        b.bind();
        b.drawWithShader(vue, proj, s);
        VertexBuffer.unbind();
        COUCHES[i].clearRenderState();
    }

    private void formes() {
        Minecraft mc = Minecraft.getInstance();
        Monde m = new Monde(mc, blocs, new Vec3(oeil[0], oeil[1], oeil[2]));
        var rendu = mc.getBlockRenderer();
        RandomSource alea = RandomSource.create();
        boolean[] ouvert = new boolean[COUCHES.length];
        PoseStack ps = new PoseStack();
        for (var e : blocs.long2ObjectEntrySet()) {
            BlockPos p = BlockPos.of(e.getLongKey());
            BlockState s = e.getValue();
            m.ici = p;
            int x = p.getX() - cam.getX(), y = p.getY() - cam.getY(), z = p.getZ() - cam.getZ();
            FluidState f = s.getFluidState();
            if (!f.isEmpty()) try {
                rendu.renderLiquid(p, m, new Decale(tampon(couche(ItemBlockRenderTypes.getRenderLayer(f)), ouvert), x - (p.getX() & 15), y - (p.getY() & 15), z - (p.getZ() & 15)), s, f);
            } catch (RuntimeException ignored) { /* liquide d'un mod qui lit son propre monde */ }
            ps.pushPose();
            ps.translate(x, y, z);
            if (s.getRenderShape() == RenderShape.MODEL) {
                alea.setSeed(s.getSeed(p));
                try {
                    rendu.renderBatched(s, p, m, ps, tampon(couche(ItemBlockRenderTypes.getChunkRenderType(s)), ouvert), true, alea);
                } catch (RuntimeException ignored) { /* modèle qui a besoin de son vrai monde */ }
            } else if (f.isEmpty()) volume(s, p, m, ps, tampon(0, ouvert)); // portes de garage, coffres… : dessinés par leur mod, ici leur volume
            ps.popPose();
        }
        for (int i = 0; i < COUCHES.length; i++) {
            if (formes[i] != null) formes[i].close();
            formes[i] = null;
            if (!ouvert[i]) continue;
            var fini = TAMPONS[i].endOrDiscardIfEmpty();
            if (fini == null) continue;
            formes[i] = new VertexBuffer(VertexBuffer.Usage.STATIC);
            formes[i].bind();
            formes[i].upload(fini);
            VertexBuffer.unbind();
        }
    }

    private static int couche(RenderType t) {
        for (int i = 0; i < COUCHES.length; i++) if (COUCHES[i] == t) return i;
        return t == RenderType.tripwire() ? 3 : 0;
    }

    private static BufferBuilder tampon(int i, boolean[] ouvert) {
        if (TAMPONS[i] == null) TAMPONS[i] = new BufferBuilder(1 << 18);
        if (!ouvert[i]) TAMPONS[i].begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        ouvert[i] = true;
        return TAMPONS[i];
    }

    private static void volume(BlockState s, BlockPos p, Monde m, PoseStack ps, VertexConsumer c) {
        List<AABB> l;
        int rgb;
        try {
            l = s.getShape(m, p).toAabbs();
            rgb = s.getMapColor(m, p).col;
        } catch (RuntimeException e) {
            l = List.of(new AABB(0, 0, 0, 1, 1, 1));
            rgb = 0;
        }
        for (AABB b : l) boite(c, ps, (float) b.minX, (float) b.minY, (float) b.minZ, (float) b.maxX, (float) b.maxY, (float) b.maxZ, rgb == 0 ? 0x8A8A8A : rgb);
    }

    private static final float[][] FACES = {{0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1}, {0, 1, 1, 1, 1, 1, 1, 1, 0, 0, 1, 0}, {1, 0, 0, 0, 0, 0, 0, 1, 0, 1, 1, 0},
            {0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 1, 1}, {0, 0, 0, 0, 0, 1, 0, 1, 1, 0, 1, 0}, {1, 0, 1, 1, 0, 0, 1, 1, 0, 1, 1, 1}};

    private static void boite(VertexConsumer c, PoseStack ps, float x0, float y0, float z0, float x1, float y1, float z1, int rgb) {
        TextureAtlasSprite t = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(new ResourceLocation("block/white_concrete"));
        Matrix4f m = ps.last().pose();
        for (Direction d : Direction.values()) {
            float k = Monde.ombre(d);
            float[] f = FACES[d.ordinal()];
            for (int i = 0; i < 4; i++)
                c.vertex(m, f[i * 3] == 0 ? x0 : x1, f[i * 3 + 1] == 0 ? y0 : y1, f[i * 3 + 2] == 0 ? z0 : z1)
                        .color((rgb >> 16 & 255) / 255f * k, (rgb >> 8 & 255) / 255f * k, (rgb & 255) / 255f * k, 1).uv(t.getU(8), t.getV(8))
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(ps.last().normal(), d.getStepX(), d.getStepY(), d.getStepZ()).endVertex();
        }
    }

    void ferme() {
        for (int i = 0; i < formes.length; i++) {
            if (formes[i] != null) formes[i].close();
            formes[i] = null;
        }
        if (cible != null) {
            cible.destroyBuffers();
            Minecraft.getInstance().getTextureManager().release(id);
        }
        cible = null;
        connus.clear();
    }

    /** La texture de l'image appartient à la cible de dessin : on ne fait que la prêter. */
    private final class Image extends AbstractTexture {
        @Override public int getId() { return cible == null ? 0 : cible.getColorTextureId(); }
        @Override public void setFilter(boolean blur, boolean mipmap) {}
        @Override public void load(ResourceManager m) {}
        @Override public void releaseId() {}
    }

    /** Les liquides s'écrivent par rapport à leur chunk : on les remet par rapport à la caméra. */
    private record Decale(VertexConsumer c, int x, int y, int z) implements VertexConsumer {
        @Override public VertexConsumer vertex(double a, double b, double d) { c.vertex(a + x, b + y, d + z); return this; }
        @Override public VertexConsumer color(int r, int g, int b, int a) { c.color(r, g, b, a); return this; }
        @Override public VertexConsumer uv(float u, float v) { c.uv(u, v); return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { c.overlayCoords(u, v); return this; }
        @Override public VertexConsumer uv2(int u, int v) { c.uv2(u, v); return this; }
        @Override public VertexConsumer normal(float a, float b, float d) { c.normal(a, b, d); return this; }
        @Override public void endVertex() { c.endVertex(); }
        @Override public void defaultColor(int r, int g, int b, int a) { c.defaultColor(r, g, b, a); }
        @Override public void unsetDefaultColor() { c.unsetDefaultColor(); }
    }

    /** Les blocs reçus, vus comme un monde. Ce qu'on ne connaît pas du côté caché à l'objectif compte comme plein : autant de faces en moins. */
    private static final class Monde implements BlockAndTintGetter {
        private final Minecraft mc;
        private final Long2ObjectOpenHashMap<BlockState> blocs;
        private final Vec3 oeil;
        BlockPos ici = BlockPos.ZERO;

        Monde(Minecraft mc, Long2ObjectOpenHashMap<BlockState> blocs, Vec3 oeil) {
            this.mc = mc;
            this.blocs = blocs;
            this.oeil = oeil;
        }

        @Override
        public BlockState getBlockState(BlockPos p) {
            BlockState s = blocs.get(p.asLong());
            if (s != null) return s;
            int x = p.getX() - ici.getX(), y = p.getY() - ici.getY(), z = p.getZ() - ici.getZ();
            if (Math.abs(x) + Math.abs(y) + Math.abs(z) != 1) return Blocks.AIR.defaultBlockState();
            double d = x * (oeil.x - ici.getX() - .5) + y * (oeil.y - ici.getY() - .5) + z * (oeil.z - ici.getZ() - .5);
            return (d < -.5 ? Blocks.BEDROCK : Blocks.AIR).defaultBlockState();
        }

        static float ombre(Direction d) {
            return switch (d) {
                case DOWN -> 0.5f;
                case UP -> 1;
                case NORTH, SOUTH -> 0.8f;
                default -> 0.6f;
            };
        }

        @Override public float getShade(Direction d, boolean shade) { return shade ? ombre(d) : 1; }
        @Override public LevelLightEngine getLightEngine() { return mc.level.getLightEngine(); }
        @Override public int getBrightness(LightLayer l, BlockPos p) { return 15; }
        @Override public int getRawBrightness(BlockPos p, int dark) { return 15; }
        @Override public int getBlockTint(BlockPos p, ColorResolver r) { return r.getColor(mc.level.getBiome(mc.player.blockPosition()).value(), p.getX(), p.getZ()); }
        @Override public BlockEntity getBlockEntity(BlockPos p) { return null; }
        @Override public FluidState getFluidState(BlockPos p) { return getBlockState(p).getFluidState(); }
        @Override public int getHeight() { return mc.level.getHeight(); }
        @Override public int getMinBuildHeight() { return mc.level.getMinBuildHeight(); }
    }
}

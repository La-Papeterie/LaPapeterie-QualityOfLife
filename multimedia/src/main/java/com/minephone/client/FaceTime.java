package com.minephone.client;

import com.minephone.MinePhone;
import com.minephone.client.gui.PhoneScreen;
import com.minephone.item.PhoneItem;
import com.minephone.network.Net;
import com.minephone.skills.client.GymAnim;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Vidéo FaceTime. Appel ouvert à l'écran : la caméra du jeu se place là où est le téléphone (avant ou arrière) et
 * l'image du monde, prise avant l'interface, est réduite puis envoyée au correspondant. Rien n'est dessiné deux fois,
 * donc Sodium et les shaders d'Iris sont dans l'image. Téléphone seulement tenu en main : le joueur garde sa vue et
 * {@link Selfie} dessine à part ce que voit la caméra avant. Les autres joueurs voient le bras tendu.
 */
public final class FaceTime {
    private FaceTime() {}

    private static final int W = 208, H = 416, FRAME_MS = 50, SLOW_MS = 200, MAX_BYTES = 20_000, MIN_BYTES = 9_000;
    /** Images envoyées et pas encore vues par le correspondant : au-delà, on ralentit au lieu de prendre du retard. */
    private static final int WINDOW = 4;
    private static final long LOST_MS = 2500;
    private static final double FRONT_DIST = 1.15, BACK_DIST = 0.75;

    public static boolean front = true;
    private static boolean on, held, pending, broken;
    /** Numéro de la dernière image envoyée, de la dernière reçue, et de la dernière que le correspondant dit avoir reçue. */
    private static int sent, got, seen;
    private static CameraType before;
    private static long lastFrame, lastBeat;
    private static TextureTarget small;
    private static final ResourceLocation SELF = new ResourceLocation(MinePhone.MODID, "dynamic/facetime_self"),
            PEER = new ResourceLocation(MinePhone.MODID, "dynamic/facetime_peer");
    private static boolean selfReady;

    private static final ExecutorService WORK = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "MinePhone-FaceTime");
        t.setDaemon(true);
        return t;
    });
    private static final AtomicBoolean ENCODING = new AtomicBoolean(), DECODING = new AtomicBoolean();

    private static DynamicTexture peer;
    private static long peerAt;
    private static boolean peerFront = true;

    /** Joueurs en train de filmer (annoncés par le serveur) et depuis quand. */
    private static final Map<UUID, Long> FILMING = new ConcurrentHashMap<>();

    /** La caméra du jeu est celle du téléphone. */
    public static boolean on() {
        return on;
    }

    // ------------------------------------------------ caméra

    /** À chaque début d'image : prend ou rend la caméra (appel terminé, réduit, téléphone rangé, mort, déconnexion). */
    static void frameStart() {
        Minecraft mc = Minecraft.getInstance();
        boolean want = calling() && !CameraMode.active && mc.screen instanceof PhoneScreen ps && ps.callShown();
        if (want && !on) {
            before = mc.options.getCameraType();
            pending = selfReady = broken = false;
        }
        // un menu ouvert ne coupe pas la caméra, même si le téléphone est resté dans l'inventaire
        boolean hand = !want && calling() && !CameraMode.active && (phoneInHand(mc.player) || mc.screen != null);
        if (hand && !held && !on) Selfie.reset();
        if (hand && !held) {
            pending = selfReady = broken = false;
        }
        held = hand;
        // vue de l'extérieur dans les deux sens : la main et le téléphone ne sont pas dessinés devant l'objectif
        if (want) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        else if (on) mc.options.setCameraType(before);
        on = want;
        if (!ClientPhone.callFt) {
            front = true; // l'objectif choisi reste le même jusqu'à la fin de l'appel
            peerAt = 0;
            sent = got = seen = 0;
        }
    }

    private static boolean calling() {
        var p = Minecraft.getInstance().player;
        return ClientPhone.callFt && ClientPhone.callState.equals("active") && ClientPhone.callPeer != null
                && p != null && p.isAlive() && !p.isSleeping();
    }

    private static boolean phoneInHand(LivingEntity e) {
        return phone(e.getMainHandItem()) || phone(e.getOffhandItem());
    }

    /** Place de la caméra du jeu : {x, y, z, lacet, tangage}, ou null si elle reste au joueur. */
    public static double[] lens(Entity e, float pt) {
        return on && e == Minecraft.getInstance().player ? place(e, pt) : null;
    }

    private static double[] place(Entity e, float pt) {
        float yaw = e.getViewYRot(pt), pitch = e.getViewXRot(pt);
        if (front) pitch = Mth.clamp(pitch, -35, 35) * 0.5f; // le visage reste cadré même en regardant ses pieds
        Vec3 eye = e.getEyePosition(pt), dir = Vec3.directionFromRotation(pitch, yaw);
        double want = front ? FRONT_DIST : BACK_DIST;
        var hit = e.level().clip(new ClipContext(eye, eye.add(dir.scale(want + 0.15)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, e));
        double d = hit.getType() == HitResult.Type.MISS ? want : Math.max(0.05, hit.getLocation().distanceTo(eye) - 0.15);
        Vec3 p = eye.add(dir.scale(d));
        return front ? new double[]{p.x, p.y - 0.06, p.z, yaw + 180, -pitch} : new double[]{p.x, p.y, p.z, yaw, pitch};
    }

    static double fov(double fov) {
        return on ? front ? 106 : 95 : fov;
    }

    public static void flip() {
        front = !front;
    }

    /** Glisser sur l'image : le joueur tourne, et le téléphone avec lui. */
    public static void turn(double dx, double dy) {
        var p = Minecraft.getInstance().player;
        if (p != null) p.turn(dx * 4, dy * 4);
    }

    // ------------------------------------------------ image envoyée

    /** Juste avant l'interface. L'image réduite est relue à l'image suivante : la carte graphique n'est pas bloquée. */
    static void capture() {
        if (on) film();
    }

    /** Objectif arrière, téléphone tenu en main : ce que voit le joueur, pris avant que sa main soit dessinée. */
    public static void captureView() {
        if (held && !front) film();
    }

    private static void film() {
        long now = System.currentTimeMillis();
        if (broken) { // image impossible : le correspondant garde la vue de secours, mais le bras reste tendu
            if (now - lastBeat > 1000) send(new byte[0], front);
            return;
        }
        try {
            if (pending) {
                pending = false;
                read();
            } else if (due(now)) {
                shrink();
                pending = true;
            }
        } catch (Exception e) {
            broken = true;
            MinePhone.LOGGER.warn("FaceTime : image impossible, vue de secours", e);
        }
    }

    /** Une image toutes les 50 ms ; bien moins si le correspondant n'a pas encore reçu les précédentes. */
    private static boolean due(long now) {
        if (now - lastFrame < (behind() > WINDOW ? SLOW_MS : FRAME_MS)) return false;
        lastFrame = now;
        return true;
    }

    private static int behind() {
        return sent - seen & 0xFFFF;
    }

    /** À chaque fin d'image, téléphone tenu en main : même rythme que {@link #capture}, avec l'image de {@link Selfie}. */
    static void selfie(float pt) {
        if (!held || !front) return;
        long now = System.currentTimeMillis();
        if (broken) {
            if (now - lastBeat > 1000) send(new byte[0], true);
            return;
        }
        try {
            if (pending) {
                pending = false;
                read();
            } else if (due(now)) {
                target();
                Selfie.render(small, place(Minecraft.getInstance().player, pt), pt);
                pending = selfReady = true;
            }
        } catch (Exception e) {
            broken = true;
            Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
            MinePhone.LOGGER.warn("FaceTime : image impossible téléphone en main, vue de secours", e);
        }
    }

    private static void target() {
        Minecraft mc = Minecraft.getInstance();
        if (small == null) {
            small = new TextureTarget(W, H, true, Minecraft.ON_OSX);
            small.setFilterMode(GL11.GL_LINEAR);
            TextureTarget t = small;
            mc.getTextureManager().register(SELF, new AbstractTexture() {
                @Override public void load(ResourceManager rm) {}
                @Override public int getId() { return t.getColorTextureId(); }
                @Override public void releaseId() {}
            });
        }
    }

    private static void shrink() {
        target();
        Minecraft mc = Minecraft.getInstance();
        var main = mc.getMainRenderTarget();
        int bw = Math.min(main.width, main.height * W / H), bh = Math.min(main.height, bw * H / W);
        int x0 = (main.width - bw) / 2, y0 = (main.height - bh) / 2;
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, small.frameBufferId);
        GL30.glBlitFramebuffer(x0, y0, x0 + bw, y0 + bh, 0, 0, W, H, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
        // l'image du monde garde une transparence quelconque (ciel, vitres) : on la rend opaque pour la vignette
        RenderSystem.colorMask(false, false, false, true);
        RenderSystem.clearColor(0, 0, 0, 1);
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.colorMask(true, true, true, true);
        main.bindWrite(true);
        selfReady = true;
    }

    private static void read() {
        if (!ENCODING.compareAndSet(false, true)) return; // l'encodeur est en retard : image sautée
        boolean f = front;
        int room = behind() > 1 ? MIN_BYTES : MAX_BYTES;
        NativeImage ni = new NativeImage(W, H, false);
        try {
            RenderSystem.bindTexture(small.getColorTextureId());
            ni.downloadTexture(0, false);
        } catch (RuntimeException e) {
            ni.close();
            ENCODING.set(false);
            throw e;
        }
        WORK.execute(() -> {
            byte[] jpg;
            try (ni) {
                jpg = PhotoCache.small(ni, room);
            } catch (Exception e) {
                jpg = new byte[0];
            } finally {
                ENCODING.set(false);
            }
            byte[] img = jpg;
            Minecraft.getInstance().execute(() -> {
                if (on || held) send(img, f);
            });
        });
    }

    private static void send(byte[] img, boolean f) {
        if (Minecraft.getInstance().getConnection() == null) return;
        lastBeat = System.currentTimeMillis();
        CompoundTag t = new CompoundTag();
        t.putString("a", "ft_frame");
        if (img.length > 0) { // 4 octets après le JPEG : numéro de cette image, et de la dernière reçue du correspondant
            sent = sent + 1 & 0xFFFF;
            img = java.util.Arrays.copyOf(img, img.length + 4);
            int o = img.length - 4;
            img[o] = (byte) (sent >> 8);
            img[o + 1] = (byte) sent;
            img[o + 2] = (byte) (got >> 8);
            img[o + 3] = (byte) got;
        }
        t.putByteArray("img", img);
        t.putBoolean("front", f);
        Net.toServer(t);
    }

    // ------------------------------------------------ image reçue

    static void receive(CompoundTag t) {
        byte[] img = t.getByteArray("img");
        if (img.length < 5 || !ClientPhone.callFt) return;
        int o = img.length - 4;
        got = (img[o] & 0xFF) << 8 | img[o + 1] & 0xFF;
        seen = (img[o + 2] & 0xFF) << 8 | img[o + 3] & 0xFF;
        if (!DECODING.compareAndSet(false, true)) return; // la précédente se décode encore : on saute celle-ci
        boolean f = t.getBoolean("front");
        WORK.execute(() -> {
            NativeImage ni = null;
            try {
                ni = PhotoCache.decode(img);
            } catch (Exception ignored) {
            } finally {
                DECODING.set(false);
            }
            if (ni == null) return;
            NativeImage pic = ni;
            Minecraft.getInstance().execute(() -> show(pic, f));
        });
    }

    private static void show(NativeImage ni, boolean f) {
        var old = peer == null ? null : peer.getPixels();
        if (old != null && old.getWidth() == ni.getWidth() && old.getHeight() == ni.getHeight()) {
            peer.setPixels(ni);
            peer.upload();
        } else {
            peer = new DynamicTexture(ni);
            Minecraft.getInstance().getTextureManager().register(PEER, peer);
        }
        peer.setFilter(true, false);
        peerFront = f;
        peerAt = System.currentTimeMillis();
    }

    /** Image du correspondant, ou null s'il ne filme pas en ce moment. */
    public static ResourceLocation peerImage() {
        return peer != null && System.currentTimeMillis() - peerAt < LOST_MS ? PEER : null;
    }

    public static boolean peerFront() {
        return peerFront;
    }

    /** Ce que filme notre téléphone, ou null. */
    public static ResourceLocation selfImage() {
        return (on || held) && selfReady && !broken ? SELF : null;
    }

    /** Dessine une image vidéo en remplissant la zone (bords coupés si besoin). */
    public static void draw(net.minecraft.client.gui.GuiGraphics g, ResourceLocation tex, float x, float y, float w, float h, boolean mirror) {
        float du = 0, dv = 0, ratio = w / h, img = (float) W / H;
        if (ratio < img) du = (1 - ratio / img) / 2;
        else dv = (1 - img / ratio) / 2;
        // les images gardent le sens des textures de rendu : bas en premier
        Faces.quad(g, tex, x, y, w, h, mirror ? 1 - du : du, 1 - dv, mirror ? du : 1 - du, dv);
    }

    // ------------------------------------------------ bras tendu

    static void states(CompoundTag t) {
        long now = System.currentTimeMillis();
        java.util.Set<UUID> set = new java.util.HashSet<>();
        for (Tag x : t.getList("l", Tag.TAG_INT_ARRAY)) set.add(net.minecraft.nbt.NbtUtils.loadUUID(x));
        FILMING.keySet().retainAll(set);
        for (UUID u : set) FILMING.putIfAbsent(u, now);
    }

    static void reset() {
        FILMING.clear();
        peerAt = 0;
        sent = got = seen = 0;
    }

    public static boolean filming(LivingEntity e) {
        return FILMING.containsKey(e.getUUID());
    }

    private static boolean phone(ItemStack s) {
        return s.getItem() instanceof PhoneItem;
    }

    /** Bras tendu devant soi à hauteur du regard : le téléphone est droit, écran vers le visage. */
    public static boolean pose(PlayerModel<?> m, LivingEntity e) {
        Long since = FILMING.get(e.getUUID());
        // pas la vue de secours de l'appel : elle montre un double du joueur, de face
        if (since == null || e.isSleeping() || e.level().getEntity(e.getId()) != e) return false;
        // dans l'image filmée le téléphone n'est pas dessiné : un bras tendu y montrerait une main vide levée
        if ((on || Selfie.filming) && e == Minecraft.getInstance().player) return false;
        boolean off = !phone(e.getMainHandItem()) && phone(e.getOffhandItem());
        boolean right = (e.getMainArm() == HumanoidArm.RIGHT) != off;
        ModelPart arm = right ? m.rightArm : m.leftArm, free = right ? m.leftArm : m.rightArm;
        float w = GymAnim.ease((System.currentTimeMillis() - since) / 350f);
        float pitch = Mth.clamp(m.head.xRot, -0.6f, 0.6f) * 0.5f;
        arm.xRot = Mth.lerp(w, arm.xRot, -Mth.HALF_PI + 0.35f + pitch);
        com.persomanager.client.Joints.bend(arm, Mth.lerp(w, com.persomanager.client.Joints.bend(arm), -0.7f)); // coude souple
        arm.yRot = Mth.lerp(w, arm.yRot, m.head.yRot + (right ? -0.45f : 0.45f));
        arm.zRot = Mth.lerp(w, arm.zRot, 0);
        free.xRot *= 1 - 0.7f * w; // l'autre bras reste le long du corps
        return true;
    }

    private static ItemStack shown;

    /** Objet dessiné dans la main principale : un joueur qui filme avec le téléphone resté dans l'inventaire en tient quand même un. */
    public static ItemStack hand(LivingEntity e, ItemStack held) {
        if ((on || Selfie.filming) && e == Minecraft.getInstance().player) return ItemStack.EMPTY; // rien devant l'objectif
        if (!filming(e) || phone(held) || phone(e.getOffhandItem())) return held;
        if (shown == null) shown = new ItemStack(MinePhone.PHONES.get(0).get());
        return shown;
    }
}

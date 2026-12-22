package com.persomanager.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.persomanager.CharacterData;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Images des coiffures sans lancer Minecraft, avec le vrai dessin du mod ({@link HairLayer}), le vrai visage ({@link FaceBuilder}, {@link FaceHD})
 * et le vrai corps, coiffé ou non d'un chapeau, d'une capuche ou d'un casque. Mesure aussi le temps de calcul.
 */
public final class ApercuCheveux {
    static final int SS = 2;
    static File assets;
    static int w, h;
    static float[] depth;
    static int cx0, cy0, cx1, cy1;

    /** Case en cours : rien ne déborde sur les voisines. */
    static void cell(int x, int y, int cw, int ch) { cx0 = x * SS; cy0 = y * SS; cx1 = Math.min(w, (x + cw) * SS) - 1; cy1 = Math.min(h, (y + ch) * SS) - 1; }

    static int[] rgb;

    static void canvas(int cw, int ch) {
        w = cw * SS; h = ch * SS;
        depth = new float[w * h]; Arrays.fill(depth, -1e9f);
        rgb = new int[w * h]; Arrays.fill(rgb, 0xFF6F7F92);
    }

    // ------------------------------------------------------------------ Dessin

    static final class Pen implements VertexConsumer {
        final BufferedImage tex; final float ox, oy, sc; final float[][] q = new float[4][]; int n;
        Pen(BufferedImage tex, float ox, float oy, float sc) { this.tex = tex; this.ox = ox * SS; this.oy = oy * SS; this.sc = sc * SS; }
        @Override public void vertex(float x, float y, float z, float r, float g, float b, float a, float u, float v, int ov, int light, float nx, float ny, float nz) {
            float l = light(nx, ny, nz);
            q[n++] = new float[]{ox + x * sc, oy - y * sc, z, u, v, r * l, g * l, b * l};
            if (n == 4) { n = 0; tri(tex, q[0], q[1], q[2]); tri(tex, q[0], q[2], q[3]); }
        }
        @Override public VertexConsumer vertex(double x, double y, double z) { throw new IllegalStateException(); }
        @Override public VertexConsumer color(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer uv(float u, float v) { return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { return this; }
        @Override public VertexConsumer uv2(int u, int v) { return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { return this; }
        @Override public void endVertex() {}
        @Override public void defaultColor(int r, int g, int b, int a) {}
        @Override public void unsetDefaultColor() {}
    }

    static final Pattern TEX = Pattern.compile("([a-z_]+):(textures/[a-z0-9_/]+\\.png)");
    static final Map<String, BufferedImage> IMG = new HashMap<>();

    static BufferedImage image(String path) {
        return IMG.computeIfAbsent(path, k -> { try { var old = ApercuCheveux.class.getResource("/apercu/" + k); return old != null ? ImageIO.read(old) : ImageIO.read(new File(assets, k)); } catch (Exception e) { throw new RuntimeException(k, e); } });
    }

    static MultiBufferSource source(float ox, float oy, float sc) {
        return (RenderType t) -> { Matcher m = TEX.matcher(t.toString()); m.find(); return new Pen(image(m.group(1) + "/" + m.group(2)), ox, oy, sc); };
    }

    /** Lumières des entités du jeu : 0,4 + 0,6 x deux directions. */
    static float light(float x, float y, float z) {
        float n = (float) Math.sqrt(0.04 + 1 + 0.49);
        return Math.min(1, 0.4f + 0.6f * (Math.max(0, (0.2f * x + y - 0.7f * z) / n) + Math.max(0, (-0.2f * x + y + 0.7f * z) / n)));
    }

    static void tri(BufferedImage t, float[] a, float[] b, float[] c) {
        float d = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
        if (Math.abs(d) < 1e-6) return;
        int x0 = (int) Math.max(cx0, Math.min(a[0], Math.min(b[0], c[0]))), x1 = (int) Math.min(cx1, Math.max(a[0], Math.max(b[0], c[0])) + 1);
        int y0 = (int) Math.max(cy0, Math.min(a[1], Math.min(b[1], c[1]))), y1 = (int) Math.min(cy1, Math.max(a[1], Math.max(b[1], c[1])) + 1);
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
            float px = x + 0.5f, py = y + 0.5f;
            float v = ((px - a[0]) * (c[1] - a[1]) - (py - a[1]) * (c[0] - a[0])) / d, s = ((b[0] - a[0]) * (py - a[1]) - (b[1] - a[1]) * (px - a[0])) / d, u = 1 - v - s;
            if (u < 0 || v < 0 || s < 0) continue;
            int i = y * w + x; float z = u * a[2] + v * b[2] + s * c[2];
            if (z <= depth[i]) continue;
            int p = t.getRGB(Math.max(0, Math.min(t.getWidth() - 1, (int) ((u * a[3] + v * b[3] + s * c[3]) * t.getWidth()))), Math.max(0, Math.min(t.getHeight() - 1, (int) ((u * a[4] + v * b[4] + s * c[4]) * t.getHeight()))));
            if ((p >>> 24) < 26) continue;
            depth[i] = z;
            rgb[i] = 0xFF000000 | ch(p >> 16, u * a[5] + v * b[5] + s * c[5]) << 16 | ch(p >> 8, u * a[6] + v * b[6] + s * c[6]) << 8 | ch(p, u * a[7] + v * b[7] + s * c[7]);
        }
    }

    static int ch(int c, float k) { return Math.min(255, (int) ((c & 255) * k)); }

    // ------------------------------------------------------------------ Personnage

    static PlayerModel<?> model(float g, boolean slim, int th) {
        PlayerModel<?> m = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(g), slim), 64, th).bakeRoot(), slim);
        m.young = false;
        return m;
    }

    static final Map<String, BufferedImage> SKINS = new HashMap<>();

    /** La peau du jeu : visage et cheveux peints, puis tête en haute définition. */
    static BufferedImage skin(CharacterData d) {
        return SKINS.computeIfAbsent(d.looksKey(), k -> {
            NativeImage img = new NativeImage(64, 64, true);
            img.fillRect(0, 0, 64, 64, 0);
            FaceBuilder.paint(img, d, d.skinColor);
            BodyBase.UNDERWEAR = BodyBase.BRA = BodyBase.DEFAULT_UW;
            BodyBase.apply(img, d.base == 1, d.female(), d.female(), d.skinColor);
            NativeImage hd = FaceHD.upscale(img, d, d.skinColor);
            BufferedImage o = new BufferedImage(hd.getWidth(), hd.getHeight(), BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < hd.getHeight(); y++) for (int x = 0; x < hd.getWidth(); x++) {
                int c = hd.getPixelRGBA(x, y);
                o.setRGB(x, y, c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255);
            }
            return o;
        });
    }

    /** Une image : coiffure, tenue, pose de la tête et du corps. */
    static final class Shot {
        int style = 5, color = 0x6A4A32, skin = 0xE8B894; boolean female = true, hood, helmet, clothes = true, far; String hat = "";
        CharacterData data; // personnage complet, à la place des réglages ci-dessus
        float yaw = 28, pitch, headX, headY, bodyX, run;
        Shot(int style) { this.style = style; }
    }

    static final CharacterData LOOK = new CharacterData();
    static Method full, fall;
    static { for (Method m : HairLayer.class.getDeclaredMethods()) { m.setAccessible(true); if (m.getName().equals("fall")) fall = m; if (m.getName().equals("draw") && m.getParameterCount() == 9) full = m; } }

    static void hair(PoseStack ps, MultiBufferSource buf, PlayerModel<?> m, Shot s, float cut) throws Exception {
        if (fall == null || full == null) { HairLayer.draw(ps, buf, 15728880, 0, m.head, s.style, s.color, cut); return; }
        fall.invoke(null, m.head, m.body, LOOK, s.run * 0.2f);
        full.invoke(null, ps, buf, 15728880, 0, m.head, s.style, s.color, cut, s.far);
    }

    static float hatBottom(BufferedImage i) {
        float sc = i.getWidth() / 64f; int last = -1;
        for (int row = 0; row < 8; row++) for (int x = 0; x < 32 * sc; x++) for (int y = 0; y < sc; y++) if ((i.getRGB(x, (int) ((8 + row) * sc) + y) >>> 24) > 40) last = row;
        return last < 0 ? -99 : -7f + last;
    }

    static void draw(Shot s, float ox, float oy, float sc) throws Exception {
        CharacterData d = new CharacterData();
        d.headMode = 1; d.base = 1; d.sex = s.female ? "F" : "M"; d.skinColor = s.skin; d.hairStyle = s.style; d.hairColor = s.color; d.brows = 1; d.eyeColor = 0x3E7D3A; d.eyeY = 4; d.eyeGap = 3; d.mouthY = 3; d.mouth = 1;
        if (s.data != null) d = s.data;
        PlayerModel<?> m = model(0, s.female, 64);
        pose(m, s);
        PoseStack ps = new PoseStack();
        ps.mulPose(Axis.XP.rotationDegrees(s.pitch));
        ps.mulPose(Axis.YP.rotationDegrees(180 + s.yaw));
        ps.scale(-1, -1, 1);
        ps.translate(0, -1.501f, 0);
        int light = 15728880;
        Pen p = new Pen(skin(d), ox, oy, sc);
        m.jacket.visible = m.leftSleeve.visible = m.rightSleeve.visible = m.leftPants.visible = m.rightPants.visible = false;
        for (ModelPart q : new ModelPart[]{m.head, m.hat, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) q.render(ps, p, light, 0);
        MultiBufferSource buf = source(ox, oy, sc);
        if (s.clothes) {
            PlayerModel<?> c = model(0.36f, s.female, 64);
            pose(c, s);
            Pen t = new Pen(image("persomanager/textures/clothing/" + (s.hood ? "sweat_bleu_ciel" : "tshirt_blanc") + (s.female ? "_slim" : "") + ".png"), ox, oy, sc);
            for (ModelPart q : new ModelPart[]{c.body, c.rightArm, c.leftArm}) q.render(ps, t, light, 0);
        }
        float cut = -99;
        if (!s.hat.isEmpty()) {
            BufferedImage i = image("persomanager/textures/clothing/" + s.hat + ".png");
            cut = hatBottom(i);
            PlayerModel<?> c = model(0.62f, false, 64);
            pose(c, s);
            c.head.render(ps, new Pen(i, ox, oy, sc), light, 0);
        }
        if (s.helmet) {
            cut = 0.5f;
            PlayerModel<?> c = model(1, false, 32);
            pose(c, s);
            BufferedImage i = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB); i.setRGB(0, 0, 0xFFC8C8CC);
            c.head.render(ps, new Pen(i, ox, oy, sc), light, 0);
        }
        if (s.hood) {
            cut = HairLayer.HOOD;
            Method hm = ClothingLayer.class.getDeclaredMethod("hood"); hm.setAccessible(true);
            ps.pushPose();
            m.head.translateAndRotate(ps);
            BufferedImage i = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB); i.setRGB(0, 0, 0xFF8A8D92);
            ((ModelPart) hm.invoke(null)).render(ps, new Pen(i, ox, oy, sc), light, 0);
            ps.popPose();
        }
        hair(ps, buf, m, s, cut);
    }

    /** Tête seule, comme {@link HeadPreview}. */
    static void head(CharacterData d, float yaw, int focus, float ox, float oy, float sc) {
        PlayerModel<?> m = model(0, false, 64);
        PoseStack ps = new PoseStack();
        ps.scale(1, -1, -1);
        ps.mulPose(Axis.XP.rotationDegrees(focus == 0 ? -10 : 0));
        ps.mulPose(Axis.YP.rotationDegrees(yaw));
        float fy = focus == 3 ? (3.5f + 0.25f * d.eyeY + Math.min(7.6f, 5.5f + 0.5f * d.mouthY)) / 2 : focus == 1 ? 3.5f + 0.25f * d.eyeY : focus == 2 ? Math.min(7.6f, 5.5f + 0.5f * d.mouthY) : 4f;
        ps.translate(0, (8 - fy) / 16f, 0);
        Pen p = new Pen(skin(d), ox, oy, sc);
        m.head.render(ps, p, 15728880, 0);
        m.hat.render(ps, p, 15728880, 0);
        if (focus == 0) HairLayer.draw(ps, source(ox, oy, sc), 15728880, 0, m.head, d.hairStyle, d.hairColor, -99f);
    }

    static void pose(PlayerModel<?> m, Shot s) {
        m.head.xRot = m.hat.xRot = s.headX; m.head.yRot = m.hat.yRot = s.headY; m.body.xRot = s.bodyX;
        if (s.bodyX > 0) { for (ModelPart q : new ModelPart[]{m.head, m.hat}) q.y = 4.2f; m.body.y = 3.2f; m.rightArm.y = m.leftArm.y = 5.2f; m.rightLeg.z = m.leftLeg.z = 4; m.rightLeg.y = m.leftLeg.y = 12.2f; }
    }

    static void save(File f, java.util.function.Consumer<Graphics2D> text) throws Exception {
        BufferedImage b = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        b.setRGB(0, 0, w, h, rgb, 0, w);
        BufferedImage o = new BufferedImage(w / SS, h / SS, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = o.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.drawImage(b, 0, 0, w / SS, h / SS, null);
        g.setFont(new Font("SansSerif", Font.BOLD, 14)); g.setColor(Color.WHITE);
        text.accept(g);
        ImageIO.write(o, "png", f);
    }

    static final int[] COLORS = {0x6A4A32, 0x3B2A20, 0x1C1A1A, 0xE0C27A, 0x93391F, 0x8C5A35, 0xF0F0F0, 0x3A6FD8};

    public static void main(String[] a) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.SharedConstants.CHECK_DATA_FIXER_SCHEMA = false;
        net.minecraft.server.Bootstrap.bootStrap(); // certaines classes de dessin citent des objets du jeu
        assets = new File(a[0]);
        File dir = new File(a[1]);
        dir.mkdirs();
        if (a[2].equals("tout") || a[2].equals("planches")) for (int page = 0; page < 3; page++) {
            int cw = 210, ch = 300;
            canvas(cw * 8, ch * 3 + 190);
            for (int i = 0; i < 8; i++) for (int v = 0; v < 4; v++) {
                Shot s = new Shot(page * 8 + i);
                s.color = COLORS[(i * 3 + page) % 6];
                s.female = switch (s.style) { case 1, 2, 8, 10, 12, 18, 19, 22, 0 -> false; default -> true; };
                s.yaw = v == 0 ? 25 : v == 1 ? 90 : v == 2 ? 205 : 25;
                s.pitch = v == 3 ? 55 : 0;
                cell(i * cw, v * ch, cw, v == 3 ? 190 : ch);
                draw(s, i * cw + cw / 2f, v * ch + (v == 3 ? 300 : 460), 205);
            }
            int p = page;
            save(new File(dir, "planche_" + (page + 1) + ".png"), g -> { for (int i = 0; i < 8; i++) g.drawString(FaceBuilder.HAIR_NAMES[p * 8 + i], i * cw + 8, 18); });
        }
        if (a[2].equals("tout") || a[2].equals("scenes")) scenes(dir);
        if (a[2].equals("tout") || a[2].equals("temps")) time();
    }

    static void scenes(File dir) throws Exception {
        int[] styles = {5, 9, 6, 11, 3, 13, 23, 15};
        String[] names = {"casquette", "bonnet", "capuche", "casque", "regarde en bas", "regarde en haut", "tête tournée", "accroupi", "course", "de loin"};
        int cw = 170, ch = 235;
        canvas(cw * names.length, ch * styles.length);
        for (int r = 0; r < styles.length; r++) for (int c = 0; c < names.length; c++) {
            Shot s = new Shot(styles[r]);
            s.color = COLORS[r % 6];
            s.yaw = c < 3 ? 30 : c == 5 || c == 4 || c == 8 || c == 7 ? 100 : 210;
            switch (c) {
                case 0 -> s.hat = "casquette_noire"; case 1 -> s.hat = "bonnet_gris"; case 2 -> s.hood = true; case 3 -> s.helmet = true;
                case 4 -> s.headX = 0.9f; case 5 -> s.headX = -0.8f; case 6 -> s.headY = 0.9f; case 7 -> s.bodyX = 0.5f; case 8 -> s.run = 1; default -> s.far = true;
            }
            cell(c * cw, r * ch, cw, ch);
            draw(s, c * cw + cw / 2f, r * ch + 335, 150);
        }
        save(new File(dir, "scenes.png"), g -> { for (int c = 0; c < names.length; c++) g.drawString(names[c], c * cw + 6, 16); });
    }

    // ------------------------------------------------------------------ Mesure

    /** Écrit les coins comme BufferBuilder (36 octets par coin). */
    static final class Writer implements VertexConsumer {
        final ByteBuffer o = ByteBuffer.allocateDirect(36 * 400_000).order(ByteOrder.nativeOrder()); int i;
        @Override public void vertex(float x, float y, float z, float r, float g, float b, float a, float u, float v, int ov, int light, float nx, float ny, float nz) {
            o.putFloat(i, x); o.putFloat(i + 4, y); o.putFloat(i + 8, z);
            o.put(i + 12, (byte) (r * 255)); o.put(i + 13, (byte) (g * 255)); o.put(i + 14, (byte) (b * 255)); o.put(i + 15, (byte) (a * 255));
            o.putFloat(i + 16, u); o.putFloat(i + 20, v);
            o.putShort(i + 24, (short) ov); o.putShort(i + 26, (short) (ov >> 16)); o.putShort(i + 28, (short) light); o.putShort(i + 30, (short) (light >> 16));
            o.put(i + 32, (byte) (nx * 127)); o.put(i + 33, (byte) (ny * 127)); o.put(i + 34, (byte) (nz * 127));
            i += 36;
        }
        @Override public VertexConsumer vertex(double x, double y, double z) { throw new IllegalStateException(); }
        @Override public VertexConsumer color(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer uv(float u, float v) { return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { return this; }
        @Override public VertexConsumer uv2(int u, int v) { return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { return this; }
        @Override public void endVertex() {}
        @Override public void defaultColor(int r, int g, int b, int a) {}
        @Override public void unsetDefaultColor() {}
    }

    /** 30 personnages par image, toutes les coiffures ; médiane en millisecondes et nombre de coins. */
    static void time() throws Exception {
        Writer out = new Writer();
        MultiBufferSource buf = t -> out;
        PlayerModel<?> m = model(0, false, 64);
        PoseStack ps = new PoseStack();
        for (int far = 0; far < (full == null ? 1 : 2); far++) for (int round = 0; round < 2; round++) {
            StringBuilder b = new StringBuilder(); double sum = 0; int corners = 0;
            for (int st = 1; st < 24; st++) {
                Shot s = new Shot(st); s.far = far == 1; s.headX = 0.3f;
                m.head.xRot = 0.3f;
                double[] t = new double[120];
                for (int k = 0; k < t.length; k++) { out.i = 0; long x = System.nanoTime(); for (int p = 0; p < 30 && out.i < 36 * 380_000; p++) hair(ps, buf, m, s, -99); t[k] = (System.nanoTime() - x) / 1e6; }
                Arrays.sort(t);
                sum += t[60]; corners += out.i / 36 / 30;
                b.append(String.format(" %d:%d/%.2f", st, out.i / 36 / 30, t[60]));
            }
            if (round == 1) System.out.printf("%s, 30 personnages (coins / ms) :%s%n   moyenne : %d coins, %.2f ms%n", far == 1 ? "De loin" : "De près", b, corners / 23, sum / 23);
        }
    }
}

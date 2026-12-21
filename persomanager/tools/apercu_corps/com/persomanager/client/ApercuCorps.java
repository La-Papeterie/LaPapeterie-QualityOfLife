package com.persomanager.client;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipFile;

/**
 * Aperçu du corps sans lancer Minecraft, avec les mêmes calculs que le jeu (BodyShape, BodyMesh, BodyPaint),
 * et contrôle que rien ne traverse les vêtements ni les armures dans plusieurs poses.
 * Arguments : jar de Minecraft (textures d'armure), dossier des textures de vêtements, dossier de sortie.
 */
public final class ApercuCorps {
    record Part(int zone, float[][] quads, float[][] normals, float px, float py, float pz, boolean loose) {
        Part loosen() { return new Part(zone, quads, normals, px, py, pz, true); }
    }
    record Layer(BufferedImage tex, List<Part> parts, BodyShape shape, int id) {}

    static ZipFile jar;
    static File clothes;

    /** Même disposition que ModelPart.Cube. */
    static Part cube(int zone, int u, int v, float x, float y, float z, float w, float h, float d, float g, boolean mirror, int tw, int th, float px, float py, float pz) {
        float x0 = x - g, y0 = y - g, z0 = z - g, x1 = x + w + g, y1 = y + h + g, z1 = z + d + g;
        if (mirror) { float t = x0; x0 = x1; x1 = t; }
        float[][] c = {{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
        float a = u, b = u + d, e = u + d + w, f = u + d + w + w, i = u + d + w + d, j = u + d + w + d + w, k = v, l = v + d, m = v + d + h;
        int[][] ix = {{5, 4, 0, 1}, {2, 3, 7, 6}, {0, 4, 7, 3}, {1, 0, 3, 2}, {5, 1, 2, 6}, {4, 5, 6, 7}};
        float[][] uv = {{b, k, e, l}, {e, l, f, k}, {a, l, b, m}, {b, l, e, m}, {e, l, i, m}, {i, l, j, m}};
        float s = mirror ? 1 : -1;
        float[][] n = {{0, -1, 0}, {0, 1, 0}, {s, 0, 0}, {0, 0, -1}, {-s, 0, 0}, {0, 0, 1}};
        float[][] q = new float[6][20];
        for (int p = 0; p < 6; p++) {
            float[][] t = {{uv[p][2], uv[p][1]}, {uv[p][0], uv[p][1]}, {uv[p][0], uv[p][3]}, {uv[p][2], uv[p][3]}};
            for (int o = 0; o < 4; o++) {
                System.arraycopy(c[ix[p][o]], 0, q[p], o * 5, 3);
                q[p][o * 5 + 3] = t[o][0] / tw; q[p][o * 5 + 4] = t[o][1] / th;
            }
        }
        return new Part(zone, q, n, px, py, pz, false);
    }

    static List<Part> model(float g, boolean slim, boolean armor, boolean body, boolean arms, boolean legs) {
        int th = armor ? 32 : 64;
        List<Part> l = new ArrayList<>();
        if (body) l.add(cube(1, 16, 16, -4, 0, -2, 8, 12, 4, g, false, 64, th, 0, 0, 0));
        if (arms) {
            float w = slim ? 3 : 4, py = slim ? 2.5f : 2;
            l.add(cube(2, 40, 16, slim ? -2 : -3, -2, -2, w, 12, 4, g, false, 64, th, -5, py, 0));
            l.add(armor ? cube(3, 40, 16, -1, -2, -2, w, 12, 4, g, true, 64, th, 5, py, 0) : cube(3, 32, 48, -1, -2, -2, w, 12, 4, g, false, 64, th, 5, py, 0));
        }
        if (legs) {
            l.add(cube(4, 0, 16, -2, 0, -2, 4, 12, 4, g, false, 64, th, -1.9f, 12, 0));
            l.add(armor ? cube(5, 0, 16, -2, 0, -2, 4, 12, 4, g, true, 64, th, 1.9f, 12, 0) : cube(5, 16, 48, -2, 0, -2, 4, 12, 4, g, false, 64, th, 1.9f, 12, 0));
        }
        return l;
    }

    /** Angles (x, z) de chaque membre, comme HumanoidModel. */
    record Pose(String name, float body, float ra, float la, float rl, float ll, float legY, float legZ, float spread) {}
    static final Pose[] POSES = {
        new Pose("debout", 0, 0, 0, 0, 0, 0, 0, 0), new Pose("marche", 0, 0.7f, -0.7f, -0.7f, 0.7f, 0, 0, 0),
        new Pose("course", 0, 1.3f, -1.3f, -1.3f, 1.3f, 0, 0, 0), new Pose("accroupi", 0.5f, 0.4f, 0.4f, 0, 0, 0.2f, 4, 0),
        new Pose("assis", 0, -0.63f, -0.63f, -1.41f, -1.41f, 0, 0, 0.31f), new Pose("nage", 0, -2.8f, -1.2f, 0.3f, -0.3f, 0, 0, 0),
        new Pose("tractions", 0, -3.0f, -3.0f, 0.1f, 0.1f, 0, 0, 0), new Pose("developpe", 0, -1.57f, -1.57f, -0.6f, -0.6f, 0, 0, 0.1f)};

    static final class View {
        final int w, h; final float[] depth; final int[] rgb, id;
        View(int w, int h) { this.w = w; this.h = h; depth = new float[w * h]; Arrays.fill(depth, 1e9f); rgb = new int[w * h]; id = new int[w * h]; }
    }

    /** Jambe dans le repère du tronc, comme Morph.leg. */
    static float[] leg(Pose p, boolean left) {
        double a = left ? p.ll : p.rl, b = left ? -p.spread : p.spread, t = p.body, ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b);
        double[][] r = {{cb, sb * sa, sb * ca, left ? 1.9 : -1.9}, {0, ca, -sa, 12 + p.legY - (t > 0 ? 3.2 : 0)}, {-sb, cb * sa, cb * ca, p.legZ}};
        float[] o = new float[12];
        for (int i = 0; i < 4; i++) {
            o[i] = (float) r[0][i];
            o[4 + i] = (float) (r[1][i] * Math.cos(t) + r[2][i] * Math.sin(t));
            o[8 + i] = (float) (-r[1][i] * Math.sin(t) + r[2][i] * Math.cos(t));
        }
        return o;
    }

    static boolean far, swing = true;

    static void draw(View o, Layer layer, Pose pose, float yaw, float scale, float cx, float cy, boolean lit) {
        double cs = Math.cos(yaw), sn = Math.sin(yaw);
        for (Part p : layer.parts) {
            float rx = switch (p.zone) { case 1 -> pose.body; case 2 -> pose.ra; case 3 -> pose.la; case 4 -> pose.rl; default -> pose.ll; };
            float ry = p.zone == 4 ? pose.spread : p.zone == 5 ? -pose.spread : 0;
            float py = p.py + (p.zone >= 4 ? pose.legY : pose.body > 0 ? 3.2f : 0), pz = p.pz + (p.zone >= 4 ? pose.legZ : 0);
            BodyMesh m = BodyMesh.build(p.quads, p.normals, p.zone, layer.shape, p.loose, far);
            float bottom = 0;
            for (float[] q : p.quads) for (int i = 1; i < 20; i += 5) bottom = Math.max(bottom, q[i]);
            float[] moved = swing && p.loose && p.zone == 1 && bottom > Skirt.FROM ? Skirt.follow(m, new float[][]{leg(pose, false), leg(pose, true)}, new float[]{pose.rl - pose.body, pose.ll - pose.body}) : null;
            float[][] t = new float[m.vertices][];
            for (int i = 0; i < m.vertices; i++) {
                float[] r = new float[8];
                for (int k = 0; k < 2; k++) { // position puis normale
                    int b = i * 8 + (k == 0 ? 0 : 5);
                    double x = m.v[b], y = m.v[b + 1], z = m.v[b + 2];
                    if (moved != null) { b = i * 6 + k * 3; x = moved[b]; y = moved[b + 1]; z = moved[b + 2]; }
                    double y2 = y * Math.cos(rx) - z * Math.sin(rx), z2 = y * Math.sin(rx) + z * Math.cos(rx);
                    double x2 = x * Math.cos(ry) + z2 * Math.sin(ry), z3 = -x * Math.sin(ry) + z2 * Math.cos(ry);
                    if (k == 0) { x2 += p.px; y2 += py; z3 += pz; }
                    r[k * 3] = (float) (x2 * cs + z3 * sn); r[k * 3 + 1] = (float) y2; r[k * 3 + 2] = (float) (-x2 * sn + z3 * cs);
                }
                r[6] = m.v[i * 8 + 3]; r[7] = m.v[i * 8 + 4];
                r[0] = cx + r[0] * scale; r[1] = cy + r[1] * scale;
                t[i] = r;
            }
            for (int i = 0; i < m.vertices; i += 4) { tri(o, layer, t[i], t[i + 1], t[i + 2], lit); tri(o, layer, t[i], t[i + 2], t[i + 3], lit); }
        }
    }

    static void tri(View o, Layer l, float[] a, float[] b, float[] c, boolean lit) {
        float d = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
        if (Math.abs(d) < 1e-6) return;
        int x0 = (int) Math.max(0, Math.floor(Math.min(a[0], Math.min(b[0], c[0])))), x1 = (int) Math.min(o.w - 1, Math.ceil(Math.max(a[0], Math.max(b[0], c[0]))));
        int y0 = (int) Math.max(0, Math.floor(Math.min(a[1], Math.min(b[1], c[1])))), y1 = (int) Math.min(o.h - 1, Math.ceil(Math.max(a[1], Math.max(b[1], c[1]))));
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
            float px = x + 0.5f, py = y + 0.5f;
            float v = ((px - a[0]) * (c[1] - a[1]) - (py - a[1]) * (c[0] - a[0])) / d, w = ((b[0] - a[0]) * (py - a[1]) - (b[1] - a[1]) * (px - a[0])) / d, u = 1 - v - w;
            if (u < -1e-4 || v < -1e-4 || w < -1e-4) continue;
            float z = u * a[2] + v * b[2] + w * c[2];
            int i = y * o.w + x;
            if (z >= o.depth[i]) continue;
            int argb = 0xFFFFFFFF;
            if (l.tex != null) {
                int tx = Math.min(l.tex.getWidth() - 1, Math.max(0, (int) ((u * a[6] + v * b[6] + w * c[6]) * l.tex.getWidth())));
                int ty = Math.min(l.tex.getHeight() - 1, Math.max(0, (int) ((u * a[7] + v * b[7] + w * c[7]) * l.tex.getHeight())));
                argb = l.tex.getRGB(tx, ty);
                if ((argb >>> 24) < 26) continue;
            }
            o.depth[i] = z; o.id[i] = l.id;
            if (lit) { // les deux lumières de Minecraft : 0,4 + 0,6 par direction
                float nx = u * a[3] + v * b[3] + w * c[3], ny = u * a[4] + v * b[4] + w * c[4], nz = u * a[5] + v * b[5] + w * c[5];
                float k = Math.min(1, 0.4f + 0.6f * (Math.max(0, 0.16f * nx - 0.80f * ny - 0.57f * nz) + Math.max(0, -0.16f * nx - 0.80f * ny + 0.57f * nz) * 0.6f + 0.35f));
                int r = (int) (((argb >> 16) & 255) * k), g = (int) (((argb >> 8) & 255) * k), bl = (int) ((argb & 255) * k);
                o.rgb[i] = 0xFF000000 | r << 16 | g << 8 | bl;
            }
        }
    }

    static BufferedImage armor(String name) throws Exception {
        try (var in = jar.getInputStream(jar.getEntry("assets/minecraft/textures/models/armor/" + name + ".png"))) { return ImageIO.read(in); }
    }

    static BufferedImage skin(BodyShape s, boolean slim) {
        BufferedImage img = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
        int w = slim ? 3 : 4;
        int[][] cubes = {{16, 16, 8}, {40, 16, w}, {0, 16, 4}, {16, 48, 4}, {32, 48, w}};
        for (int[] c : cubes) {
            int[] fx = {c[0], c[0] + 4, c[0] + 4 + c[2], c[0] + 8 + c[2]}, fw = {4, c[2], 4, c[2]};
            float[] sh = {0.88f, 1, 0.88f, 0.94f};
            for (int f = 0; f < 4; f++) fill(img, fx[f], c[1] + 4, fw[f], 12, sh[f]);
            fill(img, c[0] + 4, c[1], c[2], 4, 1.04f); fill(img, c[0] + 4 + c[2], c[1], c[2], 4, 0.8f);
        }
        BodyPaint.relief(s, slim, 4, (x, y, k) -> img.setRGB(x, y, mul(img.getRGB(x, y), k)));
        return img;
    }

    static int mul(int c, float k) {
        int r = Math.min(255, Math.round(((c >> 16) & 255) * k)), g = Math.min(255, Math.round(((c >> 8) & 255) * k)), b = Math.min(255, Math.round((c & 255) * k));
        return (c & 0xFF000000) | r << 16 | g << 8 | b;
    }

    static void fill(BufferedImage i, int x, int y, int w, int h, float k) {
        for (int b = y * 4; b < (y + h) * 4; b++) for (int a = x * 4; a < (x + w) * 4; a++) i.setRGB(a, b, mul(0xFFE0AC8A, k));
    }

    static List<Layer> look(boolean female, float v, int outfit) throws Exception {
        BodyShape s = new BodyShape(v, v, v, v, v, v, female ? 0.5f : 0, female, 0);
        List<Layer> l = new ArrayList<>();
        l.add(new Layer(skin(s, female), model(0, female, false, true, true, true), s, 1));
        l.add(new Layer(skin(new BodyShape(0, 0, 0, 0, 0, 0, 0, female, 0), female), List.of(cube(0, 16, 16, -4, -8, -4, 8, 8, 8, 0, false, 64, 64, 0, 0, 0)), s, 1)); // tête simple
        l.add(new Layer(ImageIO.read(new File(clothes, (female ? "culotte_noire" : "boxer_gris") + ".png")), model(0.12f, female, false, true, false, true), s, 2));
        if (female) l.add(new Layer(ImageIO.read(new File(clothes, "brassiere_sport_noire.png")), model(0.12f, true, false, true, false, false), s, 2));
        if (outfit == 1) {
            l.add(new Layer(ImageIO.read(new File(clothes, "tshirt_blanc" + (female ? "_slim" : "") + ".png")), model(0.36f, female, false, true, true, false), s.draped(0.5f), 3));
            l.add(new Layer(ImageIO.read(new File(clothes, "jean_bleu.png")), model(0.28f, female, false, false, false, true), s.draped(0.3f), 3));
        } else if (outfit == 2) {
            l.add(new Layer(armor("iron_layer_1"), model(1, false, true, true, true, false), s.draped(1), 4));
            l.add(new Layer(armor("iron_layer_2"), model(0.5f, false, true, true, false, true), s.draped(1), 4));
        }
        return l;
    }

    /** Pixels du dessous visibles sous une couche qui le couvre entièrement. */
    static int leak(List<Part> under, BodyShape us, List<Part> over, BodyShape os, Pose pose) {
        int n = 0;
        for (int a = 0; a < 12; a++) {
            View o = new View(260, 330);
            float yaw = (float) (a * Math.PI / 6 + 0.1);
            draw(o, new Layer(null, under, us, 1), pose, yaw, 8, 130, 70, false);
            draw(o, new Layer(null, over, os, 2), pose, yaw, 8, 130, 70, false);
            for (int i : o.id) if (i == 1) n++;
        }
        return n;
    }

    static Part box(float x, float y, float z, float w, float h, float d) { return cube(1, 0, 0, x, y, z, w, h, d, 0, false, 64, 64, 0, 0, 0).loosen(); }

    /** Haut des cuisses, sous une jupe courte. */
    static List<Part> thighs(float g) {
        return List.of(cube(4, 0, 16, -2 - g, 1, -2 - g, 4 + 2 * g, 3, 4 + 2 * g, 0, false, 64, 64, -1.9f, 12, 0), cube(5, 0, 16, -2 - g, 1, -2 - g, 4 + 2 * g, 3, 4 + 2 * g, 0, false, 64, 64, 1.9f, 12, 0));
    }

    record Check(String name, List<Part> under, float du, List<Part> over, float dov, boolean arms) {}

    static void checks(boolean female) {
        List<Check> l = new ArrayList<>();
        java.util.function.BiFunction<Float, Boolean, List<Part>> skinLike = (g, arms) -> model(g, female, false, true, arms, true);
        List<Part> belt = List.of(box(-4.35f, 10.7f, -2.35f, 8.7f, 1, 4.7f), box(-0.8f, 10.55f, -2.6f, 1.6f, 1.3f, 0.35f));
        List<Part> strap = List.of(belt.get(0));
        l.add(new Check("peau / sous-vetement", skinLike.apply(0f, true), 0, skinLike.apply(0.12f, true), 0, true));
        l.add(new Check("sous-vetement / t-shirt", skinLike.apply(0.12f, true), 0, skinLike.apply(0.36f, true), 0.5f, true));
        l.add(new Check("peau / pantalon", skinLike.apply(0f, false), 0, skinLike.apply(0.28f, false), 0.3f, false));
        l.add(new Check("t-shirt / pull", skinLike.apply(0.36f, true), 0.5f, skinLike.apply(0.43f, true), 0.7f, true));
        l.add(new Check("pull / doudoune", skinLike.apply(0.43f, true), 0.7f, skinLike.apply(0.49f, true), 0.9f, true));
        l.add(new Check("ceinture / t-shirt", strap, 0.3f, model(0.36f, female, false, true, false, false), 0.5f, false));
        l.add(new Check("ceinture / pull", strap, 0.3f, model(0.43f, female, false, true, false, false), 0.7f, false));
        l.add(new Check("ceinture / jambieres", strap, 0.3f, model(0.5f, false, true, true, false, true), 1, false));
        l.add(new Check("pantalon / jambieres", skinLike.apply(0.28f, false), 0.3f, model(0.5f, false, true, true, false, true), 1, false));
        l.add(new Check("t-shirt / jambieres", skinLike.apply(0.36f, false), 0.5f, model(0.5f, false, true, true, false, true), 1, false));
        l.add(new Check("doudoune / plastron", skinLike.apply(0.49f, true), 0.9f, model(1, false, true, true, true, true), 1, true));
        l.add(new Check("peau / plastron", skinLike.apply(0f, true), 0, model(1, false, true, true, true, true), 1, true));
        List<Part> skirt = List.of(box(-4.6f, 11, -2.6f, 9.2f, 6.3f, 5.2f)), dress = List.of(box(-4.7f, 11.3f, -2.7f, 9.4f, 5.6f, 5.4f)), coat = List.of(box(-4.5f, 11.6f, -2.5f, 9, 4.6f, 5));
        l.add(new Check("cuisses / jupe", thighs(0.12f), 0, skirt, 0.3f, false));
        l.add(new Check("cuisses / robe", thighs(0.12f), 0, dress, 0.5f, false));
        l.add(new Check("cuisses / manteau", thighs(0.28f), 0.3f, coat, 0.9f, false));
        List<BodyShape> shapes = new ArrayList<>();
        for (float bust : female ? new float[]{0.11f, 0.5f, 1} : new float[]{0}) for (float v : new float[]{0, 0.5f, 1}) shapes.add(new BodyShape(v, v, v, v, v, v, bust, female, 0));
        shapes.add(new BodyShape(1, 1, 1, 1, 1, 1, 1, female, 0).reduced(true, true));
        BodyShape plain = new BodyShape(0, 0, 0, 0, 0, 0, 0, female, 0);
        l.parallelStream().map(c -> {
            StringBuilder b = new StringBuilder(String.format("%-24s", c.name));
            for (Pose p : POSES) {
                int worst = 0;
                for (BodyShape s : shapes) worst = Math.max(worst, leak(c.under, s.draped(c.du), c.over, s.draped(c.dov), p));
                b.append(String.format(" %s %d/%d", p.name, worst, leak(c.under, plain, c.over, plain, p)));
            }
            return b.toString();
        }).toList().forEach(System.out::println);
    }

    /** Jupes et robes (volume posé sur le tronc, debout) : plus petit écart avec la cuisse, devant, derrière et dehors. */
    static void skirt() {
        float[] worst = {9, 9, 9}, d = new float[3];
        for (int f = 0; f < 2; f++) for (float v : new float[]{0, 0.25f, 0.5f, 0.75f, 1}) {
            BodyShape s = new BodyShape(v, v, v, v, v, v, 0.5f, f == 1, 0), o = s.draped(0.5f);
            for (float y = 0; y <= 10; y += 0.25f) for (float x = -1; x <= 1; x += 0.125f) {
                float xb = 1.9f + 2.12f * x;
                for (int side = -1; side <= 1; side += 2) {
                    s.displace(BodyShape.LEFT_LEG, x, y, side, d); float leg = 2.12f + side * d[2];
                    o.displace(BodyShape.BODY, Math.min(1, xb / 4), 12 + y, side, d);
                    worst[side < 0 ? 0 : 1] = Math.min(worst[side < 0 ? 0 : 1], 2.6f + side * d[2] - leg);
                }
            }
            for (float y = 0; y <= 10; y += 0.25f) {
                s.displace(BodyShape.LEFT_LEG, 1, y, 0, d); float leg = 4.02f + d[0];
                o.displace(BodyShape.BODY, 1, 12 + y, 0, d); worst[2] = Math.min(worst[2], 4.6f + d[0] - leg);
            }
        }
        System.out.printf("Jupe, plus petit ecart avec la cuisse : devant %.2f, derriere %.2f, dehors %.2f%n", worst[0], worst[1], worst[2]);
    }

    public static void main(String[] args) throws Exception {
        jar = new ZipFile(args[0]); clothes = new File(args[1]);
        File out = new File(args[2]);
        float[] values = {0, 0.5f, 1};
        String[] outfits = {"sous-vetements", "vetements", "armure"};
        for (int f = 0; f < 2; f++) {
            int cw = 190, ch = 330;
            BufferedImage img = new BufferedImage(cw * 9 + 20, (ch + 24) * 3, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(new Color(0x2A2F3A)); g.fillRect(0, 0, img.getWidth(), img.getHeight());
            g.setFont(new Font("SansSerif", Font.PLAIN, 14));
            for (int o = 0; o < 3; o++) for (int k = 0; k < 3; k++) {
                List<Layer> l = look(f == 1, values[k], o);
                for (int a = 0; a < 3; a++) {
                    View v = new View(cw * 2, ch * 2);
                    float yaw = new float[]{0.5f, 1.57f, 3.6f}[a];
                    for (Layer x : l) draw(v, x, POSES[0], yaw, 18, cw, 170, true);
                    BufferedImage t = new BufferedImage(v.w, v.h, BufferedImage.TYPE_INT_ARGB);
                    t.setRGB(0, 0, v.w, v.h, v.rgb, 0, v.w);
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g.drawImage(t, (k * 3 + a) * cw + k * 10, o * (ch + 24) + 24, cw, ch, null);
                }
                g.setColor(Color.WHITE);
                g.drawString((f == 1 ? "Femme" : "Homme") + " - muscles " + Math.round(values[k] * 100) + " % - " + outfits[o], k * (cw * 3 + 10) + 12, o * (ch + 24) + 18);
            }
            ImageIO.write(img, "png", new File(out, "corps_" + (f == 1 ? "femme" : "homme") + ".png"));
        }
        // jupe en mouvement
        BufferedImage si = new BufferedImage(5 * 200, 2 * 300, BufferedImage.TYPE_INT_RGB);
        int[] shown = {1, 2, 3, 4, 7};
        for (int c = 0; c < 5; c++) for (int a = 0; a < 2; a++) {
            BodyShape s = new BodyShape(0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, true, 0);
            View v = new View(200, 300);
            draw(v, new Layer(skin(s, true), model(0, true, false, true, false, true), s, 1), POSES[shown[c]], a == 0 ? 0.6f : 1.4f, 9, 100, 60, true);
            draw(v, new Layer(null, List.of(box(-4.6f, 11, -2.6f, 9.2f, 6.3f, 5.2f)), s.draped(0.3f), 2), POSES[shown[c]], a == 0 ? 0.6f : 1.4f, 9, 100, 60, true);
            si.setRGB(c * 200, a * 300, 200, 300, v.rgb, 0, 200);
        }
        ImageIO.write(si, "png", new File(out, "jupe.png"));
        skirt();
        for (int f = 0; f < 2; f++) for (int d = 0; d < 2; d++) {
            far = d == 1;
            System.out.println((f == 1 ? "Femme" : "Homme") + (far ? ", de loin" : ", de pres") + " - pixels du dessous visibles sur 12 angles : pire forme / corps d'origine");
            checks(f == 1);
        }
        far = false; swing = false;
        System.out.println("Pour comparer, jupes droites comme avant :"); checks(true);
    }
}

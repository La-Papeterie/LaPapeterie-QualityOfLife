package com.electricity.client.bord;

import com.electricity.ElectricityMod;
import com.electricity.bord.CommandeEntity;
import com.electricity.bord.Navire;
import com.mojang.blaze3d.platform.NativeImage;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;

/** Écran multifonction : radar qui balaie vraiment les environs, carte vue de dessus, et propulsion. Dessiné en Java2D dix fois par seconde, seulement s'il est regardé de près. */
final class Ecran {
    private static final int L = 640, H = 400, RAYON = 170, PAS = 110;
    private static final int FLOTTAISON = 3, PORTEE = 4;
    private static final int[] PORTEES = {32, 64, 128, 256};
    private static final Color FOND = new Color(7, 12, 18), TRAIT = new Color(70, 200, 150), DOUX = new Color(125, 148, 160), BLANC = new Color(238, 243, 247), VERT = new Color(70, 224, 122), AMBRE = new Color(255, 182, 46), ROUGE = new Color(255, 80, 64), BLEU = new Color(89, 180, 255), CARTE = new Color(16, 24, 33);
    private static final Map<BlockPos, Ecran> TOUS = new HashMap<>();
    private static Font police;
    /** Angle (demi-degrés) et distance de chaque point du disque radar. */
    private static short[] angles, distances;

    private final ResourceLocation nom;
    private final BufferedImage image = new BufferedImage(L, H, BufferedImage.TYPE_INT_ARGB);
    private DynamicTexture texture;
    private int page, portee = 1;
    private long dernier;
    private double balai;
    /** Échos par direction du monde (720 demi-degrés) et par distance : force de 0 à 255. */
    private final byte[][] echos = new byte[720][PAS];
    private final BufferedImage disque = new BufferedImage(2 * RAYON, 2 * RAYON, BufferedImage.TYPE_INT_ARGB);
    private BufferedImage carte = new BufferedImage(CARTE_N, CARTE_N, BufferedImage.TYPE_INT_RGB), suite = new BufferedImage(CARTE_N, CARTE_N, BufferedImage.TYPE_INT_RGB);
    private static final int CARTE_N = 200;
    private Vec3 carteC, suiteC;
    private int ligne, carteP = 1;

    private Ecran(BlockPos p) { nom = ElectricityMod.id("bord/" + Long.toHexString(p.asLong())); }

    static Ecran de(BlockPos p) {
        Ecran e = TOUS.get(p);
        if (e == null) TOUS.put(p.immutable(), e = new Ecran(p));
        return e;
    }

    static void vide() {
        TOUS.values().forEach(Ecran::libere);
        TOUS.clear();
    }

    private void libere() {
        if (texture != null) Minecraft.getInstance().getTextureManager().release(nom);
        texture = null;
    }

    void touche(int i) {
        if (i < PORTEE) page = i;
        else {
            portee = (portee + 1) % PORTEES.length;
            for (byte[] b : echos) java.util.Arrays.fill(b, (byte) 0);
            ligne = 0;
        }
        dernier = 0;
    }

    /** Image à montrer, ou null de trop loin. */
    ResourceLocation image(CommandeEntity be, BordClient.Etat e) {
        Minecraft mc = Minecraft.getInstance();
        Level l = be.getLevel();
        Vec3 c = Navire.monde(l, be.getBlockPos(), Vec3.atCenterOf(be.getBlockPos()));
        if (mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(c) > 20 * 20) return texture == null ? null : nom;
        long t = System.nanoTime();
        if (texture != null && t - dernier < 100_000_000L) return nom;
        double dt = dernier == 0 ? 0.1 : Math.min(0.3, (t - dernier) / 1e9);
        dernier = t;
        if (texture == null) {
            texture = new DynamicTexture(L, H, false);
            texture.setFilter(true, false);
            mc.getTextureManager().register(nom, texture);
        }
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setComposite(AlphaComposite.Src);
        g.setColor(FOND);
        g.fillRect(0, 0, L, H);
        g.setComposite(AlphaComposite.SrcOver);
        if (e == null || !e.a(64)) eteint(g, e);
        else {
            switch (page) {
                case 0 -> radar(g, l, c, e, dt);
                case 1 -> carte(g, l, c, e);
                case 2 -> moteurs(g, e);
                default -> flottaison(g, e);
            }
            touches(g);
        }
        g.dispose();
        int[] px = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        NativeImage n = texture.getPixels();
        for (int y = 0, i = 0; y < H; y++) for (int x = 0; x < L; x++, i++) {
            int a = px[i];
            n.setPixelRGBA(x, y, 0xFF000000 | (a & 0xFF) << 16 | a & 0xFF00 | a >> 16 & 0xFF);
        }
        texture.upload();
        return nom;
    }

    // ---------------------------------------------------------------- dessin

    private static Font police(float t, boolean gras) {
        if (police == null) {
            try (var in = Ecran.class.getResourceAsStream("/assets/electricity/font/outfit.ttf")) {
                police = Font.createFont(Font.TRUETYPE_FONT, in);
            } catch (Exception x) {
                police = new Font(Font.SANS_SERIF, Font.PLAIN, 1);
            }
        }
        return police.deriveFont(gras ? Font.BOLD : Font.PLAIN, t);
    }

    /** cale : 0 à gauche, 1 au centre, 2 à droite. */
    private static void texte(Graphics2D g, String s, double x, double y, float t, boolean gras, Color c, int cale) {
        g.setFont(police(t, gras));
        g.setColor(c);
        g.drawString(s, (float) (x - g.getFontMetrics().stringWidth(s) * cale / 2.0), (float) y);
    }

    private static void eteint(Graphics2D g, BordClient.Etat e) {
        texte(g, "LA PAPETERIE MARINE", L / 2, H / 2 - 8, 34, true, new Color(60, 74, 86), 1);
        texte(g, e == null || e.whMax <= 0 ? "Aucune batterie à bord" : "Batteries vides", L / 2, H / 2 + 28, 22, false, new Color(110, 70, 62), 1);
    }

    private void touches(Graphics2D g) {
        String[] s = com.electricity.bord.Element.TOUCHES;
        for (int i = 0; i < s.length; i++) {
            double x = L / 2.0 + (i - 2) * com.electricity.bord.Element.TOUCHE_PAS / com.electricity.bord.Element.DALLE_X * L / 2;
            boolean on = i == page;
            if (on) {
                g.setColor(new Color(36, 62, 84));
                g.fill(new RoundRectangle2D.Double(x - 60, H - 31, 120, 27, 12, 12));
            }
            texte(g, i == PORTEE ? PORTEES[portee] + " m" : s[i], x, H - 11, 19, on, on ? BLANC : DOUX, 1);
        }
    }

    private static void ligne(Graphics2D g, double x, double y, String nom, String valeur, Color c) {
        texte(g, nom, x, y, 17, false, DOUX, 0);
        texte(g, valeur, x, y + 27, 27, true, c, 0);
    }

    private static String cap(float c) {
        return String.format("%03d° %s", Math.round(c) % 360, new String[]{"N", "NE", "E", "SE", "S", "SO", "O", "NO"}[Math.round(c / 45) % 8]);
    }

    private static void coque(Graphics2D g, double x, double y, double t, double deg, Color c) {
        Path2D p = new Path2D.Double();
        p.moveTo(0, -t);
        p.quadTo(t * 0.55, -t * 0.2, t * 0.42, t * 0.8);
        p.lineTo(-t * 0.42, t * 0.8);
        p.quadTo(-t * 0.55, -t * 0.2, 0, -t);
        var m = g.getTransform();
        g.translate(x, y);
        g.rotate(Math.toRadians(deg));
        g.setColor(c);
        g.fill(p);
        g.setTransform(m);
    }

    private static boolean eau(Level l, BlockPos.MutableBlockPos p) { return !l.getFluidState(p).isEmpty(); }

    private void radar(Graphics2D g, Level l, Vec3 c, BordClient.Etat e, double dt) {
        int r = PORTEES[portee];
        // Une vraie antenne tourne à 24 tours par minute.
        double a0 = balai, a1 = balai + dt * 288;
        balai = a1 % 720;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = (int) Math.ceil(a0); i < a1; i++) {
            int k = i % 720;
            double a = Math.toRadians(k / 2.0), sx = Math.sin(a), sz = -Math.cos(a);
            boolean abri = false;
            for (int j = 0; j < PAS; j++) {
                double d = (j + 0.5) * r / PAS;
                int x = (int) Math.floor(c.x + sx * d), z = (int) Math.floor(c.z + sz * d);
                int f = 0;
                if (l.hasChunk(x >> 4, z >> 4)) {
                    int y = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                    // Derrière un relief, l'écho est masqué, comme pour un vrai radar.
                    if (y >= c.y - 2.5 && !eau(l, p.set(x, y, z))) {
                        f = abri ? 70 : (int) Math.min(255, 130 + (y - c.y) * 14);
                        if (y > c.y + 4) abri = true;
                    }
                }
                echos[k][j] = (byte) f;
            }
        }
        List<double[]> cibles = Navire.autour(l, c, r, e.navire);
        for (Entity n : l.getEntities((Entity) null, new net.minecraft.world.phys.AABB(c, c).inflate(r, 24, r), x -> x instanceof Boat || x instanceof LivingEntity && x.isInWater() || x instanceof net.minecraft.world.entity.player.Player))
            if (n.distanceToSqr(c) > 64) cibles.add(new double[]{n.getX(), n.getY(), n.getZ(), 0.8});

        double ox = 212, oy = 184;
        if (angles == null) {
            angles = new short[4 * RAYON * RAYON];
            distances = new short[4 * RAYON * RAYON];
            for (int y = 0, i = 0; y < 2 * RAYON; y++) for (int x = 0; x < 2 * RAYON; x++, i++) {
                double dx = x + 0.5 - RAYON, dy = y + 0.5 - RAYON, d = Math.hypot(dx, dy);
                angles[i] = (short) ((Math.round(Math.toDegrees(Math.atan2(dx, -dy)) * 2) + 720) % 720);
                distances[i] = (short) (d >= RAYON ? -1 : d * PAS / RAYON);
            }
        }
        int[] px = ((DataBufferInt) disque.getRaster().getDataBuffer()).getData();
        int tour = Math.round(e.cap * 2), b = (int) balai;
        for (int i = 0; i < px.length; i++) {
            if (distances[i] < 0) {
                px[i] = 0;
                continue;
            }
            int k = (angles[i] + tour) % 720, f = echos[k][distances[i]] & 255, age = (b - k + 720) % 720;
            // Rémanence : l'écho pâlit jusqu'au passage suivant, une traîne suit le balai.
            double vif = 1 - 0.55 * age / 720.0, traine = age < 90 ? (90 - age) / 90.0 * 0.20 : 0;
            int rr = (int) (4 + 20 * traine), gg = (int) (22 + 190 * traine), bb = (int) (26 + 120 * traine);
            if (f > 0) {
                double h = f / 255.0 * vif;
                rr = (int) (255 * Math.min(1, 0.25 + h));
                gg = (int) (215 * h * (1.15 - 0.5 * h));
                bb = 20;
            }
            px[i] = 0xFF000000 | Math.min(255, rr) << 16 | Math.min(255, gg) << 8 | Math.min(255, bb);
        }
        g.drawImage(disque, (int) ox - RAYON, (int) oy - RAYON, null);
        g.setStroke(new BasicStroke(1.4F));
        for (int i = 1; i <= 4; i++) {
            g.setColor(new Color(70, 200, 150, i == 4 ? 230 : 85));
            double d = RAYON * i / 4.0;
            g.draw(new Ellipse2D.Double(ox - d, oy - d, 2 * d, 2 * d));
            if (i < 4) texte(g, r * i / 4 + "", ox + 4, oy - d + 14, 13, false, new Color(120, 190, 170), 0);
        }
        for (int i = 0; i < 36; i++) {
            double a = Math.toRadians(i * 10 - e.cap), d = i % 9 == 0 ? 12 : i % 3 == 0 ? 8 : 4;
            g.setColor(TRAIT);
            g.draw(new java.awt.geom.Line2D.Double(ox + Math.sin(a) * (RAYON - d), oy - Math.cos(a) * (RAYON - d), ox + Math.sin(a) * RAYON, oy - Math.cos(a) * RAYON));
            if (i % 9 == 0) texte(g, new String[]{"N", "E", "S", "O"}[i / 9], ox + Math.sin(a) * (RAYON - 24), oy - Math.cos(a) * (RAYON - 24) + 6, 17, true, BLANC, 1);
        }
        double w = Math.toRadians(balai / 2 - e.cap);
        g.setStroke(new BasicStroke(2.6F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(150, 255, 205));
        g.draw(new java.awt.geom.Line2D.Double(ox, oy, ox + Math.sin(w) * RAYON, oy - Math.cos(w) * RAYON));
        g.setStroke(new BasicStroke(1.6F));
        g.setColor(new Color(255, 255, 255, 140));
        g.draw(new java.awt.geom.Line2D.Double(ox, oy, ox, oy - RAYON));
        double proche = Double.MAX_VALUE;
        for (double[] t : cibles) {
            double dx = t[0] - c.x, dz = t[2] - c.z, d = Math.hypot(dx, dz), a = Math.atan2(dx, -dz) - Math.toRadians(e.cap);
            if (d > r) continue;
            proche = Math.min(proche, d);
            double x = ox + Math.sin(a) * d / r * RAYON, y = oy - Math.cos(a) * d / r * RAYON, q = Math.max(5, t[3] / r * RAYON);
            g.setColor(new Color(255, 214, 64));
            g.fill(new Ellipse2D.Double(x - q, y - q, 2 * q, 2 * q));
            g.setColor(BLANC);
            g.draw(new java.awt.geom.Rectangle2D.Double(x - q - 4, y - q - 4, 2 * q + 8, 2 * q + 8));
        }
        coque(g, ox, oy, 11, 0, BLANC);
        double x = 420;
        ligne(g, x, 34, "CAP", cap(e.cap), BLANC);
        ligne(g, x, 100, "VITESSE", String.format("%.0f km/h", Math.abs(e.kmhVu)), BLANC);
        ligne(g, x, 166, "CIBLES", cibles.isEmpty() ? "aucune" : String.valueOf(cibles.size()), BLANC);
        ligne(g, x, 232, "LA PLUS PROCHE", proche == Double.MAX_VALUE ? "—" : Math.round(proche) + " m", proche < 25 ? ROUGE : proche < 60 ? AMBRE : BLANC);
        ligne(g, x, 298, e.a(16) ? "CAP TENU" : "BARRE", e.a(16) ? cap(e.cible) : Math.abs(e.barreVue) < 0.03 ? "au centre" : Math.round(Math.abs(e.barreVue) * 35) + "° " + (e.barreVue < 0 ? "bâbord" : "tribord"), e.a(16) ? AMBRE : BLANC);
    }

    private void carte(Graphics2D g, Level l, Vec3 c, BordClient.Etat e) {
        // La carte se relève par bandes : un tour complet en une seconde.
        if (ligne == 0) {
            suiteC = c;
            carteP = ligne == 0 && carteC == null ? portee : carteP;
        }
        double k = 2.0 * PORTEES[portee] / CARTE_N;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int lot = carteC == null ? CARTE_N : 20;
        for (int n = 0; n < lot && ligne < CARTE_N; n++, ligne++) for (int i = 0; i < CARTE_N; i++) {
            int x = (int) Math.floor(suiteC.x + (i + 0.5 - CARTE_N / 2.0) * k), z = (int) Math.floor(suiteC.z + (ligne + 0.5 - CARTE_N / 2.0) * k), coul = 0x0B1118;
            if (l.hasChunk(x >> 4, z >> 4)) {
                int y = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                p.set(x, y, z);
                if (eau(l, p)) {
                    int fond = l.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1, prof = y - fond;
                    // Hauts-fonds clairs, comme sur une carte marine.
                    coul = prof <= 2 ? 0x8CC9DC : prof <= 5 ? 0x5EA6C8 : prof <= 10 ? 0x3A7FAE : 0x255C8C;
                } else {
                    MapColor m = l.getBlockState(p).getMapColor(l, p);
                    int v = m == MapColor.NONE ? 0x9A9384 : m.col, avant = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z - Math.max(1, (int) k)) - 1;
                    double f = y > avant ? 1.12 : y < avant ? 0.84 : 1;
                    coul = (int) Math.min(255, (v >> 16 & 255) * f) << 16 | (int) Math.min(255, (v >> 8 & 255) * f) << 8 | (int) Math.min(255, (v & 255) * f);
                }
            }
            suite.setRGB(i, ligne, coul);
        }
        if (ligne >= CARTE_N) {
            BufferedImage t = carte;
            carte = suite;
            suite = t;
            carteC = suiteC;
            carteP = portee;
            ligne = 0;
        }
        double w = 404, h = 364, ech = w / (2.0 * PORTEES[portee]), cote = 2.0 * PORTEES[carteP] * ech;
        g.setClip(0, 0, (int) w, (int) h);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        if (carteC != null) {
            var m = g.getTransform();
            g.translate(w / 2 + (carteC.x - c.x) * ech - cote / 2, h / 2 + (carteC.z - c.z) * ech - cote / 2);
            g.scale(cote / CARTE_N, cote / CARTE_N);
            g.drawImage(carte, 0, 0, null);
            g.setTransform(m);
        }
        g.setStroke(new BasicStroke(2.4F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1, new float[]{9, 8}, 0));
        g.setColor(ROUGE);
        double a = Math.toRadians(e.a(16) ? e.cible : e.cap);
        g.draw(new java.awt.geom.Line2D.Double(w / 2, h / 2, w / 2 + Math.sin(a) * 400, h / 2 - Math.cos(a) * 400));
        for (double[] t : Navire.autour(l, c, PORTEES[portee] * 1.4, e.navire)) coque(g, w / 2 + (t[0] - c.x) * ech, h / 2 + (t[2] - c.z) * ech, 10, 0, AMBRE);
        g.setColor(new Color(10, 16, 22, 170));
        g.fill(new Ellipse2D.Double(w / 2 - 17, h / 2 - 17, 34, 34));
        coque(g, w / 2, h / 2, 14, e.cap, BLANC);
        texte(g, "N", 24, 34, 24, true, ROUGE, 1);
        g.setStroke(new BasicStroke(3));
        g.setColor(BLANC);
        g.draw(new java.awt.geom.Line2D.Double(16, h - 16, 16 + w / 4, h - 16));
        texte(g, PORTEES[portee] / 2 + " m", 20, h - 24, 17, true, BLANC, 0);
        g.setClip(null);
        ligne(g, 424, 34, "CAP", cap(e.cap), BLANC);
        ligne(g, 424, 100, "VITESSE", String.format("%.0f km/h", Math.abs(e.kmhVu)), BLANC);
        ligne(g, 424, 166, "POSITION", Math.round(c.x) + " ; " + Math.round(c.z), BLANC);
        BlockPos.MutableBlockPos f = new BlockPos.MutableBlockPos();
        int x = (int) Math.floor(c.x), z = (int) Math.floor(c.z), prof = l.hasChunk(x >> 4, z >> 4) ? l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - l.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) : 0;
        ligne(g, 424, 232, "SONDE", prof <= 0 ? "—" : prof + " m", prof > 0 && prof < 3 ? ROUGE : prof > 0 && prof < 5 ? AMBRE : BLANC);
        ligne(g, 424, 298, "AUTONOMIE", autonomie(e), BLANC);
    }

    /** Temps restant à la puissance actuelle. */
    private static String autonomie(BordClient.Etat e) {
        if (e.kwVu < 0.15) return "à l'arrêt";
        double s = e.wh / (e.kwVu * 1000) * 3600;
        return s >= 5940 ? "plus de " + (int) Math.min(99, s / 3600) + " h" : (int) (s / 60) + " min " + String.format("%02d", (int) (s % 60)) + " s";
    }

    private static void moteurs(Graphics2D g, BordClient.Etat e) {
        // Compteur de vitesse
        double vmax = 60;
        for (BordClient.Etage m : e.moteurs) if (!m.arbre()) vmax = Math.max(vmax, Math.ceil(m.vmax() / 20.0) * 20);
        cadran(g, 122, 132, 100, Math.abs(e.kmhVu) / vmax, BLEU, (int) vmax, String.valueOf(Math.round(Math.abs(e.kmhVu))), "km/h");
        double kw = Math.max(10, e.kwMax);
        cadran(g, 342, 132, 100, e.kwVu / kw, e.part < 0.99 ? ROUGE : e.kwVu / kw > 0.8 ? AMBRE : VERT, (int) Math.round(kw), String.format(e.kwVu < 10 ? "%.1f" : "%.0f", e.kwVu), "kW");
        // Batteries
        double k = e.whMax <= 0 ? 0 : e.wh / e.whMax;
        g.setColor(new Color(150, 165, 176));
        g.fill(new RoundRectangle2D.Double(532, 22, 38, 12, 6, 6));
        g.setStroke(new BasicStroke(4));
        g.draw(new RoundRectangle2D.Double(500, 32, 102, 170, 18, 18));
        g.setColor(k < 0.12 ? ROUGE : k < 0.3 ? AMBRE : VERT);
        double h = 154 * k;
        if (h > 2) g.fill(new RoundRectangle2D.Double(508, 40 + 154 - h, 86, h, 10, 10));
        texte(g, Math.round(100 * k) + " %", 551, 128, 31, true, BLANC, 1);
        texte(g, String.format("%.1f / %.0f kWh", e.wh / 1000, e.whMax / 1000), 551, 226, 17, false, DOUX, 1);
        texte(g, autonomie(e), 551, 248, 17, true, BLANC, 1);
        // Un moteur par ligne
        List<BordClient.Etage> l = e.moteurs;
        if (l.isEmpty()) texte(g, "Aucun moteur à bord", 232, 306, 22, false, DOUX, 1);
        for (int i = 0; i < Math.min(3, l.size()); i++) {
            BordClient.Etage m = l.get(i);
            double y = 262 + i * 34;
            g.setColor(CARTE);
            g.fill(new RoundRectangle2D.Double(14, y - 1, 452, 30, 10, 10));
            texte(g, (m.arbre() ? "Arbre " : "Hors-bord ") + (i + 1), 24, y + 20, 17, true, BLANC, 0);
            texte(g, m.ch() + " ch · " + m.vmax() + (m.arbre() ? " tr/min" : " km/h"), 140, y + 20, 16, false, DOUX, 0);
            g.setColor(new Color(40, 54, 68));
            g.fill(new RoundRectangle2D.Double(318, y + 9, 96, 10, 10, 10));
            double r = Math.abs(m.regime());
            g.setColor(m.regime() < 0 ? AMBRE : BLEU);
            if (r > 0.03) g.fill(new RoundRectangle2D.Double(318, y + 9, 96 * r, 10, 10, 10));
            texte(g, Math.round(r * 100) + " %", 460, y + 20, 15, false, m.arbre() || m.eau() ? BLANC : ROUGE, 2);
        }
        String alerte = e.part < 0.99 ? "Puissance limitée : ajoute des batteries" : e.a(8) ? "Ancre mouillée" : !e.contact() ? "Moteurs coupés" : l.stream().anyMatch(m -> !m.arbre() && !m.eau()) ? "Hélice hors de l'eau" : l.size() > 3 ? "+ " + (l.size() - 3) + " moteurs" : "";
        texte(g, alerte, 551, 300, 15, true, e.part < 0.99 ? ROUGE : AMBRE, 1);
    }

    // ---------------------------------------------------------------- flottaison

    /** Bouton dessiné sur la dalle : x, y, largeur, hauteur en points, texte, aide. */
    private record Zone(int x, int y, int l, int h, String nom, String aide) {}

    private static final Zone[] ZONES = {
            new Zone(276, 66, 46, 34, "−", "Baisser le seuil haut"), new Zone(330, 66, 46, 34, "+", "Monter le seuil haut"),
            new Zone(276, 162, 46, 34, "−", "Baisser le seuil bas"), new Zone(330, 162, 46, 34, "+", "Monter le seuil bas"),
            new Zone(14, 316, 118, 36, "Arrêt", "Arrêter la pompe"), new Zone(140, 316, 118, 36, "Remplir", "Prendre de l'eau de mer"),
            new Zone(266, 316, 118, 36, "Vider", "Rejeter l'eau de mer"), new Zone(392, 316, 118, 36, "Auto", "Tenir le bateau entre les seuils")};

    private int zone(double[] p, BordClient.Etat e) {
        if (page != FLOTTAISON || p == null || e == null || !e.a(64) || !e.flot.contains("hauteur")) return -1;
        double x = L / 2.0 * (1 + p[0] / com.electricity.bord.Element.DALLE_X), y = H / 2.0 * (1 - p[1] / com.electricity.bord.Element.DALLE_Y);
        for (int i = 0; i < ZONES.length; i++) if (x >= ZONES[i].x && y >= ZONES[i].y && x < ZONES[i].x + ZONES[i].l && y < ZONES[i].y + ZONES[i].h) return i;
        return -1;
    }

    /** Réglage demandé en touchant la dalle ici, ou null. */
    CompoundTag reglage(double[] p, BordClient.Etat e) {
        int i = zone(p, e);
        if (i < 0) return null;
        CompoundTag t = new CompoundTag();
        String k = i < 2 ? "max" : "min";
        if (i < 4) t.putFloat(k, e.flot.getFloat(k) + (i % 2 == 0 ? -0.1F : 0.1F));
        else t.putInt("mode", i - 4);
        dernier = 0;
        return t;
    }

    String aide(double[] p, BordClient.Etat e) {
        int i = zone(p, e);
        return i < 0 ? null : ZONES[i].aide;
    }

    private static void flottaison(Graphics2D g, BordClient.Etat e) {
        CompoundTag f = e.flot;
        if (!f.contains("hauteur")) {
            texte(g, FlottaisonScreen.message(f), L / 2, H / 2 - 20, 26, true, AMBRE, 1);
            return;
        }
        float haut = Math.max(0.5F, f.getFloat("hauteur")), w = f.getFloat("w"), min = f.getFloat("min"), max = f.getFloat("max"), bal = f.getFloat("ballast"), cap = f.getFloat("capacite");
        // Coupe de la coque, quille en bas
        double x0 = 30, x1 = 232, bas = 276, ech = 226 / haut;
        Path2D c = new Path2D.Double();
        c.moveTo(x0, bas - 226);
        c.lineTo(x0 + 8, bas - 60);
        c.quadTo(x0 + 14, bas, x0 + 62, bas);
        c.lineTo(x1 - 62, bas);
        c.quadTo(x1 - 14, bas, x1 - 8, bas - 60);
        c.lineTo(x1, bas - 226);
        c.closePath();
        double mer = bas - Math.max(0, Math.min(haut * 1.06, w)) * ech;
        if (w >= 0) {
            g.setColor(new Color(22, 62, 98));
            g.fill(new java.awt.geom.Rectangle2D.Double(8, mer, 246, 296 - mer));
        }
        g.setColor(CARTE);
        g.fill(c);
        if (cap > 0 && bal > 0) {
            g.setClip(c);
            g.setColor(new Color(60, 140, 205));
            double y = 90 * Math.min(1, bal / cap);
            g.fill(new java.awt.geom.Rectangle2D.Double(x0, bas - y, x1 - x0, y));
            g.setClip(null);
        }
        g.setStroke(new BasicStroke(4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(150, 165, 176));
        g.draw(c);
        for (int i = 0; i < 2; i++) {
            double y = bas - (i == 0 ? max : min) * ech;
            g.setColor(i == 0 ? ROUGE : AMBRE);
            g.setStroke(new BasicStroke(2.4F, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1, new float[]{8, 6}, 0));
            g.draw(new java.awt.geom.Line2D.Double(12, y, 250, y));
            texte(g, i == 0 ? "MAX" : "MIN", 131, y - 5, 13, true, i == 0 ? ROUGE : AMBRE, 1);
        }
        boolean lourd = w > max, leger = w >= 0 && w < min;
        if (w >= 0) {
            g.setStroke(new BasicStroke(3));
            g.setColor(lourd ? ROUGE : leger ? AMBRE : VERT);
            g.draw(new java.awt.geom.Line2D.Double(8, mer, 254, mer));
        }
        ligne(g, 276, 30, "SEUIL HAUT", String.format("%.1f", max), ROUGE);
        ligne(g, 276, 126, "SEUIL BAS", String.format("%.1f", min), AMBRE);
        ligne(g, 276, 222, f.getInt("flotteurs") > 0 ? "FLOTTEUR" : "AIR", f.getInt("flotteurs") > 0 ? FlottaisonScreen.tonnes(f.getFloat("porte")) : Math.round(f.getFloat("air")) + " m³", BLANC);
        ligne(g, 424, 30, "ENFONCEMENT", w < 0 ? "à sec" : String.format("%.1f blocs", w), lourd ? ROUGE : leger ? AMBRE : VERT);
        ligne(g, 424, 94, "POIDS", FlottaisonScreen.tonnes(f.getFloat("masse") + f.getFloat("fret")), BLANC);
        ligne(g, 424, 158, "BALLAST", FlottaisonScreen.tonnes(bal) + (cap > 0 ? "  " + Math.round(100 * bal / cap) + " %" : ""), BLEU);
        float reste = f.getFloat("reste");
        ligne(g, 424, 222, reste >= 0 ? "ENCORE À CHARGER" : "EN TROP", FlottaisonScreen.tonnes(Math.abs(reste)), reste >= 0 ? BLANC : ROUGE);
        int s = f.getInt("sens");
        texte(g, s > 0 ? "Remplissage du ballast" : s < 0 ? "Vidange du ballast" : FlottaisonScreen.message(f), 276, 300, 17, true, s != 0 ? BLEU : lourd ? ROUGE : AMBRE, 0);
        for (int i = 0; i < ZONES.length; i++) {
            Zone z = ZONES[i];
            boolean on = i >= 4 && f.getInt("mode") == i - 4;
            g.setColor(on ? new Color(38, 108, 196) : new Color(36, 50, 64));
            g.fill(new RoundRectangle2D.Double(z.x, z.y, z.l, z.h, 12, 12));
            texte(g, z.nom, z.x + z.l / 2.0, z.y + z.h / 2.0 + (i < 4 ? 9 : 7), i < 4 ? 28 : 20, true, i >= 4 && f.getInt("pompes") == 0 ? DOUX : BLANC, 1);
        }
    }

    private static void cadran(Graphics2D g, double x, double y, double r, double v, Color c, int max, String valeur, String unite) {
        g.setStroke(new BasicStroke(13, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(28, 40, 52));
        g.draw(new Arc2D.Double(x - r, y - r, 2 * r, 2 * r, 225, -270, Arc2D.OPEN));
        g.setColor(c);
        g.draw(new Arc2D.Double(x - r, y - r, 2 * r, 2 * r, 225, -270 * Math.max(0, Math.min(1, v)), Arc2D.OPEN));
        g.setStroke(new BasicStroke(2));
        for (int i = 0; i <= 20; i++) {
            double a = Math.toRadians(-135 + 13.5 * i), d = i % 5 == 0 ? 14 : 7;
            g.setColor(i % 5 == 0 ? BLANC : DOUX);
            g.draw(new java.awt.geom.Line2D.Double(x + Math.sin(a) * (r - 12), y - Math.cos(a) * (r - 12), x + Math.sin(a) * (r - 12 - d), y - Math.cos(a) * (r - 12 - d)));
            if (i % 5 == 0) texte(g, String.valueOf(max * i / 20), x + Math.sin(a) * (r - 40), y - Math.cos(a) * (r - 40) + 5, 14, false, DOUX, 1);
        }
        texte(g, valeur, x, y + 14, 44, true, BLANC, 1);
        texte(g, unite, x, y + 40, 17, false, DOUX, 1);
    }
}

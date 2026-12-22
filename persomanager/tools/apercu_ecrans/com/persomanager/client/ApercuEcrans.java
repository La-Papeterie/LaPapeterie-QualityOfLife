package com.persomanager.client;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.persomanager.CharacterData;
import com.persomanager.CharacterStore;
import com.persomanager.clothing.Clothes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Map;

/** Vrais écrans de PersoManager, dessinés sans lancer Minecraft : mise en page, couleurs, textes et cadres viennent du code du mod. */
public final class ApercuEcrans {
    static BufferedImage img;
    static Graphics2D g2;
    static int gs;
    static File assets;
    static java.awt.Font outfit, noto;
    static final FontRenderContext FRC = new FontRenderContext(null, true, true);
    static final Deque<Rectangle> CLIP = new ArrayDeque<>();

    // ------------------------------------------------------------------ Dessin

    static final float[][] tri = new float[3][];
    static int n;

    /** Coin d'une forme de HudDraw. */
    public static void v(Matrix4f m, float x, float y, int c) {
        Vector3f p = m.transformPosition(new Vector3f(x, y, 0));
        tri[n++] = new float[]{p.x * gs, p.y * gs, c >>> 24, c >> 16 & 255, c >> 8 & 255, c & 255};
        if (n == 3) { n = 0; triangle(tri[0], tri[1], tri[2]); }
    }

    static Rectangle clip() { return CLIP.isEmpty() ? new Rectangle(0, 0, img.getWidth(), img.getHeight()) : CLIP.peek(); }

    static void triangle(float[] a, float[] b, float[] c) {
        double d = (b[0] - a[0]) * (double) (c[1] - a[1]) - (b[1] - a[1]) * (double) (c[0] - a[0]);
        if (Math.abs(d) < 1e-9) return;
        Rectangle k = clip();
        int x0 = Math.max(k.x, (int) Math.floor(Math.min(a[0], Math.min(b[0], c[0])))), x1 = Math.min(k.x + k.width - 1, (int) Math.ceil(Math.max(a[0], Math.max(b[0], c[0]))));
        int y0 = Math.max(k.y, (int) Math.floor(Math.min(a[1], Math.min(b[1], c[1])))), y1 = Math.min(k.y + k.height - 1, (int) Math.ceil(Math.max(a[1], Math.max(b[1], c[1]))));
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
            double px = x + 0.50013, py = y + 0.50029; // jamais pile sur un bord commun à deux triangles
            double q = ((px - a[0]) * (c[1] - a[1]) - (py - a[1]) * (c[0] - a[0])) / d, r = ((b[0] - a[0]) * (py - a[1]) - (b[1] - a[1]) * (px - a[0])) / d, p = 1 - q - r;
            if (p < 0 || q < 0 || r < 0) continue;
            float[] o = new float[4];
            for (int i = 0; i < 4; i++) o[i] = (float) (p * a[i + 2] + q * b[i + 2] + r * c[i + 2]);
            blend(x, y, o[0] / 255, o[1], o[2], o[3]);
        }
    }

    static void blend(int x, int y, float a, float r, float g, float b) {
        int o = img.getRGB(x, y);
        img.setRGB(x, y, 0xFF000000 | Math.round((o >> 16 & 255) * (1 - a) + r * a) << 16 | Math.round((o >> 8 & 255) * (1 - a) + g * a) << 8 | Math.round((o & 255) * (1 - a) + b * a));
    }

    static float advance(int cp) {
        if (cp == 0) return 0;
        java.awt.Font f = outfit.canDisplay(cp) ? outfit : noto;
        return (float) f.deriveFont(64f).getStringBounds(new String(Character.toChars(cp)), FRC).getWidth() / 64 * (f == outfit ? 10.7f : 10.5f);
    }

    static final java.util.Set<String> MISSING = new java.util.TreeSet<>();

    static final class Gui extends GuiGraphics {
        Gui(Minecraft mc) { super(mc, MultiBufferSource.immediate(new BufferBuilder(256))); }

        @Override public void fill(RenderType t, int x0, int y0, int x1, int y1, int z, int c) { fillGradient(x0, y0, x1, y1, c, c); }

        @Override public void fillGradient(int x0, int y0, int x1, int y1, int c0, int c1) {
            Matrix4f m = pose().last().pose();
            v(m, x0, y0, c0); v(m, x0, y1, c1); v(m, x1, y1, c1);
            v(m, x0, y0, c0); v(m, x1, y1, c1); v(m, x1, y0, c0);
        }

        @Override public int drawString(Font f, String s, int x, int y, int c, boolean shadow) {
            Matrix4f m = pose().last().pose();
            float px = 0, k = m.m00() * gs;
            Vector3f o = m.transformPosition(new Vector3f(x, y + 7.5f, 0));
            g2.setClip(clip());
            g2.setColor(new Color(c >>> 24 == 0 ? c | 0xFF000000 : c, true));
            for (int i = 0; i < s.length(); ) {
                int cp = s.codePointAt(i);
                java.awt.Font w = outfit.canDisplay(cp) ? outfit : noto;
                if (!outfit.canDisplay(cp)) MISSING.add(new String(Character.toChars(cp)));
                g2.setFont(w.deriveFont((w == outfit ? 10.7f : 10.5f) * k));
                g2.drawString(new String(Character.toChars(cp)), o.x * gs + px * k, o.y * gs);
                px += advance(cp);
                i += Character.charCount(cp);
            }
            return (int) (x + px);
        }

        @Override public int drawString(Font f, FormattedCharSequence s, int x, int y, int c, boolean shadow) {
            StringBuilder b = new StringBuilder();
            int[] k = {c};
            s.accept((i, st, cp) -> { b.appendCodePoint(cp); if (st.getColor() != null) k[0] = c & 0xFF000000 | st.getColor().getValue(); return true; });
            return drawString(f, b.toString(), x, y, k[0], shadow);
        }

        @Override public void enableScissor(int x0, int y0, int x1, int y1) { CLIP.push(clip().intersection(new Rectangle(x0 * gs, y0 * gs, (x1 - x0) * gs, (y1 - y0) * gs))); }
        @Override public void disableScissor() { CLIP.pop(); }
        @Override public void flush() {}

        @Override public void renderItem(ItemStack s, int x, int y) {
            if (s.isEmpty()) return;
            String id = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
            Integer tint = Clothes.TINT.get(id);
            String[] files = tint == null ? new String[]{id} : new String[]{Clothes.MODEL.get(id) + "_d", Clothes.MODEL.get(id) + "_t"};
            for (String f : files) try {
                BufferedImage i = ImageIO.read(new File(assets, "persomanager/textures/item/" + f + ".png"));
                for (int b = 0; b < 16 * gs; b++) for (int a = 0; a < 16 * gs; a++) {
                    int c = i.getRGB(a * i.getWidth() / (16 * gs), b * i.getHeight() / (16 * gs));
                    int k = f.endsWith("_t") && tint != null ? tint : 0xFFFFFF;
                    if (clip().contains(x * gs + a, y * gs + b)) blend(x * gs + a, y * gs + b, (c >>> 24) / 255f, (c >> 16 & 255) * (k >> 16 & 255) / 255f, (c >> 8 & 255) * (k >> 8 & 255) / 255f, (c & 255) * (k & 255) / 255f);
                }
            } catch (Exception e) { System.out.println("icône absente : " + f); }
        }
    }

    // ------------------------------------------------------------------ Personnage

    interface Draw { void run() throws Exception; }

    static void scene(Draw d) {
        ApercuCheveux.canvas(img.getWidth() / ApercuCheveux.SS + 1, img.getHeight() / ApercuCheveux.SS + 1);
        Arrays.fill(ApercuCheveux.rgb, 0);
        ApercuCheveux.cell(0, 0, 100000, 100000);
        try { d.run(); } catch (Exception e) { throw new RuntimeException(e); }
        Rectangle k = clip();
        for (int y = k.y; y < k.y + k.height; y++) for (int x = k.x; x < k.x + k.width; x++) {
            int c = ApercuCheveux.rgb[y * ApercuCheveux.w + x];
            if (c != 0) img.setRGB(x, y, c);
        }
    }

    static final float U = 1f / ApercuCheveux.SS;

    static void head(float cx, float cy, float size, CharacterData d, float yaw, boolean close, float fy) { scene(() -> ApercuCheveux.head(d, yaw, close, fy, cx * gs * U, cy * gs * U, size * gs * U)); }

    public static void body(int x, int y, int scale, LivingEntity e) {
        CharacterData d = CharacterStore.preview;
        ApercuCheveux.Shot s = new ApercuCheveux.Shot(d.hairStyle);
        s.data = d; s.color = d.hairColor; s.female = d.female(); s.yaw = e.yBodyRot - 180 + 50;
        scene(() -> ApercuCheveux.draw(s, x * gs * U, y * gs * U, scale * 0.9375f * gs * U));
    }

    // ------------------------------------------------------------------ Jeu simulé

    static final sun.misc.Unsafe UNSAFE;
    static { try { Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe"); f.setAccessible(true); UNSAFE = (sun.misc.Unsafe) f.get(null); } catch (Exception e) { throw new RuntimeException(e); } }

    static void set(Class<?> c, Object o, String name, Object v) throws Exception {
        Field f = c.getDeclaredField(name);
        if (o == null) UNSAFE.putObject(UNSAFE.staticFieldBase(f), UNSAFE.staticFieldOffset(f), v); else UNSAFE.putObject(o, UNSAFE.objectFieldOffset(f), v);
    }

    static Minecraft mc;

    static Font font() throws Exception {
        Font f = new Font(id -> null, false) {
            @Override public int width(String s) { return net.minecraft.util.Mth.ceil(getSplitter().stringWidth(s)); }
        };
        set(Font.class, f, "splitter", new StringSplitter((cp, st) -> advance(cp)));
        return f;
    }

    /** Enregistrer puis relire redonne le même visage ; un perso d'avant (sans « style ») garde les valeurs neutres. */
    static void checkSave() throws Exception {
        java.util.Random r = new java.util.Random(5);
        int bad = 0;
        for (int i = 0; i < 2000; i++) {
            CharacterData d = new CharacterData();
            d.created = true; d.headMode = 1;
            for (String f : new String[]{"hairStyle", "brows", "mouth", "beard", "marks", "eyeShape", "eyeSize", "nose", "noseY", "eyeY", "eyeGap", "mouthY", "mouthSize", "makeup", "jewel", "age"}) CharacterData.class.getField(f).setInt(d, r.nextInt(16) - 1);
            for (String f : new String[]{"lipColor", "eyeColor2", "beardColor"}) CharacterData.class.getField(f).setInt(d, r.nextInt(3) == 0 ? -1 : r.nextInt(0x1000000));
            d.makeupColor = r.nextInt(0x1000000); d.jewelColor = r.nextInt(0x1000000);
            d.clamp();
            net.minecraft.nbt.CompoundTag t = d.save();
            CharacterData e = CharacterData.load(t);
            if (!e.looksKey().equals(d.looksKey()) || !d.copy().looksKey().equals(d.looksKey())) bad++;
            t.remove("style");
            CharacterData old = CharacterData.load(t);
            if (old.makeup != 0 || old.lipColor != -1 || old.eyeColor2 != -1 || old.beardColor != -1 || old.jewel != 0 || old.age != 0 || old.beard != d.beard) bad++;
        }
        System.out.printf("Enregistrer puis relire : %s%n", bad == 0 ? "2000 visages identiques" : bad + " ERREURS"); // println passe par le journal du jeu
    }

    static CharacterScreen visage(int sub) throws Exception {
        CharacterScreen s = new CharacterScreen(look(), false, true);
        field(s, "page", page(2));
        field(s, "sub", sub);
        return s;
    }

    static void shot(Screen s, int w, int h, int scale, int mx, int my, File out) throws Exception {
        gs = scale; CLIP.clear();
        Field sc = Window.class.getDeclaredField("guiScale");
        UNSAFE.putDouble(mc.getWindow(), UNSAFE.objectFieldOffset(sc), scale);
        img = new BufferedImage(w * scale, h * scale, BufferedImage.TYPE_INT_RGB);
        g2 = img.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g2.setPaint(new java.awt.GradientPaint(0, 0, new Color(0x7FA8D8), 0, h * scale, new Color(0x6E8F55)));
        g2.fillRect(0, 0, w * scale, h * scale); // le monde derrière l'écran
        s.width = w; s.height = h;
        set(Screen.class, s, "minecraft", mc);
        set(Screen.class, s, "font", mc.font);
        Method init = Screen.class.getDeclaredMethod("rebuildWidgets");
        init.setAccessible(true);
        init.invoke(s);
        s.render(new Gui(mc), mx, my, 0);
        ImageIO.write(img, "png", out);
    }

    static void field(Object o, String name, Object v) throws Exception { Field f = o.getClass().getDeclaredField(name); f.setAccessible(true); f.set(o, v); }

    static Object page(int i) throws Exception { return Class.forName("com.persomanager.client.CharacterScreen$Page").getEnumConstants()[i]; }

    static CharacterData look() {
        CharacterData d = new CharacterData();
        d.firstName = "Lina"; d.lastName = "Moreau"; d.birth = "14/05/1998"; d.place = "Valbourg"; d.sex = "F"; d.headMode = 1; d.base = 1;
        d.skinColor = 0xE8B894; d.hairStyle = 5; d.hairColor = 0x6A4A32; d.brows = 1; d.eyeColor = 0x3E7D3A; d.eyeY = 4; d.eyeGap = 3; d.mouthY = 3; d.mouth = 1;
        d.worn = new String[]{"", "tshirt_blanc", "jean_bleu", "baskets_adidos_blanches"};
        return d;
    }

    static CompoundTag state(boolean shop) {
        CompoundTag t = new CompoundTag(), worn = new CompoundTag();
        ListTag own = new ListTag();
        int k = 0;
        for (String id : Clothes.SLOT_OF.keySet()) if (k++ % 3 == 0) own.add(StringTag.valueOf(id));
        t.put("owned", own);
        worn.putString("TOP", "tshirt_blanc"); worn.putString("LEGS", "jean_bleu");
        t.put("worn", worn);
        t.putLong("balance", 125_000);
        if (shop) { t.putString("slot", "TOP"); t.putBoolean("admin", true); }
        else {
            CompoundTag o = new CompoundTag(), a = new CompoundTag();
            a.putString("name", "Travail"); o.put("0", a); t.put("outfits", o);
        }
        return t;
    }

    public static void main(String[] a) {
        java.io.PrintStream out = System.out;
        try { run(a, out); } catch (Throwable e) { // la sortie du jeu est redirigée : on écrit dans la vraie
            for (Throwable t = e; t != null; t = t.getCause()) { out.println(t); for (int i = 0; i < Math.min(12, t.getStackTrace().length); i++) out.println("   " + t.getStackTrace()[i]); }
        }
        System.exit(0);
    }

    static void run(String[] a, java.io.PrintStream print) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.SharedConstants.CHECK_DATA_FIXER_SCHEMA = false;
        net.minecraft.server.Bootstrap.bootStrap();
        ApercuCheveux.assets = assets = new File(a[0]);
        File dir = new File(a[1]);
        dir.mkdirs();
        File fonts = new File(assets, "../../../../../multimedia/src/main/resources/assets/multimedia/font");
        outfit = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, new File(fonts, "outfit.ttf"));
        noto = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, new File(fonts, "notosans.ttf"));

        // registre des objets rouvert le temps d'ajouter les vêtements
        Field frozen = MappedRegistry.class.getDeclaredField("frozen");
        UNSAFE.putBoolean(BuiltInRegistries.ITEM, UNSAFE.objectFieldOffset(frozen), false);
        set(MappedRegistry.class, BuiltInRegistries.ITEM, "unregisteredIntrusiveHolders", new IdentityHashMap<>());
        Clothes.ITEMS.register();

        // textes français du mod
        Map<String, String> fr = new java.util.HashMap<>();
        new com.google.gson.JsonParser().parse(Files.readString(new File(assets, "persomanager/lang/fr_fr.json").toPath())).getAsJsonObject().entrySet().forEach(e -> fr.put(e.getKey(), e.getValue().getAsString()));
        net.minecraft.locale.Language.inject(new net.minecraft.locale.Language() {
            @Override public String getOrDefault(String k, String d) { return fr.getOrDefault(k, d); }
            @Override public boolean has(String k) { return fr.containsKey(k); }
            @Override public boolean isDefaultRightToLeft() { return false; }
            @Override public FormattedCharSequence getVisualOrder(net.minecraft.network.chat.FormattedText t) { 
                java.util.List<FormattedCharSequence> l = new java.util.ArrayList<>();
                t.visit((st, x) -> { l.add(FormattedCharSequence.forward(x, st)); return java.util.Optional.empty(); }, net.minecraft.network.chat.Style.EMPTY);
                return FormattedCharSequence.composite(l);
            }
        });

        mc = (Minecraft) UNSAFE.allocateInstance(Minecraft.class);
        set(Minecraft.class, null, "instance", mc);
        set(Minecraft.class, mc, "window", UNSAFE.allocateInstance(Window.class));
        Font f = font();
        set(Minecraft.class, mc, "font", f);
        set(com.minephone.client.Hd.class, null, "font", f);
        set(com.minephone.client.Hd.class, null, "menu", f);
        LocalPlayer p = (LocalPlayer) UNSAFE.allocateInstance(LocalPlayer.class);
        mc.player = p;
        set(net.minecraft.world.entity.player.Player.class, p, "gameProfile", new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Joueur"));
        var level = (net.minecraft.client.multiplayer.ClientLevel) UNSAFE.allocateInstance(net.minecraft.client.multiplayer.ClientLevel.class);
        UNSAFE.putBoolean(level, UNSAFE.objectFieldOffset(net.minecraft.world.level.Level.class.getDeclaredField("isClientSide")), true);
        set(net.minecraft.world.entity.Entity.class, p, "level", level);

        String[] names = {"infos", "corps", "visage", "peau", "tenue"};
        for (int i = 0; i < 10; i++) { // 1080p plein écran, échelle automatique : le plus courant
            CharacterData c = look();
            if (i < 5) { c.firstName = c.lastName = c.birth = c.place = ""; }
            CharacterScreen s = new CharacterScreen(c, i < 5, i == 5);
            field(s, "page", page(i % 5));
            shot(s, 480, 270, 4, 0, 0, new File(dir, "hd_" + (i < 5 ? "creer_" : "modifier_") + names[i % 5] + ".png"));
        }
        for (int i = 0; i < 5; i++) {
            CharacterScreen s = new CharacterScreen(look(), i == 0 || i == 4, false);
            field(s, "page", page(i));
            shot(s, 640, 360, 2, i == 1 ? 300 : 40, i == 1 ? 90 : 100, new File(dir, "perso_" + names[i] + ".png"));
        }
        CharacterScreen s = new CharacterScreen(look(), false, true);
        shot(s, 640, 360, 2, 0, 0, new File(dir, "perso_modifier.png"));
        s = new CharacterScreen(look(), false, false);
        field(s, "page", page(2));
        shot(s, 427, 240, 3, 0, 0, new File(dir, "perso_petit.png"));
        s = new CharacterScreen(look(), true, false);
        field(s, "page", page(0)); field(s, "error", "Date de naissance : JJ/MM/AAAA");
        shot(s, 340, 220, 3, 0, 0, new File(dir, "perso_mini.png"));

        java.util.UUID id = java.util.UUID.randomUUID();
        p.setUUID(id);
        CharacterStore.putClient(id, look());
        s = new CharacterScreen(look(), true, false);
        field(s, "page", page(4));
        shot(s, 340, 220, 3, 0, 0, new File(dir, "perso_mini_tenue.png"));
        s = new CharacterScreen(look(), false, false);
        field(s, "page", page(2));
        shot(s, 960, 540, 2, 0, 0, new File(dir, "perso_grand.png"));
        DressingScreen d = new DressingScreen(state(false));
        checkSave();
        // sous-pages du visage
        String[] subs = {"cheveux", "yeux", "sourcils", "nez", "bouche", "barbe", "signes", "style"};
        for (int i = 1; i < 8; i++) {
            s = visage(i); shot(s, 480, 270, 3, 0, 0, new File(dir, "visage_" + subs[i] + ".png"));
        }
        s = visage(7); shot(s, 427, 240, 3, 0, 0, new File(dir, "visage_petit.png"));
        s = visage(4); shot(s, 340, 220, 3, 0, 0, new File(dir, "visage_mini.png"));
        shot(d, 640, 360, 2, 60, 80, new File(dir, "armoire.png"));
        field(d, "tab", 4);
        shot(d, 427, 240, 3, 0, 0, new File(dir, "armoire_tenues.png"));
        d = new DressingScreen(state(true));
        shot(d, 640, 360, 2, 0, 0, new File(dir, "boutique.png"));
        field(d, "editing", true);
        shot(d, 427, 240, 3, 0, 0, new File(dir, "boutique_admin.png"));
        shot(d, 480, 270, 4, 0, 0, new File(dir, "hd_boutique_admin.png"));
        d = new DressingScreen(state(false));
        shot(d, 480, 270, 4, 0, 0, new File(dir, "hd_armoire.png"));
        field(d, "tab", 4);
        shot(d, 480, 270, 4, 0, 0, new File(dir, "hd_armoire_tenues.png"));
        print.println("Signes absents d'Outfit : " + MISSING);
    }
}

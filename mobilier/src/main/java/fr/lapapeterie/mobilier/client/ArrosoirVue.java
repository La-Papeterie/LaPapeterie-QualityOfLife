package fr.lapapeterie.mobilier.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.lapapeterie.mobilier.Arrosoir;
import fr.lapapeterie.mobilier.Culture;
import fr.lapapeterie.mobilier.Def;
import fr.lapapeterie.mobilier.FleurBlock;
import fr.lapapeterie.mobilier.MeubleBlock;
import fr.lapapeterie.mobilier.Reseau;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * L'arrosoir quitte la main, se pose sous le robinet et se remplit à vue, ou se penche sur la plante : l'eau tombe en filets et la terre s'assombrit
 * depuis le point où elle tombe. Le serveur mène le geste ({@link Arrosoir}) ; ici, on ne fait que le montrer.
 */
public final class ArrosoirVue {
    private static final float VA = .36f, REVIENT = .3f, TICK = .05f;
    /** Repère du modèle, en blocs : centre de rotation, bouche où tombe le jet, pomme du bec. */
    private static final Vector3f PIVOT = new Vector3f(.5f, .25f, .5f), POMME = new Vector3f(1.0f / 16, 7.6f / 16, .5f);
    private static final int FILETS = 9, PAS = 8;

    private static final class Geste {
        int genre;
        BlockPos b;
        Vec3 v;
        float angle, jet, ouvert, trempe, niveau = -1;
        long debut, fin;
        /** Position et rotation affichées : le geste suivant part de là. */
        Vec3 pos, depart;
        final Quaternionf rot = new Quaternionf(), rotDepart = new Quaternionf();
        float taille = .5f, tailleDepart = .5f;
    }

    private static final Map<Integer, Geste> GESTES = new HashMap<>();
    private static long avant;

    private ArrosoirVue() {}

    static void init() {
        ClientPlayNetworking.registerGlobalReceiver(Reseau.ARROSOIR, (mc, h, b, r) -> {
            int id = b.readVarInt(), genre = b.readByte();
            BlockPos p = b.readBlockPos();
            Vec3 v = new Vec3(b.readDouble(), b.readDouble(), b.readDouble());
            float a = b.readFloat(), jet = b.readFloat();
            mc.execute(() -> recoit(id, genre, p, v, a, jet));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(GESTES::clear));
        WorldRenderEvents.AFTER_ENTITIES.register(ArrosoirVue::dessine);
    }

    private static void recoit(int id, int genre, BlockPos p, Vec3 v, float a, float jet) {
        Geste g = GESTES.get(id);
        if (genre == Arrosoir.RANGE) {
            if (g != null && g.fin == 0) g.fin = System.nanoTime();
            return;
        }
        if (g == null) GESTES.put(id, g = new Geste());
        g.genre = genre;
        g.b = p;
        g.v = v;
        g.angle = a;
        g.jet = jet;
        g.ouvert = g.trempe = 0;
        g.debut = System.nanoTime();
        g.fin = 0;
        g.depart = g.pos;
        g.rotDepart.set(g.rot);
        g.tailleDepart = g.taille;
    }

    /** Vrai tant que l'arrosoir de ce joueur est ailleurs que dans sa main. */
    public static boolean absent(Entity e, ItemStack s) {
        // le jeu garde en main l'ancienne pile quand son contenu change : on ne compare pas les piles entre elles
        return !GESTES.isEmpty() && s.getItem() instanceof Arrosoir && e instanceof Player p && p.getOffhandItem() != s && GESTES.containsKey(e.getId());
    }

    private static float doux(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static void dessine(WorldRenderContext c) {
        long t = System.nanoTime();
        float dt = Math.min(.1f, (t - avant) / 1e9f);
        avant = t;
        if (GESTES.isEmpty() || c.consumers() == null) return;
        GESTES.entrySet().removeIf(x -> {
            Geste g = x.getValue();
            if (g.fin != 0 && (t - g.fin) / 1e9f > REVIENT + .35f) return true; // la terre finit de foncer
            if (!(c.world().getEntity(x.getKey()) instanceof Player p)) return true;
            montre(c, g, p, t, dt);
            return false;
        });
    }

    private static void montre(WorldRenderContext c, Geste g, Player p, long t, float dt) {
        float pt = c.tickDelta(), age = (t - g.debut) / 1e9f, rend = g.fin == 0 ? 0 : doux((t - g.fin) / 1e9f / REVIENT);
        ItemStack s = p.getMainHandItem();
        boolean verse = g.genre == Arrosoir.VERSE_EAU;
        int ml = Arrosoir.eau(s);
        g.niveau = g.niveau < 0 ? ml : g.niveau + (ml - g.niveau) * Math.min(1, dt * 7);
        // main du joueur
        boolean moi = p == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        Vec3 vue = moi ? p.getViewVector(pt) : Vec3.directionFromRotation(0, Mth.lerp(pt, p.yBodyRotO, p.yBodyRot)), cote = new Vec3(-vue.z, 0, vue.x).normalize();
        Vec3 main = moi ? p.getEyePosition(pt).add(vue.scale(.6)).add(cote.scale(.42)).add(0, -.42, 0) : p.getPosition(pt).add(0, p.getBbHeight() * .48, 0).add(vue.scale(.35)).add(cote.scale(.36));
        Quaternionf tenu = new Quaternionf().rotateY((float) Math.atan2(vue.z, -vue.x));
        // but : sous le robinet, bouche dans l'axe du jet ; ou penché, pomme au-dessus de la plante
        float ux = Mth.cos(g.angle), uz = Mth.sin(g.angle), taille = verse ? .85f : .84f;
        Quaternionf rot = new Quaternionf().rotateY((float) Math.atan2(uz, -ux));
        Vec3 but;
        if (verse) {
            rot.rotateZ((float) Math.toRadians(36 + 1.6 * Math.sin(age * 5)));
            but = g.v.add(-ux * .62, .64 + .012 * Math.sin(age * 3.1), -uz * .62);
        } else but = g.v.add(-ux * .075, PIVOT.y * taille, -uz * .075);
        float va = doux(age / VA);
        Vec3 de = g.depart == null ? main : g.depart;
        Quaternionf rd = g.depart == null ? tenu : g.rotDepart;
        double arc = Math.sin(Math.PI * va) * .3; // il passe par-dessus le bord de l'évier
        g.pos = de.lerp(but, va).add(0, arc, 0);
        new Quaternionf(rd).slerp(rot, va, g.rot);
        g.taille = Mth.lerp(va, g.depart == null ? .5f : g.tailleDepart, taille);
        if (rend > 0) {
            g.pos = g.pos.lerp(main, rend).add(0, Math.sin(Math.PI * rend) * .32, 0);
            g.rot.slerp(tenu, rend);
            g.taille = Mth.lerp(rend, g.taille, .5f);
        }
        Vec3 cam = c.camera().getPosition();
        PoseStack pose = c.matrixStack();
        MultiBufferSource buf = c.consumers();
        int light = LevelRenderer.getLightColor(c.world(), BlockPos.containing(g.pos.x, g.pos.y + .2, g.pos.z));
        boolean coule = (verse || g.jet > 0) && g.fin == 0 && age > Arrosoir.AMENE * TICK;
        g.ouvert = Mth.clamp(g.ouvert + (coule ? dt * 4 : -dt * 5), 0, 1);
        if (rend < 1) {
            pose.pushPose();
            pose.translate(g.pos.x - cam.x, g.pos.y - cam.y, g.pos.z - cam.z);
            pose.mulPose(g.rot);
            pose.scale(g.taille, g.taille, g.taille);
            pose.translate(-PIVOT.x, -PIVOT.y, -PIVOT.z);
            var tag = BlockItem.getBlockEntityData(s);
            Def d = Def.de("arrosoir");
            MeubleRenderer.entier(d, false, 0, tag != null && tag.contains("Couleur") ? tag.getInt("Couleur") : d.teinte, pose, buf, light);
            eau(pose, buf, g.niveau / Arrosoir.PLEIN, light, age, !verse && g.fin == 0 && age > Arrosoir.AMENE * TICK);
            pose.popPose();
        }
        if (g.ouvert > .01f) {
            if (verse) filets(c, g, cam, age, light);
            else robinet(c, g, cam, age, light);
        }
        if (verse) {
            float duree = (Arrosoir.JET - 4) * TICK;
            if (coule) g.trempe = Math.min(1, g.trempe + dt / duree);
            float efface = g.fin == 0 ? 1 : 1 - doux(((t - g.fin) / 1e9f - .1f) / (REVIENT + .2f));
            if (g.trempe > 0 && efface > 0) tache(c, g, cam, efface);
        }
    }

    // ------------------------------------------------------------------ eau

    /** Une surface de la feuille d'images des blocs, sans dessin, à colorer. */
    private static VertexConsumer voile(MultiBufferSource b) {
        return b.getBuffer(RenderType.entityTranslucentCull(TextureAtlas.LOCATION_BLOCKS));
    }

    private static void point(VertexConsumer c, PoseStack.Pose m, float x, float y, float z, int rgb, float a, TextureAtlasSprite s, int light) {
        c.vertex(m.pose(), x, y, z).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) (a * 255)).uv(s.getU(8), s.getV(8)).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(m.normal(), 0, 1, 0).endVertex();
    }

    /** Eau dans l'arrosoir (repère du modèle, en blocs), avec des rides quand le jet y tombe. */
    static void eau(PoseStack pose, MultiBufferSource buf, float plein, int light, float age, boolean rides) {
        if (plein <= .005f) return;
        TextureAtlasSprite s = Modeles.image("peinture");
        VertexConsumer c = voile(buf);
        PoseStack.Pose m = pose.last();
        float y = (.7f + 5.2f * plein) / 16, r = (2.58f - .06f * plein) / 16;
        int n = 20, k = 5;
        for (int j = 0; j < k; j++) for (int i = 0; i < n; i++) {
            float[][] q = {{j, i}, {j, i + 1}, {j + 1, i + 1}, {j + 1, i}};
            for (float[] e : q) {
                float f = e[0] / k, a = e[1] * Mth.TWO_PI / n, onde = rides ? Mth.sin(f * 14 - age * 16) * (1 - f) : Mth.sin(a * 2 + age * 1.5f) * .15f;
                int clair = (int) (Mth.clamp(.5f + .5f * onde, 0, 1) * 46);
                point(c, m, .5f + r * f * Mth.cos(a), y + onde * .0035f, .5f + r * f * Mth.sin(a), 92 + clair << 16 | 158 + clair << 8 | Math.min(255, 200 + clair), .86f, s, light);
            }
        }
    }

    /** L'eau du robinet : une colonne lisse qui s'amincit en tombant, jusqu'à la surface de l'eau dans l'arrosoir. */
    private static void robinet(WorldRenderContext x, Geste g, Vec3 cam, float age, int light) {
        TextureAtlasSprite s = Modeles.image("peinture");
        VertexConsumer c = voile(x.consumers());
        PoseStack.Pose m = x.matrixStack().last();
        float t = age - Arrosoir.AMENE * TICK, bas = (.7f + 5.2f * g.niveau / Arrosoir.PLEIN) / 16 * .84f;
        float haut = g.fin == 0 ? g.jet : Mth.lerp(g.ouvert, bas, g.jet), fin = g.fin == 0 ? Math.max(bas, g.jet - 6 * t * t - t) : bas;
        float px = (float) (g.v.x - cam.x), py = (float) (g.v.y - cam.y), pz = (float) (g.v.z - cam.z);
        int n = 12, h = 10;
        for (int j = 0; j < h; j++) for (int i = 0; i < n; i++) {
            int[][] q = {{j, i}, {j, i + 1}, {j + 1, i + 1}, {j + 1, i}};
            for (int[] e : q) {
                float y = Mth.lerp(e[0] / (float) h, haut, fin), a = e[1] * Mth.TWO_PI / n, r = .0155f / (1 + 1.1f * (g.jet - y)) * (1 + .1f * Mth.sin(y * 60 + age * 38 + a * 2));
                int clair = (int) (28 * (1 + Mth.sin(a * 3 + y * 25 + age * 30)));
                point(c, m, px + r * Mth.cos(a), py + y, pz + r * Mth.sin(a), 150 + clair << 16 | 195 + clair / 2 << 8 | 225 + clair / 2, .6f, s, light);
            }
        }
    }

    /** Filets d'eau, de la pomme au pied de la plante, en rubans tournés vers la caméra. */
    private static void filets(WorldRenderContext x, Geste g, Vec3 cam, float age, int light) {
        TextureAtlasSprite s = Modeles.image("peinture");
        VertexConsumer c = voile(x.consumers());
        PoseStack.Pose m = x.matrixStack().last();
        Matrix4f f = new Matrix4f().translate((float) (g.pos.x - cam.x), (float) (g.pos.y - cam.y), (float) (g.pos.z - cam.z)).rotate(g.rot).scale(g.taille).translate(-PIVOT.x, -PIVOT.y, -PIVOT.z);
        Vector3f sort = f.transformDirection(new Vector3f(-.63f, .77f, 0)).normalize();
        float t0 = age - Arrosoir.AMENE * TICK, tete = g.fin == 0 ? Math.min(1, t0 / .22f) : 1, queue = g.fin == 0 ? 0 : 1 - g.ouvert;
        for (int i = 0; i < FILETS; i++) {
            float a = i * 2.4f, r = .11f * Mth.sqrt(i / (float) FILETS), sol = r * 1.25f;
            // trous de la pomme : dans son plan, perpendiculaire à sa sortie
            Vector3f p0 = f.transformPosition(new Vector3f(POMME).add(.77f * r * .42f * Mth.cos(a), .63f * r * .42f * Mth.cos(a), r * .42f * Mth.sin(a)));
            Vector3f p2 = new Vector3f((float) (g.v.x - cam.x) + sol * Mth.cos(a), (float) (g.v.y - cam.y), (float) (g.v.z - cam.z) + sol * Mth.sin(a));
            Vector3f p1 = new Vector3f(p0).add(sort.x * .17f, sort.y * .17f + .05f, sort.z * .17f), avant = null, cote = new Vector3f();
            float l0 = 0;
            Vector3f bord0 = null, bord1 = null;
            for (int k = 0; k <= PAS; k++) {
                float u = queue + (tete - queue) * k / PAS;
                if (tete <= queue) break;
                Vector3f p = new Vector3f(p0).mul((1 - u) * (1 - u)).add(new Vector3f(p1).mul(2 * u * (1 - u))).add(new Vector3f(p2).mul(u * u));
                Vector3f dir = new Vector3f(p1).sub(p0).mul(1 - u).add(new Vector3f(p2).sub(p1).mul(u));
                dir.cross(p, cote).normalize();
                // le filet se pince et se renfle : l'eau semble descendre
                float l = .0062f * (1 - .35f * u) * (.72f + .28f * Mth.sin(u * 26 - age * 34 + i * 1.7f));
                Vector3f b0 = new Vector3f(p).add(cote.x * l, cote.y * l, cote.z * l), b1 = new Vector3f(p).sub(cote.x * l, cote.y * l, cote.z * l);
                if (avant != null) for (int face = 0; face < 2; face++) {
                    Vector3f[] q = face == 0 ? new Vector3f[]{bord0, bord1, b1, b0} : new Vector3f[]{b0, b1, bord1, bord0};
                    for (Vector3f e : q) point(c, m, e.x, e.y, e.z, 0xBFE0F2, .62f, s, light);
                }
                avant = p;
                bord0 = b0;
                bord1 = b1;
            }
        }
    }

    // ------------------------------------------------------------------ terre mouillée

    /** Terre visible autour du point arrosé. {@code tour} : bord rond. Rayons depuis {@code cx, cz}. */
    private record Sol(double x0, double z0, double x1, double z1, double y, boolean rond, float rayon) {}

    private static Sol sol(Level l, Geste g) {
        BlockState s = l.getBlockState(g.b);
        if (s.getBlock() instanceof MeubleBlock b) {
            List<float[]> terre = Modeles.maille(b.def.modele + "_terre");
            if (terre.isEmpty()) return null;
            float[] q = {9, 9, -9, -9};
            for (float[] f : terre) for (int i = 0; i < 4; i++) {
                double[] d = Def.tourne(f[i * 8] - .5, f[i * 8 + 2] - .5, s.getValue(MeubleBlock.FACING));
                q[0] = Math.min(q[0], (float) d[0]);
                q[1] = Math.min(q[1], (float) d[1]);
                q[2] = Math.max(q[2], (float) d[0]);
                q[3] = Math.max(q[3], (float) d[1]);
            }
            double cx = g.b.getX() + .5, cz = g.b.getZ() + .5;
            boolean rond = terre.size() > 30; // un disque ; les bacs ont une simple boîte
            return new Sol(cx + q[0], cz + q[1], cx + q[2], cz + q[3], g.v.y + (rond ? .02 : .0085), rond, 1.1f);
        }
        if (s.getBlock() instanceof FleurBlock) return new Sol(g.v.x - .5, g.v.z - .5, g.v.x + .5, g.v.z + .5, g.v.y + .004, false, .46f);
        return Culture.labour(l, g.b) == null ? null : new Sol(g.v.x - 1.5, g.v.z - 1.5, g.v.x + 1.5, g.v.z + 1.5, g.v.y + .004, false, 1.7f);
    }

    /** Tache sombre qui s'étend depuis l'eau ; quand la vraie terre a changé de couleur, elle s'efface. */
    private static void tache(WorldRenderContext x, Geste g, Vec3 cam, float force) {
        Sol o = sol(x.world(), g);
        if (o == null) return;
        TextureAtlasSprite s = Modeles.image("peinture");
        VertexConsumer c = voile(x.consumers());
        PoseStack.Pose m = x.matrixStack().last();
        boolean champ = o.x1 - o.x0 > 2;
        int n = champ ? 24 : 16;
        float ray = o.rayon * (.12f + .95f * doux(g.trempe));
        double cx = (o.x0 + o.x1) / 2, cz = (o.z0 + o.z1) / 2, bord = Math.min(o.x1 - o.x0, o.z1 - o.z0) / 2;
        float[] h = new float[(n + 1) * (n + 1)];
        for (int i = 0; i <= n; i++) for (int k = 0; k <= n; k++) {
            double px = o.x0 + (o.x1 - o.x0) * i / n, pz = o.z0 + (o.z1 - o.z0) * k / n, d = Math.hypot(px - g.v.x, pz - g.v.z);
            d += .035 * Math.sin(px * 31 + pz * 17) + .03 * Math.sin(pz * 43 - px * 11); // contour irrégulier
            float a = doux((float) ((ray - d) / (.16 + .1 * o.rayon)));
            if (o.rond) a *= doux((float) ((bord - Math.hypot(px - cx, pz - cz)) / .02));
            h[i * (n + 1) + k] = a * .6f * force;
        }
        for (int i = 0; i < n; i++) for (int k = 0; k < n; k++) {
            int a = i * (n + 1) + k;
            if (h[a] + h[a + 1] + h[a + n + 1] + h[a + n + 2] < .01f) continue;
            if (champ && !x.world().getBlockState(BlockPos.containing(o.x0 + (o.x1 - o.x0) * (i + .5) / n, o.y - .3, o.z0 + (o.z1 - o.z0) * (k + .5) / n)).hasProperty(FarmBlock.MOISTURE)) continue;
            int[][] q = {{i, k}, {i, k + 1}, {i + 1, k + 1}, {i + 1, k}};
            for (int[] e : q) {
                double px = o.x0 + (o.x1 - o.x0) * e[0] / n, pz = o.z0 + (o.z1 - o.z0) * e[1] / n;
                point(c, m, (float) (px - cam.x), (float) (o.y - cam.y), (float) (pz - cam.z), 0x1E130C, h[e[0] * (n + 1) + e[1]], s, LevelRenderer.getLightColor(x.world(), BlockPos.containing(px, o.y + .5, pz)));
            }
        }
    }
}

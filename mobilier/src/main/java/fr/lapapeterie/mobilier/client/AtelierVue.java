package fr.lapapeterie.mobilier.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.lapapeterie.mobilier.Def;
import fr.lapapeterie.mobilier.MeubleBlock;
import fr.lapapeterie.mobilier.Mobilier;
import fr.lapapeterie.mobilier.PartieBlock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * À l'établi : la caméra se penche sur le plateau, les ingrédients s'y posent, et chaque fabrication se joue avec les bons outils
 * (scie et marteau pour le bois, burin pour la pierre…). Rien n'est décidé ici : l'écran prend l'objet quand le travail est fini.
 * Repère du plateau : x à droite, y en haut, z vers le joueur ; origine au centre du tapis.
 */
public final class AtelierVue {
    private static final float CASE = .2125f, OUVRE = .55f, FERME = .35f, RASSEMBLE = .4f, FINAL = .85f;
    /** Place de la caméra au-dessus du plateau, décalage du regard (le livre est à droite), objectif. */
    private static float recul = 1.75f, haut = 1.75f, cote = 21, plonge = -9, focale = 45;
    private static final Vector3f EPAULE = new Vector3f(1.05f, .3f, .85f);

    private static boolean ouvert;
    private static long bouge, avant;
    private static float depart;
    private static BlockPos bloc;
    private static Vec3 centre = Vec3.ZERO, face = Vec3.ZERO;
    private static final ItemStack[] POSES = new ItemStack[9];
    private static final float[] ARRIVE = new float[9];
    private static Travail travail;
    /** Démonstration de la cinématique : pas de bruit d'établi. */
    private static boolean muet;
    private static final List<Eclat> ECLATS = new ArrayList<>();

    static {
        Arrays.fill(POSES, ItemStack.EMPTY);
    }

    private AtelierVue() {}

    // ------------------------------------------------------------------ métiers

    /** Outil : maillage, point qui travaille et point tenu (pixels du modèle). */
    private enum Outil {
        MARTEAU("marteau", 2, 5.2f, 13.4f, 8), SCIE("scie", 5, 5.8f, 13.5f, 8), BURIN("burin", 8, 1, 8, 10), CISEAUX("ciseaux", 2.5f, 8, 12.9f, 7),
        COUTEAU("couteau", 5, 6, 13.4f, 7.5f), TOURNEVIS("tournevis", 8, .6f, 8, 10.4f), PINCEAU("pinceau", 8, .8f, 8, 8.6f);

        final String nom;
        final Vector3f pointe, prise;

        Outil(String n, float px, float py, float gx, float gy) {
            nom = "outil_" + n;
            pointe = new Vector3f(px / 16, py / 16, .5f);
            prise = new Vector3f(gx / 16, gy / 16, .5f);
        }
    }

    private record Geste(Outil outil, int coups, float pas) {}

    /** Gestes, son d'un coup, couleurs des éclats ; {@code feu} : étincelles. */
    private enum Metier {
        BOIS(SoundEvents.WOOD_HIT, false, new int[]{0xD9B27C, 0xB98A55, 0xE8CDA0}, new Geste(Outil.SCIE, 4, .17f), new Geste(Outil.MARTEAU, 4, .21f)),
        METAL(SoundEvents.SMITHING_TABLE_USE, true, new int[]{0xFFD27A, 0xFF9A3C, 0xFFF1C4}, new Geste(Outil.MARTEAU, 6, .23f)),
        PIERRE(SoundEvents.STONE_HIT, false, new int[]{0xA8A8A8, 0x7E7E80, 0xC9C7C2}, new Geste(Outil.BURIN, 6, .21f)),
        TISSU(SoundEvents.SHEEP_SHEAR, false, new int[]{0xF1ECE2, 0xDAD3C6, 0xC9BFAF}, new Geste(Outil.CISEAUX, 6, .22f)),
        CUISINE(SoundEvents.PUMPKIN_CARVE, false, new int[]{0x7FB24A, 0xE08A3A, 0xE9D9A0}, new Geste(Outil.COUTEAU, 8, .16f)),
        TECHNIQUE(SoundEvents.ITEM_FRAME_ROTATE_ITEM, true, new int[]{0x9FD8FF, 0xFFE28A, 0xE8F6FF}, new Geste(Outil.TOURNEVIS, 6, .22f)),
        COULEUR(SoundEvents.BRUSH_GENERIC, false, new int[]{0xE2574C, 0x4C8FE2, 0xF0C541}, new Geste(Outil.PINCEAU, 5, .26f)),
        PAPIER(SoundEvents.BOOK_PAGE_TURN, false, new int[]{0xF6F1E3, 0xE4DBC4, 0xFFFFFF}, new Geste(Outil.CISEAUX, 3, .22f), new Geste(Outil.PINCEAU, 3, .26f));

        final SoundEvent son;
        final boolean feu;
        final int[] eclats;
        final Geste[] gestes;

        Metier(SoundEvent son, boolean feu, int[] eclats, Geste... gestes) {
            this.son = son;
            this.feu = feu;
            this.eclats = eclats;
            this.gestes = gestes;
        }

        private static boolean mot(String n, String... mots) {
            List<String> l = List.of(n.split("[_/.]"));
            for (String m : mots) if (l.contains(m)) return true;
            return false;
        }

        static Metier de(ItemStack s, ItemStack[] avec) {
            var id = BuiltInRegistries.ITEM.getKey(s.getItem());
            String n = id.getPath();
            if (s.getItem().isEdible() || mot(n, "cake", "pie", "dough", "bread", "soup", "stew", "crate")) return CUISINE;
            if (mot(n, "paper", "book", "map", "banner", "pattern", "schematic", "painting", "card")) return PAPIER;
            if (mot(n, "dye", "paint", "terracotta") || mot(n, "concrete") && mot(n, "powder")) return COULEUR;
            for (ItemStack i : avec) if (i.getItem() instanceof net.minecraft.world.item.DyeItem) return COULEUR;
            if (mot(n, "wool", "carpet", "bed", "leather", "string", "canvas", "rope", "sail", "cushion", "backpack", "flag")) return TISSU;
            if (Set.of("electricity", "multimedia", "createaddition", "flowcraft").contains(id.getNamespace()) || mot(n, "redstone", "repeater", "comparator", "observer", "piston", "dispenser", "dropper", "hopper", "clock", "compass", "circuit", "tube", "motor", "engine")) return TECHNIQUE;
            StringBuilder b = new StringBuilder();
            for (ItemStack i : avec) if (!i.isEmpty()) b.append(BuiltInRegistries.ITEM.getKey(i.getItem()).getPath()).append('_');
            boolean metal = mot(b.toString(), "ingot", "nugget", "alloy", "sheet", "diamond", "netherite");
            if (s.getItem() instanceof BlockItem i) {
                SoundType t = i.getBlock().defaultBlockState().getSoundType();
                if (t == SoundType.WOOL) return TISSU;
                if (t == SoundType.METAL || t == SoundType.ANVIL || t == SoundType.COPPER || t == SoundType.CHAIN || t == SoundType.NETHERITE_BLOCK) return METAL;
                if (t == SoundType.WOOD || t == SoundType.LADDER || t == SoundType.CHERRY_WOOD || t == SoundType.BAMBOO_WOOD || t == SoundType.NETHER_WOOD) return BOIS;
                return metal ? METAL : PIERRE;
            }
            return metal ? METAL : mot(b.toString(), "planks", "stick", "log") ? BOIS : mot(b.toString(), "cobblestone", "stone", "flint") ? PIERRE : TECHNIQUE;
        }
    }

    private static final class Travail {
        final ItemStack[] avec;
        final ItemStack objet;
        final Metier metier;
        final Runnable fini;
        final int coups;
        final float oeuvre;
        /** Des blocs sur l'établi : les outils travaillent au-dessus. */
        final boolean cubes;
        float t;
        int faits;

        Travail(ItemStack[] avec, ItemStack objet, Runnable fini) {
            this.avec = avec;
            this.objet = objet;
            this.fini = fini;
            metier = Metier.de(objet, avec);
            int n = 0;
            float d = 0;
            for (Geste g : metier.gestes) {
                n += g.coups;
                d += g.coups * g.pas;
            }
            coups = n;
            oeuvre = d;
            cubes = Arrays.stream(avec).anyMatch(s -> !s.isEmpty() && Minecraft.getInstance().getItemRenderer().getModel(s, null, null, 0).isGui3d());
        }
    }

    /** Copeau, étincelle ou poussière. */
    private static final class Eclat {
        float x, y, z, vx, vy, vz, vie, taille;
        int rgb;
        boolean feu;
    }

    // ------------------------------------------------------------------ pour l'écran

    /** Se penche sur l'établi visé. Faux s'il n'y en a pas (table ouverte à distance). */
    public static boolean ouvre() {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.hitResult instanceof BlockHitResult h) || h.getType() != HitResult.Type.BLOCK) return false;
        BlockPos m = PartieBlock.maitre(mc.level, h.getBlockPos()), p = m == null ? h.getBlockPos() : m;
        BlockState s = mc.level.getBlockState(p);
        if (s.getBlock() instanceof MeubleBlock b && "craft".equals(b.def.atelier)) {
            Direction f = s.getValue(MeubleBlock.FACING);
            double[] c = Def.tourne(15 / 16., -.4 / 16, f);
            centre = new Vec3(p.getX() + .5 + c[0], p.getY() + 15.79 / 16, p.getZ() + .5 + c[1]);
            face = Vec3.atLowerCornerOf(f.getNormal());
        } else if (s.is(Blocks.CRAFTING_TABLE)) {
            centre = new Vec3(p.getX() + .5, p.getY() + 15.77 / 16, p.getZ() + .5);
            Vec3 j = mc.player.position().subtract(centre);
            face = Vec3.atLowerCornerOf(Direction.getNearest(j.x, 0, j.z).getNormal());
        } else return false;
        depart = avance();
        bloc = p;
        ouvert = true;
        bouge = System.nanoTime();
        travail = null;
        Arrays.fill(POSES, ItemStack.EMPTY);
        return true;
    }

    public static void ferme() {
        if (!ouvert) return;
        depart = avance();
        ouvert = false;
        bouge = System.nanoTime();
        travail = null;
    }

    /** Ce qui est posé dans les neuf cases. */
    public static void grille(int i, ItemStack s) {
        if (s.isEmpty() || !ItemStack.isSameItem(s, POSES[i])) ARRIVE[i] = 0;
        POSES[i] = s;
    }

    public static boolean fabrique() {
        return travail != null;
    }

    public static void fabrique(ItemStack objet, Runnable fini) {
        ItemStack[] l = new ItemStack[9];
        for (int i = 0; i < 9; i++) l[i] = POSES[i].copy();
        travail = new Travail(l, objet.copy(), fini);
    }

    /** Finit tout de suite. */
    public static void passe() {
        if (travail == null) return;
        Runnable r = travail.fini;
        travail = null;
        r.run();
    }

    /** Joue une fabrication hors du monde, sur l'établi d'un décor ; {@code pose} est au centre du tapis. */
    static void demonstration(PoseStack pose, MultiBufferSource buf, float dt, ItemStack[] avec, ItemStack objet, float t) {
        Travail garde = travail;
        muet = true;
        try {
            if (demo == null || !ItemStack.isSameItem(demo.objet, objet)) {
                demo = new Travail(avec, objet, () -> {});
                ECLATS.clear();
            }
            demo.t = Math.max(0, t - dt);
            if (demo.t >= RASSEMBLE + demo.oeuvre + FINAL) return;
            travail = demo;
            travaille(pose, buf, 0xF000F0, dt);
            eclats(pose, buf, 0xF000F0, dt, new Quaternionf().rotateX(-.6f));
        } finally {
            travail = garde;
            muet = false;
        }
    }

    static void finDemonstration() {
        demo = null;
        ECLATS.clear();
    }

    private static Travail demo;

    // ------------------------------------------------------------------ caméra

    private static float doux(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** 0 : œil du joueur, 1 : penché sur l'établi. */
    private static float avance() {
        if (bloc == null) return 0;
        float t = (System.nanoTime() - bouge) / 1e9f;
        return ouvert ? Math.min(1, depart + t / OUVRE) : Math.max(0, depart - t / FERME);
    }

    public static boolean actif() {
        return avance() > 0;
    }

    public static double objectif(double fov) {
        float k = doux(avance());
        return k <= 0 ? fov : Mth.lerp(k, fov, focale);
    }

    /** x, y, z, lacet, tangage ; ou null. */
    public static double[] camera(Entity e, float pt) {
        float k = doux(avance());
        if (k <= 0 || e == null) return null;
        Vec3 oeil = e.getEyePosition(pt), but = centre.add(face.scale(recul)).add(0, haut, 0);
        var mur = e.level().clip(new ClipContext(centre.add(0, .35, 0), but, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, e));
        if (mur.getType() != HitResult.Type.MISS) but = mur.getLocation().lerp(centre.add(0, .35, 0), .12);
        Vec3 d = centre.subtract(but);
        float lacet = (float) Math.toDegrees(Math.atan2(-d.x, d.z)) + cote, tangage = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))) - plonge;
        Vec3 p = oeil.lerp(but, k);
        return new double[]{p.x, p.y, p.z, Mth.rotLerp(k, e.getViewYRot(pt), lacet), Mth.lerp(k, e.getViewXRot(pt), tangage)};
    }

    // ------------------------------------------------------------------ dessin

    static void init() {
        WorldRenderEvents.AFTER_ENTITIES.register(AtelierVue::dessine);
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((c, h) -> !actif());
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(() -> {
            ouvert = false;
            bloc = null;
            travail = null;
        }));
    }

    private static void dessine(WorldRenderContext x) {
        long t = System.nanoTime();
        float dt = Math.min(.05f, (t - avant) / 1e9f);
        avant = t;
        if (!actif() || x.consumers() == null) return;
        Vec3 cam = x.camera().getPosition();
        PoseStack pose = x.matrixStack();
        MultiBufferSource buf = x.consumers();
        int light = LevelRenderer.getLightColor(x.world(), BlockPos.containing(centre.x, centre.y + .3, centre.z));
        pose.pushPose();
        pose.translate(centre.x - cam.x, centre.y - cam.y, centre.z - cam.z);
        float angle = (float) Math.atan2(face.x, face.z);
        pose.mulPose(new Quaternionf().rotateY(angle));
        if (travail != null) travaille(pose, buf, light, dt);
        else for (int i = 0; i < 9; i++) if (!POSES[i].isEmpty()) {
            ARRIVE[i] = Math.min(1, ARRIVE[i] + dt / .38f);
            float k = doux(ARRIVE[i]), cx = (i % 3 - 1) * CASE, cz = (i / 3 - 1) * CASE;
            objet(pose, buf, light, POSES[i], Mth.lerp(k, 1, cx), .55f * (1 - k) + .22f * Mth.sin(k * Mth.PI), Mth.lerp(k, .7f, cz), .17f, (1 - k) * 200, 0, 1);
        }
        eclats(pose, buf, light, dt, new Quaternionf().rotateY(-angle).mul(x.camera().rotation()));
        pose.popPose();
        if (buf instanceof MultiBufferSource.BufferSource b) b.endBatch();
    }

    /** Objet posé à plat (les blocs restent debout), {@code taille} en blocs. {@code dresse} : 1 pour le montrer debout, face au joueur. */
    private static void objet(PoseStack pose, MultiBufferSource buf, int light, ItemStack s, float x, float y, float z, float taille, float tour, float dresse, float ecrase) {
        Minecraft mc = Minecraft.getInstance();
        boolean cube = mc.getItemRenderer().getModel(s, mc.level, null, 0).isGui3d();
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotationDegrees(tour));
        if (cube) {
            pose.scale(1, ecrase, 1);
            pose.translate(0, taille * .42f, 0);
            pose.mulPose(Axis.YP.rotationDegrees(25));
            pose.scale(taille * 1.7f, taille * 1.7f, taille * 1.7f);
        } else {
            pose.translate(0, .008f + taille * .5f * dresse, 0);
            pose.mulPose(Axis.XP.rotationDegrees(-90 + 70 * dresse));
            pose.scale(taille, taille, taille);
        }
        mc.getItemRenderer().renderStatic(s, cube ? ItemDisplayContext.FIXED : ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buf, mc.level, 0);
        pose.popPose();
    }

    private static void travaille(PoseStack pose, MultiBufferSource buf, int light, float dt) {
        Travail w = travail;
        w.t += dt;
        float t = w.t - RASSEMBLE, avance = Mth.clamp(t / w.oeuvre, 0, 1), fin = Mth.clamp((t - w.oeuvre) / FINAL, 0, 1);
        // geste en cours
        Geste g = null;
        float reste = t, phase = 0;
        int coup = 0;
        if (t >= 0 && avance < 1) for (Geste q : w.metier.gestes) {
            if (reste < q.coups * q.pas) {
                g = q;
                coup += (int) (reste / q.pas);
                phase = reste / q.pas % 1;
                break;
            }
            reste -= q.coups * q.pas;
            coup += q.coups;
        }
        int faits = avance >= 1 ? w.coups : coup + (phase > .7f ? 1 : 0);
        while (w.faits < faits) {
            w.faits++;
            frappe(w, g);
        }
        float choc = g == null || phase < .7f ? 0 : 1 - (phase - .7f) / .3f, p = w.faits / (float) w.coups;
        // les ingrédients se serrent, puis disparaissent un à un dans l'ouvrage
        int n = 0, i = 0;
        for (ItemStack s : w.avec) if (!s.isEmpty()) n++;
        float serre = doux((t + RASSEMBLE) / RASSEMBLE);
        for (int c = 0; c < 9; c++) {
            if (w.avec[c].isEmpty()) continue;
            float reprise = Mth.clamp((p - i / (float) n) * n, 0, 1), k = Mth.lerp(serre, 1, .5f);
            if (reprise < 1) objet(pose, buf, light, w.avec[c], (c % 3 - 1) * CASE * k, i * .004f + choc * .012f * (c % 2), (c / 3 - 1) * CASE * k, .17f * (1 - .85f * doux(reprise)), choc * 4 * (c % 2 == 0 ? 1 : -1), 0, 1);
            i++;
        }
        // l'ouvrage prend forme à chaque coup, puis saute, tourne et part dans le sac
        if (w.faits > 0) {
            float pousse = .35f + .65f * doux(p), saut = Mth.sin(Mth.clamp(fin / .6f, 0, 1) * Mth.PI) * .2f, part = doux((fin - .62f) / .38f), debout = doux(fin / .3f);
            objet(pose, buf, light, w.objet, .25f * part, saut + .28f * part, .95f * part, .3f * pousse * (1 - .75f * part) * (1 + .06f * choc), 360 * doux(fin / .6f), debout, 1 - .22f * choc);
        }
        if (g != null) outil(pose, buf, light, w, g, phase, coup, t);
        if (fin >= 1) passe();
    }

    /** Un coup vient de porter : bruit et éclats. */
    private static void frappe(Travail w, Geste g) {
        var l = Minecraft.getInstance().level;
        var r = l.random;
        boolean fini = w.faits == w.coups, scie = g != null && g.outil == Outil.SCIE;
        SoundEvent son = g == null ? w.metier.son : switch (g.outil) {
            case SCIE -> SoundEvents.AXE_STRIP;
            case CISEAUX -> SoundEvents.SHEEP_SHEAR;
            case PINCEAU -> SoundEvents.BRUSH_GENERIC;
            default -> w.metier.son;
        };
        if (!muet) l.playLocalSound(centre.x, centre.y, centre.z, son, SoundSource.BLOCKS, w.metier == Metier.METAL ? .35f : .7f, (scie ? 1.25f : 1) * (.92f + r.nextFloat() * .16f), false);
        if (fini && !muet) l.playLocalSound(centre.x, centre.y, centre.z, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, .45f, .8f, false);
        for (int i = fini ? 26 : 11; i > 0; i--) {
            Eclat e = new Eclat();
            float a = r.nextFloat() * Mth.TWO_PI, v = .25f + r.nextFloat() * (fini ? .9f : .6f);
            e.x = (r.nextFloat() - .5f) * .12f;
            e.y = .05f;
            e.z = (r.nextFloat() - .5f) * .12f;
            e.vx = Mth.cos(a) * v;
            e.vz = Mth.sin(a) * v;
            e.vy = .5f + r.nextFloat() * (w.metier.feu ? 1.3f : .9f);
            e.vie = .45f + r.nextFloat() * .45f;
            e.taille = .011f + r.nextFloat() * .012f;
            e.rgb = w.metier.eclats[r.nextInt(w.metier.eclats.length)];
            e.feu = w.metier.feu;
            ECLATS.add(e);
        }
    }

    private static void eclats(PoseStack pose, MultiBufferSource buf, int light, float dt, Quaternionf vue) {
        if (ECLATS.isEmpty()) return;
        TextureAtlasSprite s = Modeles.image("peinture");
        VertexConsumer c = buf.getBuffer(RenderType.entityTranslucentCull(TextureAtlas.LOCATION_BLOCKS));
        Vector3f u = vue.transform(new Vector3f(1, 0, 0)), h = vue.transform(new Vector3f(0, 1, 0));
        var m = pose.last();
        ECLATS.removeIf(e -> {
            e.vie -= dt;
            e.vy -= 3.4f * dt;
            e.x += e.vx * dt;
            e.y += e.vy * dt;
            e.z += e.vz * dt;
            if (e.y < .004f && Math.abs(e.x) < .5f && Math.abs(e.z) < .4f) { // retombe sur le plateau
                e.y = .004f;
                e.vy = Math.abs(e.vy) * .3f;
                e.vx *= .5f;
                e.vz *= .5f;
            }
            if (e.vie <= 0) return true;
            float a = Math.min(1, e.vie * 5), r = e.taille;
            for (int[] q : new int[][]{{-1, -1}, {1, -1}, {1, 1}, {-1, 1}})
                c.vertex(m.pose(), e.x + (u.x * q[0] + h.x * q[1]) * r, e.y + r + (u.y * q[0] + h.y * q[1]) * r, e.z + (u.z * q[0] + h.z * q[1]) * r).color(e.rgb >> 16 & 255, e.rgb >> 8 & 255, e.rgb & 255, (int) (a * 255))
                        .uv(s.getU(8), s.getV(8)).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(e.feu ? 0xF000F0 : light).normal(m.normal(), 0, 1, 0).endVertex();
            return false;
        });
    }

    // ------------------------------------------------------------------ outils

    private static Matrix4f autour(Vector3f p, float x, float y, float z) {
        return new Matrix4f().translate(p.x, p.y, p.z).rotateY((float) Math.toRadians(y)).rotateZ((float) Math.toRadians(z)).rotateX((float) Math.toRadians(x)).translate(-p.x, -p.y, -p.z);
    }

    private static void outil(PoseStack pose, MultiBufferSource buf, int light, Travail w, Geste g, float phase, int coup, float t) {
        Outil o = g.outil;
        // levé lentement, abattu d'un coup
        float leve = phase < .5f ? doux(phase / .5f) : phase < .7f ? 1 - doux((phase - .5f) / .2f) : 0, va = Mth.sin(phase * Mth.TWO_PI), taille = o == Outil.BURIN || o == Outil.TOURNEVIS || o == Outil.PINCEAU ? .62f : .52f;
        float x = 0, y = .035f + (w.cubes ? .13f * (1 - .5f * t / w.oeuvre) : 0), z = 0, lacet = -38, roulis = 0;
        float bouche = 0;
        switch (o) {
            case MARTEAU -> {
                x = ((coup * 7) % 3 - 1) * .05f;
                z = ((coup * 5) % 3 - 1) * .04f;
            }
            case SCIE -> {
                x = va * .13f;
                z = va * .1f;
                roulis = 14;
            }
            case BURIN -> {
                x = ((coup * 7) % 3 - 1) * .045f;
                roulis = 26;
                lacet = 15;
            }
            case CISEAUX -> {
                x = .12f - .2f * t / w.oeuvre;
                z = x * .8f;
                bouche = 17 * (.5f + .5f * Mth.cos(phase * Mth.TWO_PI * .71f));
                roulis = 10;
            }
            case COUTEAU -> {
                x = -.09f + .18f * ((coup % 8) / 7f);
                y += leve * .09f;
                roulis = leve * 10;
            }
            case TOURNEVIS -> {
                x = ((coup * 7) % 3 - 1) * .05f;
                z = ((coup * 5) % 3 - 1) * .04f;
                roulis = -26;
            }
            case PINCEAU -> {
                x = va * .1f;
                z = ((coup % 3) - 1) * .05f;
                roulis = -30;
                lacet = 25;
            }
        }
        Matrix4f m = new Matrix4f().translate(x, y, z).rotateY((float) Math.toRadians(lacet)).rotateZ((float) Math.toRadians(roulis)).scale(taille).translate(-o.pointe.x, -o.pointe.y, -o.pointe.z);
        if (o == Outil.MARTEAU) m.mul(autour(o.prise, 0, 0, -52 * leve));
        if (o == Outil.TOURNEVIS) m.mul(autour(o.pointe, 0, phase * 200 + coup * 60, 0));
        if (o == Outil.CISEAUX) {
            Vector3f pivot = new Vector3f(.5f, .5f, .5f);
            maille(pose, buf, light, o, "_a", new Matrix4f(m).mul(autour(pivot, 0, 0, -bouche)));
            maille(pose, buf, light, o, "_b", new Matrix4f(m).mul(autour(pivot, 0, 0, bouche)));
        } else maille(pose, buf, light, o, "", m);
        Vector3f main = m.transformPosition(new Vector3f(o.prise));
        if (o == Outil.BURIN) { // le marteau tape sur le burin
            Vector3f tete = m.transformPosition(new Vector3f(.5f, 13.1f / 16, .5f));
            Matrix4f k = new Matrix4f().translate(tete).rotateY((float) Math.toRadians(-38)).rotateZ((float) Math.toRadians(roulis * .6f)).scale(taille).translate(-Outil.MARTEAU.pointe.x, -Outil.MARTEAU.pointe.y, -.5f).mul(autour(Outil.MARTEAU.prise, 0, 0, -48 * leve));
            maille(pose, buf, light, Outil.MARTEAU, "", k);
            bras(pose, buf, light, k.transformPosition(new Vector3f(Outil.MARTEAU.prise)), false);
            bras(pose, buf, light, main, true);
        } else bras(pose, buf, light, main, false);
    }

    private static void maille(PoseStack pose, MultiBufferSource buf, int light, Outil o, String piece, Matrix4f m) {
        pose.pushPose();
        pose.mulPoseMatrix(m);
        MeubleRenderer.met(Modeles.quads(o.nom + piece, o.nom), pose, buf.getBuffer(RenderType.cutoutMipped()), 0xFFFFFF, light);
        pose.popPose();
    }

    /** Bras du joueur, de l'épaule (hors champ) à la main refermée sur l'outil. */
    private static void bras(PoseStack pose, MultiBufferSource buf, int light, Vector3f main, boolean gauche) {
        LocalPlayer j = Minecraft.getInstance().player;
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(j) instanceof PlayerRenderer r)) return;
        Vector3f vers = new Vector3f(gauche ? -EPAULE.x : EPAULE.x, EPAULE.y, EPAULE.z).sub(main).normalize();
        pose.pushPose();
        pose.translate(main.x, main.y, main.z);
        pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, -1, 0), vers));
        pose.scale(.56f, .56f, .56f);
        pose.translate((gauche ? -6 : 6) / 16f, -11.2f / 16, 0);
        if (gauche) r.renderLeftHand(pose, buf, light, j);
        else r.renderRightHand(pose, buf, light, j);
        pose.popPose();
    }
}

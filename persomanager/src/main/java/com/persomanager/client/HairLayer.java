package com.persomanager.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.persomanager.CharacterData;
import com.persomanager.CharacterStore;
import com.persomanager.PersoManager;
import com.persomanager.clothing.ClothingSlot;
import com.persomanager.clothing.Clothes;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Coiffures en relief pour les visages personnalisés, construites mèche par mèche (longueurs irrégulières, volume
 * qui s'évase vers le bas, boucles en petites touffes inclinées), teintées de la couleur des cheveux.
 * Sous un couvre-chef, tout ce qui est au-dessus de la ligne du chapeau est masqué ; les mèches qui pendent en dessous restent.
 */
public class HairLayer<T extends net.minecraft.world.entity.LivingEntity, M extends net.minecraft.client.model.HumanoidModel<T>> extends RenderLayer<T, M> {
    private static final ResourceLocation TEX = new ResourceLocation(PersoManager.MODID, "textures/entity/hair.png");

    /** Les mèches qui pendent passent au-delà de HAT_R, juste à l'extérieur d'un couvre-chef (gonflé à 0,62). */
    private static final float HAT_R = 4.68f;

    /** Une boîte centrée en (x,y,z), tournée, avec une nuance de couleur ; {@code top} = cachée sous un chapeau. */
    private record Piece(float yTop, ModelPart part, float shade, boolean front) {}

    /** Valeur de {@code cut} : capuche relevée, seules les mèches de devant (frange, mèches sur les épaules) restent. */
    static final float HOOD = 1000f;

    private static final List<List<Piece>> STYLES = new ArrayList<>();

    // ------------------------------------------------------------------ Construction

    private static final class B {
        final List<Piece> out = new ArrayList<>();
        final Random r;
        B(long seed) { r = new Random(seed); }

        float rnd(float a, float b) { return a + r.nextFloat() * (b - a); }

        /** Boîte par ses coins ; coupée à la ligne du chapeau pour que la partie basse reste visible dessous. */
        void box(float x, float y, float z, float w, float h, float d, float shade) {
            // découpée à chaque rangée de la tête : sous un chapeau, on masque exactement ce qu'il recouvre
            float cur = y, end = y + h;
            while (cur < end - 0.01f) {
                float next = cur < 0f ? Math.min(end, (float) Math.floor(cur) + 1f) : end;
                raw(cur, x, cur, z, w, next - cur, d, 0, 0, 0, shade);
                cur = next;
            }
        }

        void raw(float yTop, float x, float y, float z, float w, float h, float d, float rx, float ry, float rz, float shade) {
            MeshDefinition mesh = new MeshDefinition();
            int u = 0, v = 0; // même zone de texture partout : teinte homogène
            mesh.getRoot().addOrReplaceChild("x", CubeListBuilder.create().texOffs(u, v).addBox(-w / 2, -h / 2, -d / 2, w, h, d),
                    PartPose.offsetAndRotation(x + w / 2, y + h / 2, z + d / 2, rx, ry, rz));
            out.add(new Piece(yTop, LayerDefinition.create(mesh, 64, 64).bakeRoot(), 0.97f + (shade - 0.95f) * 0.25f, z < -3.0f)); // nuance très légère
        }

        /** Calotte : fine couche sur le dessus du crâne. */
        void cap() { box(-4.6f, -8.7f, -4.6f, 9.2f, 0.75f, 9.2f, 1f); }

        /**
         * Rideau de mèches à l'arrière : colonnes de ~1,2 px, longueur {@code len} ± irrégularité, qui s'écartent du crâne
         * vers le bas (deuxième segment décalé) pour donner du volume.
         */
        void back(float len, float jag) {
            int n = 8;
            for (int i = 0; i < n; i++) {
                float x = -4.75f + i * 9.5f / n, w = 9.5f / n + 0.05f;
                float l = len + rnd(-jag, jag) - (i == 0 || i == n - 1 ? jag : 0);
                float sh = rnd(0.86f, 1.06f);
                float upper = Math.min(l, 6.5f);
                box(x, -8f, 4.6f, w, upper, 0.6f + rnd(0f, 0.15f), sh);
                if (l > upper) box(x + rnd(-0.1f, 0.1f), -8f + upper, 4.75f + 0.25f * Math.abs(i - (n - 1) / 2f) / n, w, l - upper, 0.75f, sh);
            }
        }

        /** Mèches sur un côté (sx = -1 gauche, +1 droite), de l'avant (z0) vers l'arrière. */
        void side(int sx, float z0, float len, float jag, boolean frontLock) {
            float x = sx < 0 ? -HAT_R - 0.6f : HAT_R;
            int n = 6;
            for (int i = 0; i < n; i++) {
                float z = z0 + i * (4.7f - z0) / n, d = (4.7f - z0) / n + 0.05f;
                float l = len + rnd(-jag, jag) + (i * 0.35f);
                if (z + d < 2.6f) l = Math.min(l, 8.3f + rnd(0f, 0.4f)); // au-dessus de l'épaule : jusqu'au cou
                box(x + rnd(-0.08f, 0.08f), -8f, z, 0.6f, l, d, rnd(0.84f, 1.02f));
            }
            if (frontLock) // mèche qui tombe devant l'épaule
                box(sx < 0 ? -3.9f : 2.3f, -0.6f, -3.3f, 1.6f, len - 4.5f + rnd(0, 1.5f), 0.7f, 1f);
        }

        /** Frange balayée sur le côté (dir = 1 vers la droite du perso). */
        void sweep(int dir) {
            for (int i = 0; i < 9; i++) {
                float x = -4.6f + i * 9.2f / 9, t = dir > 0 ? i / 8f : 1 - i / 8f;
                box(x, -8.2f, -4.85f, 9.2f / 9 + 0.05f, 0.8f + 3.2f * t + rnd(-0.3f, 0.3f), 0.5f, 1f);
            }
        }

        /** Frange irrégulière sur le front. */
        void fringe(float len, float jag) {
            for (int i = 0; i < 9; i++) {
                float x = -4.6f + i * 9.2f / 9;
                box(x, -8.2f, -4.85f, 9.2f / 9 + 0.05f, len + rnd(-jag, jag) - (i == 0 || i == 8 ? 0.6f : 0), 0.5f, 1f);
            }
        }

        /** Masse de boucles : {@code top} sur le dessus, {@code ring} autour ; {@code out} = éloignement du crâne, {@code low} = bas des côtés. */
        void curls(int top, int ring, float out, float low, float s0, float s1) {
            for (int i = 0; i < top; i++) {
                float a = rnd(0, (float) (Math.PI * 2)), rr = rnd(0, 4.2f);
                curl((float) Math.cos(a) * rr, -8.7f - out * 0.6f + rnd(-0.3f, 0.2f), (float) Math.sin(a) * rr, rnd(s0, s1));
            }
            for (int i = 0; i < ring; i++) { // pas devant le visage
                float a = rnd((float) (-Math.PI * 0.15), (float) (Math.PI * 1.15));
                float cx = (float) Math.cos(a), cz = (float) Math.sin(a), k = Math.max(Math.abs(cx), Math.abs(cz));
                float rad = HAT_R - 0.2f + rnd(0.1f, out);
                float y = rnd(-8.3f, cz > 0.4f ? low + 1.5f : low);
                curl(cx / k * rad, y, cz / k * rad, rnd(s0, s1));
            }
        }

        /** Boucle : touffe inclinée sur un point de la coiffure. */
        void curl(float x, float y, float z, float s) {
            raw(y - s / 2, x - s / 2, y - s / 2, z - s / 2, s, s * rnd(0.85f, 1.2f), s, rnd(-0.35f, 0.35f), rnd(-0.6f, 0.6f), rnd(-0.35f, 0.35f), rnd(0.82f, 1.06f));
        }
    }

    static {
        // 0 chauve
        STYLES.add(List.of());
        // 1 court : calotte + mèches courtes ébouriffées sur le dessus
        { B b = new B(11); b.cap();
            for (int i = 0; i < 7; i++) b.raw(-12f, -3.8f + i * 1.1f, -9.4f + b.rnd(0, 0.4f), -4.9f + b.rnd(0, 1.2f), 1.2f, 1.1f, 2.4f, b.rnd(-0.35f, -0.1f), 0, b.rnd(-0.2f, 0.2f), b.rnd(0.9f, 1.05f));
            b.box(-4.85f, -8.4f, -3.8f, 0.4f, 3.4f, 8.4f, 0.92f); b.box(4.45f, -8.4f, -3.8f, 0.4f, 3.4f, 8.4f, 0.92f);
            STYLES.add(b.out); }
        // 2 rasé
        STYLES.add(List.of());
        // 3 frange
        { B b = new B(33); b.cap(); b.fringe(2.6f, 0.6f);
            b.box(-4.85f, -8.4f, -3.8f, 0.4f, 4.5f, 8.4f, 0.92f); b.box(4.45f, -8.4f, -3.8f, 0.4f, 4.5f, 8.4f, 0.92f);
            STYLES.add(b.out); }
        // 4 mi-long : au carré jusqu'aux épaules
        { B b = new B(44); b.cap(); b.fringe(1.4f, 0.5f);
            b.side(-1, -4.1f, 9.2f, 0.7f, false); b.side(1, -4.1f, 9.2f, 0.7f, false); b.back(9.8f, 0.6f);
            STYLES.add(b.out); }
        // 5 long : jusqu'au milieu du dos, mèches devant les épaules
        { B b = new B(55); b.cap();
            b.side(-1, -3.6f, 11f, 1.2f, true); b.side(1, -3.6f, 11f, 1.2f, true); b.back(19f, 1.6f);
            STYLES.add(b.out); }
        // 6 bouclé : une masse de boucles autour de la tête et sur la nuque
        { B b = new B(66);
            b.cap();
            b.curls(40, 70, 0.6f, -1.2f, 1.2f, 1.7f);
            STYLES.add(b.out); }
        // 7 chignon : cheveux tirés + chignon rond et élastique
        { B b = new B(77); b.cap();
            b.box(-4.85f, -8.4f, -3.6f, 0.4f, 5.5f, 8.2f, 0.9f); b.box(4.45f, -8.4f, -3.6f, 0.4f, 5.5f, 8.2f, 0.9f);
            b.box(-4.6f, -8.4f, 4.45f, 9.2f, 6.5f, 0.4f, 0.9f);
            b.raw(-12f, -1.6f, -8.6f, 4.8f, 3.2f, 3.2f, 2.6f, 0, 0, 0, 1f);
            b.raw(-12f, -2.1f, -8.1f, 5.1f, 4.2f, 2.2f, 1.8f, 0, 0, 0, 0.95f);
            b.raw(-12f, -1.1f, -9.1f, 5.1f, 2.2f, 4.2f, 1.8f, 0, 0, 0, 0.95f);
            b.raw(-12f, -1.7f, -8.7f, 4.5f, 3.4f, 3.4f, 0.5f, 0, 0, 0, 0.55f);
            STYLES.add(b.out); }
        // 8 crête : pointes de hauteurs différentes
        { B b = new B(88);
            for (int i = 0; i < 7; i++) {
                float hgt = 2.2f + (float) Math.sin(i / 6.0 * Math.PI) * 1.6f + b.rnd(-0.3f, 0.3f);
                b.raw(-12f, -0.9f, -8f - hgt, -4.5f + i * 1.35f, 1.8f, hgt + 0.2f, 1.3f, b.rnd(-0.25f, 0.1f), 0, 0, b.rnd(0.9f, 1.05f));
            }
            STYLES.add(b.out); }
        // 9 queue de cheval : cheveux tirés, élastique et queue qui tombe dans le dos
        { B b = new B(99); b.cap();
            b.box(-4.85f, -8.4f, -3.6f, 0.4f, 5.0f, 8.2f, 0.9f); b.box(4.45f, -8.4f, -3.6f, 0.4f, 5.0f, 8.2f, 0.9f);
            b.box(-4.6f, -8.4f, 4.45f, 9.2f, 5.5f, 0.4f, 0.9f);
            b.raw(-12f, -0.9f, -4.4f, 4.7f, 1.8f, 1.4f, 1.6f, 0, 0, 0, 0.55f);                     // élastique
            for (int i = 0; i < 5; i++) b.raw(-12f, -1.3f + b.rnd(-0.2f, 0.2f), -3.2f + i * 1.9f, 5.0f + i * 0.35f, 2.6f - i * 0.25f, 2.2f, 1.8f, 0.18f, 0, b.rnd(-0.08f, 0.08f), b.rnd(0.88f, 1.04f));
            STYLES.add(b.out); }
        // 10 dégradé : dessus fourni, côtés très courts
        { B b = new B(1010); b.cap();
            for (int i = 0; i < 7; i++) b.raw(-12f, -3.6f + i * 1.05f, -9.6f + b.rnd(0, 0.4f), -4.6f + b.rnd(0, 1f), 1.15f, 1.4f, 3.0f, b.rnd(-0.4f, -0.15f), 0, b.rnd(-0.15f, 0.15f), b.rnd(0.9f, 1.05f));
            STYLES.add(b.out); }
        // 11 tresses : fines nattes qui pendent tout autour, perles au bout
        { B b = new B(1111); b.cap();
            for (int i = 0; i < 22; i++) {
                float a = (float) (-Math.PI * 0.05 + i / 21.0 * Math.PI * 1.1);
                float cx = (float) Math.cos(a), cz = (float) Math.sin(a), k = Math.max(Math.abs(cx), Math.abs(cz));
                float x = cx / k * (HAT_R + 0.1f), z = cz / k * (HAT_R + 0.1f);
                if (z < -3.2f) continue;                                    // visage dégagé
                float len = (z > 2 ? 14f : 10f) + b.rnd(-1.2f, 1.2f);
                for (float y = -8f; y < -8f + len; y += 1.1f) b.raw(y, x - 0.4f, y, z - 0.4f, 0.8f, 1.15f, 0.8f, 0, b.rnd(-0.3f, 0.3f), 0, (int) (y * 2) % 2 == 0 ? 0.92f : 1.04f);
                b.raw(-12f, x - 0.5f, -8f + len, z - 0.5f, 1f, 0.8f, 1f, 0, 0, 0, 0.6f);
            }
            STYLES.add(b.out); }
        // 12 plaqué en arrière : cheveux lissés vers la nuque
        { B b = new B(1212); b.cap();
            b.box(-4.85f, -8.4f, -3.0f, 0.4f, 3.6f, 7.6f, 0.92f); b.box(4.45f, -8.4f, -3.0f, 0.4f, 3.6f, 7.6f, 0.92f);
            b.box(-4.6f, -8.4f, 4.45f, 9.2f, 6.0f, 0.5f, 0.92f);
            b.raw(-12f, -4.5f, -9.2f, -4.9f, 9.0f, 0.9f, 3.0f, -0.25f, 0, 0, 1.04f);           // volume au-dessus du front
            STYLES.add(b.out); }
        // 13 long, frange sur le côté : mèche oblique sur le front, les cheveux tombent quand même
        { B b = new B(1313); b.cap(); b.sweep(1);
            b.side(-1, -3.6f, 11f, 1f, true); b.side(1, -3.6f, 11f, 1f, false); b.back(16f, 1.4f);
            STYLES.add(b.out); }
        // 14 carré plongeant : court derrière, plus long devant
        { B b = new B(1414); b.cap(); b.fringe(1.0f, 0.3f);
            b.side(-1, -4.3f, 8.0f, 0.3f, false); b.side(1, -4.3f, 8.0f, 0.3f, false); b.back(6.0f, 0.3f);
            STYLES.add(b.out); }
        // 15 afro : grosse masse ronde de petites boucles
        { B b = new B(1515); b.cap(); b.curls(60, 90, 2.2f, -2.5f, 1.4f, 2.0f); STYLES.add(b.out); }
        // 16 ondulé : long, mèches légèrement décalées
        { B b = new B(1616); b.cap(); b.fringe(1.2f, 0.6f);
            b.side(-1, -3.8f, 10f, 1.4f, false); b.side(1, -3.8f, 10f, 1.4f, false); b.back(14f, 2.2f);
            b.curls(0, 24, 0.5f, -2f, 1.0f, 1.4f);
            STYLES.add(b.out); }
        // 17 couettes : deux queues sur les côtés
        { B b = new B(1717); b.cap(); b.fringe(1.4f, 0.4f);
            b.box(-4.6f, -8.4f, 4.45f, 9.2f, 6.0f, 0.4f, 0.9f);
            for (int sx = -1; sx <= 1; sx += 2) {
                b.raw(-12f, sx * 5.0f - 0.7f, -6.2f, 1.2f, 1.4f, 1.4f, 1.4f, 0, 0, 0, 0.55f);
                for (int i = 0; i < 4; i++) b.raw(-12f, sx * (5.4f + i * 0.25f) - 1.0f, -5.4f + i * 1.7f, 0.9f, 2.0f - i * 0.2f, 1.9f, 2.0f - i * 0.2f, 0, 0, sx * 0.15f, b.rnd(0.9f, 1.04f));
            }
            STYLES.add(b.out); }
        // 18 undercut : côtés rasés, long dessus rabattu sur un côté
        { B b = new B(1818); b.cap();
            b.raw(-12f, -4.4f, -9.6f, -4.9f, 8.8f, 1.2f, 9.2f, 0, 0, -0.08f, 1.04f);
            b.raw(-12f, 3.2f, -8.9f, -4.9f, 1.6f, 3.0f, 9.0f, 0, 0, 0.35f, 0.98f);
            STYLES.add(b.out); }
        // 19 mulet : court devant et sur les côtés, long sur la nuque
        { B b = new B(1919); b.cap(); b.fringe(1.0f, 0.4f);
            b.box(-4.85f, -8.4f, -3.8f, 0.4f, 3.6f, 8.4f, 0.92f); b.box(4.45f, -8.4f, -3.8f, 0.4f, 3.6f, 8.4f, 0.92f);
            b.back(11f, 1.2f);
            STYLES.add(b.out); }
        // 20 pixie : très court, longue mèche balayée sur le front
        { B b = new B(2020); b.cap(); b.sweep(-1);
            b.box(-4.85f, -8.4f, -3.8f, 0.4f, 3.0f, 8.4f, 0.92f); b.box(4.45f, -8.4f, -3.8f, 0.4f, 3.0f, 8.4f, 0.92f);
            b.box(-4.6f, -8.4f, 4.45f, 9.2f, 4.0f, 0.5f, 0.92f);
            STYLES.add(b.out); }
        // 21 demi-queue : cheveux longs lâchés, petite queue sur le haut de l'arrière
        { B b = new B(2121); b.cap(); b.fringe(1.2f, 0.5f);
            b.side(-1, -3.6f, 10f, 1f, true); b.side(1, -3.6f, 10f, 1f, true); b.back(15f, 1.2f);
            b.raw(-12f, -0.8f, -6.2f, 5.2f, 1.6f, 1.2f, 1.2f, 0, 0, 0, 0.55f);
            for (int i = 0; i < 3; i++) b.raw(-12f, -1.1f, -5.2f + i * 1.6f, 5.6f + i * 0.3f, 2.2f - i * 0.3f, 1.8f, 1.4f, 0.2f, 0, 0, b.rnd(0.9f, 1.04f));
            STYLES.add(b.out); }
        // 22 locks : grosses mèches roulées qui tombent tout autour
        { B b = new B(2222); b.cap();
            for (int i = 0; i < 16; i++) {
                float a = (float) (-Math.PI * 0.05 + i / 15.0 * Math.PI * 1.1);
                float cx = (float) Math.cos(a), cz = (float) Math.sin(a), k = Math.max(Math.abs(cx), Math.abs(cz));
                float x = cx / k * (HAT_R + 0.2f), z = cz / k * (HAT_R + 0.2f);
                if (z < -3.2f) continue;                                    // visage dégagé
                float len = (z > 2 ? 15f : 10.5f) + b.rnd(-1.5f, 1.5f);
                for (float y = -8f; y < -8f + len; y += 1.6f) b.raw(y, x - 0.65f, y, z - 0.65f, 1.3f, 1.7f, 1.3f, 0, b.rnd(-0.4f, 0.4f), 0, b.rnd(0.86f, 1.04f));
            }
            STYLES.add(b.out); }
        // 23 très long : jusqu'en bas du dos
        { B b = new B(2323); b.cap(); b.fringe(1.0f, 0.4f);
            b.side(-1, -3.6f, 12f, 1.2f, true); b.side(1, -3.6f, 12f, 1.2f, true); b.back(24f, 1.8f);
            STYLES.add(b.out); }
    }

    private static final java.util.Map<String, Float> HAT_BOTTOM = new java.util.HashMap<>();

    /** Jusqu'où descend un couvre-chef sur la tête : dernière rangée opaque de sa texture (faces avant/côtés/arrière). */
    private static float hatBottom(String id) {
        if (id == null || id.isEmpty()) return 0.5f;
        return HAT_BOTTOM.computeIfAbsent(id, k -> {
            try (var in = net.minecraft.client.Minecraft.getInstance().getResourceManager()
                    .open(new ResourceLocation(PersoManager.MODID, "textures/clothing/" + ClothingLayer.fabricFile(k) + ".png"));
                 var img = com.mojang.blaze3d.platform.NativeImage.read(in)) {
                float sc = img.getWidth() / 64f; // 32 px (qualité Très basse) à 512 px
                int last = -1, w = Math.round(32 * sc), rows = Math.max(1, Math.round(sc));
                for (int row = 0; row < 8; row++)
                    for (int x = 0; x < w && last < row; x++)
                        for (int sy = 0; sy < rows; sy++)
                            if ((img.getPixelRGBA(x, (int) ((8 + row) * sc) + sy) >>> 24) > 40) { last = row; break; }
                return last < 0 ? -99f : -8f + last + 1f;
            } catch (Exception e) {
                return 0.5f;
            }
        });
    }

    public HairLayer(RenderLayerParent<T, M> parent) { super(parent); }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, T p, float limbSwing,
                       float limbSwingAmount, float partial, float age, float headYaw, float headPitch) {
        if (p.isInvisible()) return;
        CharacterData d = CharacterStore.of(p);
        if (d == null || d.headMode != 1 || d.hairStyle <= 0 || d.hairStyle >= STYLES.size()) return;
        String hatId = ClothingLayer.wornId(p, d, ClothingSlot.HEAD);
        boolean hat = hatId != null && !hatId.isEmpty() && !com.persomanager.clothing.ClothingItem.stowed(com.persomanager.clothing.Clothes.worn(p, ClothingSlot.HEAD));
        float cut = hat ? hatBottom(hatId) : -99f;
        if (!hat && !p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty()) cut = 0.5f; // casque/armure : toute la tête
        if (ClothingLayer.hoodUp(p)) cut = HOOD;

        M m = getParentModel();
        if (!m.head.visible && !m.head.skipDraw) return;
        draw(ps, buffers, light, LivingEntityRenderer.getOverlayCoords(p, 0f), m.head, d.hairStyle, d.hairColor, cut);
    }

    /** Dessine la coiffure {@code style} accrochée à {@code head} (aussi utilisé par les vignettes du menu des coupes). */
    static void draw(PoseStack ps, MultiBufferSource buffers, int light, int overlay, ModelPart head, int style, int color, float cut) {
        if (style <= 0 || style >= STYLES.size()) return;
        int c = color < 0 ? 0x3B2A20 : color;
        float r = ((c >> 16) & 255) / 255f, g = ((c >> 8) & 255) / 255f, b = (c & 255) / 255f;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEX));
        // repère de la tête appliqué une fois (comme les calques de visage de Smooth Player Animations) ; les mèches gardent
        // une pose neutre, sinon SPA les prend pour un casque et les redéforme à sa façon
        ps.pushPose();
        head.translateAndRotate(ps);
        for (Piece pc : STYLES.get(style)) {
            if (cut == HOOD ? !pc.front : pc.yTop < cut) continue;
            ModelPart part = pc.part;
            part.resetPose();
            float k = pc.shade;
            part.render(ps, vc, light, overlay, Math.min(1, r * k), Math.min(1, g * k), Math.min(1, b * k), 1f);
        }
        ps.popPose();
    }
}

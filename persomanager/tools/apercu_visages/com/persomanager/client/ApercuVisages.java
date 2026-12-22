package com.persomanager.client;

import com.persomanager.CharacterData;

import java.io.File;
import java.util.function.BiConsumer;

/** Images des visages sans lancer Minecraft : tous les choix, des personnages variés, de près et à la taille vue en jeu. Mesure aussi le temps de dessin. */
public final class ApercuVisages {
    static CharacterData who(String sex, int skin, int hair, int color, int eyes) {
        CharacterData d = new CharacterData();
        d.sex = sex; d.headMode = 1; d.base = 1; d.skinColor = skin; d.hairStyle = hair; d.hairColor = color; d.eyeColor = eyes;
        return d;
    }

    static void head(CharacterData d, float yaw, int x, int y, int s) {
        ApercuCheveux.cell(x, y, s, s);
        ApercuCheveux.head(d, yaw, true, 4, x + s / 2f, y + s * 0.53f, s * 1.45f);
        com.mojang.blaze3d.vertex.PoseStack ps = new com.mojang.blaze3d.vertex.PoseStack();
        ps.scale(1, -1, -1);
        ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(yaw));
        ps.translate(0, 4 / 16f, 0);
        HairLayer.draw(ps, ApercuCheveux.source(x + s / 2f, y + s * 0.53f, s * 1.45f), 15728880, 0, ApercuCheveux.model(0, false, 64).head, d.hairStyle, d.hairColor, -99f);
    }

    static final int[] SKIN = {0xFFE3D0, 0xE8B894, 0xC68A5C, 0x8D5A3B, 0x5A3825};

    static CharacterData[] cast() {
        CharacterData[] c = {
                who("F", 0xF3C9A8, 5, 0x6A4A32, 0x3E7D3A), who("M", 0xE8B894, 10, 0x3B2A20, 0x5A3A22), who("F", 0x8D5A3B, 15, 0x1C1A1A, 0x2A1A12), who("M", 0x6E4430, 2, 0x1C1A1A, 0x5A3A22),
                who("F", 0xFFE3D0, 3, 0xC2502A, 0x4A7BB5), who("M", 0xFFE3D0, 13, 0xE0C27A, 0x8EC5E8), who("F", 0xC68A5C, 16, 0x3B2A20, 0xB0782A), who("M", 0xC68A5C, 12, 0x1C1A1A, 0x2A1A12),
                who("F", 0xE8B894, 14, 0x1C1A1A, 0x2A1A12), who("M", 0xF3C9A8, 1, 0x9A9A9A, 0x8A939B), who("F", 0x3F271A, 22, 0x1C1A1A, 0x5A3A22), who("M", 0xD9A07A, 6, 0x6A4A32, 0x3E7D3A)};
        int[][] f = { // yeux, taille, sourcils, nez, bouche, barbe, signes
                {0, 2, 2, 5, 1, 0, 0}, {0, 2, 1, 1, 0, 3, 0}, {4, 2, 2, 2, 6, 0, 2}, {0, 2, 1, 2, 1, 4, 0}, {1, 3, 0, 3, 2, 0, 1}, {2, 2, 3, 4, 7, 1, 0},
                {6, 2, 2, 5, 3, 0, 0}, {2, 2, 4, 1, 5, 2, 3}, {0, 2, 3, 0, 4, 0, 0}, {3, 2, 4, 4, 8, 5, 0}, {4, 3, 2, 2, 10, 0, 4}, {8, 2, 1, 1, 10, 1, 4}};
        for (int i = 0; i < c.length; i++) { c[i].eyeShape = f[i][0]; c[i].eyeSize = f[i][1]; c[i].brows = f[i][2]; c[i].nose = f[i][3]; c[i].mouth = f[i][4]; c[i].beard = f[i][5]; c[i].marks = f[i][6]; }
        return c;
    }

    static void row(int y, String title, String[] names, int s, java.util.List<Object[]> labels, BiConsumer<CharacterData, Integer> set) {
        labels.add(new Object[]{title, 6, y + 16});
        for (int i = 0; i < names.length; i++) {
            CharacterData d = who(i % 2 == 0 ? "F" : "M", SKIN[i % 3], 0, 0x3B2A20, new int[]{0x3E7D3A, 0x4A7BB5, 0x5A3A22}[i % 3]);
            if (title.equals("Barbe")) d.sex = "M";
            set.accept(d, i);
            head(d, title.equals("Bijoux") ? 40 : 0, i * s, y + 20, s);
            labels.add(new Object[]{names[i], i * s + 6, y + s + 18});
        }
    }

    public static void main(String[] a) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.SharedConstants.CHECK_DATA_FIXER_SCHEMA = false;
        net.minecraft.server.Bootstrap.bootStrap();
        ApercuCheveux.assets = new File(a[0]);
        File dir = new File(a[1]);
        dir.mkdirs();

        CharacterData[] c = cast();
        int s = 300;
        ApercuCheveux.canvas(s * 6, s * 2 + 170);
        for (int i = 0; i < 12; i++) {
            head(c[i], i % 3 == 2 ? 25 : 0, i % 6 * s, i / 6 * s, s);
            head(c[i], 20, i * 150 + 40, s * 2 + 10, 70);
            head(c[i], 20, i * 150 + 60, s * 2 + 100, 34); // à une dizaine de blocs
        }
        ApercuCheveux.save(new File(dir, "personnages.png"), g -> {});

        java.util.List<Object[]> l = new java.util.ArrayList<>();
        s = 170;
        int h = s + 26;
        ApercuCheveux.canvas(s * 14, h * 10);
        row(0, "Yeux", FaceBuilder.EYE_NAMES, s, l, (d, i) -> d.eyeShape = i);
        row(h, "Sourcils", FaceBuilder.BROW_NAMES, s, l, (d, i) -> d.brows = i);
        row(h * 2, "Nez", FaceBuilder.NOSE_NAMES, s, l, (d, i) -> d.nose = i);
        row(h * 3, "Bouche", FaceBuilder.MOUTH_NAMES, s, l, (d, i) -> d.mouth = i);
        row(h * 4, "Barbe", FaceBuilder.BEARD_NAMES, s, l, (d, i) -> { d.beard = i; d.hairStyle = 1; });
        row(h * 5, "Signes", FaceBuilder.MARK_NAMES, s, l, (d, i) -> d.marks = i);
        row(h * 6, "Réglages extrêmes", new String[]{"Yeux très petits", "Yeux très grands", "Yeux hauts", "Yeux bas", "Serrés", "Écartés", "Bouche haute", "Bouche basse", "Bouche petite", "Bouche grande", "Tout serré"}, s, l, (d, i) -> {
            switch (i) {
                case 0 -> d.eyeSize = 0; case 1 -> d.eyeSize = 4; case 2 -> d.eyeY = 0; case 3 -> d.eyeY = 8; case 4 -> d.eyeGap = 0; case 5 -> d.eyeGap = 6;
                case 6 -> d.mouthY = 0; case 7 -> d.mouthY = 5; case 8 -> d.mouthSize = 0; case 9 -> { d.mouthSize = 4; d.mouth = 10; } default -> { d.eyeY = 8; d.mouthY = 0; d.noseY = 0; d.eyeSize = 4; d.eyeGap = 0; }
            }
        });
        row(h * 7, "Maquillage", FaceBuilder.MAKEUP_NAMES, s, l, (d, i) -> { d.sex = "F"; d.makeup = i; });
        row(h * 8, "Bijoux", FaceBuilder.JEWEL_NAMES, s, l, (d, i) -> { d.jewel = i; d.hairStyle = 2; });
        row(h * 9, "Âge, couleurs", new String[]{"Jeune", "Adulte", "Mûr", "Âgé", "Âgée", "Yeux vairons", "Lèvres prune", "Barbe rousse"}, s, l, (d, i) -> {
            if (i < 4) { d.age = i; d.sex = "M"; } else if (i == 4) { d.age = 3; d.sex = "F"; } else if (i == 5) d.eyeColor2 = 0x3E8AD0; else if (i == 6) d.lipColor = 0x7A3A90; else { d.beard = 3; d.beardColor = 0xC2502A; }
        });
        ApercuCheveux.save(new File(dir, "choix.png"), g -> { g.setFont(g.getFont().deriveFont(12f)); for (Object[] o : l) g.drawString((String) o[0], (int) o[1], (int) o[2]); });

        ApercuCheveux.canvas(1500, 1000); // côtés : oreilles et barbes
        for (int i = 0; i < 10; i++) { CharacterData d = who("M", SKIN[i % 5], new int[]{0, 1, 10, 2, 8}[i % 5], 0x6A4A32, 0x4A7BB5); d.beard = i; d.jewel = i % 3; head(d, i < 5 ? 60 : 90, i % 5 * 300, i / 5 * 300, 300); head(d, -60, i * 150, 640, 150); }
        ApercuCheveux.save(new File(dir, "profils.png"), g -> {});

        // ce que la carte graphique affiche selon la distance : version simple (256, 128, 64) puis fine (512, 256, 128, 64)
        ApercuCheveux.canvas(12 * 150, 7 * 150);
        for (int k = 0; k < 7; k++) {
            ApercuCheveux.FINE = k < 3 ? 1 : 2; ApercuCheveux.LEVEL = k < 3 ? k : k - 3;
            ApercuCheveux.SKINS.clear();
            for (int i = 0; i < 12; i++) { c[i].jewel = i % 8; head(c[i], i % 2 * 40, i * 150, k * 150, 150); }
        }
        ApercuCheveux.save(new File(dir, "distances.png"), g -> {});

        BodyShape fit = new BodyShape(0.8f, 0.8f, 0.8f, 0.8f, 0.8f, 0, 0.5f, false, 0); // muscles : le cas le plus long
        for (int fine = 1; fine <= 2; fine++) for (int pass = 0; pass < 3; pass++) {
            long t = System.nanoTime(), max = 0;
            for (int i = 0; i < 120; i++) {
                long u = System.nanoTime();
                for (com.mojang.blaze3d.platform.NativeImage n : SkinTexture.levels(SkinTinter.paint(null, c[i % 12], false, fit, fine))) n.close();
                max = Math.max(max, System.nanoTime() - u);
            }
            if (pass == 2) System.out.printf("Texture complète (corps musclé, visage, versions réduites), finesse %d : %.2f ms, au pire %.2f ms%n", fine, (System.nanoTime() - t) / 120e6, max / 1e6);
        }
        System.exit(0);
    }
}

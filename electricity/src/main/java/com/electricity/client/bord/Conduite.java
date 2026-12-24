package com.electricity.client.bord;

import com.electricity.ElectricityMod;
import com.electricity.bord.CommandeEntity;
import com.electricity.bord.Element;
import com.electricity.bord.Navire;
import com.electricity.client.ElectricityClient;
import com.electricity.client.Paint;
import com.mojang.blaze3d.vertex.PoseStack;
import fr.lapapeterie.qualityoflife.client.Champ;
import java.util.LinkedHashSet;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Pilotage : un clic sur le volant fait glisser la caméra au poste, la main gauche prend le volant et la droite la manette.
 * Toutes les positions sont gardées dans le repère du bateau, converties à l'image affichée : rien ne tremble quand il avance.
 */
public final class Conduite {
    private static final double ENTREE = 0.85, SORTIE = 0.45;
    /** Œil du pilote, en pixels du volant : un pas en arrière, un peu au-dessus. */
    private static final double RECUL = -15.5, HAUTEUR = 19.5;
    static final Set<CommandeEntity> COMMANDES = new LinkedHashSet<>();

    /** Volant tenu, et volant que l'on quitte (retour de la caméra). */
    private static BlockPos barre, quitte;
    private static long debut, fin;
    private static Vec3 oeilAvant, piedsAvant, regardFin;
    private static float yawAvant, pitchAvant;
    private static int touches, envoyees, ticks, absence;
    /** Prise de la main sur le volant : angle de la jante sous la main au repos, et changement de prise en cours. */
    private static final Prise GAUCHE = new Prise(155), DROITE = new Prise(25);
    /** Pendant le dessin de nos mains, la pose de pilote vue de l'extérieur ne s'applique pas. */
    private static boolean dessine;
    private static int peau = -1;

    private Conduite() {}

    public static boolean active() { return barre != null; }

    private static CommandeEntity volant(BlockPos p) { return p != null && Minecraft.getInstance().level != null && Minecraft.getInstance().level.getBlockEntity(p) instanceof CommandeEntity c && c.element() == Element.VOLANT ? c : null; }

    // ---------------------------------------------------------------- repères

    /** Pixels du modèle (face au nord) vers les coordonnées du bloc, dans le repère du bateau. */
    static Vec3 local(CommandeEntity c, double x, double y, double z) {
        Direction f = c.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        double a = x / 16 - 0.5, b = z / 16 - 0.5;
        double[] r = switch (f) {
            case SOUTH -> new double[]{-a, -b};
            case EAST -> new double[]{-b, a};
            case WEST -> new double[]{b, -a};
            default -> new double[]{a, b};
        };
        BlockPos p = c.getBlockPos();
        return new Vec3(p.getX() + 0.5 + r[0], p.getY() + y / 16, p.getZ() + 0.5 + r[1]);
    }

    static Vec3 local(CommandeEntity c, Vec3 v) { return local(c, v.x, v.y, v.z); }

    private static double doux(double t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * t * (t * (6 * t - 15) + 10);
    }

    // ---------------------------------------------------------------- prendre et lâcher la barre

    static void prend(BlockPos p) {
        Minecraft mc = Minecraft.getInstance();
        if (barre != null) {
            lache();
            return;
        }
        CommandeEntity c = volant(p);
        LocalPlayer j = mc.player;
        if (c == null || j == null) return;
        barre = p.immutable();
        quitte = null;
        debut = System.nanoTime();
        touches = 0;
        envoyees = -1;
        absence = 0;
        oeilAvant = Navire.bloc(mc.level, p, mc.gameRenderer.getMainCamera().getPosition());
        piedsAvant = Navire.bloc(mc.level, p, j.position());
        yawAvant = j.getYRot();
        pitchAvant = j.getXRot();
        peau = -1;
        GAUCHE.lache();
        DROITE.lache();
        // Le regard finit entre le haut du volant et les autres commandes : la mer devant, l'écran et la manette en vue.
        double x = 0;
        int n = 1;
        for (CommandeEntity o : voisines(c)) if (o.element() == Element.ECRAN || o.element() == Element.GAZ) {
            x += droite(c, o);
            n++;
        }
        regardFin = local(c, 8 - 16 * Mth.clamp(x / n, -0.45, 0.45), 12.5, 8);
        CommandeEntity g = manette(c);
        if (g == null) j.displayClientMessage(net.minecraft.network.chat.Component.literal("Pose une manette des gaz à côté du volant pour l'avoir en main"), true);
    }

    /** Décalage d'une commande vers la droite du pilote, en blocs. */
    private static double droite(CommandeEntity volant, CommandeEntity o) {
        Vec3 d = local(volant, 0, 8, 8).subtract(local(volant, 16, 8, 8));
        return Vec3.atCenterOf(o.getBlockPos()).subtract(Vec3.atCenterOf(volant.getBlockPos())).dot(d);
    }

    private static java.util.List<CommandeEntity> voisines(CommandeEntity c) {
        return COMMANDES.stream().filter(o -> o != c && !o.isRemoved() && o.lien().numero == c.lien().numero && o.getBlockPos().closerThan(c.getBlockPos(), 2.9)).toList();
    }

    private static CommandeEntity manette(CommandeEntity c) {
        return voisines(c).stream().filter(o -> o.element() == Element.GAZ).min(java.util.Comparator.comparingDouble(o -> o.getBlockPos().distSqr(c.getBlockPos()))).orElse(null);
    }

    static void lache() {
        if (barre == null) return;
        CompoundTag t = new CompoundTag();
        t.putString("op", "pilote");
        t.putLong("pos", barre.asLong());
        ElectricityClient.send("bord", t);
        quitte = barre;
        barre = null;
        fin = System.nanoTime();
    }

    static void oublie() {
        barre = quitte = null;
        COMMANDES.clear();
    }

    /** Les touches de marche commandent le bateau ; le joueur reste à la barre. */
    public static void touches(Input i) {
        if (barre == null) return;
        if (i.shiftKeyDown) {
            lache();
            i.shiftKeyDown = false;
            return;
        }
        touches = (i.up ? 1 : 0) | (i.down ? 2 : 0) | (i.left ? 4 : 0) | (i.right ? 8 : 0);
        i.up = i.down = i.left = i.right = i.jumping = false;
        i.forwardImpulse = i.leftImpulse = 0;
    }

    static void tick(Minecraft mc) {
        COMMANDES.removeIf(CommandeEntity::isRemoved);
        if (barre == null) return;
        ticks++;
        CommandeEntity c = volant(barre);
        if (c == null || mc.player.isDeadOrDying()) {
            barre = null;
            return;
        }
        BordClient.Etat e = BordClient.etat(c);
        // Le serveur a donné la barre à un autre, ou l'a reprise.
        absence = e == null || e.pilote != mc.player.getId() ? absence + 1 : 0;
        if (absence > 30) {
            quitte = barre;
            barre = null;
            fin = System.nanoTime();
            return;
        }
        corps(mc, c);
        if (touches == envoyees && ticks % 10 != 0) return;
        envoyees = touches;
        CompoundTag t = new CompoundTag();
        t.putString("op", "pilote");
        t.putLong("pos", barre.asLong());
        t.putBoolean("on", true);
        t.putInt("k", touches);
        ElectricityClient.send("bord", t);
    }

    /** Le joueur lui-même se place derrière le volant, s'il y a la place : les autres le voient au poste. */
    private static void corps(Minecraft mc, CommandeEntity c) {
        LocalPlayer j = mc.player;
        if (j.isPassenger()) return;
        Vec3 but = local(c, 8, 0, -12);
        but = new Vec3(but.x, piedsAvant.y, but.z);
        BlockPos b = BlockPos.containing(but.x, but.y + 0.05, but.z);
        for (int i = 0; i < 2; i++) if (!mc.level.getBlockState(b.above(i)).getCollisionShape(mc.level, b.above(i)).isEmpty()) but = piedsAvant;
        double t = doux((System.nanoTime() - debut) / 1e9 / ENTREE);
        Vec3 p = Navire.monde(mc.level, barre, piedsAvant.lerp(but, t));
        j.setPos(p.x, p.y, p.z);
        j.setDeltaMovement(Vec3.ZERO);
        j.fallDistance = 0;
    }

    // ---------------------------------------------------------------- caméra

    /** Position de la caméra à cette image, ou null si elle reste celle du jeu. */
    public static Vec3 camera(Vec3 jeu) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !mc.options.getCameraType().isFirstPerson()) return null;
        CommandeEntity c = volant(barre != null ? barre : quitte);
        if (c == null) return null;
        BlockPos p = c.getBlockPos();
        Vec3 poste = local(c, 8, HAUTEUR, RECUL);
        if (barre != null) {
            double t = doux((System.nanoTime() - debut) / 1e9 / ENTREE);
            // Un léger arc : on se redresse en s'installant.
            return Navire.monde(mc.level, p, oeilAvant.lerp(poste, t).add(0, 0.08 * Math.sin(Math.PI * t), 0));
        }
        double t = (System.nanoTime() - fin) / 1e9 / SORTIE;
        if (t >= 1) {
            quitte = null;
            return null;
        }
        return Navire.monde(mc.level, p, poste).lerp(jeu, doux(t));
    }

    /** Une fois par image, avant la caméra : le regard se pose sur les commandes. Ensuite il est libre, et Valkyrien Skies le tourne avec le bateau. */
    static void regarde() {
        Minecraft mc = Minecraft.getInstance();
        CommandeEntity c = volant(barre);
        LocalPlayer j = mc.player;
        if (c == null || j == null) return;
        double t = (System.nanoTime() - debut) / 1e9 / ENTREE;
        if (t < 1) {
            Vec3 d = Navire.monde(mc.level, barre, regardFin).subtract(Navire.monde(mc.level, barre, local(c, 8, HAUTEUR, RECUL)));
            float y = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), x = (float) Math.toDegrees(-Math.atan2(d.y, Math.hypot(d.x, d.z))), k = (float) doux(t);
            tourne(j, yawAvant + Mth.wrapDegrees(y - yawAvant) * k, pitchAvant + (x - pitchAvant) * k);
        }
    }

    private static void tourne(LocalPlayer j, float yaw, float pitch) {
        float a = yaw - j.getYRot(), b = pitch - j.getXRot();
        j.setYRot(yaw);
        j.setXRot(pitch);
        j.yRotO += a;
        j.xRotO += b;
        j.yHeadRot = yaw;
    }

    /** La caméra n'est plus dans les yeux du joueur : la commande visée se cherche depuis elle. */
    public static void vise() {
        Minecraft mc = Minecraft.getInstance();
        CommandeEntity c = volant(barre);
        if (c == null) return;
        CommandeEntity mieux = null;
        double pres = 3.2;
        java.util.List<CommandeEntity> l = new java.util.ArrayList<>(voisines(c));
        l.add(c);
        for (CommandeEntity o : l) {
            double[] p = BordClient.regard(o.getBlockPos(), o.element());
            if (p == null || Math.abs(p[0]) > 7.6 || Math.abs(p[1]) > 6.4) continue;
            Vec3 s = local(o, o.element().o.add(o.element().u.scale(p[0])).add(o.element().v.scale(p[1])));
            double d = Navire.monde(mc.level, o.getBlockPos(), s).distanceTo(mc.gameRenderer.getMainCamera().getPosition());
            if (d >= pres) continue;
            pres = d;
            mieux = o;
        }
        mc.crosshairPickEntity = null;
        mc.hitResult = mieux != null ? new BlockHitResult(Vec3.atCenterOf(mieux.getBlockPos()), mieux.getBlockState().getValue(HorizontalDirectionalBlock.FACING), mieux.getBlockPos(), false)
                : BlockHitResult.miss(mc.player.getEyePosition(), Direction.UP, mc.player.blockPosition());
    }

    // ---------------------------------------------------------------- mains

    /** Main sur la jante : elle tourne avec le volant, puis change de prise quand le bras arrive au bout. */
    private static final class Prise {
        private static final double COURSE = 62, DUREE = 0.26;
        private final double repos;
        private double decalage, de, vers;
        private long change;
        private boolean tient;

        Prise(double repos) { this.repos = repos; }

        void lache() {
            tient = false;
            change = 0;
        }

        /** @return angle sur la jante (degrés, sens contraire des aiguilles) et recul de la main */
        double[] place(double volant) {
            long now = System.nanoTime();
            if (!tient) {
                tient = true;
                decalage = -volant;
            }
            double a = volant + decalage;
            if (change != 0) {
                double t = (now - change) / 1e9 / DUREE;
                if (t < 1) {
                    double k = doux(t);
                    return new double[]{repos + de + (vers - de) * k, Math.sin(Math.PI * t)};
                }
                change = 0;
                decalage = vers - volant;
                a = vers;
            }
            if (Math.abs(a) > COURSE) {
                de = a;
                vers = -Math.signum(a) * COURSE * 0.55;
                change = now;
            }
            return new double[]{repos + a, 0};
        }
    }

    static void dessineMains(WorldRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        CommandeEntity c = volant(barre != null ? barre : quitte);
        LocalPlayer j = mc.player;
        if (c == null || j == null || !mc.options.getCameraType().isFirstPerson() || ctx.consumers() == null || Champ.ombre() || !(mc.getEntityRenderDispatcher().getRenderer(j) instanceof PlayerRenderer r)) return;
        BordClient.Etat e = BordClient.etat(c);
        // Les mains arrivent dans la deuxième moitié du trajet, et repartent d'abord.
        double t = barre != null ? doux(((System.nanoTime() - debut) / 1e9 / ENTREE - 0.35) / 0.75) : 1 - doux((System.nanoTime() - fin) / 1e9 / (SORTIE * 0.6));
        if (t <= 0.001) return;
        CommandeEntity g = manette(c);
        // À gauche du volant, la manette va dans la main gauche : on ne croise pas les bras.
        boolean gaucher = g != null && droite(c, g) < -0.01;
        double volant = e == null ? 0 : -e.barreVue * 360 * BordClient.TOURS;
        if (peau == -1) peau = teint(j);
        dessine = true;
        try {
            main(ctx, c, r, j, gaucher ? levier(g, e) : jante(c, GAUCHE.place(volant), false), t, false);
            main(ctx, c, r, j, gaucher || g == null ? jante(c, DROITE.place(volant), true) : levier(g, e), t, true);
        } finally {
            dessine = false;
        }
    }

    /** Point tenu, et axe de la barre serrée (du pouce vers le petit doigt pour la main droite), dans le repère du bateau. */
    private record Appui(Vec3 point, Vec3 axe) {}

    private static Appui jante(CommandeEntity c, double[] p, boolean droite) {
        double a = Math.toRadians(p[0]);
        Element k = Element.VOLANT;
        Vec3 o = local(c, k.o), tangente = local(c, k.o.add(k.u.scale(-Math.sin(a))).add(k.v.scale(Math.cos(a)))).subtract(o).scale(16);
        // Le pouce reste vers le haut de la jante.
        return new Appui(local(c, k.o.add(k.u.scale(5.7 * Math.cos(a))).add(k.v.scale(5.7 * Math.sin(a))).add(k.n.scale(2.6 * p[1]))), tangente.scale(-1));
    }

    private static Appui levier(CommandeEntity g, BordClient.Etat e) {
        double a = Math.toRadians(e == null ? 0 : e.gazVu * BordClient.COURSE), h = 6.7;
        return new Appui(local(g, 8, 3.5 + h * Math.cos(a), 8.5 + h * Math.sin(a)), local(g, 0, 0, 0).subtract(local(g, 16, 0, 0)));
    }

    /** Couleur de la main sur l'image du joueur, avec la teinte choisie pour son personnage. */
    private static int teint(LocalPlayer j) {
        var d = com.persomanager.CharacterStore.get(j);
        if (d == null || !d.hasVisualChanges()) return peau(j.getSkinTextureLocation());
        var image = com.persomanager.client.SkinTinter.get(j.getUUID(), j.getSkinTextureLocation(), com.persomanager.client.SkinTinter.bare(j, d), d.female(), true);
        return peau(image != null ? image : j.getSkinTextureLocation());
    }

    private static int peau(net.minecraft.resources.ResourceLocation image) {
        var t = Minecraft.getInstance().getTextureManager().getTexture(image);
        t.bind();
        int w = org.lwjgl.opengl.GL11.glGetTexLevelParameteri(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, 0, org.lwjgl.opengl.GL11.GL_TEXTURE_WIDTH), h = org.lwjgl.opengl.GL11.glGetTexLevelParameteri(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, 0, org.lwjgl.opengl.GL11.GL_TEXTURE_HEIGHT);
        if (w < 64 || w > 1024 || h != w) return 0xD8A17F;
        try (var n = new com.mojang.blaze3d.platform.NativeImage(w, h, false)) {
            n.downloadTexture(0, false);
            int r = 0, g = 0, b = 0;
            for (int i = 0; i < 16; i++) {
                int p = n.getPixelRGBA((44 + i % 4) * w / 64, (28 + i / 4) * h / 64);
                r += p & 255;
                g += p >> 8 & 255;
                b += p >> 16 & 255;
            }
            return r / 16 << 16 | g / 16 << 8 | b / 16;
        }
    }

    private static PoseStack.Pose repere(PoseStack m, Vec3 o, Vec3 x, Vec3 y, Vec3 z) {
        m.pushPose();
        m.translate(o.x, o.y, o.z);
        Matrix3f r = new Matrix3f((float) x.x, (float) x.y, (float) x.z, (float) y.x, (float) y.y, (float) y.z, (float) z.x, (float) z.y, (float) z.z);
        m.last().pose().mul(new Matrix4f(r));
        m.last().normal().mul(r);
        return m.last();
    }

    /** Main fermée sur la commande, puis bras du joueur (sa peau, sa manche) du poignet jusqu'au coude, hors de l'image. */
    private static void main(WorldRenderContext ctx, CommandeEntity c, PlayerRenderer r, LocalPlayer j, Appui appui, double t, boolean droite) {
        Minecraft mc = Minecraft.getInstance();
        BlockPos p = c.getBlockPos();
        Vec3 cam = ctx.camera().getPosition(), x = local(c, 0, 0, 0).subtract(local(c, 16, 0, 0)), z = local(c, 0, 0, 16).subtract(local(c, 0, 0, 0));
        // Coudes en bas de l'image : ils restent liés au poste, pas au regard.
        Vec3 poste = local(c, 8, HAUTEUR, RECUL), coude = poste.add(x.scale(droite ? 0.46 : -0.40)).add(0, -0.74, 0).add(z.scale(0.16)), repos = coude.add(0, -0.25, 0).add(z.scale(0.45));
        Vec3 prise = Navire.monde(mc.level, p, repos.lerp(appui.point, t)).subtract(cam), e = Navire.monde(mc.level, p, coude).subtract(cam);
        Vec3 ax = Navire.dirMonde(mc.level, p, appui.axe).normalize();
        Vec3 arriere = e.subtract(prise);
        arriere = arriere.subtract(ax.scale(arriere.dot(ax))).normalize();
        // Le poignet accompagne le bras au lieu de rester à angle droit de la barre.
        Vec3 haut = arriere.cross(ax);
        int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(cam));
        PoseStack m = ctx.matrixStack();
        float k = 0.84F;
        repere(m, prise, ax, haut, arriere).pose().scale(k);
        Dessin.piece(m, ctx.consumers(), droite ? "helm_hand" : "helm_hand_g", "helm_hand", light, peau);
        m.popPose();

        Vec3 poignet = prise.add(arriere.scale(0.235)).add(haut.scale(0.012)), d = poignet.subtract(e);
        double longueur = d.length();
        d = d.scale(1 / longueur);
        Vec3 u = Navire.dirMonde(mc.level, p, x.scale(-1)), g = u.subtract(d.scale(u.dot(d))).normalize(), w = g.cross(d);
        float l = 0.40F, o = droite ? 6 / 16F : -6 / 16F;
        repere(m, e, g, d, w).pose().scale(l, (float) (longueur / 0.75), l).translate(o, 0, 0);
        if (droite) r.renderRightHand(m, ctx.consumers(), light, j);
        else r.renderLeftHand(m, ctx.consumers(), light, j);
        m.popPose();
    }

    /** Vu de l'extérieur : les deux bras tendus vers les commandes, qui suivent leurs mouvements. */
    public static void pose(HumanoidModel<?> m, LivingEntity j) {
        BordClient.Etat e = BordClient.pilote(j.getId());
        if (e == null || dessine) return;
        m.leftArm.xRot = -1.25F + 0.22F * (float) Math.sin(e.barreVue * 7.85);
        m.leftArm.yRot = 0.30F + 0.18F * (float) Math.cos(e.barreVue * 7.85);
        m.leftArm.zRot = 0;
        m.rightArm.xRot = -1.05F - 0.28F * e.gazVu;
        m.rightArm.yRot = 0.12F;
        m.rightArm.zRot = 0;
    }

    static void hud(net.minecraft.client.gui.GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        CommandeEntity c = volant(barre);
        if (c == null || mc.options.hideGui) return;
        BordClient.Etat e = BordClient.etat(c);
        if (e == null) return;
        // Avec un écran sous les yeux, seul un rappel des touches s'affiche, quelques secondes.
        boolean ecran = voisines(c).stream().anyMatch(o -> o.element() == Element.ECRAN);
        double age = (System.nanoTime() - debut) / 1e9;
        String alerte = !e.contact() ? "Moteurs coupés : appuie sur Contact" : e.a(8) ? "Ancre mouillée" : null;
        if (ecran && alerte == null && age > 6) return;
        float x = g.guiWidth() / 2F - 80, y = g.guiHeight() - 74;
        Paint.round(g, x, y, 160, 24, 8, 0xC0181B20);
        if (alerte != null) Paint.text(g, alerte, x + 80, y + 4.8F, 0.9F, 0xFFFFB020, 1);
        else {
            Paint.text(g, Math.round(Math.abs(e.kmhVu)) + " km/h", x + 9, y + 4, 1.1F, 0xFFF2F4F7, 0);
            Paint.text(g, e.gaz == 0 ? "Point mort" : (e.gaz > 0 ? "Avant " : "Arrière ") + Math.round(Math.abs(e.gaz) * 100) + " %", x + 151, y + 4.8F, 0.85F, 0xFFF2F4F7, 2);
        }
        var o = mc.options;
        String t = nom(o.keyUp) + " / " + nom(o.keyDown) + " : gaz   " + nom(o.keyLeft) + " / " + nom(o.keyRight) + " : volant   " + nom(o.keyShift) + " : lâcher";
        Paint.fit(g, t, x + 80, y + 15, 0.68F, 150, 0xFF9BA3AF, 1);
    }

    private static String nom(net.minecraft.client.KeyMapping k) { return k.getTranslatedKeyMessage().getString().toUpperCase(java.util.Locale.ROOT); }
}

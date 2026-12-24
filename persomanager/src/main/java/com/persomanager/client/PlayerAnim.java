package com.persomanager.client;

import com.cinematv.item.MicrophoneItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.UseAnim;

import java.util.HashMap;
import java.util.Map;

/**
 * Animations du personnage : repos, marche, course, accroupi, saut, chute, réception, échelle, assis, frappe, repas.
 * Les pieds suivent un trajet au sol et le genou se plie de ce qu'il faut pour les y amener ; les coudes suivent l'effort.
 * Tout est fondu d'un état à l'autre. Les poses particulières (arc, nage, élytres, emotes, sport, téléphone) gardent la main.
 */
public final class PlayerAnim {
    private PlayerAnim() {}

    /** Ce que fait le joueur à cet instant. Séparé de l'entité pour pouvoir être vérifié hors du jeu. */
    static final class Input {
        float limb, amount, age, bodyYaw, y, vy, attack, swim;
        /** Course en cours, 0 à 1 : tapis de course. -1 : selon le sprint. */
        float pace = -1;
        /** Assise ({@link com.cinematv.entity.SeatEntity}) : 0 = aucune ou simple chaise. {@code push} : avancement du pet, 0 à 1. */
        int seat;
        float push;
        boolean sprint, crouch, air, climb, ride, boat, fly, attackLeft, back, eat, drink, useLeft, off, porte, menotte;
        int id;
    }

    /** État lissé d'un joueur, d'une image à l'autre. */
    static final class State {
        long at;
        float run, air, crouch, climb, ride, boat, fly, fall, use, turn, step, own = 1, land, amount, porte, menotte;
        float yaw = Float.NaN;
        boolean wasAir;
        float fastest;
        float seat;
        final float[] sit = new float[Sitting.N];
    }

    private static final Map<Integer, State> STATES = new HashMap<>();

    /** Bras et jambes tels que posés ici, pour repérer ceux qu'un autre mod reprend ensuite (volant, arme, micro). */
    private static final float[] SET = new float[4];
    private static boolean live;
    /**
     * Dessin dans un menu. Le même joueur est aussi dessiné dans le monde, tourné autrement : sans état à part, chaque image
     * ressemblerait à un demi-tour et il ferait des pas sans fin.
     */
    public static boolean menu;

    private static ModelPart[] limbs(PlayerModel<?> m) { return new ModelPart[]{m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}; }

    /** Juste après la pose de Minecraft, avant celles des autres mods. */
    public static void apply(PlayerModel<?> m, LivingEntity e, float limb, float amount, float age) {
        ModelPart[] parts = limbs(m);
        for (ModelPart p : parts) Joints.bend(p, 0);
        // le modèle sert à tous les joueurs et Minecraft ne remet pas ces valeurs à zéro
        m.head.zRot = m.head.z = m.body.zRot = m.body.z = 0;
        m.rightLeg.x = -1.9f;
        m.leftLeg.x = 1.9f;
        live = age != 0; // 0 = bras de la vue à la 1re personne
        if (!live) return;
        Input in = read(m, e, limb, amount, age);
        State s = STATES.computeIfAbsent(menu ? -1 - e.getId() : e.getId(), k -> new State());
        long now = System.nanoTime();
        float dt = s.at == 0 || now - s.at > 500_000_000L ? 1 : (now - s.at) / 1e9f;
        s.at = now;
        if (STATES.size() > 300) STATES.values().removeIf(x -> now - x.at > 5_000_000_000L);
        if (!in.off) pose(m, in, s, dt);
        m.hat.copyFrom(m.head); // Minecraft l'a déjà copié, avant nos mouvements de tête
        for (int i = 0; i < 4; i++) SET[i] = parts[i].xRot;
    }

    /** Quand les autres mods ont posé le personnage : un membre qu'ils ont repris n'a pas notre pli. */
    public static void finish(PlayerModel<?> m, LivingEntity e) {
        if (!live) return;
        ModelPart[] parts = limbs(m);
        boolean mic = MicrophoneItem.talking(e);
        for (int i = 0; i < 4; i++) {
            ModelPart p = parts[i];
            if (p.xRot == SET[i]) continue;
            if (i > 1) Joints.bend(p, p.xRot < -1.2f ? 1.05f : 0);
            else if (mic) {
                p.xRot += 0.55f; // bras contre le corps, avant-bras relevé vers la bouche
                Joints.bend(p, -1.15f);
            } else Joints.bend(p, -0.12f);
        }
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);
        m.leftPants.copyFrom(m.leftLeg);
    }

    private static Input read(PlayerModel<?> m, LivingEntity e, float limb, float amount, float age) {
        Input in = new Input();
        in.id = e.getId();
        in.limb = limb;
        in.amount = amount;
        in.age = age;
        in.bodyYaw = e.yBodyRot;
        in.y = (float) Mth.lerp(Minecraft.getInstance().getFrameTime(), e.yo, e.getY());
        in.vy = (float) (e.getY() - e.yo);
        in.sprint = e.isSprinting();
        in.crouch = m.crouching;
        in.swim = m.swimAmount;
        in.ride = m.riding;
        in.boat = e.getVehicle() instanceof Boat;
        in.climb = e.onClimbable() && !e.onGround() && !m.riding;
        in.fly = e instanceof Player p && p.getAbilities().flying;
        in.air = !e.onGround() && !m.riding && !in.climb && !e.isInWater() && !in.fly;
        double dx = e.getX() - e.xo, dz = e.getZ() - e.zo, yaw = Math.toRadians(e.yBodyRot);
        in.back = -Math.sin(yaw) * dx + Math.cos(yaw) * dz < -0.02;
        in.attack = m.attackTime;
        in.attackLeft = (e.getMainArm() == HumanoidArm.LEFT) == (e.swingingArm != InteractionHand.OFF_HAND);
        if (e.isUsingItem()) {
            UseAnim use = e.getUseItem().getUseAnimation();
            in.eat = use == UseAnim.EAT;
            in.drink = use == UseAnim.DRINK;
            in.useLeft = (e.getMainArm() == HumanoidArm.LEFT) == (e.getUsedItemHand() != InteractionHand.OFF_HAND);
        }
        float[] tread = com.minephone.skills.client.GymAnim.tread(e);
        if (tread != null) { // sur le tapis : la vraie marche et la vraie course, sans avancer
            in.limb = tread[0] / 0.6662f;
            in.amount = tread[1];
            in.pace = tread[2];
            in.air = in.crouch = in.back = false;
        }
        if (e.getVehicle() instanceof com.cinematv.entity.SeatEntity seat) {
            in.seat = seat.style();
            in.push = seat.push(Minecraft.getInstance().getFrameTime());
        }
        in.porte = com.minephone.sante.client.ClientSante.porte(e);
        in.menotte = com.minephone.justice.client.ClientJustice.menotte(e);
        if (menu) {
            in.amount = in.bodyYaw = in.vy = 0;
            in.pace = -1;
            in.sprint = in.air = in.climb = in.fly = in.back = false;
        }
        in.off = e.isSleeping() || e.isFallFlying() || e.isAutoSpinAttack() || e.getPose() == Pose.DYING || Emotes.playing(e);
        return in;
    }

    // ------------------------------------------------------------------ Outils

    private static float ease(float t) { t = Mth.clamp(t, 0, 1); return t * t * (3 - 2 * t); }

    private static float follow(float v, float to, float dt, float speed) { return v + (to - v) * (1 - (float) Math.exp(-dt * speed)); }

    private static void put(ModelPart p, float x, float y, float z, float w) {
        p.xRot = Mth.lerp(w, p.xRot, x);
        p.yRot = Mth.lerp(w, p.yRot, y);
        p.zRot = Mth.lerp(w, p.zRot, z);
    }

    // ------------------------------------------------------------------ Pose

    static void pose(PlayerModel<?> m, Input in, State s, float dt) {
        s.own = follow(s.own, 1 - Mth.clamp(in.swim, 0, 1), dt, 14);
        s.run = follow(s.run, in.pace >= 0 ? in.pace : in.sprint && !in.crouch ? 1 : 0, dt, 7);
        s.crouch = follow(s.crouch, in.crouch ? 1 : 0, dt, 13);
        s.climb = follow(s.climb, in.climb ? 1 : 0, dt, 10);
        s.ride = follow(s.ride, in.ride ? 1 : 0, dt, 12);
        s.boat = in.boat ? 1 : 0;
        s.fly = follow(s.fly, in.fly ? 1 : 0, dt, 6);
        s.air = follow(s.air, in.air ? 1 : 0, dt, in.air ? 9 : 16);
        s.fall = follow(s.fall, in.air ? Mth.clamp(-in.vy / 0.7f, -0.6f, 1) : 0, dt, 8);
        s.porte = follow(s.porte, in.porte ? 1 : 0, dt, 9);
        s.menotte = follow(s.menotte, in.menotte ? 1 : 0, dt, 9);
        s.use = follow(s.use, in.eat || in.drink ? 1 : 0, dt, 12);
        if (in.air) s.fastest = Math.min(s.fastest, in.vy);
        else {
            if (s.wasAir) s.land = Mth.clamp(-s.fastest * 1.5f, 0, 1);
            s.fastest = 0;
        }
        s.wasAir = in.air;
        s.land = follow(s.land, 0, dt, 7);
        // pivoter sur place fait faire de petits pas
        if (Float.isNaN(s.yaw)) s.yaw = in.bodyYaw;
        float turned = Mth.wrapDegrees(in.bodyYaw - s.yaw);
        s.yaw = in.bodyYaw;
        s.turn = follow(s.turn, dt <= 0 ? s.turn : Mth.clamp(Math.abs(turned) / dt / 260f, 0, 1), dt, 9);
        s.step += Math.abs(turned) * 0.055f;

        float ground = (1 - s.air) * (1 - s.climb) * (1 - s.ride) * (1 - s.fly);
        float walk = Math.min(1, in.amount), a = Math.max(walk, s.turn * 0.3f), run = s.run * walk;
        float ph = (in.back ? -1 : 1) * in.limb * 0.6662f + s.step, c = Mth.cos(ph), sn = Mth.sin(ph);
        float t = in.age + in.id * 37 % 200, breath = Mth.sin(t * 0.085f), idle = 1 - a;

        // ---- buste
        float stroll = a * (1 - run); // marche : le poids passe d'une jambe à l'autre
        float lean = 0.055f * a + 0.14f * run + 0.012f * breath * idle + 0.16f * s.land * ground - 0.06f * s.fall * s.air;
        float bx = 0.5f * s.crouch + (in.back ? -0.6f : 1) * lean * (1 - s.ride) + 0.05f * s.climb;
        float by = -Mth.cos(ph - 0.15f) * (0.12f + 0.06f * run) * a * (1 - s.ride) + 0.02f * Mth.sin(t * 0.031f) * idle;
        float bz = (sn * 0.02f * run - sn * 0.05f * stroll) * (1 - s.ride) * ground + 0.014f * Mth.sin(t * 0.043f) * idle * ground;
        float hx = 0;

        // ---- hauteur du bassin : descend un peu en marchant, s'enfonce à la réception
        float shift = in.crouch ? 2 : 0;                                              // décalage déjà fait par le rendu de Minecraft
        float oy = 5.2f * s.crouch - shift + (0.25f * a + 0.85f * stroll * c * c + 0.45f * run) * ground + 3.4f * ease(s.land) * ground + 0.12f * breath * idle
                - run * ground * 1.3f * c * c;                                        // course : les deux pieds quittent le sol
        float oz = -1.6f * s.crouch - 6 * (Mth.sin(bx) - Mth.sin(0.5f * s.crouch)) * (1 - s.ride);
        float hipY = oy + 12 * Mth.cos(bx), hipZ = oz + 12 * Mth.sin(bx);

        // ---- jambes
        float stride = (6.1f + 2.3f * run) * a * (1 - 0.25f * s.crouch), lift = (2.3f + 4.2f * run) * a;
        float[] leg = new float[2], pt = new float[2], hip = new float[2], knee = new float[2], pel = new float[2];
        float soft = 0.35f * Mth.sin(t * 0.043f) * idle; // au repos, le poids passe d'une jambe à l'autre
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? -1 : 1; // droite puis gauche
            Joints.foot(ph + (i == 0 ? 0 : Mth.PI), stride, lift, pt);
            float pelvis = pel[i] = (i == 0 ? c : -c) * 0.7f * stroll; // le bassin tourne avec la jambe qui avance
            float fy = 24 - shift - pt[1] - hipY, fz = pt[0] - pelvis - 1.2f * run + 1.2f * s.crouch - hipZ + (i == 0 ? -0.5f : 0.5f) * idle * (1 - s.crouch);
            fy -= 0.06f * idle + Math.max(0, side * soft) * 0.25f;
            // en l'air : une jambe ramassée devant, l'autre derrière ; en chute elles se rejoignent pour amortir
            float f = Math.max(0, s.fall);
            float ay = Mth.lerp(f, i == 0 ? 8.6f : 10.6f, 10.6f), az = Mth.lerp(f, i == 0 ? -3.2f : 2.6f, i == 0 ? -1.8f : 0.2f);
            fy = Mth.lerp(s.air, fy, ay);
            fz = Mth.lerp(s.air, fz, az);
            float cl = in.y * 3.4f + (i == 0 ? 0 : Mth.PI);                          // échelle : une prise après l'autre
            fy = Mth.lerp(s.climb, fy, 9.2f + 1.9f * Mth.sin(cl));
            fz = Mth.lerp(s.climb, fz, -3.2f);
            fy = Mth.lerp(s.fly, fy, 11.3f);
            fz = Mth.lerp(s.fly, fz, 0.8f + i + 0.5f * Mth.sin(t * 0.07f + i * 2));
            Joints.reach(fy, fz, leg);
            hip[i] = Mth.lerp(s.ride, leg[0], -1.38f - 0.03f * s.boat);
            knee[i] = Mth.lerp(s.ride, leg[1], 1.34f - 1.05f * s.boat);
        }

        // ---- bras
        float swing = (0.5f + 0.22f * run) * a;
        float[] ax = new float[2], ay = new float[2], az = new float[2], el = new float[2];
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? 1 : -1;                                               // signe d'un écart vers l'extérieur
            float late = Mth.cos(ph - 0.3f * (1 - run)), k = i == 0 ? late : -late, front = Math.max(0, k); // bras opposé à la jambe, un peu en retard en marchant
            ax[i] = -k * swing * (k > 0 ? 1.1f : 0.8f) - 0.12f * run + 0.03f * breath * idle - 0.04f * idle;
            az[i] = side * (0.055f + 0.02f * breath * idle + 0.05f * run + 0.1f * s.land);
            ay[i] = side * -0.12f * run;
            el[i] = -(0.16f + 0.12f * a + (0.12f + 0.26f * (1 - run)) * front * a + 0.95f * run + 0.35f * s.land);
            // accroupi : bras un peu devant, prêts
            ax[i] -= 0.28f * s.crouch;
            el[i] -= 0.4f * s.crouch;
            // en l'air : bras écartés pour l'équilibre, plus haut en chute
            float f = Math.max(0, s.fall), w = s.air * (1 - 0.3f * run);
            ax[i] = Mth.lerp(w, ax[i], (i == 0 ? 0.3f : -0.5f) * (1 - f) - 0.35f * f + 0.12f * f * Mth.sin(t * 0.9f + i * 2));
            az[i] = Mth.lerp(w, az[i], side * (0.35f + 0.95f * f));
            el[i] = Mth.lerp(w, el[i], -0.75f + 0.15f * f);
            float cl = in.y * 3.4f + (i == 0 ? Mth.PI : 0);
            ax[i] = Mth.lerp(s.climb, ax[i], -2.15f - 0.42f * Mth.sin(cl));
            az[i] = Mth.lerp(s.climb, az[i], side * 0.12f);
            el[i] = Mth.lerp(s.climb, el[i], -0.75f + 0.5f * Mth.sin(cl));
            ax[i] = Mth.lerp(s.fly, ax[i], -0.1f);
            az[i] = Mth.lerp(s.fly, az[i], side * (0.32f + 0.05f * breath));
            el[i] = Mth.lerp(s.fly, el[i], -0.35f);
            // assis : mains sur les cuisses
            ax[i] = Mth.lerp(s.ride, ax[i], -0.42f + 0.02f * breath);
            ay[i] = Mth.lerp(s.ride, ay[i], side * -0.1f);
            az[i] = Mth.lerp(s.ride, az[i], side * 0.06f);
            el[i] = Mth.lerp(s.ride, el[i], -0.72f);
            // un blessé dans les bras
            ax[i] = Mth.lerp(s.porte, ax[i], -0.62f + 0.03f * breath);
            ay[i] = Mth.lerp(s.porte, ay[i], side * 0.12f);
            az[i] = Mth.lerp(s.porte, az[i], side * 0.12f);
            el[i] = Mth.lerp(s.porte, el[i], -1.0f);
            // menotté : les mains jointes dans le dos
            ax[i] = Mth.lerp(s.menotte, ax[i], 0.62f + 0.02f * breath);
            ay[i] = Mth.lerp(s.menotte, ay[i], side * 0.35f);
            az[i] = Mth.lerp(s.menotte, az[i], side * -0.3f);
            el[i] = Mth.lerp(s.menotte, el[i], -0.42f);
        }

        // ---- repas : la main va à la bouche et y revient
        if (s.use > 0.01f) {
            int i = in.useLeft ? 1 : 0, side = in.useLeft ? -1 : 1;
            float chew = Mth.sin(in.age * (in.drink ? 0.35f : 1.1f));
            ax[i] = Mth.lerp(s.use, ax[i], -0.95f + (in.drink ? -0.25f : 0.08f * chew));
            ay[i] = Mth.lerp(s.use, ay[i], side * -0.42f);
            az[i] = Mth.lerp(s.use, az[i], side * 0.1f);
            el[i] = Mth.lerp(s.use, el[i], -1.75f + (in.drink ? -0.15f : 0.12f * chew));
            hx += s.use * (in.drink ? -0.3f + 0.04f * chew : 0.1f + 0.05f * chew);
        }

        // ---- frappe : le coude s'arme, le bras se déplie et l'épaule accompagne
        if (in.attack > 0) {
            int i = in.attackLeft ? 1 : 0, side = in.attackLeft ? -1 : 1;
            float hit = in.attack < 0.3f ? ease(in.attack / 0.3f) : 1 - ease((in.attack - 0.3f) / 0.7f);
            float arm = Mth.sin(Mth.PI * Math.min(1, in.attack / 0.32f));
            ax[i] = Mth.lerp(hit, ax[i], -1.5f + m.head.xRot * 0.8f) - 0.35f * arm;
            ay[i] = Mth.lerp(hit, ay[i], side * -0.22f + m.head.yRot * 0.5f);
            az[i] = Mth.lerp(hit, az[i], 0);
            el[i] = Mth.lerp(hit, el[i], -0.18f) - 1.25f * arm;
            by -= side * 0.34f * hit;
            el[1 - i] -= 0.35f * hit;
        }

        // ---- application
        float w = s.own;
        float armY = 2 + oy + 0.06f * breath * idle, sin = Mth.sin(by), cos = Mth.cos(by);
        put(m.body, bx, by, bz, w);
        m.body.y = Mth.lerp(w, m.body.y, oy);
        m.body.z = Mth.lerp(w, m.body.z, oz);
        m.head.xRot += hx * w;
        m.head.y = Mth.lerp(w, m.head.y, oy + 0.9f * s.crouch);
        m.head.z = Mth.lerp(w, m.head.z, oz);
        for (int i = 0; i < 2; i++) {
            ModelPart arm = i == 0 ? m.rightArm : m.leftArm, l = i == 0 ? m.rightLeg : m.leftLeg;
            int side = i == 0 ? -1 : 1;
            float special = special(i == 0 ? m.rightArmPose : m.leftArmPose, i == 0 ? m.leftArmPose : m.rightArmPose);
            boolean keep = !Float.isNaN(special) && in.attack == 0;
            if (!keep) {
                boolean holds = (i == 0 ? m.rightArmPose : m.leftArmPose) == ArmPose.ITEM;
                put(arm, ax[i] - (holds ? 0.12f : 0), ay[i] + by, az[i] + bz, w);
                Joints.bend(arm, (el[i] - (holds ? 0.28f : 0)) * w);
            } else Joints.bend(arm, special * w);
            arm.x = Mth.lerp(w, arm.x, side * 5 * cos);
            arm.z = Mth.lerp(w, arm.z, oz + 2 * Mth.sin(bx) - side * 5 * sin);
            arm.y = Mth.lerp(w, arm.y, armY + side * 5 * Mth.sin(bz));
            float sway = -12 * Mth.sin(bz) * stroll; // hanches vers la jambe d'appui, le pied reste en place
            put(l, hip[i], side * -0.24f * s.ride, side * -0.02f + sway / 12, w);
            l.x = side * 1.9f + sway * w;
            Joints.bend(l, knee[i] * w + (1 - w) * (0.3f + 0.25f * Mth.sin(in.limb * 0.33f + i * Mth.PI)));
            l.y = Mth.lerp(w, l.y, Mth.lerp(s.ride, hipY, 12));
            l.z = Mth.lerp(w, l.z, Mth.lerp(s.ride, hipZ + pel[i], 0.1f));
        }
        Sitting.pose(m, in, s, t, dt);
    }

    /** Pli du coude des poses de Minecraft qu'on garde (arc, bouclier, longue-vue…), NaN si le bras est libre. */
    private static float special(ArmPose own, ArmPose other) {
        return switch (own) {
            case BLOCK -> -0.95f;
            case BOW_AND_ARROW -> -0.08f;
            case THROW_SPEAR -> -0.45f;
            case CROSSBOW_CHARGE -> -0.7f;
            case CROSSBOW_HOLD -> -0.35f;
            case SPYGLASS -> -0.6f;
            case TOOT_HORN -> -0.75f;
            case BRUSH -> -0.5f;
            default -> switch (other) { // l'autre main tire la corde ou soutient l'arme
                case BOW_AND_ARROW -> -1.0f;
                case CROSSBOW_CHARGE, CROSSBOW_HOLD -> -0.7f;
                default -> Float.NaN;
            };
        };
    }
}

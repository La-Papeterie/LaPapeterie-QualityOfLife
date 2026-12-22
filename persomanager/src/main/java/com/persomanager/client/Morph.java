package com.persomanager.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.persomanager.CharacterData;
import com.persomanager.CharacterStore;
import fr.lapapeterie.qualityoflife.Musculature;
import fr.lapapeterie.qualityoflife.Musculature.Zone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Donne au corps sa forme (muscles, poitrine, fessiers) au moment où un membre est dessiné.
 * Pendant le rendu d'un personnage, chaque membre de tout modèle humanoïde (peau, vêtements, armure, ornements, enchantement)
 * passe par {@link #draw} : toutes les couches prennent la même forme. Hors de ce rendu, ou sans volume, rien ne change.
 */
public final class Morph {
    private Morph() {}

    private record Frame(LivingEntity entity, BodyShape shape, boolean far) {}
    private record Key(ModelPart.Cube cube, long shape, boolean far) {}

    private static final int MAX_MESHES = 1500;
    private static final double FAR = 14 * 14, NOTHING = 64 * 64;
    private static final ArrayDeque<Frame> STACK = new ArrayDeque<>();
    private static final Map<Key, BodyMesh> MESHES = new LinkedHashMap<>(256, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Key, BodyMesh> e) { return size() > MAX_MESHES; }
    };
    private static BodyShape shape;
    private static boolean far;

    // ------------------------------------------------------------------ Personnage en cours de rendu

    public static void begin(LivingEntity e) {
        while (STACK.size() > 8) STACK.removeLast(); // rendus interrompus par un autre mod
        double d = Minecraft.getInstance().getEntityRenderDispatcher().camera == null ? 0 : Minecraft.getInstance().getEntityRenderDispatcher().distanceToSqr(e);
        STACK.push(new Frame(e, d > NOTHING ? null : shapeOf(e), d > FAR));
        top();
    }

    /** Forme d'un personnage dessiné sans entité (écran titre), à terminer par {@code end(null)}. */
    static void begin(BodyShape s) {
        STACK.push(new Frame(null, s, false));
        top();
    }

    public static void end(LivingEntity e) {
        while (!STACK.isEmpty() && STACK.pop().entity != e) { }
        top();
    }

    private static void top() {
        Frame f = STACK.peek();
        shape = f == null ? null : f.shape;
        far = f != null && f.far;
    }

    /** Tombé du tissu des prochains membres dessinés : 0 = peau, 1 = armure. */
    public static void drape(float d) { if (shape != null && shape.drape != d) shape = shape.draped(d); }

    private static BodyShape shapeOf(LivingEntity e) {
        CharacterData d = CharacterStore.of(e);
        if (d == null) return e instanceof Player ? PLAIN : null; // un joueur sans personnage a quand même des coudes et des genoux
        BodyShape s = muscles(e.getUUID(), d);
        boolean upper = special(e.getItemBySlot(EquipmentSlot.CHEST)), lower = special(e.getItemBySlot(EquipmentSlot.LEGS));
        if (upper || lower) s = s.reduced(upper, lower);
        return s;
    }

    /** Forme d'un personnage ; les PNJ n'ont pas de musculature, seulement leur poitrine. */
    static BodyShape muscles(UUID id, CharacterData d) {
        return new BodyShape(Musculature.client(id, Zone.BRAS), Musculature.client(id, Zone.EPAULES), Musculature.client(id, Zone.PECTORAUX),
                Musculature.client(id, Zone.DOS), Musculature.client(id, Zone.JAMBES), Musculature.client(id, Zone.FESSIERS), d.bust, d.female(), 0);
    }

    /** Recul de la cape ou des élytres, en blocs. */
    public static float behind(float free) { return shape == null ? 0 : shape.behind(free) / 16f; }

    // ------------------------------------------------------------------ Armures au modèle spécial

    private static final Map<Item, Boolean> SPECIAL = new IdentityHashMap<>();

    /** Armure qui n'utilise pas le modèle normal (rendu Fabric propre, GeckoLib…) : elle ne peut pas prendre la forme. */
    private static boolean special(ItemStack stack) {
        return !stack.isEmpty() && SPECIAL.computeIfAbsent(stack.getItem(), item -> {
            try {
                if (net.fabricmc.fabric.impl.client.rendering.ArmorRendererRegistryImpl.get(item) != null) return true;
            } catch (Throwable ignored) {
                // Fabric API différente : seul le contrôle par nom reste
            }
            for (Class<?> c = item.getClass(); c != null; c = c.getSuperclass())
                for (Class<?> i : c.getInterfaces())
                    if (i.getName().contains("geckolib") || i.getName().contains("azurelib")) return true;
            return false;
        });
    }

    // ------------------------------------------------------------------ Repérage des membres

    public static void tag(HumanoidModel<?> m) {
        MorphPart.tag(m.body, BodyShape.BODY);
        MorphPart.tag(m.rightArm, BodyShape.RIGHT_ARM);
        MorphPart.tag(m.leftArm, BodyShape.LEFT_ARM);
        MorphPart.tag(m.rightLeg, BodyShape.RIGHT_LEG);
        MorphPart.tag(m.leftLeg, BodyShape.LEFT_LEG);
        trunk(m.body, m.rightLeg, m.leftLeg);
    }

    private static void trunk(ModelPart body, ModelPart... legs) { for (ModelPart l : legs) ((MorphPart) (Object) l).persomanager$trunk(body); }

    /** Redresse le pied d'une jambe inclinée ; un peu moins que le sol, comme un vrai pas. */
    private static float sole(ModelPart part, float bend) {
        return ((MorphPart) (Object) part).persomanager$trunk() == null ? 0 : net.minecraft.util.Mth.clamp(0.8f * (fold(part, new org.joml.Vector3f(0, 1, 0)) - bend * flat), -0.8f, 0.8f);
    }

    /** Angle entre la cuisse et le bassin (0 = debout). */
    private static float hip(ModelPart part) {
        ModelPart body = ((MorphPart) (Object) part).persomanager$trunk();
        return body == null ? 0 : net.minecraft.util.Mth.clamp(fold(part, new org.joml.Vector3f(0, 1, 0).rotate(turn(body))), -1.7f, 1.7f);
    }

    private static float flat;

    private static org.joml.Quaternionf turn(ModelPart p) { return new org.joml.Quaternionf().rotationZYX(p.zRot, p.yRot, p.xRot); }

    /** Angle avant-arrière de {@code down} vu par la jambe ; s'efface ({@code flat} vers 0) quand la cuisse part sur le côté (tailleur). */
    private static float fold(ModelPart leg, org.joml.Vector3f down) {
        down.rotate(turn(leg).conjugate());
        flat = (float) Math.min(1, Math.hypot(down.y, down.z) * 1.1);
        return (float) Math.atan2(down.z, down.y) * flat;
    }

    public static void tag(PlayerModel<?> m) {
        MorphPart.tag(m.jacket, BodyShape.BODY);
        MorphPart.tag(m.rightSleeve, BodyShape.RIGHT_ARM);
        MorphPart.tag(m.leftSleeve, BodyShape.LEFT_ARM);
        MorphPart.tag(m.rightPants, BodyShape.RIGHT_LEG);
        MorphPart.tag(m.leftPants, BodyShape.LEFT_LEG);
        trunk(m.body, m.rightPants, m.leftPants);
    }

    // ------------------------------------------------------------------ Dessin

    /** Dessine le membre avec sa forme. false = le laisser à Minecraft. */
    public static boolean draw(ModelPart part, int zone, List<ModelPart.Cube> cubes, Collection<ModelPart> children, PoseStack ps, VertexConsumer vc,
                               int light, int overlay, float r, float g, float b, float a) {
        BodyShape s = shape;
        if (s == null || !part.visible || part.skipDraw || cubes.isEmpty() || s.flat(zone)) return false;
        ps.pushPose();
        part.translateAndRotate(ps);
        long key = s.key(zone);
        for (ModelPart.Cube c : cubes) {
            BodyMesh m = MESHES.get(new Key(c, key, far));
            if (m == null) MESHES.put(new Key(c, key, far), m = mesh(c, zone, s, null));
            float emote = Bend.hinge(c); // emote en cours : c'est elle qui plie, avec notre arrondi et notre biceps
            float[] bent = !Float.isNaN(emote) && zone > BodyShape.BODY ? Joints.fold(m, zone, emote, hip(part), sole(part, emote), s) : Bend.apply(c, m);
            emit(ps.last(), vc, m, bent != null ? bent : Joints.fold(m, zone, ((MorphPart) (Object) part).persomanager$bend(), hip(part), sole(part, Joints.bend(part)), s), light, overlay, r, g, b, a);
        }
        for (ModelPart child : children) child.render(ps, vc, light, overlay, r, g, b, a);
        ps.popPose();
        return true;
    }

    /** Volume d'un vêtement (col, ceinture, jupe…) posé sur un membre : il suit la surface. false = pas de forme à suivre. */
    static boolean drawExtra(ModelPart box, ModelPart support, HumanoidModel<?> body, float bottom, PoseStack ps, VertexConsumer vc, int light, int overlay, float r, float g, float b) {
        BodyShape s = shape;
        int zone = ((MorphPart) (Object) support).persomanager$zone();
        boolean skirt = zone == BodyShape.BODY && bottom > Skirt.FROM;
        if (zone == BodyShape.NONE || !skirt && (s == null || s.flat(zone))) return false;
        if (s == null) s = PLAIN;
        float[][] legs = skirt ? new float[][]{leg(body.body, body.rightLeg), leg(body.body, body.leftLeg)} : null;
        float[] angles = {body.rightLeg.xRot - body.body.xRot, body.leftLeg.xRot - body.body.xRot};
        long key = s.key(zone);
        for (ModelPart.Cube c : ((MorphPart) (Object) box).persomanager$cubes()) {
            BodyMesh m = MESHES.get(new Key(c, key, far));
            if (m == null) {
                Matrix4f rot = new Matrix4f().rotationZYX(box.zRot, box.yRot, box.xRot);
                MESHES.put(new Key(c, key, far), m = mesh(c, zone, s, rot));
            }
            emit(ps.last(), vc, m, skirt ? Skirt.follow(m, legs, angles) : Joints.fold(m, zone, ((MorphPart) (Object) support).persomanager$bend(), hip(support), sole(support, Joints.bend(support)), s), light, overlay, r, g, b, 1f);
        }
        return true;
    }

    private static final BodyShape PLAIN = new BodyShape(0, 0, 0, 0, 0, 0, 0, false, 0);

    /** Position d'une jambe dans le repère du tronc. */
    private static float[] leg(ModelPart body, ModelPart leg) {
        Matrix4f m = place(body).invert().mul(place(leg));
        return new float[]{m.m00(), m.m10(), m.m20(), m.m30(), m.m01(), m.m11(), m.m21(), m.m31(), m.m02(), m.m12(), m.m22(), m.m32()};
    }

    private static Matrix4f place(ModelPart p) { return new Matrix4f().translation(p.x, p.y, p.z).rotateZYX(p.zRot, p.yRot, p.xRot); }

    /** @param rot rotation propre d'un volume rapporté, null pour un membre */
    private static BodyMesh mesh(ModelPart.Cube c, int zone, BodyShape s, Matrix4f rot) {
        int n = c.polygons.length;
        float[][] quads = new float[n][20], normals = new float[n][];
        for (int i = 0; i < n; i++) {
            var p = c.polygons[i];
            for (int k = 0; k < 4; k++) {
                Vector3f v = new Vector3f(p.vertices[k].pos);
                if (rot != null) rot.transformPosition(v);
                quads[i][k * 5] = v.x; quads[i][k * 5 + 1] = v.y; quads[i][k * 5 + 2] = v.z;
                quads[i][k * 5 + 3] = p.vertices[k].u; quads[i][k * 5 + 4] = p.vertices[k].v;
            }
            Vector3f v = new Vector3f(p.normal);
            if (rot != null) rot.transformDirection(v);
            normals[i] = new float[]{v.x, v.y, v.z};
        }
        return BodyMesh.build(quads, normals, zone, s, rot != null, far);
    }

    /** @param bent positions et normales pliées (emote, jupe), null sinon */
    private static void emit(PoseStack.Pose pose, VertexConsumer vc, BodyMesh mesh, float[] bent, int light, int overlay, float r, float g, float b, float a) {
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        float[] v = mesh.v;
        Vector3f p = new Vector3f(), q = new Vector3f();
        for (int i = 0; i < mesh.vertices; i++) {
            int o = i * 8;
            if (bent == null) { p.set(v[o], v[o + 1], v[o + 2]); q.set(v[o + 5], v[o + 6], v[o + 7]); }
            else { p.set(bent[i * 6], bent[i * 6 + 1], bent[i * 6 + 2]); q.set(bent[i * 6 + 3], bent[i * 6 + 4], bent[i * 6 + 5]); }
            m.transformPosition(p.div(16f));
            n.transform(q);
            vc.vertex(p.x, p.y, p.z, r, g, b, a, v[o + 3], v[o + 4], overlay, light, q.x, q.y, q.z);
        }
    }
}

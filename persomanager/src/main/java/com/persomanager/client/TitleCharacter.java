package com.persomanager.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import com.persomanager.CharacterData;
import com.persomanager.clothing.ClothingItem;
import com.persomanager.clothing.ClothingSlot;
import com.persomanager.clothing.Layers;
import fr.lapapeterie.qualityoflife.Musculature.Zone;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;

import java.util.UUID;

/**
 * Le personnage du joueur, en entier, dans la moitié droite de l'écran titre. Il n'y a ni monde ni joueur à cet
 * endroit : tout est dessiné à partir de l'{@link Snapshot instantané}. Une erreur désactive l'affichage, sans jamais
 * remonter : ce code tourne au menu de tous les joueurs.
 */
final class TitleCharacter {
    private TitleCharacter() {}

    /** Identifiant à part : la texture du menu ne remplace jamais celle du joueur en jeu. */
    private static final UUID ID = new UUID(0x5045_5253_4D45_4E55L, 1);

    private static boolean broken, toLoad;
    private static Loaded loaded;
    /** Un seul tampon pour toute la session : sa mémoire n'est jamais rendue. */
    private static BufferBuilder buffer;

    private record Loaded(CharacterData data, BodyShape muscles, BodyShape shape, ClothingLayer.Look look,
                          PlayerModel<LivingEntity> model, ClothingLayer<LivingEntity, PlayerModel<LivingEntity>> clothes) {}

    static void register() {
        try {
            ClientTickEvents.END_CLIENT_TICK.register(Snapshot::tick);
            ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
                if (broken || !(screen instanceof TitleScreen)) return;
                try {
                    // le premier écran titre s'ouvre avant la fin du chargement des ressources : les modèles se chargent au dessin
                    loaded = null;
                    toLoad = true;
                    ScreenEvents.afterRender(screen).register((s, g, mx, my, dt) -> render(g, s.width, s.height, mx, my));
                } catch (Throwable e) {
                    fail(e);
                }
            });
        } catch (Throwable e) {
            fail(e);
        }
    }

    private static void fail(Throwable e) {
        broken = true;
        loaded = null;
        LogUtils.getLogger().warn("Personnage de l'écran titre désactivé", e);
    }

    private static Loaded load(Minecraft mc) throws Exception {
        CompoundTag t = Snapshot.read(mc);
        if (t == null) return null;
        CharacterData d = CharacterData.load(t.getCompound("look"));
        if (!d.created) return null;
        var top = Snapshot.stack(t, ClothingSlot.TOP);
        var hat = Snapshot.stack(t, ClothingSlot.HEAD);
        String[] ids = {"", "", "", ""};
        for (ClothingSlot s : ClothingSlot.values())
            if (s != ClothingSlot.TOP && Snapshot.stack(t, s).getItem() instanceof ClothingItem ci) ids[s.ordinal()] = ci.id;
        ClothingLayer.Look look = new ClothingLayer.Look(Layers.of(top), ids, ClothingItem.stowed(hat), ClothingItem.reversed(hat), ClothingItem.hooded(top));
        // de vrais sous-vêtements : on ne peint pas ceux du corps (voir SkinTinter.bare)
        if (d.base == 1 && !look.tops()[Layers.UNDER_BOTTOM].isEmpty()) d.base = 2;
        BodyShape muscles = new BodyShape(m(t, Zone.BRAS), m(t, Zone.EPAULES), m(t, Zone.PECTORAUX), m(t, Zone.DOS),
                m(t, Zone.JAMBES), m(t, Zone.FESSIERS), d.bust, d.female(), 0);
        BodyShape shape = null;
        for (int z = BodyShape.BODY; z <= BodyShape.LEFT_LEG; z++) if (!muscles.flat(z)) shape = muscles;
        boolean slim = d.female();
        // nos propres modèles : ceux du moteur de rendu sont partagés avec d'autres mods
        var set = mc.getEntityModels();
        PlayerModel<LivingEntity> model = new PlayerModel<>(set.bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim);
        model.young = false;
        return new Loaded(d, muscles, shape, look, model, new ClothingLayer<>(null, set, slim));
    }

    private static float m(CompoundTag t, Zone z) { return t.getFloat("muscle_" + z.name()); }

    private static void render(GuiGraphics g, int width, int height, int mouseX, int mouseY) {
        if (broken || width < 200 || height < 120) return;
        Loaded c;
        try {
            if (toLoad) { toLoad = false; loaded = load(Minecraft.getInstance()); }
            c = loaded;
        } catch (Throwable e) {
            fail(e);
            return;
        }
        if (c == null) return;
        // taille d'un bloc à l'écran : le plus grand personnage (avec chapeau) tient dans la moitié droite
        float size = Math.min(height * 0.72f / 2.6f, width * 0.5f / 2.2f), cx = width * 0.75f, feet = height * 0.5f + size * 1.2f;
        float yaw = (float) Math.atan((cx - mouseX) / 120f), pitch = (float) Math.atan((mouseY - (feet - size * 1.7f)) / 120f);
        draw(g, c, ID, cx, feet, size, yaw, pitch, yaw * 18, 0);
    }

    // figurants : personnages inventés, pour les scènes hors du monde

    private static final java.util.Map<Long, Loaded> EXTRAS = new java.util.HashMap<>();

    /** Le même numéro donne toujours le même personnage. {@code outfit} : vêtements imposés (tête, haut, bas, chaussures ; null : au hasard). */
    static void extra(GuiGraphics g, long seed, boolean female, String[] outfit, float cx, float feet, float size, float turn, float walk) {
        if (broken) return;
        try {
            Loaded c = EXTRAS.computeIfAbsent(seed, k -> invent(k, female, outfit));
            if (g != null) draw(g, c, new UUID(0x5045_5253_4646_4947L, seed), cx, feet, size, 0, 0, turn, walk);
            else SkinTinter.get(new UUID(0x5045_5253_4646_4947L, seed), DefaultPlayerSkin.getDefaultSkin(), c.data, female, c.muscles, true); // préparé d'avance
        } catch (Throwable e) {
            fail(e);
        }
    }

    private static Loaded invent(long seed, boolean female, String[] outfit) {
        CharacterData d = CharacterData.load(com.persomanager.api.PersoApi.randomLook(female, seed));
        String[] worn = com.persomanager.clothing.Clothes.random(new java.util.Random(seed), d.sex);
        if (outfit != null) for (int i = 0; i < 4; i++) if (outfit[i] != null) worn[i] = outfit[i];
        var top = worn[1].isEmpty() ? net.minecraft.world.item.ItemStack.EMPTY : new net.minecraft.world.item.ItemStack(com.persomanager.clothing.Clothes.BY_ID.get(worn[1]).get());
        String[] ids = worn.clone();
        ids[ClothingSlot.TOP.ordinal()] = "";
        BodyShape muscles = new BodyShape(0, 0, 0, 0, 0, 0, d.bust, female, 0);
        BodyShape shape = null;
        for (int z = BodyShape.BODY; z <= BodyShape.LEFT_LEG; z++) if (!muscles.flat(z)) shape = muscles;
        var set = Minecraft.getInstance().getEntityModels();
        PlayerModel<LivingEntity> model = new PlayerModel<>(set.bakeLayer(female ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), female);
        model.young = false;
        return new Loaded(d, muscles, shape, new ClothingLayer.Look(Layers.of(top), ids, false, false, false), model, new ClothingLayer<>(null, set, female));
    }

    /** @param walk amplitude des pas, 0 : sur place ; négatif : mains dans le dos */
    private static void draw(GuiGraphics g, Loaded c, UUID id, float cx, float feet, float size, float yaw, float pitch, float turn, float walk) {
        CharacterData d = c.data;
        float fog = RenderSystem.getShaderFogStart();
        boolean morph = false;
        try {
            g.flush();
            ResourceLocation skin = SkinTinter.get(id, DefaultPlayerSkin.getDefaultSkin(), d, d.female(), c.muscles, true);
            if (skin == null) return;
            pose(c.model, d, yaw, pitch);
            if (walk < 0) {
                c.model.rightArm.xRot = c.model.leftArm.xRot = .62f;
                c.model.rightArm.yRot = c.model.leftArm.zRot = -.38f;
                c.model.leftArm.yRot = c.model.rightArm.zRot = .38f;
                c.model.rightSleeve.copyFrom(c.model.rightArm);
                c.model.leftSleeve.copyFrom(c.model.leftArm);
            }
            if (walk > 0) {
                float s = (float) Math.sin(System.currentTimeMillis() % 100_000L / 130f) * walk;
                c.model.rightLeg.xRot = s;
                c.model.leftLeg.xRot = -s;
                c.model.rightArm.xRot = -s * .8f;
                c.model.leftArm.xRot = s * .8f;
                c.model.rightPants.copyFrom(c.model.rightLeg);
                c.model.leftPants.copyFrom(c.model.leftLeg);
                c.model.rightSleeve.copyFrom(c.model.rightArm);
                c.model.leftSleeve.copyFrom(c.model.leftArm);
            }

            PoseStack ps = new PoseStack(); // copie : rien à dépiler sur celui de l'écran si le dessin échoue
            ps.mulPoseMatrix(g.pose().last().pose());
            ps.translate(cx, feet, 200);
            ps.mulPoseMatrix(new Matrix4f().scaling(size, size, -size)); // sans toucher aux normales (éclairage), comme InventoryScreen
            ps.mulPose(Axis.YP.rotationDegrees(turn));
            ps.scale(d.width, d.height, d.width);
            ps.translate(0, -1.5f, 0);                  // les pieds du modèle sont à 1,5 bloc sous l'origine

            Lighting.setupForEntityInInventory();
            RenderSystem.setShaderFogStart(Float.MAX_VALUE);
            RenderSystem.enableDepthTest();
            if (buffer == null) buffer = new BufferBuilder(1536);
            MultiBufferSource.BufferSource buf = MultiBufferSource.immediate(buffer); // à nous : plus utilisé après une erreur
            int light = LightTexture.FULL_BRIGHT, ov = OverlayTexture.NO_OVERLAY;
            Morph.begin(c.shape);
            morph = true;
            c.model.renderToBuffer(ps, buf.getBuffer(RenderType.entityTranslucent(skin)), light, ov, 1f, 1f, 1f, 1f);
            buf.endBatch();
            c.clothes.draw(ps, buf, light, ov, c.model, false, c.look);
            hair(ps, buf, light, ov, c);
            buf.endBatch();
        } catch (Throwable e) {
            fail(e);
        } finally {
            if (morph) Morph.end(null);
            RenderSystem.setShaderFogStart(fog);
            Lighting.setupFor3DItems();
        }
    }

    /** Debout, bras qui respirent, tête et léger pivot vers la souris. */
    private static void pose(PlayerModel<LivingEntity> m, CharacterData d, float yaw, float pitch) {
        float t = (System.currentTimeMillis() % 100_000L) / 50f;
        m.head.yRot = yaw * 0.45f;
        m.head.xRot = pitch * 0.35f;
        m.rightArm.yRot = m.leftArm.yRot = m.rightLeg.xRot = m.leftLeg.xRot = 0; // le même modèle a pu marcher juste avant
        m.rightArm.zRot = (float) Math.cos(t * 0.09f) * 0.05f + 0.05f;
        m.leftArm.zRot = -m.rightArm.zRot;
        m.rightArm.xRot = (float) Math.sin(t * 0.067f) * 0.05f;
        m.leftArm.xRot = -m.rightArm.xRot;
        for (ModelPart head : new ModelPart[]{m.head, m.hat}) head.xScale = head.yScale = head.zScale = d.head;
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);
        m.leftPants.copyFrom(m.leftLeg);
    }

    private static void hair(PoseStack ps, MultiBufferSource buf, int light, int ov, Loaded c) {
        CharacterData d = c.data;
        if (d.headMode != 1 || d.hairStyle <= 0) return;
        String hat = c.look.ids()[ClothingSlot.HEAD.ordinal()];
        float cut = !hat.isEmpty() && !c.look.stowed() ? HairLayer.hatBottom(hat) : -99f;
        if (c.look.hood()) cut = HairLayer.HOOD;
        HairLayer.draw(ps, buf, light, ov, c.model, d, cut);
    }
}

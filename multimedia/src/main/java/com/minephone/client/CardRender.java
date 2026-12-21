package com.minephone.client;

import com.minephone.MinePhone;
import com.minephone.item.IdCardItem;
import com.minephone.item.LicenseItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * Carte d'identité et permis : avec le pack Réaliste (512x512), qui laisse les champs vides, le titulaire est écrit
 * par-dessus la carte (en main, dans l'inventaire, au sol). Sans ce pack, la carte reste telle quelle (infobulle et clic droit).
 */
public final class CardRender {
    private static final Map<BakedModel, BakedModel> ORIGINAL = new HashMap<>();
    /** Mise en page mesurée sur le pack Réaliste 512 (px du 512) : colonne x=195, traits jusqu'à 423, lignes de saisie à y = 215…367. */
    private static final float COL_X = 195, WIDTH = 228, BODY = 19;
    private static final float[] BASE = {213, 251, 289, 327, 365};
    private static final int INK = 0xFF222C46;

    private static final ResourceLocation WHITE = new ResourceLocation("textures/misc/white.png");

    private CardRender() {}

    public static void init() {
        net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin.register(plugin -> {
            ORIGINAL.clear();
            plugin.modifyModelAfterBake().register((model, ctx) -> {
                if (model == null || !isCardModel(ctx.id())) return model;
                var wrap = new net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel() {
                    { wrapped = model; }
                    @Override public boolean isCustomRenderer() { return true; }
                };
                ORIGINAL.put(wrap, model);
                return wrap;
            });
        });
        for (var item : new net.minecraft.world.item.Item[]{MinePhone.ID_CARD.get(), MinePhone.LICENSE.get()})
            net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry.INSTANCE.register(item,
                    (stack, ctx, pose, buf, light, overlay) -> render(stack, ctx, pose, buf, light, overlay));
    }

    private static boolean isCardModel(ResourceLocation k) {
        return k instanceof ModelResourceLocation mrl && "inventory".equals(mrl.getVariant()) && MinePhone.MODID.equals(k.getNamespace())
                && (k.getPath().equals("carte_identite") || k.getPath().equals("permis_conduire"));
    }

    private static void render(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        var ir = Minecraft.getInstance().getItemRenderer();
        BakedModel shown = ir.getModel(stack, null, null, 0);
        BakedModel orig = ORIGINAL.getOrDefault(shown, shown);
        ir.renderModelLists(orig, stack, light, overlay, pose, buf.getBuffer(ItemBlockRenderTypes.getRenderType(stack, true)));
        if (!HeldPhoneScreen.realistic()) return;
        boolean license = stack.getItem() == MinePhone.LICENSE.get();
        CompoundTag d = license ? LicenseItem.data(stack) : IdCardItem.data(stack);
        if (d.getString("nom").isEmpty()) return;
        pose.pushPose();
        // Repère « pixels du 512 » (y vers le bas) sur la face avant de l'objet plat (z = 8,5/16)
        pose.translate(0, 1, 8.5f / 16f + 0.0006f);
        pose.scale(1 / 512f, -1 / 512f, 1 / 512f);
        overlay(pose, buf, d, license, light);
        pose.popPose();
    }

    /** Photo (tête et buste du titulaire) et texte, en coordonnées de la texture 512x512 de la carte. */
    static void overlay(PoseStack pose, MultiBufferSource buf, CompoundTag d, boolean license, int light) {
        java.util.UUID owner = owner(d);
        portrait(pose, buf, owner, texture(license), 50, 182, 122, 195, 0, light);
        portrait(pose, buf, owner, texture(license), 126, 304, 42, 73, 0.6f, light);
        Font font = Minecraft.getInstance().font;
        String[] lines = lines(d, license);
        float s = BODY / 8f;
        for (int i = 0; i < lines.length && i < BASE.length; i++) {
            String t = lines[i];
            if (t == null || t.isBlank()) continue;
            float w = font.width(t);
            pose.pushPose();
            pose.translate(COL_X, BASE[i], 0.3f);
            pose.scale(Math.min(s, w > 0 ? WIDTH / w : s), s, 1);
            font.drawInBatch(t, 0, -7, INK, false, pose.last().pose(), buf, Font.DisplayMode.NORMAL, 0, light);
            pose.popPose();
        }
    }

    static ResourceLocation texture(boolean license) {
        return new ResourceLocation(MinePhone.MODID, "textures/item/" + (license ? "permis_conduire" : "carte_identite") + ".png");
    }

    /** Titulaire (une carte sans titulaire montre le joueur local). */
    private static java.util.UUID owner(CompoundTag d) {
        var p = Minecraft.getInstance().player;
        return d.hasUUID("owner") ? d.getUUID("owner") : p != null ? p.getUUID() : net.minecraft.Util.NIL_UUID;
    }

    /** Fond de photo (repris de la texture de la carte), puis le personnage PersoManager en buste, ou le skin Minecraft s'il n'en a pas. */
    private static void portrait(PoseStack pose, MultiBufferSource buf, java.util.UUID owner, ResourceLocation card,
                                 float x, float y, float w, float h, float z, int light) {
        quad(pose, buf, card, x, y, w, h, z, 56, 190, 2, 2, 512, light);
        float u = w / 12.2f;                 // taille d'un pixel de skin
        float hx = x + (w - 8 * u) / 2, hy = y + h * 0.1f;
        float ty = hy + 8 * u, th = Math.min(12 * u, y + h - ty), tv = th / u;
        ResourceLocation face = Faces.head(owner);
        if (face != null) {
            // le corps généré n'a pas de vêtements : pull uni, comme sur la version PC de la carte
            quad(pose, buf, WHITE, x, ty, w, th, z + 0.1f, 0, 0, 1, 1, 1, light, 0xFF2A3A55);
            quad(pose, buf, WHITE, hx, ty, 8 * u, th, z + 0.15f, 0, 0, 1, 1, 1, light, 0xFF34476A);
            float s = 8 * u * Faces.SCALE;
            quad(pose, buf, face, hx + 4 * u - s / 2, hy + 4 * u - s / 2, s, s, z + 0.25f, 0, 1, 1, -1, 1, light);
            return;
        }
        ResourceLocation skin = Faces.vanilla(owner);
        quad(pose, buf, skin, hx, ty, 8 * u, th, z + 0.1f, 20, 20, 8, tv, 64, light);
        quad(pose, buf, skin, hx, ty, 8 * u, th, z + 0.15f, 20, 36, 8, tv, 64, light);
        float aw = hx - x, au = aw / u;      // bras coupés au bord de la photo
        quad(pose, buf, skin, x, ty, aw, th, z + 0.1f, 48 - au, 20, au, tv, 64, light);
        quad(pose, buf, skin, hx + 8 * u, ty, aw, th, z + 0.1f, 36, 52, au, tv, 64, light);
        quad(pose, buf, skin, hx, hy, 8 * u, 8 * u, z + 0.1f, 8, 8, 8, 8, 64, light);
        quad(pose, buf, skin, hx - 0.4f * u, hy - 0.4f * u, 8.8f * u, 8.8f * u, z + 0.2f, 40, 8, 8, 8, 64, light);
    }

    static void quad(PoseStack pose, MultiBufferSource buf, ResourceLocation tex, float x, float y, float w, float h, float z,
                     float u, float v, float uw, float vh, float size, int light) {
        quad(pose, buf, tex, x, y, w, h, z, u, v, uw, vh, size, light, -1);
    }

    private static void quad(PoseStack pose, MultiBufferSource buf, ResourceLocation tex, float x, float y, float w, float h, float z,
                             float u, float v, float uw, float vh, float size, int light, int color) {
        var vc = buf.getBuffer(net.minecraft.client.renderer.RenderType.text(tex));
        var m = pose.last().pose();
        float u0 = u / size, v0 = v / size, u1 = (u + uw) / size, v1 = (v + vh) / size;
        vc.vertex(m, x, y, z).color(color).uv(u0, v0).uv2(light).endVertex();
        vc.vertex(m, x, y + h, z).color(color).uv(u0, v1).uv2(light).endVertex();
        vc.vertex(m, x + w, y + h, z).color(color).uv(u1, v1).uv2(light).endVertex();
        vc.vertex(m, x + w, y, z).color(color).uv(u1, v0).uv2(light).endVertex();
    }

    /** Les 5 lignes du titulaire. */
    private static String[] lines(CompoundTag d, boolean license) {
        String fourth = license ? (d.contains("delivre") ? com.minephone.client.gui.Ui.dateNum(d.getLong("delivre")) : "")
                : d.getString("sexe") + (d.getString("taille").isEmpty() ? "" : " · " + d.getString("taille"));
        return new String[]{d.getString("nom"), d.getString("prenom"), d.getString("naissance"), fourth, d.getString("numero")};
    }
}

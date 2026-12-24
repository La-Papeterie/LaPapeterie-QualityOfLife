package fr.lapapeterie.qualityoflife.client;

import static com.minephone.skills.client.HudDraw.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Sous le viseur : ce que fera le clic sur le bloc visé, avec un cadre doré quand une partie précise est visée. Chaque module ajoute sa source. */
public final class Visee implements ClientModInitializer {
    /** @param boite partie visée, en pixels dans le repère du bloc {@code origine} face au nord ; null : le contour ordinaire suffit */
    public record Cible(String texte, BlockPos origine, Direction face, double[] boite) {
        public static Cible de(String texte) {
            return texte == null ? null : new Cible(texte, null, null, null);
        }
    }

    public record Vue(LocalPlayer joueur, Level monde, BlockPos pos, BlockState etat, BlockHitResult point, ItemStack main) {}

    public interface Source {
        /** Null : ce bloc ne me concerne pas. */
        Cible vise(Vue v);
    }

    /** Texte pour ce qui est visé devant les blocs (points des véhicules) ; null : rien. */
    public static java.util.function.Supplier<String> devant = () -> null;
    private static final List<Source> SOURCES = new ArrayList<>();
    private static HitResult vu;
    private static Cible cible;

    public static void ajoute(Source s) {
        SOURCES.add(s);
    }

    /** Calculée une fois par image : le jeu refait son point visé à chaque image. */
    private static Cible cible() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.hitResult == vu) return cible;
        vu = mc.hitResult;
        cible = null;
        if (mc.player == null || mc.level == null || mc.player.isSpectator() || mc.player.isPassenger() || !(vu instanceof BlockHitResult h) || h.getType() != HitResult.Type.BLOCK) return null;
        BlockState s = mc.level.getBlockState(h.getBlockPos());
        if (s.isAir()) return null;
        Vue v = new Vue(mc.player, mc.level, h.getBlockPos(), s, h, mc.player.getMainHandItem());
        for (Source o : SOURCES) if ((cible = o.vise(v)) != null) break;
        return cible;
    }

    @Override
    public void onInitializeClient() {
        Champ.init();
        Actions.init();
        WorldRenderEvents.BLOCK_OUTLINE.register((c, o) -> {
            Cible t = cible();
            if (t == null || t.boite == null || c.consumers() == null) return true;
            double[] z = t.boite;
            PoseStack m = c.matrixStack();
            var cam = c.camera().getPosition();
            m.pushPose();
            m.translate(t.origine.getX() + .5 - cam.x, t.origine.getY() - cam.y, t.origine.getZ() + .5 - cam.z);
            m.mulPose(Axis.YP.rotationDegrees(180 - t.face.toYRot()));
            m.scale(1 / 16f, 1 / 16f, 1 / 16f);
            m.translate(-8, 0, -8);
            LevelRenderer.renderLineBox(m, c.consumers().getBuffer(RenderType.lines()), z[0], z[1], z[2], z[3], z[4], z[5], .93f, .73f, .38f, .9f);
            m.popPose();
            return false;
        });
        HudRenderCallback.EVENT.register((g, pt) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen != null || mc.options.hideGui || !mc.options.getCameraType().isFirstPerson()) return;
            String texte = devant.get();
            if (texte == null) {
                Cible t = cible();
                texte = t == null ? null : t.texte;
            }
            if (texte == null) return;
            float w = width(texte, .9f) + 14, y = g.guiHeight() / 2f + 14;
            plate(g, g.guiWidth() / 2f - w / 2, y, w, 14, 7, .85f);
            text(g, texte, g.guiWidth() / 2f, y + 3.4f, .9f, 0xFFFFFFFF, .5f);
        });
    }
}

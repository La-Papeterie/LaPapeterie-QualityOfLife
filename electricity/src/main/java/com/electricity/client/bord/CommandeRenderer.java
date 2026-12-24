package com.electricity.client.bord;

import com.electricity.bord.CommandeEntity;
import com.electricity.bord.Element;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.lapapeterie.qualityoflife.client.Champ;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.Vec3;

/** Parties mobiles des commandes de bord ; le corps est dans le maillage du chunk. */
final class CommandeRenderer implements BlockEntityRenderer<CommandeEntity> {
    private static final int VERT = 0x46E07A, AMBRE = 0xFFB62E, BLEU = 0x59B4FF, ROUGE = 0xFF5040, BLANC = 0xE8F2FF, ETEINT = 0x3A3E44;
    private final Map<CommandeEntity, float[]> portes = new WeakHashMap<>();

    @Override
    public void render(CommandeEntity be, float partial, PoseStack m, MultiBufferSource b, int light, int overlay) {
        BordClient.Etat e = BordClient.etat(be);
        Element k = be.element();
        Dessin.oriente(m, be.getBlockState().getValue(HorizontalDirectionalBlock.FACING));
        switch (k) {
            case VOLANT -> {
                Dessin.pivote(m, k.o.x, k.o.y, k.o.z, Dessin.autour(k.n, e == null ? 0 : -e.barreVue * 360 * BordClient.TOURS));
                Dessin.piece(m, b, "boat_wheel_roue", "boat_wheel", light);
            }
            case GAZ -> {
                m.pushPose();
                Dessin.pivote(m, 8, 3.5, 8.5, Axis.XP.rotationDegrees((float) (e == null ? 0 : e.gazVu * BordClient.COURSE)));
                Dessin.piece(m, b, "boat_throttle_levier", "boat_throttle", light);
                m.popPose();
                boolean on = e != null && e.contact();
                Dessin.voyant(m, b, "boat_throttle_v0", !on ? ETEINT : Math.abs(e.gazVu) < 0.02 ? VERT : e.gazVu > 0 ? BLANC : AMBRE, light, on);
            }
            case CONSOLE -> {
                for (Element.Bouton x : Element.Bouton.values()) {
                    int i = x.ordinal();
                    double p = be.getBlockPos().equals(BordClient.presse) && BordClient.bouton == i ? enfonce() : 0;
                    m.pushPose();
                    m.translate(-k.n.x * p, -k.n.y * p, -k.n.z * p);
                    Dessin.piece(m, b, "boat_console_b" + i, "boat_console", light);
                    boolean on = e != null && switch (x) {
                        case CONTACT -> e.a(1);
                        case FEUX -> e.a(2);
                        case CORNE -> e.a(4);
                        case ANCRE -> e.a(8);
                        case CAP -> e.a(16);
                        case QUILLE -> e.a(32);
                    };
                    int c = switch (x) {
                        case CONTACT -> VERT;
                        case ANCRE -> ROUGE;
                        case CAP -> AMBRE;
                        case QUILLE -> BLEU;
                        default -> BLANC;
                    };
                    // Sous tension, chaque anneau reste faiblement éclairé, comme sur un vrai tableau.
                    boolean veille = e != null && e.a(64);
                    Dessin.voyant(m, b, "boat_console_v" + i, on ? c : veille ? sombre(c) : ETEINT, light, on || veille);
                    m.popPose();
                }
            }
            case ECRAN -> {
                for (int i = 0; i < Element.TOUCHES.length; i++) {
                    double p = be.getBlockPos().equals(BordClient.presse) && BordClient.bouton == i ? enfonce() * 0.6 : 0;
                    m.pushPose();
                    m.translate(-k.n.x * p, -k.n.y * p, -k.n.z * p);
                    Dessin.piece(m, b, "boat_display_t" + i, "boat_display", light);
                    m.popPose();
                }
                if (!Champ.ombre()) dalle(be, e, m, b);
            }
            case PUPITRE -> {
                float[] a = portes.computeIfAbsent(be, x -> new float[]{0, System.nanoTime() / 1_000_000 % 1_000_000});
                float t = System.nanoTime() / 1_000_000 % 1_000_000, dt = Math.max(0, Math.min(0.05F, (t - a[1]) / 1000));
                a[1] = t;
                a[0] += ((be.ouvert ? 1 : 0) - a[0]) * (1 - (float) Math.exp(-dt * 9));
                for (int s = -1; s <= 1; s += 2) {
                    m.pushPose();
                    Dessin.pivote(m, 8 + s * 7.2, 0, 0.9, Axis.YP.rotationDegrees(-s * 105 * a[0]));
                    Dessin.piece(m, b, s < 0 ? "boat_desk_pd" : "boat_desk_pg", "boat_desk", light);
                    m.popPose();
                }
            }
        }
        m.popPose();
    }

    private static int sombre(int c) { return (c >> 16 & 255) * 2 / 7 << 16 | (c >> 8 & 255) * 2 / 7 << 8 | (c & 255) * 2 / 7; }

    /** Course d'un bouton, en blocs : il s'enfonce puis remonte en un cinquième de seconde. */
    private static double enfonce() {
        double t = (System.nanoTime() - BordClient.instant) / 2e8;
        return t < 0 || t > 1 ? 0 : 0.035 * Math.sin(Math.PI * Math.min(1, t));
    }

    private static void dalle(CommandeEntity be, BordClient.Etat e, PoseStack m, MultiBufferSource b) {
        var image = Ecran.de(be.getBlockPos()).image(be, e);
        if (image == null) return;
        Element k = Element.ECRAN;
        VertexConsumer v = b.getBuffer(RenderType.text(image));
        double[][] c = {{-1, 1, 0, 0}, {-1, -1, 0, 1}, {1, -1, 1, 1}, {1, 1, 1, 0}};
        for (double[] q : c) {
            Vec3 p = k.o.add(k.u.scale(q[0] * Element.DALLE_X)).add(k.v.scale(q[1] * Element.DALLE_Y)).add(k.n.scale(0.03)).scale(1 / 16.0);
            v.vertex(m.last().pose(), (float) p.x, (float) p.y, (float) p.z).color(255, 255, 255, 255).uv((float) q[2], (float) q[3]).uv2(LightTexture.FULL_BRIGHT).endVertex();
        }
    }
}

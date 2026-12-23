package fr.lapapeterie.mobilier.client;

import fr.lapapeterie.mobilier.Peinture;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Peinture des murs, côté image. Rien n'est posé par-dessus le mur : les faces du bloc sont elles-mêmes recolorées quand le tronçon est construit.
 * Donc pas de scintillement, les ombres et les shaders du bloc, et aucun coût par image.
 */
public final class PeintureClient {
    /** Lu par les fils qui construisent les tronçons. */
    private static final Map<Long, int[]> BLOCS = new ConcurrentHashMap<>();
    private static final Map<Long, Set<Long>> CHUNKS = new ConcurrentHashMap<>();
    private static ClientLevel monde;

    private PeintureClient() {}

    static void init() {
        ClientPlayNetworking.registerGlobalReceiver(Peinture.PAQUET, (mc, h, b, r) -> {
            int n = b.readVarInt();
            long[] p = new long[n];
            int[][] c = new int[n][6];
            for (int i = 0; i < n; i++) {
                p[i] = b.readLong();
                for (int k = 0; k < 6; k++) c[i][k] = b.readInt();
            }
            mc.execute(() -> recoit(mc, p, c));
        });
        ClientChunkEvents.CHUNK_UNLOAD.register((l, c) -> {
            Set<Long> s = l == monde ? CHUNKS.remove(c.getPos().toLong()) : null;
            if (s != null) s.forEach(BLOCS::remove);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(PeintureClient::vide));
    }

    private static void vide() {
        BLOCS.clear();
        CHUNKS.clear();
    }

    private static void recoit(Minecraft mc, long[] p, int[][] c) {
        if (monde != mc.level) {
            vide();
            monde = mc.level;
        }
        Set<Long> sections = new HashSet<>();
        for (int i = 0; i < p.length; i++) {
            BlockPos pos = BlockPos.of(p[i]);
            Set<Long> s = CHUNKS.computeIfAbsent(ChunkPos.asLong(pos), k -> new HashSet<>());
            if (Arrays.stream(c[i]).allMatch(v -> v == 0)) {
                s.remove(p[i]);
                BLOCS.remove(p[i]);
            } else {
                s.add(p[i]);
                BLOCS.put(p[i], c[i]);
            }
            if (sections.add(net.minecraft.core.SectionPos.asLong(pos))) mc.levelRenderer.setBlocksDirty(pos.getX(), pos.getY(), pos.getZ(), pos.getX(), pos.getY(), pos.getZ());
        }
    }

    /** Le modèle à dessiner pour ce bloc : le sien, ou le sien repeint. */
    public static BakedModel habille(BlockPos p, BakedModel m) {
        int[] c = BLOCS.isEmpty() ? null : BLOCS.get(p.asLong());
        return c == null || m instanceof Peint || !RendererAccess.INSTANCE.hasRenderer() ? m : new Peint(m, c);
    }

    private static final class Peint extends ForwardingBakedModel {
        private final int[] c;

        Peint(BakedModel m, int[] c) {
            wrapped = m;
            this.c = c;
        }

        @Override
        public boolean isVanillaAdapter() {
            return false;
        }

        @Override
        public void emitBlockQuads(BlockAndTintGetter l, BlockState s, BlockPos p, Supplier<RandomSource> r, RenderContext x) {
            TextureAtlasSprite image = Modeles.image("peinture");
            Renderer moteur = RendererAccess.INSTANCE.getRenderer();
            RenderMaterial mat = moteur.materialFinder().blendMode(BlendMode.SOLID).find();
            x.pushTransform(q -> {
                int v = c[q.lightFace().ordinal()];
                if (v == 0) return true;
                q.spriteBake(image, MutableQuadView.BAKE_LOCK_UV).colorIndex(-1).color(v, v, v, v).material(mat);
                return true;
            });
            super.emitBlockQuads(l, s, p, r, x);
            x.popTransform();
        }
    }
}

package com.electricity.bord;

import com.electricity.block.CableBlock;
import com.simibubi.create.content.kinetics.base.IRotate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Lit les blocs d'un navire par petits lots, sur le fil du jeu, puis calcule sa {@link Coque} sur un autre fil. */
final class Releve {
    /** Au-delà, la mémoire et le temps de lecture deviennent déraisonnables : 200 x 200 x 200. */
    private static final long MAX = 8_000_000;
    /** Sections de 4 096 blocs lues par tick. */
    private static final int LOT = 16;
    /** Poids d'une pile complète d'objets dans un coffre, en tonnes. */
    static final double PILE = 0.1;
    private static final Map<BlockState, Integer> FORMES = new IdentityHashMap<>();
    private static final ResourceLocation FLOTTEUR_EUREKA = new ResourceLocation("vs_eureka", "floater");
    private static final BooleanProperty[] BRAS = {BlockStateProperties.DOWN, BlockStateProperties.UP, BlockStateProperties.NORTH, BlockStateProperties.SOUTH, BlockStateProperties.WEST, BlockStateProperties.EAST};

    /** Bout d'un tuyau ou face d'une pompe : première case, direction, et nombre de blocs pleins que l'on peut traverser. */
    private record Bout(int x, int y, int z, Direction d, int murs, boolean direct) {}

    /** Ce qui sert à une pompe : son compartiment, et les cases où elle touche la mer. */
    record Plomberie(Coque.Cuve cuve, List<BlockPos> mer) {}

    /** @param fret poids des coffres (t) ; {@code eureka} : flotteurs d'Eureka, quinze par bloc, moins le signal de redstone */
    record Resultat(Coque coque, BlockPos origine, double fret, int eureka, Map<PompeEntity, Plomberie> pompes) {
        int quille() { return origine.getY() + coque.quille; }
    }

    private final ServerLevel level;
    private final int x0, y0, z0, nx, ny, nz;
    private final byte[] faces, plein;
    private final List<PompeEntity> pompes;
    private final Set<Object> stocks = Collections.newSetFromMap(new IdentityHashMap<>());
    private double fret;
    private int eureka, section;

    private Releve(ServerLevel level, int[] b, List<PompeEntity> pompes) {
        this.level = level;
        this.pompes = List.copyOf(pompes);
        x0 = b[0] - 1;
        y0 = b[1] - 1;
        z0 = b[2] - 1;
        nx = b[3] - x0 + 2;
        ny = b[4] - y0 + 2;
        nz = b[5] - z0 + 2;
        faces = new byte[nx * ny * nz];
        plein = new byte[faces.length];
    }

    /** @param b coins du navire, compris ; renvoie null s'il est trop grand */
    static Releve de(ServerLevel l, int[] b, List<PompeEntity> pompes) { return (b[3] - b[0] + 3L) * (b[4] - b[1] + 3L) * (b[5] - b[2] + 3L) > MAX ? null : new Releve(l, b, pompes); }

    /** Lit un lot de plus. Vrai quand tout est lu. */
    boolean avance() {
        int cx0 = x0 >> 4, cz0 = z0 >> 4, sy0 = y0 >> 4, cx = (x0 + nx - 1 >> 4) - cx0 + 1, cz = (z0 + nz - 1 >> 4) - cz0 + 1, sy = (y0 + ny - 1 >> 4) - sy0 + 1;
        for (int fait = 0; section < cx * cz * sy; section++) {
            if (fait >= LOT) return false;
            LevelChunk c = level.getChunk(cx0 + section / sy % cx, cz0 + section / sy / cx);
            int s = sy0 + section % sy, i = c.getSectionIndexFromSectionY(s);
            if (i < 0 || i >= c.getSectionsCount() || c.getSection(i).hasOnlyAir()) continue;
            fait++;
            lit(c, c.getSection(i), s);
        }
        return true;
    }

    private void lit(LevelChunk c, LevelChunkSection s, int sy) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int bx = c.getPos().getMinBlockX(), by = SectionPos.sectionToBlockCoord(sy), bz = c.getPos().getMinBlockZ();
        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            BlockState st = s.getBlockState(x, y, z);
            if (st.isAir()) continue;
            p.set(bx + x, by + y, bz + z);
            int i = indice(p.getX(), p.getY(), p.getZ());
            if (i < 0) continue;
            int f = forme(st, p);
            faces[i] = (byte) (f & 63);
            plein[i] = (byte) (f >> 8);
            if (!st.hasBlockEntity()) {
                if (BuiltInRegistries.BLOCK.getKey(st.getBlock()).equals(FLOTTEUR_EUREKA)) eureka += 15 - (st.hasProperty(BlockStateProperties.POWER) ? st.getValue(BlockStateProperties.POWER) : 0);
                continue;
            }
            BlockEntity be = c.getBlockEntity(p);
            if (be != null) fret += PILE * piles(be);
        }
    }

    private int indice(int x, int y, int z) { return x < x0 || y < y0 || z < z0 || x >= x0 + nx || y >= y0 + ny || z >= z0 + nz ? -1 : ((y - y0) * nz + z - z0) * nx + x - x0; }

    /** Faces qui arrêtent l'eau, et part de la case occupée (seizièmes, huit bits plus haut). Gardé par état de bloc : sa forme ne dépend presque jamais de l'endroit. */
    private int forme(BlockState s, BlockPos p) {
        Integer connu = FORMES.get(s);
        if (connu != null) return connu;
        VoxelShape v = s.getCollisionShape(level, p);
        double[] vol = {0};
        v.forAllBoxes((a, b, c, d, e, f) -> vol[0] += Math.max(0, Math.min(1, d) - Math.max(0, a)) * Math.max(0, Math.min(1, e) - Math.max(0, b)) * Math.max(0, Math.min(1, f) - Math.max(0, c)));
        int f = 0;
        if (traversee(s.getBlock())) f = Coque.ETANCHE;
        else if (!v.isEmpty()) for (Direction d : Direction.values()) if (Block.isFaceFull(v, d)) f |= 1 << d.ordinal();
        f |= (vol[0] <= 0 ? 0 : (int) Math.max(1, Math.min(16, Math.round(vol[0] * 16)))) << 8;
        FORMES.put(s, f);
        return f;
    }

    /** Ce qui se pose dans une paroi sans la percer : hublots, portes, tuyaux, câbles, arbres de Create. */
    private static boolean traversee(Block b) {
        return b instanceof DoorBlock || b instanceof IronBarsBlock && b != Blocks.IRON_BARS || b instanceof CableBlock || b instanceof IRotate || BuiltInRegistries.BLOCK.getKey(b).getPath().contains("pipe");
    }

    /** Nombre de piles complètes que contient ce coffre, ce tonneau ou ce caisson de Create. */
    private double piles(BlockEntity be) {
        double n = 0;
        if (be instanceof Container c) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack s = c.getItem(i);
                if (!s.isEmpty()) n += s.getCount() / (double) s.getMaxStackSize();
            }
            return n;
        }
        Storage<ItemVariant> t = ItemStorage.SIDED.find(level, be.getBlockPos(), be.getBlockState(), be, null);
        // Un caisson de plusieurs blocs montre le même stock partout : on ne le pèse qu'une fois.
        if (t == null || !stocks.add(t)) return 0;
        for (StorageView<ItemVariant> v : t) if (!v.isResourceBlank()) n += Math.min(64, v.getAmount() / (double) v.getResource().getItem().getMaxStackSize());
        return n;
    }

    // ---------------------------------------------------------------- tuyaux

    private static boolean tuyau(BlockState s) {
        ResourceLocation n = BuiltInRegistries.BLOCK.getKey(s.getBlock());
        return n.getNamespace().equals("flowcraft") && n.getPath().contains("pipe") && s.hasProperty(BlockStateProperties.DOWN) && s.hasProperty(BlockStateProperties.EAST);
    }

    /** Suit les tuyaux de Flowcraft depuis la pompe. Un tuyau relié d'un seul côté est ouvert de l'autre, au besoin à travers une paroi. */
    private List<Bout> bouts(BlockPos pompe) {
        List<Bout> out = new ArrayList<>();
        ArrayDeque<BlockPos> file = new ArrayDeque<>();
        Set<BlockPos> vus = new HashSet<>();
        for (Direction d : Direction.values()) {
            BlockPos n = pompe.relative(d);
            BlockState s = level.getBlockState(n);
            if (tuyau(s) && s.getValue(BRAS[d.getOpposite().ordinal()])) {
                if (vus.add(n)) file.add(n);
            } else out.add(new Bout(n.getX(), n.getY(), n.getZ(), d, 2, true));
        }
        while (!file.isEmpty() && vus.size() < 800) {
            BlockPos p = file.poll();
            BlockState s = level.getBlockState(p);
            int liens = 0;
            Direction seul = null;
            for (Direction d : Direction.values()) if (s.getValue(BRAS[d.ordinal()])) {
                liens++;
                seul = d;
                BlockPos n = p.relative(d);
                if (tuyau(level.getBlockState(n)) && vus.add(n)) file.add(n);
            }
            if (liens != 1) continue;
            Direction d = seul.getOpposite();
            BlockPos n = p.relative(d);
            out.add(new Bout(n.getX(), n.getY(), n.getZ(), d, 1, false));
        }
        return out;
    }

    /** À appeler une fois tout lu, sur le fil du jeu. */
    CompletableFuture<Resultat> calcule() {
        Map<PompeEntity, List<Bout>> bouts = new LinkedHashMap<>();
        for (PompeEntity p : pompes) if (!p.isRemoved()) bouts.put(p, bouts(p.getBlockPos()));
        return CompletableFuture.supplyAsync(() -> {
            Coque c = new Coque(nx, ny, nz, faces, plein);
            BitSet pris = new BitSet();
            Map<PompeEntity, Plomberie> m = new LinkedHashMap<>();
            bouts.forEach((p, l) -> m.put(p, plomberie(c, l, pris)));
            return new Resultat(c, new BlockPos(x0, y0, z0), fret, eureka, m);
        }, Util.backgroundExecutor());
    }

    private Plomberie plomberie(Coque c, List<Bout> bouts, BitSet pris) {
        List<BlockPos> mer = new ArrayList<>();
        List<Integer> loin = new ArrayList<>(), ici = new ArrayList<>();
        for (Bout b : bouts) {
            int x = b.x, y = b.y, z = b.z;
            boolean mur = false;
            for (int k = 0; k <= b.murs; k++, x += b.d.getStepX(), y += b.d.getStepY(), z += b.d.getStepZ()) {
                int i = indice(x, y, z);
                if (c.etanche(i)) {
                    mur = true;
                    continue;
                }
                if (c.dehors(i)) mer.add(new BlockPos(x, y, z));
                else if (!b.direct) loin.add(i);
                else if (!mur) ici.add(i);
                break;
            }
        }
        // Une pompe raccordée à un compartiment par ses tuyaux ne noie pas la salle des machines où elle est posée.
        return new Plomberie(c.cuve(loin.isEmpty() ? ici : loin, pris), mer);
    }
}

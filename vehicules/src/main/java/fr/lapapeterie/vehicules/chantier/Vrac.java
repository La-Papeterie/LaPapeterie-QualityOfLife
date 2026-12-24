package fr.lapapeterie.vehicules.chantier;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Matières en vrac : un bloc creusé vaut une unité, rendue plus tard en un bloc. L'ordre est sauvegardé : ajouter à la fin seulement. */
public enum Vrac {
    TERRE("terre", Blocks.DIRT, 0),
    TERRE_STERILE("terre stérile", Blocks.COARSE_DIRT, 0),
    TERRE_RACINES("terre racinée", Blocks.ROOTED_DIRT, 0),
    BOUE("boue", Blocks.MUD, 0),
    SABLE("sable", Blocks.SAND, 1),
    SABLE_ROUGE("sable rouge", Blocks.RED_SAND, 1),
    GRAVIER("gravier", Blocks.GRAVEL, 2),
    ARGILE("argile", Blocks.CLAY, 3);

    public static final Vrac[] TOUS = values();

    public final String nom;
    public final Block bloc;
    /** Aspect du chargement dans les modèles des engins : 0 terre, 1 sable, 2 gravier, 3 argile. */
    public final int aspect;

    Vrac(String nom, Block bloc, int aspect) {
        this.nom = nom;
        this.bloc = bloc;
        this.aspect = aspect;
    }

    public Item item() {
        return bloc.asItem();
    }

    /** Matière donnée par ce bloc, ou null s'il ne se creuse pas. */
    public static Vrac de(BlockState s) {
        if (s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.PODZOL) || s.is(Blocks.MYCELIUM) || s.is(Blocks.DIRT_PATH) || s.is(Blocks.FARMLAND)) return TERRE;
        for (Vrac v : TOUS) if (s.is(v.bloc)) return v;
        return null;
    }

    /** La matière la plus présente, ou null si tout est vide. */
    public static Vrac principale(int[] q) {
        Vrac m = null;
        for (Vrac v : TOUS) if (q[v.ordinal()] > 0 && (m == null || q[v.ordinal()] > q[m.ordinal()])) m = v;
        return m;
    }

    /** Une unité au hasard, selon les quantités : un chargement mélangé se verse mélangé. Null si tout est vide. */
    public static Vrac auHasard(int[] q, net.minecraft.util.RandomSource r) {
        int t = total(q);
        if (t <= 0) return null;
        int n = r.nextInt(t);
        for (Vrac v : TOUS) if ((n -= q[v.ordinal()]) < 0) return v;
        return null;
    }

    public static int total(int[] q) {
        int t = 0;
        for (int n : q) t += n;
        return t;
    }
}

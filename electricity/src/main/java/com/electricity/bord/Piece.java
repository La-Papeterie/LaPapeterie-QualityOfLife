package com.electricity.bord;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Entité de bloc qui fait partie d'un bord : commande, moteur, batterie ou feu. */
public interface Piece {
    /** Lien vers le bord : sauvegardé avec chaque pièce, pour survivre à l'assemblage et au démontage du bateau. */
    final class Lien {
        public Bord bord;
        CompoundTag lu;
        /** Numéro connu des joueurs (0 : aucun). */
        public int numero;

        public void save(CompoundTag t) {
            CompoundTag e = bord != null ? bord.etat() : lu;
            if (e != null) t.put("Bord", e);
            t.putInt("Numero", numero);
        }

        public void load(CompoundTag t) {
            if (t.contains("Bord")) lu = t.getCompound("Bord");
            numero = t.getInt("Numero");
        }
    }

    Lien lien();

    /** Le numéro du bord a changé : à montrer aux joueurs. */
    void montre();

    default BlockEntity entite() { return (BlockEntity) this; }
}

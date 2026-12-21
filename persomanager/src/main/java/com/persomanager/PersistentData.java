package com.persomanager;

import net.minecraft.nbt.CompoundTag;

/** Remplace getPersistentData() de Forge ; même balise « ForgeData » pour garder les personnages d'un monde Forge. */
public interface PersistentData {
    CompoundTag persomanager$data();
}

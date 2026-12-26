package com.minephone.network;

import net.minecraft.nbt.CompoundTag;

/** Pour l'aperçu : note ce qui partirait au serveur. */
public final class Net {
    public static final java.util.List<String> ENVOIS = new java.util.ArrayList<>();
    public static void toServer(CompoundTag t) { ENVOIS.add(t.toString()); }
}

package com.minephone.client.pc;

import com.minephone.network.Net;
import net.minecraft.nbt.CompoundTag;

import java.lang.ref.WeakReference;

/** Fenêtre « Tableau de bord ». */
public final class TableauWin extends PlancheWin {
    private static WeakReference<Tableau> ouverte = new WeakReference<>(null);

    public TableauWin() {
        super("Tableau de bord", "tableau", new Tableau(Net::toServer), .86f, .9f);
        ouverte = new WeakReference<>((Tableau) planche);
    }

    public static void recoit(CompoundTag t) {
        Tableau p = ouverte.get();
        if (p != null) p.recoit(t);
    }
}

package com.electricity.client;

import com.minephone.client.pc.PlancheWin;
import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;

/** Fenêtre « Réseau électrique » de l'ordinateur. */
public final class ReseauWin extends PlancheWin {
    private static WeakReference<ReseauPc> ouverte = new WeakReference<>(null);

    public ReseauWin() {
        super("Réseau électrique", "reseau", new ReseauPc(new ReseauPc.Monde() {
            @Override public double[] moi() {
                var p = Minecraft.getInstance().player;
                return p == null ? new double[2] : new double[]{p.getX(), p.getZ()};
            }

            @Override public void envoie(CompoundTag t) { ElectricityClient.send("reseau", t); }
        }));
        ouverte = new WeakReference<>((ReseauPc) planche);
    }

    /** Une coupure vient d'arriver : la fenêtre se met à jour sans attendre. */
    static void incident() {
        ReseauPc p = ouverte.get();
        if (p != null) p.presse();
    }

    static void recoit(CompoundTag t) {
        ReseauPc p = ouverte.get();
        if (p != null) p.recoit(t);
    }
}

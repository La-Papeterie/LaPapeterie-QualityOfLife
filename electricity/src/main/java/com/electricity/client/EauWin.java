package com.electricity.client;

import com.minephone.client.pc.PlancheWin;
import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;

/** Fenêtre « Réseau d'eau » de l'ordinateur. */
public final class EauWin extends PlancheWin {
    private static WeakReference<EauPc> ouverte = new WeakReference<>(null);

    public EauWin() {
        super("Réseau d'eau", "eau", new EauPc(new ReseauPc.Monde() {
            @Override public double[] moi() {
                var p = Minecraft.getInstance().player;
                return p == null ? new double[2] : new double[]{p.getX(), p.getZ()};
            }

            @Override public void envoie(CompoundTag t) { ElectricityClient.send("eau", t); }
        }));
        ouverte = new WeakReference<>((EauPc) planche);
    }

    static void recoit(CompoundTag t) {
        EauPc p = ouverte.get();
        if (p != null) p.recoit(t);
    }
}

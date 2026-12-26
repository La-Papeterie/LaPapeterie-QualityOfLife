package com.minephone.client.pc;

import com.minephone.client.Gps;
import com.minephone.network.Net;
import com.minephone.quetes.Mission;
import com.minephone.quetes.client.ClientQuetes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;

/** Fenêtre du GPS Studio. */
public final class GpsAdminWin extends PlancheWin {
    public GpsAdminWin() {
        super("GPS Studio", "gps", new GpsStudio(new Jeu()));
        CompoundTag t = new CompoundTag();
        t.putString("a", "gps_sync");
        Net.toServer(t);
        ClientQuetes.envoie("quete_sync", "");
    }

    void quetes() { ((GpsStudio) planche).quetes(); }

    private static final class Jeu implements GpsStudio.Monde {
        private static final Minecraft MC = Minecraft.getInstance();

        @Override public String dim() { return MC.level == null ? "" : MC.level.dimension().location().toString(); }
        @Override public double[] moi() { return MC.player == null ? new double[3] : new double[]{MC.player.getX(), MC.player.getY(), MC.player.getZ()}; }

        @Override
        public List<Object[]> autres() {
            List<Object[]> l = new ArrayList<>();
            if (MC.level != null) for (var p : MC.level.players()) if (p != MC.player) l.add(new Object[]{p.getGameProfile().getName(), p.getX(), p.getZ()});
            return l;
        }

        @Override public boolean admin() { return Gps.admin; }
        @Override public List<CompoundTag> lieux() { return Gps.PLACES; }
        @Override public List<Mission> missions() { return ClientQuetes.MISSIONS; }
        @Override public String touche() { return ClientQuetes.TOUCHE.getTranslatedKeyMessage().getString().toUpperCase(); }
        @Override public void envoie(CompoundTag t) { Net.toServer(t); }
        @Override public int bas() { return MC.level == null ? 0 : MC.level.getMinBuildHeight() + 1; }
    }
}

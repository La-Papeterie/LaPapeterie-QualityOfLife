package com.minephone.client;

import com.minephone.Secours;
import com.minephone.network.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;

/** Alertes d'urgence reçues du serveur : les miennes, et celles de mon service si je suis de garde. */
public final class ClientUrgences {
    public static final List<CompoundTag> alertes = new ArrayList<>();
    public static CompoundTag dispo = new CompoundTag();
    /** Numéros auxquels je réponds, séparés par des espaces ("" = pas du métier). */
    public static String services = "";
    public static boolean duty, loaded;

    private ClientUrgences() {}

    public static void request() {
        Net.toServer(ClientPhone.action("urg_sync"));
    }

    public static void appelle(String num, String motif) {
        CompoundTag t = ClientPhone.action("urg_call");
        t.putString("num", Secours.service(num));
        t.putString("motif", motif);
        Net.toServer(t);
    }

    /** Service à la demande : « taxi » ou « depannage ». */
    public static void demande(String service, String motif) {
        CompoundTag t = ClientPhone.action("urg_call");
        t.putString("num", service);
        t.putString("motif", motif);
        Net.toServer(t);
    }

    public static void duty(boolean on) {
        CompoundTag t = ClientPhone.action("urg_duty");
        t.putBoolean("on", on);
        Net.toServer(t);
    }

    /** urg_take, urg_done ou urg_cancel. */
    public static void action(String a, long id) {
        CompoundTag t = ClientPhone.action(a);
        t.putLong("alerte", id);
        Net.toServer(t);
    }

    static void update(CompoundTag t) {
        alertes.clear();
        for (Tag x : t.getList("alertes", Tag.TAG_COMPOUND)) alertes.add((CompoundTag) x);
        dispo = t.getCompound("dispo");
        services = t.getString("services");
        duty = t.getBoolean("duty");
        loaded = true;
    }

    /** Nouvelle alerte pour mon service : bandeau et sirène à deux tons, même en silencieux. */
    static void nouvelle(CompoundTag a) {
        Banners.push(Secours.appli(a.getString("num")), Secours.nom(a.getString("num")) + " · " + a.getString("motif"), a.getString("nom") + distance(a));
        var mc = Minecraft.getInstance();
        for (int i = 0; i < (Secours.NUMEROS.contains(a.getString("num")) ? 6 : 1); i++) { // pas de sirène pour un taxi
            float ton = i % 2 == 0 ? 1.19f : 0.89f;
            Scheduler.later(1 + i * 7, () -> mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT.value(), ton, 0.8f)));
        }
    }

    public static boolean ici(CompoundTag a) {
        var l = Minecraft.getInstance().level;
        return l != null && l.dimension().location().toString().equals(a.getString("dim"));
    }

    /** « · 240 m », ou « · autre monde ». */
    public static String distance(CompoundTag a) {
        var p = Minecraft.getInstance().player;
        if (p == null) return "";
        if (!ici(a)) return " · autre monde";
        return " · " + Gps.distanceText((int) Math.hypot(a.getInt("x") - p.getX(), a.getInt("z") - p.getZ()));
    }

    /** Itinéraire jusqu'à l'alerte : téléphone, mini-carte et CarPlay suivent le même GPS. */
    public static void itineraire(CompoundTag a) {
        if (!ici(a)) {
            ClientPhone.notify("urgences", "Urgences", "L'appel vient d'un autre monde : pas d'itinéraire");
            return;
        }
        Gps.start(a.getInt("x"), a.getInt("y"), a.getInt("z"), Secours.nom(a.getString("num")) + " · " + a.getString("motif"));
    }
}

package com.minephone.sante.client;

import com.cinematv.entity.SeatEntity;
import com.minephone.client.ClientPhone;
import com.minephone.network.Net;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import org.lwjgl.glfw.GLFW;

import java.util.UUID;

/** Mon état de santé, envoyé par le serveur, la touche « Secourir » et l'ouverture des deux écrans. */
public final class ClientSante {
    private ClientSante() {}

    public static final KeyMapping SECOURIR = new KeyMapping("key.multimedia.secourir", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.minephone");

    /** Ticks restants et attente avant de pouvoir abandonner ; décomptés ici entre deux messages. */
    public static int ko, abandon;
    public static boolean secours, appel;
    public static CompoundTag blessures = new CompoundTag();
    /** Geste en cours. */
    static String acte = "";
    static int duree, fait;
    /** Blessé le plus proche, ou null. */
    static Player proche;
    private static int tick;

    public static void reset() {
        ko = abandon = duree = fait = 0;
        secours = appel = false;
        blessures = new CompoundTag();
        acte = "";
        proche = null;
    }

    public static void receive(String a, CompoundTag t) {
        Minecraft mc = Minecraft.getInstance();
        switch (a) {
            case "sante" -> {
                ko = t.getInt("ko");
                abandon = t.getInt("abandon");
                secours = t.getBoolean("secours");
                appel = t.getBoolean("appel");
                blessures = t.getCompound("b");
            }
            case "sante_vue" -> {
                if (mc.screen instanceof SoinsScreen s) s.recoit(t);
            }
            default -> {
                acte = t.getString("label");
                duree = t.getInt("duree");
                fait = 0;
            }
        }
    }

    public static void envoie(String a, UUID id, String quoi) {
        CompoundTag t = ClientPhone.action(a);
        if (id != null) t.putUUID("id", id);
        t.putString("quoi", quoi);
        Net.toServer(t);
    }

    public static Player proche() {
        return proche != null && proche.isAlive() && !proche.isRemoved() ? proche : null;
    }

    static boolean inconscient(Entity e) {
        return e.getVehicle() instanceof SeatEntity s && s.style() == SeatEntity.INCONSCIENT;
    }

    /** Vrai si cette personne porte un blessé dans ses bras. */
    public static boolean porte(LivingEntity e) {
        if (!(e instanceof Player) || e.level().players().size() < 2) return false;
        for (Player o : e.level().players()) if (o.getVehicle() instanceof SeatEntity s && s.style() == SeatEntity.INCONSCIENT && s.porteur() == e) return true;
        return false;
    }

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) return;
        tick++;
        if (!acte.isEmpty() && fait < duree) fait++;
        if (ko > 0) {
            ko = Math.max(1, ko - 1);
            abandon = Math.max(0, abandon - 1);
            if (p.isAlive() && !(mc.screen instanceof InconscientScreen || mc.screen instanceof ChatScreen || mc.screen instanceof PauseScreen || mc.screen instanceof DeathScreen)
                    && (mc.screen == null || tick % 20 == 0)) mc.setScreen(new InconscientScreen());
            if (tick % 34 == 0) p.playSound(SoundEvents.WARDEN_HEARTBEAT, .8f, .8f);
        } else if (mc.screen instanceof InconscientScreen) mc.setScreen(null);
        if (tick % 5 == 0) {
            proche = null;
            double min = 4 * 4;
            if (ko == 0) for (Player o : p.level().players()) {
                double d = o == p ? 1e9 : o.distanceToSqr(p);
                if (d < min && inconscient(o)) {
                    min = d;
                    proche = o;
                }
            }
        }
        while (SECOURIR.consumeClick()) {
            if (ko > 0 || mc.screen != null || p.isSpectator()) continue;
            Player o = proche() != null ? proche : mc.hitResult instanceof EntityHitResult h && h.getEntity() instanceof Player q ? q : assis(p);
            if (!com.minephone.justice.client.ClientJustice.interpelle(o)) mc.setScreen(new SoinsScreen(o.getUUID()));
        }
    }

    /** Un passager proche (un blessé dans un véhicule n'a plus la posture allongée), sinon soi-même. */
    private static Player assis(LocalPlayer p) {
        Player r = p;
        double min = 4 * 4;
        if (!p.isPassenger()) for (Player o : p.level().players()) {
            double d = o == p ? 1e9 : o.distanceToSqr(p);
            if (d < min && o.isPassenger() && !(o.getVehicle() instanceof SeatEntity)) {
                min = d;
                r = o;
            }
        }
        return r;
    }
}

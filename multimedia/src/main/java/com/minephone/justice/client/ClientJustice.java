package com.minephone.justice.client;

import com.minephone.client.ClientPhone;
import com.minephone.network.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Police côté client : qui est menotté, mes plaintes, le fichier, et le menu d'interpellation. */
public final class ClientJustice {
    private ClientJustice() {}

    private static final Set<UUID> MENOTTES = new HashSet<>();
    public static boolean police, mairie;
    public static ListTag plaintes = new ListTag(), gens = new ListTag(), cellules = new ListTag(), ecrans = new ListTag();
    /** Dossier ouvert dans l'appli. */
    public static CompoundTag dossier;

    public static void init() {
        net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((p, w, h, e, hit) -> {
            if (!w.isClientSide || h != InteractionHand.MAIN_HAND || !p.getMainHandItem().isEmpty() || !(e instanceof Player o) || !interpelle(o)) return InteractionResult.PASS;
            return InteractionResult.SUCCESS;
        });
    }

    /** Ouvre le menu d'interpellation si je suis policier et que cette personne est menottée. */
    public static boolean interpelle(Player o) {
        var mc = Minecraft.getInstance();
        if (!police || o == mc.player || !menotte(o) || mc.screen != null) return false;
        mc.execute(() -> mc.setScreen(new InterpellationScreen(o.getUUID())));
        return true;
    }

    public static boolean menotte(LivingEntity e) {
        return !MENOTTES.isEmpty() && MENOTTES.contains(e.getUUID());
    }

    public static void reset() {
        MENOTTES.clear();
        police = mairie = false;
        plaintes = new ListTag();
        gens = new ListTag();
        cellules = new ListTag();
        ecrans = new ListTag();
        dossier = null;
    }

    public static void receive(String a, CompoundTag t) {
        switch (a) {
            case "justice" -> {
                police = t.getBoolean("police");
                mairie = t.getBoolean("mairie");
                plaintes = t.getList("plaintes", Tag.TAG_COMPOUND);
                gens = t.getList("gens", Tag.TAG_COMPOUND);
                cellules = t.getList("cellules", Tag.TAG_COMPOUND);
                ecrans = t.getList("ecrans", Tag.TAG_COMPOUND);
            }
            case "justice_etats" -> {
                MENOTTES.clear();
                for (String s : t.getString("l").split(" ")) if (!s.isEmpty()) MENOTTES.add(UUID.fromString(s));
            }
            case "justice_dossier" -> dossier = t;
            default -> {
                if (Minecraft.getInstance().screen instanceof InterpellationScreen s) s.recoit(t);
            }
        }
    }

    public static CompoundTag action(String a, UUID id) {
        CompoundTag t = ClientPhone.action(a);
        if (id != null) t.putUUID("id", id);
        return t;
    }

    public static void envoie(String a, UUID id) {
        Net.toServer(action(a, id));
    }
}

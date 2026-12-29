package com.cinematv.client.vue;

import com.minephone.client.ClientPhone;
import com.minephone.network.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Caméras regardées par ce joueur : demande au serveur ce qu'elles voient et garde leurs images. */
public final class VueClient {
    private VueClient() {}

    /** D'où on regarde : un moniteur devant soi (« e »), un écran relié à la police (« r ») ou une sonnette de chez soi (« s »). */
    public record Source(String cle, long id) {
        public CompoundTag action(String a) {
            CompoundTag t = ClientPhone.action(a);
            t.putLong(cle, id);
            return t;
        }

        public static Source moniteur(BlockPos p) { return new Source("e", p.asLong()); }
        public static Source police(long id) { return new Source("r", id); }
        /** Sonnette d'un logement habité. */
        public static Source sonnette(long logement) { return new Source("s", logement); }
    }

    private record Groupe(Source source, boolean vif, boolean neuf) {}

    private record Cle(String dim, BlockPos cam) {}

    /** Au-delà, une image que personne ne demande plus est effacée. */
    private static final long GARDE = 4000, VUE = 1500;
    private static final Map<Cle, VueLointaine> VUES = new HashMap<>();
    /** Dernière liste reçue : dim, cams, police, regle, nom. */
    public static CompoundTag liste;
    private static int ticks;

    /** L'image de cette caméra ; à redemander à chaque dessin, c'est ce qui la garde vivante. {@code vif} : plein écran. */
    public static VueLointaine image(Source s, String dim, BlockPos cam, boolean vif) {
        VueLointaine v = VUES.computeIfAbsent(new Cle(dim, cam.immutable()), k -> new VueLointaine());
        v.demande(s, vif);
        return v;
    }

    public static VueLointaine image(Source s, BlockPos cam) {
        return image(s, Minecraft.getInstance().level.dimension().location().toString(), cam, false);
    }

    public static void vise(Source s, BlockPos cam, float yaw, float pitch) {
        CompoundTag t = s.action("vue_vise");
        t.putLong("cam", cam.asLong());
        t.putFloat("yaw", yaw);
        t.putFloat("pitch", pitch);
        Net.toServer(t);
    }

    public static void tick() {
        ticks++;
        if (VUES.isEmpty()) return;
        long now = System.currentTimeMillis();
        VUES.values().removeIf(v -> {
            if (now - v.demandee < GARDE) return false;
            v.ferme();
            return true;
        });
        Map<Groupe, List<Long>> l = new HashMap<>();
        boolean tour = ticks % 20 == 0;
        for (var e : VUES.entrySet()) {
            VueLointaine v = e.getValue();
            if (now - v.demandee > VUE || !tour && v.annoncee) continue;
            l.computeIfAbsent(new Groupe(v.source, v.vif, v.sansBlocs()), k -> new ArrayList<>()).add(e.getKey().cam.asLong());
            v.annoncee = true;
        }
        for (var e : l.entrySet()) {
            CompoundTag t = e.getKey().source.action("vue_voir");
            t.putLongArray("cams", e.getValue());
            t.putBoolean("vif", e.getKey().vif);
            t.putBoolean("neuf", e.getKey().neuf);
            Net.toServer(t);
        }
    }

    public static void receive(String a, CompoundTag t) {
        if (a.equals("vue_liste")) {
            liste = t;
            return;
        }
        VueLointaine v = VUES.get(new Cle(t.getString("dim"), BlockPos.of(t.getLong("cam"))));
        if (v != null) v.recoit(t, BlockPos.of(t.getLong("cam")));
    }

    /** Avant l'image du jeu : une seule caméra redessinée par image, celle qui attend depuis le plus longtemps. */
    public static void frame() {
        if (VUES.isEmpty() || Minecraft.getInstance().level == null) return;
        long now = System.currentTimeMillis();
        VUES.values().stream().filter(v -> now - v.demandee < VUE && v.attend(now)).min(Comparator.comparingLong(v -> v.dessinee)).ifPresent(v -> v.dessine(now));
    }

    public static void vide() {
        VUES.values().forEach(VueLointaine::ferme);
        VUES.clear();
        liste = null;
    }

    public static List<BlockPos> cameras(CompoundTag l) {
        List<BlockPos> out = new ArrayList<>();
        for (Tag t : l.getList("cams", Tag.TAG_COMPOUND)) out.add(BlockPos.of(((CompoundTag) t).getLong("p")));
        return out;
    }
}

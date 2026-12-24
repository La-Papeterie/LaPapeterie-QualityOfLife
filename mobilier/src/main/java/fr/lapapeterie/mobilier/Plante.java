package fr.lapapeterie.mobilier;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Légume ou fleur à planter ({@code mobilier/plantes.json}, écrit par tools/catalogue.py). Son identifiant est celui de l'objet récolté. */
public final class Plante {
    public static final int MURE = 3;

    public String id, modele;
    public int couleur = 0xFFFFFF, n = 2;
    /** Repousse après la récolte ; sinon il faut replanter. */
    public boolean vivace, fleur;
    private String[] graines;

    private static Map<String, Plante> toutes;
    private static final Map<Item, Plante> PAR_GRAINE = new HashMap<>();

    /** Au premier usage : tous les mods ont alors leurs objets. Une plante dont le mod manque n'existe pas. */
    private static synchronized Map<String, Plante> toutes() {
        if (toutes != null) return toutes;
        Map<String, Plante> m = new HashMap<>();
        try (var in = new InputStreamReader(Plante.class.getResourceAsStream("/mobilier/plantes.json"), StandardCharsets.UTF_8)) {
            List<Plante> l = new Gson().fromJson(in, new TypeToken<List<Plante>>() {}.getType());
            for (Plante p : l) {
                if (!BuiltInRegistries.ITEM.containsKey(new ResourceLocation(p.id))) continue;
                m.put(p.id, p);
                for (String g : p.graines) BuiltInRegistries.ITEM.getOptional(new ResourceLocation(g)).ifPresentOrElse(i -> PAR_GRAINE.putIfAbsent(i, p), () -> Mobilier.LOG.warn("Graine inconnue : {}", g));
            }
        } catch (Exception e) {
            throw new IllegalStateException("Liste des plantes illisible", e);
        }
        return toutes = m;
    }

    public static Plante de(String id) {
        return id == null || id.isEmpty() ? null : toutes().get(id);
    }

    /** Ce que donne cette graine, ou null. */
    public static Plante graine(ItemStack s) {
        toutes();
        return s.isEmpty() ? null : PAR_GRAINE.get(s.getItem());
    }

    public static java.util.Collection<Plante> liste() {
        return toutes().values();
    }

    public ItemStack recolte(int k) {
        return new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(id)), k);
    }

    public Component nom() {
        return recolte(1).getHoverName();
    }
}

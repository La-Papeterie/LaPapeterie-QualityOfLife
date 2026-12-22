package com.persomanager.api;

import com.persomanager.CharacterData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/**
 * Point d'entrée pour les autres mods (appelé par réflexion, sans dépendance de compilation) :
 * un PNJ peut porter une apparence PersoManager (visage généré, cheveux 3D, poitrine, vêtements Curios).
 * <ul>
 *     <li>{@link #registerLookProvider} : fonction entité → apparence (NBT au format {@link CharacterData}), ou null.</li>
 *     <li>{@link #randomLook} : tire une apparence au hasard (côté serveur, à stocker sur l'entité).</li>
 *     <li>{@code com.persomanager.client.PersoClientApi.skin(entity, slim)} : texture générée à utiliser dans le rendu.</li>
 * </ul>
 */
public final class PersoApi {
    private PersoApi() {}

    private static final List<Function<LivingEntity, CompoundTag>> PROVIDERS = new CopyOnWriteArrayList<>();
    private static final Map<LivingEntity, Object[]> CACHE = new WeakHashMap<>();

    public static void registerLookProvider(Function<LivingEntity, CompoundTag> provider) { PROVIDERS.add(provider); }

    /** Apparence d'une entité non joueur, ou null si aucun mod ne lui en donne une. */
    /** Éditeur ouvert sur un PNJ : son aperçu montre l'apparence en cours de modification. */
    public static LivingEntity editing;
    public static CharacterData editingData;

    public static CharacterData lookOf(LivingEntity e) {
        if (e != null && e == editing && editingData != null) return editingData;
        if (PROVIDERS.isEmpty()) return null;
        CompoundTag tag = null;
        for (Function<LivingEntity, CompoundTag> p : PROVIDERS) {
            tag = p.apply(e);
            if (tag != null && !tag.isEmpty()) break;
        }
        if (tag == null || tag.isEmpty()) return null;
        synchronized (CACHE) {
            Object[] c = CACHE.get(e);
            if (c != null && c[0].equals(tag)) return (CharacterData) c[1];
            CharacterData d = CharacterData.load(tag);
            CACHE.put(e, new Object[]{tag.copy(), d});
            return d;
        }
    }

    private static final int[] SKINS = {0xF2D0B8, 0xE8B896, 0xE0AC8A, 0xC98E68, 0xA86E4C, 0x8A5638, 0x6B3F28, 0x4E2C1C};
    private static final int[] HAIRS = {0x1A1410, 0x3B2A20, 0x5A3A22, 0x8A5A30, 0xC8A060, 0xE6CC8A, 0x9A3A1E, 0x6E6E6E};
    private static final int[] EYES = {0x4A7BB5, 0x5E8A4A, 0x6B4A2E, 0x3A2A1E, 0x7A8A9A};
    private static final int[] HAIR_F = {3, 4, 5, 5, 6, 7}, HAIR_M = {0, 1, 1, 2, 3, 6, 8};

    /** Apparence aléatoire complète (visage personnalisé, corps en sous-vêtements). */
    public static CompoundTag randomLook(boolean female, long seed) {
        Random r = new Random(seed);
        CharacterData d = new CharacterData();
        d.created = true;
        d.sex = female ? "F" : "M";
        d.headMode = 1;
        d.base = 1;
        d.skinColor = SKINS[r.nextInt(SKINS.length)];
        d.hairColor = HAIRS[r.nextInt(HAIRS.length)];
        d.eyeColor = EYES[r.nextInt(EYES.length)];
        int[] hs = female ? HAIR_F : HAIR_M;
        d.hairStyle = hs[r.nextInt(hs.length)];
        d.eyeY = 2 + r.nextInt(5);
        d.eyeGap = 1 + r.nextInt(4);
        // bornes fixes : une même graine donne toujours le même visage, même quand on ajoute des choix
        d.brows = r.nextInt(5);
        d.mouth = r.nextInt(11);
        d.beard = female ? 0 : r.nextInt(6);
        d.marks = r.nextInt(5) == 0 ? 1 + r.nextInt(4) : 0;
        d.bust = 0.3f + r.nextFloat() * 0.6f;
        d.clamp();
        return d.save();
    }
}

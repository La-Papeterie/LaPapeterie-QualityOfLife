package fr.lapapeterie.qualityoflife.client.menu;

import fr.lapapeterie.mobilier.Def;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;

/** Comment obtenir un objet, et à quoi il sert : toutes les recettes du jeu et des mods, ramenées à neuf cases. */
final class Recettes {
    private Recettes() {}

    private static final Map<String, String> LIEUX = Map.ofEntries(Map.entry("minecraft:smelting", "Four"), Map.entry("minecraft:blasting", "Haut fourneau"), Map.entry("minecraft:smoking", "Fumoir"),
            Map.entry("minecraft:campfire_cooking", "Feu de camp"), Map.entry("minecraft:stonecutting", "Tailleur de pierre"), Map.entry("minecraft:smithing", "Table de forge"),
            Map.entry("create:crushing", "Roues de concassage"), Map.entry("create:milling", "Meule"), Map.entry("create:pressing", "Presse mécanique"), Map.entry("create:mixing", "Mélangeur mécanique"),
            Map.entry("create:compacting", "Presse et bassin"), Map.entry("create:cutting", "Scie mécanique"), Map.entry("create:deploying", "Main mécanique"), Map.entry("create:filling", "Bec verseur"),
            Map.entry("create:emptying", "Égouttoir"), Map.entry("create:splashing", "Ventilateur et eau"), Map.entry("create:haunting", "Ventilateur et feu des âmes"), Map.entry("create:sandpaper_polishing", "Papier de verre"),
            Map.entry("create:item_application", "À la main, sur le bloc posé"), Map.entry("create:mechanical_crafting", "Assembleurs mécaniques"), Map.entry("create:sequenced_assembly", "Chaîne d'assemblage"),
            Map.entry("farmersdelight:cooking", "Marmite"), Map.entry("farmersdelight:cutting", "Planche à découper"), Map.entry("createaddition:rolling", "Laminoir"), Map.entry("createaddition:charging", "Bobine Tesla"));

    /** {@code cases} : ce qui convient à chaque case, vide sinon. {@code pose} : la recette, si une table de craft sait la faire. {@code id} : pour la retrouver plus tard. */
    record Fiche(ItemStack resultat, List<ItemStack[]> cases, String lieu, Recipe<?> pose, boolean petite, String id) {}

    private static Object pour;
    private static final Map<Item, List<Recipe<?>>> PAR_RESULTAT = new HashMap<>();

    private static ItemStack resultat(Recipe<?> r) {
        try {
            ItemStack s = r.getResultItem(Minecraft.getInstance().level.registryAccess());
            return s == null ? ItemStack.EMPTY : s;
        } catch (RuntimeException e) { // recette d'un mod sans résultat fixe
            return ItemStack.EMPTY;
        }
    }

    private static void range() {
        var l = Minecraft.getInstance().level.getRecipeManager().getRecipes();
        Object cle = List.of(System.identityHashCode(Minecraft.getInstance().level.getRecipeManager()), l.size());
        if (cle.equals(pour)) return;
        pour = cle;
        PAR_RESULTAT.clear();
        for (Recipe<?> r : l) {
            ItemStack s = resultat(r);
            if (!s.isEmpty() && !r.isSpecial()) PAR_RESULTAT.computeIfAbsent(s.getItem(), k -> new ArrayList<>()).add(r);
        }
    }

    /** Façons d'obtenir l'objet : celles que l'on peut faire tout de suite d'abord. */
    static List<Fiche> de(ItemStack s, StackedContents ai) {
        range();
        List<Recipe<?>> l = PAR_RESULTAT.getOrDefault(s.getItem(), List.of());
        List<Recipe<?>> juste = l.stream().filter(r -> ItemStack.isSameItemSameTags(resultat(r), s)).toList();
        List<Fiche> f = fiches(juste.isEmpty() ? l : juste, ai);
        Def d = Def.de(BuiltInRegistries.ITEM.getKey(s.getItem()).getPath());
        if (d == null || !BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals("lapapeterie_mobilier")) d = Def.de(BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
        if (d != null && d.cout != null && !d.cout.isEmpty()) {
            List<ItemStack[]> c = new ArrayList<>();
            d.cout.forEach((k, n) -> c.add(Arrays.stream(objets(k)).map(x -> x.copyWithCount(n)).toArray(ItemStack[]::new)));
            f.add(new Fiche(s, neuf(c), "Établi d'aménagement", null, false, "amenagement"));
        }
        return f;
    }

    /** La recette de ce nom pour cet objet, ou null si elle n'existe plus. */
    static Fiche par(String id, ItemStack s) {
        List<Fiche> l = de(s, null);
        return l.stream().filter(f -> f.id.equals(id)).findFirst().orElse(l.isEmpty() ? null : l.get(0));
    }

    private static ItemStack[] objets(String cle) {
        return cle.startsWith("#") ? Ingredient.of(TagKey.create(Registries.ITEM, new ResourceLocation(cle.substring(1)))).getItems() : new ItemStack[]{new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(cle)))};
    }

    /** Recettes où l'objet sert d'ingrédient. */
    static List<Fiche> avec(ItemStack s, StackedContents ai) {
        range();
        List<Recipe<?>> l = new ArrayList<>();
        for (Recipe<?> r : Minecraft.getInstance().level.getRecipeManager().getRecipes()) {
            if (r.isSpecial() || resultat(r).isEmpty()) continue;
            for (Ingredient i : r.getIngredients()) if (!i.isEmpty() && i.test(s)) {
                l.add(r);
                break;
            }
        }
        return fiches(l, ai);
    }

    private static List<Fiche> fiches(List<Recipe<?>> l, StackedContents ai) {
        List<Fiche> a = new ArrayList<>(), b = new ArrayList<>(), c = new ArrayList<>();
        for (Recipe<?> r : l) {
            Fiche f = fiche(r);
            if (f.cases.stream().allMatch(x -> x.length == 0)) continue;
            (f.pose == null ? c : ai != null && ai.canCraft(r, null) ? a : b).add(f);
        }
        a.addAll(b);
        a.addAll(c);
        return a;
    }

    private static List<ItemStack[]> neuf(List<ItemStack[]> c) {
        List<ItemStack[]> l = new ArrayList<>(c.subList(0, Math.min(9, c.size())));
        while (l.size() < 9) l.add(new ItemStack[0]);
        return l;
    }

    private static Fiche fiche(Recipe<?> r) {
        NonNullList<Ingredient> l = r.getIngredients();
        List<ItemStack[]> c = new ArrayList<>();
        if (r instanceof CraftingRecipe) {
            int large = r instanceof ShapedRecipe s ? s.getWidth() : l.size() <= 4 ? 2 : 3;
            c = neuf(c);
            for (int i = 0; i < l.size() && i / large < 3; i++) c.set(i / large * 3 + i % large, l.get(i).getItems());
            return new Fiche(resultat(r), c, "Établi", r, r.canCraftInDimensions(2, 2), r.getId().toString());
        }
        // ailleurs qu'à la table : la place ne compte pas, les mêmes ingrédients sont groupés
        Map<List<Item>, Integer> n = new java.util.LinkedHashMap<>();
        Map<List<Item>, ItemStack[]> quoi = new HashMap<>();
        for (Ingredient i : l) {
            if (i.isEmpty()) continue;
            List<Item> k = Arrays.stream(i.getItems()).map(ItemStack::getItem).toList();
            n.merge(k, 1, Integer::sum);
            quoi.putIfAbsent(k, i.getItems());
        }
        for (var e : n.entrySet()) c.add(Arrays.stream(quoi.get(e.getKey())).map(x -> x.copyWithCount(x.getCount() * e.getValue())).toArray(ItemStack[]::new));
        String t = String.valueOf(BuiltInRegistries.RECIPE_TYPE.getKey(r.getType())), lieu = LIEUX.get(t);
        if (lieu == null) lieu = r.getToastSymbol().is(net.minecraft.world.item.Items.CRAFTING_TABLE) ? nomDe(t) : r.getToastSymbol().getHoverName().getString();
        if (r instanceof com.simibubi.create.content.processing.recipe.ProcessingRecipe<?> p && !p.getFluidIngredients().isEmpty()) lieu += " (et un liquide)";
        return new Fiche(resultat(r), neuf(c), lieu, null, false, r.getId().toString());
    }

    private static String nomDe(String type) {
        String s = type.substring(type.indexOf(':') + 1).replace('_', ' ').replace('/', ' ');
        return s.isEmpty() ? "Machine" : s.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + s.substring(1);
    }

    /** Cases pour lesquelles le joueur n'a pas ce qu'il faut (ce qui est déjà sur la table compte). */
    static boolean[] manque(Fiche f, Inventory inv, List<ItemStack> table) {
        List<ItemStack> ai = new ArrayList<>();
        for (ItemStack s : inv.items) if (!s.isEmpty()) ai.add(s.copy());
        for (ItemStack s : table) if (!s.isEmpty()) ai.add(s.copy());
        boolean[] r = new boolean[9];
        for (int i = 0; i < 9; i++) {
            ItemStack[] l = f.cases.get(i);
            if (l.length == 0) continue;
            int faut = l[0].getCount();
            for (ItemStack a : ai) for (ItemStack x : l) if (faut > 0 && a.is(x.getItem())) {
                int k = Math.min(faut, a.getCount());
                a.shrink(k);
                faut -= k;
                if (a.isEmpty()) break;
            }
            r[i] = faut > 0;
        }
        return r;
    }
}

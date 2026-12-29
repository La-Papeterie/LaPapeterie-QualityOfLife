package fr.lapapeterie.mobilier;

import fr.lapapeterie.qualityoflife.courant.Appareil;
import fr.lapapeterie.qualityoflife.courant.Branchement;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleVariantStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

/** Contenu, couleur, portes ouvertes, courant et eau d'un meuble. */
public class MeubleEntity extends BaseContainerBlockEntity implements Appareil {
    private final Branchement branchement = new Branchement();
    private final NonNullList<ItemStack> items = NonNullList.withSize(def().cases, ItemStack.EMPTY);
    private final int[] cuisson = new int[def().cases];
    private int couleur = def().teinte, ouvert, regards;
    /** Peinture restante d'un bac, en faces de bloc. */
    public int peinture;
    public long depuis;
    /** Note d'un tableau. */
    public String note = "";
    /** Plantes d'un bac ou d'un pot (identifiants, vide = place libre), leur âge, et la terre ({@link Culture}). */
    public final String[] plants = new String[def().trous.length];
    public final int[] ages = new int[plants.length];
    public int humide = 1;
    /** Eau d'un arrosoir posé, en millilitres. */
    public int litres;
    private volatile Terre terre;
    private boolean raccorde;
    /** Réserve d'eau : remplie par un tuyau, elle remplace alors le robinet de la ville. */
    public final SingleVariantStorage<FluidVariant> eau = new SingleVariantStorage<>() {
        @Override protected FluidVariant getBlankVariant() { return FluidVariant.blank(); }
        @Override protected long getCapacity(FluidVariant v) { return FluidConstants.BUCKET * 8; }
        @Override protected boolean canInsert(FluidVariant v) { return v.isOf(Fluids.WATER); }
        @Override protected void onFinalCommit() {
            if (amount > 0) raccorde = true;
            setChanged();
        }
    };
    /** Client : ouverture affichée de chaque pièce (0 à 1, un peu plus quand elle dépasse), et son mouvement en cours. */
    public final float[] pose = new float[def().pieces.length];
    private final float[] depart = new float[pose.length], temps = new float[pose.length];
    private int sens;
    private long vu;
    /** Client : une porte est ouverte ou bouge, elle est dessinée à part. Sinon elle fait partie du maillage du tronçon et ne coûte rien. */
    private boolean bouge;
    private long repos;

    /** Vrai s'il faut dessiner les portes à cette image. */
    public boolean bouge() {
        boolean b = ouvert != 0;
        for (int i = 0; i < pose.length && !b; i++) b = pose[i] != 0;
        if (b != bouge) {
            bouge = b;
            repos = System.nanoTime() + 500_000_000L; // le temps que le tronçon soit refait
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8);
        }
        return b || System.nanoTime() < repos;
    }

    /** Copie figée de ce qui pousse ici : le dessin des tronçons se fait sur un autre fil. */
    public record Terre(int humide, java.util.List<String> plants, java.util.List<Integer> ages) {}

    public Terre terre() {
        Terre t = terre;
        return t != null ? t : (terre = new Terre(humide, java.util.List.of(plants), java.util.Arrays.stream(ages).boxed().toList()));
    }

    /** Lu à la construction du tronçon : non nul, les portes n'y sont pas. */
    public Object getRenderData() {
        if (def().vivant()) return terre();
        return bouge ? Boolean.TRUE : null;
    }

    protected MeubleEntity(BlockPos p, BlockState s) {
        super(Mobilier.MEUBLE_ENTITE, p, s);
        java.util.Arrays.fill(plants, "");
    }

    public static MeubleEntity cree(BlockPos p, BlockState s) {
        return new MeubleEntity(p, s);
    }

    public Def def() {
        return ((MeubleBlock) getBlockState().getBlock()).def;
    }

    public boolean alimente() {
        return branchement.sous_tension();
    }

    @Override public Branchement branchement() { return branchement; }
    @Override public boolean electrique() { return def().courant; }

    /** Un appareil arrêté reste en veille. */
    @Override
    public double watts() {
        boolean on = getBlockState().getValue(MeubleBlock.LIT);
        return switch (def().id) {
            case "fridge" -> 120;
            case "oven", "stove_hob" -> on ? 2200 : 2;
            case "washing_machine", "lave_vaisselle" -> on ? 1900 : 1;
            case "micro_ondes" -> on ? 900 : 2;
            case "compresseur" -> 60;
            case "range_hood" -> on ? 70 : 0;
            case "seche_serviettes" -> 300;
            case "mur_tv" -> on ? 20 : 0;
            default -> 3;
        };
    }

    @Override public void courantChange() { montre(); }

    // ------------------------------------------------------------------ état montré à tous

    private void montre() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public void humide(int h) {
        if (h == humide) return;
        humide = h;
        terre = null;
        montre();
    }

    public void plante(int i, String id, int age) {
        plants[i] = id;
        ages[i] = age;
        terre = null;
        montre();
    }

    /** Tirage au hasard du jeu : la terre sèche (moins vite pour une plante d'intérieur), la pluie arrose, et ce qui est arrosé pousse. */
    void pousse(net.minecraft.server.level.ServerLevel l, net.minecraft.util.RandomSource r) {
        int haut = 1;
        for (int[] o : def().parties) haut = Math.max(haut, o[1] + 1);
        int h = l.isRainingAt(worldPosition.above(haut)) ? Culture.TREMPE : FleurBlock.seche(humide, plants.length > 0 ? 6 : 30, r);
        boolean change = h != humide;
        humide = h;
        if (h >= 2) for (int i = 0; i < plants.length; i++) if (!plants[i].isEmpty() && ages[i] < Plante.MURE && r.nextInt(4) == 0) {
            ages[i]++;
            change = true;
        }
        if (!change) return;
        terre = null;
        montre();
    }

    /** Bacs posés avant que l'on puisse planter : ils avaient déjà leurs légumes ou leurs fleurs. */
    public static String[] garni(Def d) {
        String[][] m = switch (d.id) {
            case "bac_potager" -> new String[][]{{"farmersdelight:tomato", "croptopia:tomato", "minecraft:beetroot"}, {"croptopia:lettuce", "farmersdelight:cabbage", "minecraft:carrot"}, {"farmersdelight:onion", "croptopia:onion", "minecraft:potato"}};
            case "jardiniere" -> new String[][]{{Mobilier.ID + ":marguerite"}, {Mobilier.ID + ":rose"}, {Mobilier.ID + ":pensee"}};
            default -> new String[d.trous.length][0];
        };
        return java.util.Arrays.stream(m).map(x -> java.util.Arrays.stream(x).filter(i -> Plante.de(i) != null).findFirst().orElse("")).toArray(String[]::new);
    }

    public int couleur() {
        return couleur < 0 ? 0xFFFFFF : couleur;
    }

    public void couleur(int c) {
        couleur = c & 0xFFFFFF;
        montre();
    }

    public int ouvert() {
        return ouvert;
    }

    /** Ouvre ou ferme des pièces (un bit par pièce). */
    public void ouvrir(int masque) {
        if (masque == ouvert) return;
        boolean ouvre = (masque & ~ouvert) != 0;
        ouvert = masque;
        montre();
        String s = def().son == null ? "" : def().son;
        boolean froid = s.contains("fridge") || s.contains("freezer"), metal = s.contains("oven") || s.contains("microwave"), glisse = s.contains("drawer");
        SoundEvent e = froid ? ouvre ? SoundEvents.BAMBOO_WOOD_DOOR_OPEN : SoundEvents.BAMBOO_WOOD_DOOR_CLOSE : metal ? ouvre ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE
                : glisse ? ouvre ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE : ouvre ? SoundEvents.CHERRY_WOOD_DOOR_OPEN : SoundEvents.CHERRY_WOOD_DOOR_CLOSE;
        level.playSound(null, worldPosition, e, SoundSource.BLOCKS, metal ? .35f : .55f, (froid ? .7f : metal ? 1.4f : 1) * (.92f + .1f * level.random.nextFloat()));
    }

    /** Client : on n'attend pas la réponse du serveur pour voir la porte bouger. */
    public void devine(int masque) {
        ouvert = masque;
    }

    /** Client : fait avancer portes et tiroirs. Peut être appelé plusieurs fois par image. */
    public void anime() {
        long t = System.nanoTime();
        float dt = vu == 0 ? 0 : Math.min(.05f, (t - vu) / 1e9f);
        vu = t;
        for (int i = 0; i < pose.length; i++) {
            boolean o = (ouvert >> i & 1) == 1;
            if (o != ((sens >> i & 1) == 1)) { // demi-tour possible en plein mouvement, sans saut
                sens ^= 1 << i;
                depart[i] = pose[i];
                temps[i] = 0;
            }
            if (pose[i] == (o ? 1 : 0)) continue;
            Mouvement m = Mouvement.de(def().son, def().pieces[i].m);
            float reste = Math.min(1, Math.max(.35f, Math.abs((o ? 1 : 0) - depart[i])));
            temps[i] = Math.min(1, temps[i] + dt / ((o ? m.ouvre() : m.ferme()) * reste));
            pose[i] = temps[i] >= 1 ? o ? 1 : 0 : o ? depart[i] + (1 - depart[i]) * m.ouverture(temps[i]) : depart[i] * (1 - m.fermeture(temps[i]));
        }
    }

    /** Durées (secondes) et dépassement d'une pièce : un frigo est lourd, un tiroir file. */
    private record Mouvement(float ouvre, float ferme, float elan, float rebond) {
        static final Mouvement FRIGO = new Mouvement(.75f, .5f, .7f, .012f), FOUR = new Mouvement(.7f, .45f, .4f, .015f), PORTE = new Mouvement(.5f, .38f, .9f, .02f), TIROIR = new Mouvement(.45f, .35f, 1.1f, .025f);

        static Mouvement de(String son, String m) {
            if (m.equals("z") || m.equals("g")) return TIROIR;
            return son == null ? PORTE : son.contains("fridge") || son.contains("freezer") ? FRIGO : m.equals("x") ? FOUR : PORTE;
        }

        /** Part vite, ralentit, dépasse un peu et revient. */
        float ouverture(float t) {
            float r = t - 1;
            return 1 + (elan + 1) * r * r * r + elan * r * r;
        }

        /** Accélère, claque, et rebondit à peine. */
        float fermeture(float t) {
            if (t < .8f) {
                float w = t / .8f;
                return w * (.35f + .65f * w);
            }
            return 1 - rebond * (float) Math.sin((t - .8f) / .2f * Math.PI);
        }
    }

    /** Prend de l'eau : au robinet de la ville, ou dans la réserve si un tuyau l'a déjà remplie. */
    public boolean tire(long mb) {
        if (!raccorde) return true;
        long v = mb * 81;
        if (eau.amount < v) return false;
        eau.amount -= v;
        setChanged();
        return true;
    }

    // ------------------------------------------------------------------ travail

    static void tick(Level l, BlockPos p, BlockState s, MeubleEntity e) {
        e.travaille(l, p, s);
    }

    private void travaille(Level l, BlockPos p, BlockState s) {
        if (!s.getValue(MeubleBlock.LIT)) return;
        Def d = def();
        long t = l.getGameTime();
        if (d.courant && !alimente() && t - depuis > 5 || d.laver && t - depuis > 600) {
            l.setBlock(p, s.setValue(MeubleBlock.LIT, false), 3);
            if (d.laver) l.playSound(null, p, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, .6f, 1.4f);
            return;
        }
        if (d.laver && t % 30 == 0) l.playSound(null, p, SoundEvents.PLAYER_SWIM, SoundSource.BLOCKS, .25f, .5f);
        if (d.douche && t % 20 == 0) {
            if (((MeubleBlock) s.getBlock()).manque(l, p, s) != null) return;
            if (!tire(100)) l.setBlock(p, s.setValue(MeubleBlock.LIT, false), 3);
            l.playSound(null, p, SoundEvents.WEATHER_RAIN, SoundSource.BLOCKS, .2f, 1.3f);
            for (var pl : l.getEntitiesOfClass(net.minecraft.server.level.ServerPlayer.class, new net.minecraft.world.phys.AABB(p).expandTowards(0, 1, 0))) {
                pl.clearFire();
                com.minephone.skills.Mental.change(pl, .15f);
                com.minephone.skills.Hygiene.lave(pl);
            }
        }
        if (d.four && t % 10 == 0 && ouvert == 0) cuit(l, p);
    }

    /** Four : cuit chaque case comme un fumoir (toutes les recettes de Croptopia et de Farmer's Delight), sinon comme un four. */
    private void cuit(Level l, BlockPos p) {
        for (int i = 0; i < items.size(); i++) {
            ItemStack in = items.get(i);
            AbstractCookingRecipe r = in.isEmpty() ? null : recette(l, in);
            if (r == null) {
                cuisson[i] = 0;
                continue;
            }
            cuisson[i] += 10;
            if (cuisson[i] < 200) continue; // une pile entière à la fois, comme une plaque de cuisson
            cuisson[i] = 0;
            ItemStack out = r.getResultItem(l.registryAccess()).copy();
            int n = in.getCount() * out.getCount();
            out.setCount(Math.min(n, out.getMaxStackSize()));
            items.set(i, out);
            for (n -= out.getCount(); n > 0; n -= out.getMaxStackSize()) {
                ItemStack reste = out.copy();
                reste.setCount(Math.min(n, out.getMaxStackSize()));
                net.minecraft.world.level.block.Block.popResource(l, p.above(), reste);
            }
            l.playSound(null, p, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, .5f, 1.6f);
            montre();
        }
    }

    private static AbstractCookingRecipe recette(Level l, ItemStack in) {
        var c = new SimpleContainer(in);
        AbstractCookingRecipe r = l.getRecipeManager().getRecipeFor(RecipeType.SMOKING, c, l).orElse(null);
        if (r == null) r = l.getRecipeManager().getRecipeFor(RecipeType.SMELTING, c, l).orElse(null);
        return r != null && r.getResultItem(l.registryAccess()).isEdible() ? r : null;
    }

    // ------------------------------------------------------------------ coffre

    @Override public int getContainerSize() { return items.size(); }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int i) { return items.get(i); }

    @Override
    public ItemStack removeItem(int i, int n) {
        ItemStack r = ContainerHelper.removeItem(items, i, n);
        if (!r.isEmpty()) setChanged();
        return r;
    }

    @Override public ItemStack removeItemNoUpdate(int i) { return ContainerHelper.takeItem(items, i); }

    @Override
    public void setItem(int i, ItemStack s) {
        items.set(i, s);
        setChanged();
    }

    @Override public boolean stillValid(Player p) { return net.minecraft.world.Container.stillValidBlockEntity(this, p); }
    @Override public void clearContent() { items.clear(); }
    @Override protected Component getDefaultName() { return Component.translatable(getBlockState().getBlock().getDescriptionId()); }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inv) {
        int r = getContainerSize() / 9; // toujours des rangées entières
        MenuType<?> t = switch (r) {
            case 1 -> MenuType.GENERIC_9x1;
            case 2 -> MenuType.GENERIC_9x2;
            case 3 -> MenuType.GENERIC_9x3;
            case 4 -> MenuType.GENERIC_9x4;
            case 5 -> MenuType.GENERIC_9x5;
            default -> MenuType.GENERIC_9x6;
        };
        return new ChestMenu(t, id, inv, this, r);
    }

    @Override
    public void startOpen(Player p) {
        if (!p.isSpectator() && regards++ == 0) ouvrir((1 << def().pieces.length) - 1);
    }

    @Override
    public void stopOpen(Player p) {
        if (p.isSpectator()) return;
        regards = Math.max(0, regards - 1);
        if (regards == 0) {
            ouvrir(0);
            if (def().jette) { // poubelle : vidée quand on la referme, et l'éboueur aura de quoi faire
                if (level instanceof net.minecraft.server.level.ServerLevel w) com.minephone.server.Dechets.jette(w, worldPosition, (int) items.stream().filter(i -> !i.isEmpty()).count());
                items.clear();
            }
        }
    }

    // ------------------------------------------------------------------ sauvegarde

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        ContainerHelper.saveAllItems(t, items);
        if (couleur >= 0) t.putInt("Couleur", couleur);
        t.putInt("Peinture", peinture);
        t.putLong("Eau", eau.amount);
        t.putBoolean("Raccorde", raccorde);
        t.putLong("Depuis", depuis);
        branchement.save(t);
        if (!note.isEmpty()) t.putString("Note", note);
        if (litres > 0) t.putInt("Litres", litres);
        if (def().vivant()) {
            t.putInt("Humide", humide);
            net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
            for (String p : plants) l.add(net.minecraft.nbt.StringTag.valueOf(p));
            t.put("Plants", l);
            t.putIntArray("Ages", ages);
        }
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        int avant = couleur;
        items.clear();
        ContainerHelper.loadAllItems(t, items);
        if (t.contains("Couleur")) couleur = t.getInt("Couleur");
        peinture = t.getInt("Peinture");
        eau.amount = t.getLong("Eau");
        if (eau.amount > 0) eau.variant = FluidVariant.of(Fluids.WATER);
        raccorde = t.getBoolean("Raccorde");
        depuis = t.getLong("Depuis");
        branchement.load(t);
        note = t.getString("Note");
        litres = t.getInt("Litres");
        Terre vue = terre();
        if (t.contains("Humide")) {
            humide = net.minecraft.util.Mth.clamp(t.getInt("Humide"), 0, Culture.TREMPE);
            var l = t.getList("Plants", 8);
            int[] a = t.getIntArray("Ages");
            for (int i = 0; i < plants.length; i++) {
                plants[i] = l.getString(i);
                ages[i] = i < a.length ? net.minecraft.util.Mth.clamp(a[i], 0, Plante.MURE) : 0;
            }
        } else if (def().vivant()) {
            humide = 2;
            String[] g = garni(def());
            for (int i = 0; i < plants.length; i++) {
                plants[i] = g[i];
                ages[i] = Plante.MURE;
            }
        }
        terre = null;
        if (t.contains("Ouvert")) ouvert = t.getInt("Ouvert"); // seulement dans les paquets : au chargement, tout est fermé
        if (level != null && level.isClientSide && (avant != couleur || !vue.equals(terre()))) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = saveWithoutMetadata();
        t.remove("Items");
        t.putInt("Ouvert", ouvert);
        return t;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

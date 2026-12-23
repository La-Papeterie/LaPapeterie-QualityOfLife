package fr.lapapeterie.mobilier;

import com.minephone.skills.Mental;
import com.minephone.skills.ServerSkills;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Ce que fait un clic sur les petits objets : chacun a son usage. */
final class Gestes {
    /** Bienfait d'un objet : une fois de temps en temps par joueur et par sorte. */
    private static final Map<String, Long> REPOS = new ConcurrentHashMap<>();

    private Gestes() {}

    private static boolean pret(ServerPlayer p, String quoi, int ticks) {
        long t = p.level().getGameTime();
        Long l = REPOS.get(p.getUUID() + quoi);
        if (l != null && t >= l && t - l < ticks) return false;
        REPOS.put(p.getUUID() + quoi, t);
        return true;
    }

    private static void dit(ServerPlayer p, String s) {
        p.displayClientMessage(Component.literal(s), true);
    }

    private static void son(MeubleEntity e, SoundEvent s, float v, float ton) {
        e.getLevel().playSound(null, e.getBlockPos(), s, SoundSource.BLOCKS, v, ton);
    }

    private static void donne(ServerPlayer p, ItemStack s) {
        p.getInventory().placeItemBackInInventory(s);
    }

    /** Premier de ces objets qui existe dans le pack. */
    private static ItemStack objet(int n, String... ids) {
        for (String i : ids) {
            Item o = BuiltInRegistries.ITEM.get(new ResourceLocation(i));
            if (o != Items.AIR) return new ItemStack(o, n);
        }
        return ItemStack.EMPTY;
    }

    static void fait(BlockState s, MeubleEntity e, ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        BlockPos b = e.getBlockPos();
        ItemStack main = p.getMainHandItem();
        if (e.def().courant && !e.alimente()) {
            dit(p, fr.lapapeterie.qualityoflife.courant.Appareil.SANS_COURANT);
            return;
        }
        switch (e.def().geste) {
            case "plante" -> {
                if (!eau(p, main)) dit(p, "Arrose-la avec une bouteille d'eau");
                else soin(p, e, l, b);
            }
            case "fleurs" -> {
                if (eau(p, main)) soin(p, e, l, b);
                else recolte(p, e, 6000, "Rien à cueillir pour l'instant", new ItemStack(l.random.nextBoolean() ? Items.POPPY : Items.CORNFLOWER, 2));
            }
            case "potager" -> {
                if (eau(p, main)) {
                    soin(p, e, l, b);
                    if (pret(p, "potager" + b.asLong(), 1200)) e.depuis -= 2400; // arrosé, il pousse plus vite
                } else {
                    ItemStack[] r = {objet(3, "farmersdelight:tomato", "croptopia:tomato", "minecraft:beetroot"), objet(2, "croptopia:lettuce", "farmersdelight:cabbage", "minecraft:carrot"), objet(2, "farmersdelight:onion", "croptopia:onion", "minecraft:potato")};
                    recolte(p, e, 9000, "Les légumes poussent encore", r);
                }
            }
            case "heure" -> {
                long t = l.getDayTime() % 24000;
                var d = fr.lapapeterie.temps.WorldCalendar.today(l);
                dit(p, d.full() + " · " + moment(t));
                son(e, SoundEvents.NOTE_BLOCK_HAT.value(), .4f, 1.6f);
            }
            case "globe" -> {
                BlockPos c = p.blockPosition();
                var bio = l.getBiome(c).unwrapKey().map(k -> Component.translatable(k.location().toLanguageKey("biome"))).orElse(Component.literal("?"));
                p.displayClientMessage(Component.literal("Tu es ici : x " + c.getX() + ", z " + c.getZ() + " · ").append(bio), true);
                son(e, SoundEvents.ITEM_FRAME_ROTATE_ITEM, .6f, 1.2f);
            }
            case "copie" -> copie(p, e, main);
            case "tableau" -> tableau(p, e, main);
            case "papier" -> recolte(p, e, 1200, "Il n'y a plus de papier, reviens dans une minute", new ItemStack(Items.PAPER, 2));
            case "pain" -> {
                if (!main.is(Items.BREAD)) {
                    dit(p, "Il faut du pain");
                    return;
                }
                if (!p.getAbilities().instabuild) main.shrink(1);
                donne(p, objet(2, "croptopia:toast", "minecraft:bread"));
                son(e, SoundEvents.PISTON_EXTEND, .3f, 1.8f);
                l.sendParticles(ParticleTypes.SMOKE, b.getX() + .5, b.getY() + .5, b.getZ() + .5, 5, .1, .05, .1, 0);
            }
            case "the" -> {
                if (!pret(p, "the", 1200)) {
                    dit(p, "L'eau chauffe encore");
                    return;
                }
                ServerSkills.drink(p, 15, 8);
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0, true, false, true));
                Mental.change(p, 2);
                son(e, SoundEvents.BREWING_STAND_BREW, .6f, 1.5f);
                dit(p, "Un thé bien chaud");
            }
            case "eteint" -> eteint(p, e, l, b);
            case "arrose" -> arrose(p, e, l, b);
            case "calin" -> {
                if (pret(p, "calin", 1200)) Mental.change(p, 3);
                son(e, SoundEvents.WOOL_HIT, .8f, 1.4f);
                l.sendParticles(ParticleTypes.HEART, b.getX() + .5, b.getY() + 1, b.getZ() + .5, 3, .2, .1, .2, 0);
            }
            case "jeu" -> {
                if (pret(p, "jeu", 1200)) Mental.change(p, 2);
                son(e, l.random.nextBoolean() ? SoundEvents.NOTE_BLOCK_XYLOPHONE.value() : SoundEvents.NOTE_BLOCK_BELL.value(), .7f, .8f + l.random.nextFloat() * .8f);
                l.sendParticles(ParticleTypes.NOTE, b.getX() + .5, b.getY() + .8, b.getZ() + .5, 1, .2, .1, .2, 1);
            }
            case "fusee" -> {
                if (!pret(p, "fusee", 100)) return;
                l.addFreshEntity(new FireworkRocketEntity(l, b.getX() + .5, b.getY() + 1, b.getZ() + .5, feu()));
                Mental.change(p, 1);
            }
            case "seche" -> {
                p.setTicksFrozen(0);
                if (pret(p, "seche", 1200)) Mental.change(p, 1.5f);
                p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, true, false, false));
                son(e, SoundEvents.WOOL_PLACE, .7f, 1);
                dit(p, "Une serviette bien chaude");
            }
            case "cone" -> {
                if (p.getInventory().armor.get(3).isEmpty()) {
                    ItemStack c = new ItemStack(s.getBlock());
                    l.removeBlock(b, false);
                    p.getInventory().armor.set(3, c);
                    son0(p, SoundEvents.ARMOR_EQUIP_LEATHER);
                } else dit(p, "Tu portes déjà quelque chose sur la tête");
            }
            case "rideau", "parasol" -> {
                boolean on = !s.getValue(MeubleBlock.LIT);
                l.setBlock(b, s.setValue(MeubleBlock.LIT, on), 3);
                son(e, SoundEvents.WOOL_STEP, 1, .8f);
                if (e.def().geste.equals("rideau")) voisins(l, b, s, on);
            }
            case "tapis" -> com.cinematv.entity.SeatEntity.sit(l, b, p, .02, p.getDirection(), com.cinematv.entity.SeatEntity.TAILOR);
            case "tipi" -> {
                if (com.cinematv.entity.SeatEntity.sit(l, b, p, .06, s.getValue(MeubleBlock.FACING), com.cinematv.entity.SeatEntity.TAILOR) && pret(p, "tipi", 1200)) Mental.change(p, 2);
            }
            default -> {}
        }
    }

    private static void son0(ServerPlayer p, SoundEvent s) {
        p.level().playSound(null, p.blockPosition(), s, SoundSource.PLAYERS, 1, 1);
    }

    /** Tous les rideaux d'une même tringle bougent ensemble. */
    private static void voisins(Level l, BlockPos b, BlockState s, boolean on) {
        for (var d : new net.minecraft.core.Direction[]{s.getValue(MeubleBlock.FACING).getClockWise(), s.getValue(MeubleBlock.FACING).getCounterClockWise()})
            for (int i = 1; i < 9; i++) {
                BlockPos q = b.relative(d, i);
                BlockState o = l.getBlockState(q);
                if (!o.is(s.getBlock()) || o.getValue(MeubleBlock.FACING) != s.getValue(MeubleBlock.FACING)) break;
                l.setBlock(q, o.setValue(MeubleBlock.LIT, on), 3);
            }
    }

    private static boolean eau(ServerPlayer p, ItemStack m) {
        boolean seau = m.is(Items.WATER_BUCKET), bouteille = m.is(Items.POTION) && net.minecraft.world.item.alchemy.PotionUtils.getPotion(m) == net.minecraft.world.item.alchemy.Potions.WATER;
        if (!seau && !bouteille) return false;
        if (bouteille && !p.getAbilities().instabuild) {
            m.shrink(1);
            donne(p, new ItemStack(Items.GLASS_BOTTLE));
        }
        return true;
    }

    private static void soin(ServerPlayer p, MeubleEntity e, ServerLevel l, BlockPos b) {
        if (pret(p, "plante", 1200)) Mental.change(p, 2);
        son(e, SoundEvents.BOTTLE_EMPTY, .7f, 1);
        l.sendParticles(ParticleTypes.HAPPY_VILLAGER, b.getX() + .5, b.getY() + .8, b.getZ() + .5, 8, .3, .3, .3, 0);
        dit(p, "Elle en avait besoin");
    }

    private static void recolte(ServerPlayer p, MeubleEntity e, int ticks, String non, ItemStack... r) {
        long t = p.level().getGameTime();
        if (t - e.depuis < ticks) {
            dit(p, non);
            return;
        }
        e.depuis = t;
        e.setChanged();
        for (ItemStack s : r) if (!s.isEmpty()) donne(p, s);
        son(e, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, .8f, 1);
    }

    private static String moment(long t) {
        return t < 1000 ? "lever du soleil" : t < 5000 ? "matin" : t < 7000 ? "midi" : t < 11500 ? "après-midi" : t < 13500 ? "coucher du soleil" : t < 17000 ? "soirée" : t < 19000 ? "minuit" : "nuit";
    }

    /** Photocopie un livre signé, une carte ou un livre et plume, contre une feuille ou un livre. */
    private static void copie(ServerPlayer p, MeubleEntity e, ItemStack m) {
        Item prix = m.is(Items.FILLED_MAP) ? Items.PAPER : m.is(Items.WRITTEN_BOOK) || m.is(Items.WRITABLE_BOOK) ? Items.BOOK : null;
        if (prix == null) {
            dit(p, "Tiens une carte ou un livre écrit pour le copier");
            return;
        }
        ItemStack q = ItemStack.EMPTY;
        for (ItemStack s : p.getInventory().items) if (s.is(prix)) q = s;
        if (q.isEmpty() && !p.getAbilities().instabuild) {
            dit(p, prix == Items.PAPER ? "Il faut une feuille de papier" : "Il faut un livre vierge");
            return;
        }
        if (!p.getAbilities().instabuild) q.shrink(1);
        donne(p, m.copyWithCount(1));
        son(e, SoundEvents.VILLAGER_WORK_CARTOGRAPHER, .8f, 1.3f);
    }

    /** Une note : le nom donné à une feuille (à l'enclume) ou la première page d'un livre. */
    private static void tableau(ServerPlayer p, MeubleEntity e, ItemStack m) {
        String note = null;
        if (m.is(Items.PAPER) && m.hasCustomHoverName()) note = m.getHoverName().getString();
        else if (m.is(Items.WRITABLE_BOOK) && m.hasTag() && !m.getTag().getList("pages", 8).isEmpty()) note = m.getTag().getList("pages", 8).getString(0);
        if (note != null) {
            e.note = note.length() > 200 ? note.substring(0, 200) : note;
            e.setChanged();
            son(e, SoundEvents.VILLAGER_WORK_CARTOGRAPHER, .6f, 1.5f);
            dit(p, "Note accrochée");
        } else if (e.note.isEmpty()) dit(p, "Accroche une feuille renommée, ou la première page d'un livre et plume");
        else p.sendSystemMessage(Component.literal("Tableau : " + e.note));
    }

    private static void eteint(ServerPlayer p, MeubleEntity e, ServerLevel l, BlockPos b) {
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed(b.offset(-10, -4, -10), b.offset(10, 6, 10))) {
            BlockState o = l.getBlockState(q);
            if (o.getBlock() instanceof BaseFireBlock) l.removeBlock(q, false);
            else continue;
            n++;
            l.sendParticles(ParticleTypes.CLOUD, q.getX() + .5, q.getY() + .5, q.getZ() + .5, 6, .3, .3, .3, .01);
        }
        p.clearFire();
        son(e, SoundEvents.FIRE_EXTINGUISH, 1, 1);
        dit(p, n == 0 ? "Aucun feu à éteindre" : n + (n > 1 ? " feux éteints" : " feu éteint"));
    }

    /** Arrose autour : la terre labourée devient humide et les cultures avancent un peu. */
    private static void arrose(ServerPlayer p, MeubleEntity e, ServerLevel l, BlockPos b) {
        if (!pret(p, "arrose", 600)) {
            dit(p, "L'arrosoir se remplit");
            return;
        }
        for (BlockPos q : BlockPos.betweenClosed(b.offset(-4, -1, -4), b.offset(4, 1, 4))) {
            BlockState o = l.getBlockState(q);
            if (o.is(net.minecraft.world.level.block.Blocks.FARMLAND)) l.setBlock(q, o.setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE, 7), 2);
            else if (o.getBlock() instanceof CropBlock c && !c.isMaxAge(o) && l.random.nextInt(3) == 0) l.setBlock(q, c.getStateForAge(c.getAge(o) + 1), 2);
            else continue;
            l.sendParticles(ParticleTypes.SPLASH, q.getX() + .5, q.getY() + 1, q.getZ() + .5, 4, .3, .1, .3, 0);
        }
        son(e, SoundEvents.BUCKET_EMPTY, .6f, 1.4f);
    }

    private static ItemStack feu() {
        ItemStack s = new ItemStack(Items.FIREWORK_ROCKET);
        CompoundTag f = s.getOrCreateTagElement("Fireworks"), x = new CompoundTag();
        x.putByte("Type", (byte) 2);
        x.putIntArray("Colors", new int[]{0xF0B429, 0xFFFFFF, 0x3B78AC});
        var li = new net.minecraft.nbt.ListTag();
        li.add(x);
        f.put("Explosions", li);
        f.putByte("Flight", (byte) 1);
        return s;
    }
}

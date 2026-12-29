package fr.lapapeterie.mobilier;

import com.cinematv.entity.SeatEntity;
import com.minephone.skills.Mental;
import com.minephone.skills.ServerSkills;
import fr.lapapeterie.qualityoflife.courant.Appareil;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Bloc maître d'un meuble. FACING = le côté où regarde sa face avant. */
public class MeubleBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** Petit objet posé sur un meuble bas, une dalle, un tapis… : il descend jusqu'à lui. */
    public static final BooleanProperty BAISSE = BooleanProperty.create("baisse");
    public final Def def;

    public MeubleBlock(Def d) {
        this(d, props(d));
    }

    protected MeubleBlock(Def d, BlockBehaviour.Properties p) {
        super(p);
        def = d;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false).setValue(BAISSE, false));
    }

    protected static BlockBehaviour.Properties props(Def d) {
        var p = BlockBehaviour.Properties.of().strength(1.2f, 3).noOcclusion().pushReaction(PushReaction.BLOCK).isViewBlocking((s, l, b) -> false).isSuffocating((s, l, b) -> false)
                .sound(d.courant || d.cout != null && d.cout.containsKey("minecraft:iron_ingot") ? SoundType.METAL : d.canape ? SoundType.WOOL : SoundType.WOOD);
        int l = d.lumiere > 0 ? d.lumiere : d.chaleur ? 9 : d.four ? 7 : 0;
        if (d.petit) p = p.dynamicShape();
        if (d.vivant()) p = p.randomTicks();
        return l == 0 ? p : p.lightLevel(s -> s.getValue(LIT) ? l : 0);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, LIT, BAISSE);
    }

    @Override
    public RenderShape getRenderShape(BlockState s) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FACING, r.rotate(s.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState s, Mirror m) {
        return s.rotate(m.getRotation(s.getValue(FACING)));
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        VoxelShape f = def.forme(s.getValue(FACING), 0, 0, 0);
        return s.getValue(BAISSE) ? f.move(0, descente(l, p), 0) : f;
    }

    /** Écart (négatif) entre le bas de ce bloc et le dessus de ce qui est en dessous, au centre. */
    public static double descente(BlockGetter l, BlockPos p) {
        BlockPos b = p.below();
        double haut = 0;
        for (var a : l.getBlockState(b).getShape(l, b).toAabbs()) if (a.minX <= .5 && a.maxX >= .5 && a.minZ <= .5 && a.maxZ >= .5) haut = Math.max(haut, a.maxY);
        return haut > 0 && haut < 1 ? haut - 1 : 0;
    }

    @Override
    public BlockState updateShape(BlockState s, Direction d, BlockState o, net.minecraft.world.level.LevelAccessor l, BlockPos p, BlockPos q) {
        return def.petit && d == Direction.DOWN ? s.setValue(BAISSE, descente(l, p) < 0) : s;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return def.passe ? Shapes.empty() : super.getCollisionShape(s, l, p, c);
    }

    // ------------------------------------------------------------------ pose et casse

    /** Bloc invisible à poser à l'écart {@code o} du maître. */
    protected BlockState partie(int[] o, BlockState s) {
        return Mobilier.PARTIE.defaultBlockState();
    }

    /** Vrai si on vise le robinet ou la cuve, et non le rangement d'en dessous. */
    protected boolean eauVisee(Vec3 v, boolean dessus) {
        return dessus;
    }

    /** Ce qui empêche l'eau de couler ici, ou null. */
    public String manque(Level l, BlockPos p, BlockState s) {
        return null;
    }

    public static BlockPos partie(BlockPos p, int[] o, Direction f) {
        double[] d = Def.tourne(o[0], o[2], f);
        return p.offset((int) d[0], o[1], (int) d[1]);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction f = c.getHorizontalDirection().getOpposite();
        if (c.getClickedFace().getAxis().isHorizontal() && !c.replacingClickedOnBlock()) f = c.getClickedFace(); // contre un mur : dos au mur
        for (int[] o : def.parties) {
            BlockPos q = partie(c.getClickedPos(), o, f);
            if (!c.getLevel().getBlockState(q).canBeReplaced(c) || c.getLevel().isOutsideBuildHeight(q)) {
                if (c.getPlayer() != null) c.getPlayer().displayClientMessage(Component.literal("Pas assez de place ici"), true);
                return null;
            }
        }
        return defaultBlockState().setValue(FACING, f).setValue(BAISSE, def.petit && descente(c.getLevel(), c.getClickedPos()) < 0);
    }

    @Override
    public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity e, ItemStack it) {
        if (l.isClientSide) return;
        if (l.getBlockEntity(p) instanceof MeubleEntity m) m.depuis = l.getGameTime(); // la première récolte se mérite aussi
        for (int[] o : def.parties) {
            BlockPos q = partie(p, o, s.getValue(FACING));
            l.setBlock(q, partie(o, s), 3);
            if (l.getBlockEntity(q) instanceof PartieBlock.Entite x) x.maitre(p);
        }
    }

    @Override
    public void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        if (!s.is(n.getBlock())) {
            if (!l.isClientSide && l.getBlockEntity(p) instanceof MeubleEntity e) {
                Containers.dropContents(l, p, e);
                for (String q : e.plants) if (Plante.de(q) != null) popResource(l, p, Plante.de(q).recolte(1));
            }
            super.onRemove(s, l, p, n, moved);
            for (int[] o : def.parties) {
                BlockPos q = partie(p, o, s.getValue(FACING));
                if (l.getBlockEntity(q) instanceof PartieBlock.Entite x && p.equals(x.maitre())) l.removeBlock(q, false);
            }
        }
    }

    // ------------------------------------------------------------------ utilisation

    /** Point touché, dans le repère du meuble (pixels). */
    public static Vec3 local(BlockState s, BlockPos p, Vec3 v) {
        double[] d = Def.detourne(v.x - p.getX() - .5, v.z - p.getZ() - .5, s.getValue(FACING));
        return new Vec3(d[0] * 16 + 8, (v.y - p.getY()) * 16, d[1] * 16 + 8);
    }

    /** Vrai si ce clic ouvre le rangement (et ne concerne ni un bouton, ni un objet à poser dessus). */
    public static boolean ouvre(Player pl, BlockPos p, BlockState s) {
        if (!(s.getBlock() instanceof MeubleBlock b) || b.def.cases == 0) return false;
        ItemStack it = pl.getMainHandItem();
        if (Outils.outil(it) || it.getItem() instanceof DyeItem && b.def.teinte >= 0) return false;
        if (b.def.id.equals("boite_lettres") && com.minephone.immo.Logements.visiteur(pl, p)) return false;
        if (!(pl.pick(6, 1, false) instanceof BlockHitResult h) || h.getType() == HitResult.Type.MISS) return true;
        boolean haut = h.getDirection() == Direction.UP;
        if (haut && it.getItem() instanceof BlockItem) return false; // on pose le bloc dessus
        Vec3 v = local(s, p, h.getLocation());
        return !b.def.surBouton(v.x, v.y, haut) && !(b.def.eau && b.eauVisee(v, haut));
    }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand hand, BlockHitResult hit) {
        return use(s, l, p, pl, hand, hit, p);
    }

    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand hand, BlockHitResult hit, BlockPos touche) {
        ItemStack it = pl.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || Outils.outil(it) || !(l.getBlockEntity(p) instanceof MeubleEntity e)) return InteractionResult.PASS;
        boolean haut = hit.getDirection() == Direction.UP;
        Vec3 v = local(s, p, hit.getLocation());
        if (def.id.equals("boite_lettres") && com.minephone.immo.Logements.visiteur(pl, p)) { // chez quelqu'un d'autre : on poste
            if (l.isClientSide) fr.lapapeterie.mobilier.client.MobilierClient.poste(p);
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
        if (it.getItem() instanceof DyeItem dye && def.teinte >= 0 && !def.bac) {
            if (!l.isClientSide) {
                float[] c = dye.getDyeColor().getTextureDiffuseColors();
                e.couleur((int) (c[0] * 255) << 16 | (int) (c[1] * 255) << 8 | (int) (c[2] * 255));
                l.playSound(null, p, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1, 1);
                if (!pl.getAbilities().instabuild) it.shrink(1);
            }
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
        if ("craft".equals(def.atelier)) {
            if (!l.isClientSide) {
                pl.openMenu(new net.minecraft.world.SimpleMenuProvider((i, inv, q) -> new net.minecraft.world.inventory.CraftingMenu(i, inv, net.minecraft.world.inventory.ContainerLevelAccess.create(l, p)) {
                    @Override
                    public boolean stillValid(Player q) {
                        return l.getBlockState(p).is(MeubleBlock.this) && q.distanceToSqr(p.getX() + .5, p.getY() + .5, p.getZ() + .5) <= 64;
                    }
                }, Component.translatable("container.crafting")));
                pl.awardStat(net.minecraft.stats.Stats.INTERACT_WITH_CRAFTING_TABLE);
            }
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
        if (def.atelier != null) {
            if (l.isClientSide) fr.lapapeterie.mobilier.client.MobilierClient.atelier(def.atelier, p);
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
        if (def.vivant()) { // avant la règle « on pose le bloc dessus » : une carotte est aussi un bloc
            InteractionResult r = Culture.clic(e, pl, it, v);
            if (r != InteractionResult.PASS) return r;
        }
        if (def.geste != null && !(haut && it.getItem() instanceof BlockItem)) {
            if (def.geste.equals("miroir")) {
                if (l.isClientSide) fr.lapapeterie.mobilier.client.MobilierClient.miroir();
            } else if (!l.isClientSide) Gestes.fait(s, e, (ServerPlayer) pl);
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
        if (def.eau) {
            InteractionResult r = eau(l, p, pl, hand, it, e, haut || def.pieces.length == 0, v);
            if (r != InteractionResult.PASS) return r;
        }
        if (it.isEmpty() || !(it.getItem() instanceof BlockItem) || !haut) {
            if (def.repare || def.gonfle) if (def.surBouton(v.x, v.y, haut)) {
                if (!l.isClientSide) Garage.agit(e, (ServerPlayer) pl);
                return InteractionResult.sidedSuccess(l.isClientSide);
            }
            if (def.cafe) {
                if (!l.isClientSide && !e.alimente()) refuse(l, p, pl, Appareil.SANS_COURANT);
                else if (!l.isClientSide) cafe(l, p, (ServerPlayer) pl);
                return InteractionResult.sidedSuccess(l.isClientSide);
            }
            if (def.allumable() && def.surBouton(v.x, v.y, haut)) {
                if (!l.isClientSide) bascule(l, p, s, e, pl);
                return InteractionResult.sidedSuccess(l.isClientSide);
            }
        }
        if (def.dort || def.couche > 0 && !def.canape && !def.bain) {
            if (!l.isClientSide) lit(s, l, p, (ServerPlayer) pl, touche);
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
        if (def.toilettes) {
            String non = l.isClientSide ? null : manque(l, p, s);
            if (non != null) {
                refuse(l, p, pl, non);
                return InteractionResult.CONSUME;
            }
            if (!l.isClientSide) evacue(l, p, 6);
            if (pl instanceof ServerPlayer sp) com.cinematv.entity.Sit.toilet(l, p, sp, def.assise / 16, s.getValue(FACING));
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
        if (def.assise > 0 && !(it.getItem() instanceof BlockItem)) {
            if (!l.isClientSide && SeatEntity.sit(l, p, pl, def.assise / 16, s.getValue(FACING)) && def.couche > 0)
                ((SeatEntity) pl.getVehicle()).hint(Component.keybind(com.cinematv.entity.Sit.KEY_NAME).append(" : s'allonger · ").append(Component.keybind("key.sneak")).append(" : se lever"));
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
        if (def.jette && pl instanceof ServerPlayer eboueur && com.minephone.server.Dechets.vide(eboueur, p)) {
            e.clearContent();
            return InteractionResult.CONSUME;
        }
        if (def.cases > 0 && !(haut && it.getItem() instanceof BlockItem)) {
            if (!l.isClientSide) pl.openMenu(e);
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
        return InteractionResult.PASS;
    }

    private void bascule(Level l, BlockPos p, BlockState s, MeubleEntity e, Player pl) {
        boolean on = !s.getValue(LIT);
        String non = !on ? null : def.courant && !e.alimente() ? Appareil.SANS_COURANT : def.laver ? manque(l, p, s) : null;
        if (non != null) {
            refuse(l, p, pl, non);
            return;
        }
        if (on && def.laver) evacue(l, p, 50);
        if (on && def.douche && manque(l, p, s) != null) pl.displayClientMessage(Component.literal(manque(l, p, s)), true);
        l.setBlock(p, s.setValue(LIT, on), 3);
        e.depuis = l.getGameTime();
        l.playSound(null, p, def.chaleur && !def.courant && on ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, .3f, on ? .9f : .7f);
    }

    protected InteractionResult eau(Level l, BlockPos p, Player pl, InteractionHand hand, ItemStack it, MeubleEntity e, boolean robinet, Vec3 v) {
        ItemStack plein = it.is(Items.BUCKET) ? new ItemStack(Items.WATER_BUCKET) : it.is(Items.GLASS_BOTTLE) ? PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER) : null;
        if (plein != null) {
            if (l.isClientSide) return InteractionResult.SUCCESS;
            if (!e.tire(it.is(Items.BUCKET) ? 1000 : 333)) {
                pl.displayClientMessage(Component.literal("La réserve d'eau est vide"), true);
                return InteractionResult.CONSUME;
            }
            pl.setItemInHand(hand, ItemUtils.createFilledResult(it, pl, plein));
            l.playSound(null, p, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, .7f, 1.1f);
            return InteractionResult.CONSUME;
        }
        if (!it.isEmpty() || !robinet) return InteractionResult.PASS;
        if (def.bain) {
            if (!l.isClientSide) lit(l.getBlockState(p), l, p, (ServerPlayer) pl, p);
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
        if (def.douche) return InteractionResult.PASS; // robinet = marche/arrêt
        if (!l.isClientSide && e.tire(250)) {
            pl.clearFire();
            ServerSkills.drink((ServerPlayer) pl, 12, 4);
            l.playSound(null, p, SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, .5f, 1);
            ((net.minecraft.server.level.ServerLevel) l).sendParticles(ParticleTypes.SPLASH, p.getX() + .5, p.getY() + 1, p.getZ() + .5, 8, .12, .02, .12, 0);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    public static void refuse(Level l, BlockPos p, Player pl, String non) {
        pl.displayClientMessage(Component.literal(non), true);
        l.playSound(null, p, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, .3f, .5f);
    }

    /** Eau usée envoyée à l'égout, en litres. */
    protected void evacue(Level l, BlockPos p, int litres) {}

    private static void cafe(Level l, BlockPos p, ServerPlayer pl) {
        if (pl.getCooldowns().isOnCooldown(Items.COCOA_BEANS)) return;
        pl.getCooldowns().addCooldown(Items.COCOA_BEANS, 1200);
        pl.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 1200, 0, true, false, true));
        Mental.change(pl, 2);
        ServerSkills.drink(pl, 6, 8);
        l.playSound(null, p, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, .6f, 1.2f);
        pl.displayClientMessage(Component.literal("Un bon café !"), true);
    }

    // ------------------------------------------------------------------ dormir et s'allonger

    static void lit(BlockState s, Level l, BlockPos p, ServerPlayer pl, BlockPos touche) {
        Def d = ((MeubleBlock) s.getBlock()).def;
        if (d.dort && !l.isDay() && l.dimensionType().bedWorks()) {
            BlockPos avant = pl.blockPosition();
            var r = pl.startSleepInBed(p);
            if (r.left().isEmpty()) {
                pl.setRespawnPosition(l.dimension(), avant, pl.getYRot(), true, true);
                return;
            }
            if (r.left().get().getMessage() != null) pl.displayClientMessage(r.left().get().getMessage(), true);
            return;
        }
        allonge(s, l, p, pl, touche);
    }

    /** Allonge le joueur : sur un lit la tête est au dossier ; sur un canapé il s'étend sur le module voisin. */
    public static boolean allonge(BlockState s, Level l, BlockPos p, ServerPlayer pl, BlockPos touche) {
        if (!(s.getBlock() instanceof MeubleBlock b) || b.def.couche <= 0) return false;
        Def d = b.def;
        Direction f = s.getValue(FACING), pieds = f;
        double x = p.getX() + .5, z = p.getZ() + .5, y = p.getY() + d.couche / 16;
        if (d.canape) {
            pieds = null;
            for (Direction k : List.of(f.getClockWise(), f.getCounterClockWise()))
                if (pieds == null && l.getBlockState(p.relative(k)).getBlock() instanceof MeubleBlock o && o.def.canape && l.getBlockState(p.relative(k)).getValue(FACING) == f) pieds = k;
            if (pieds == null) {
                pl.displayClientMessage(Component.literal("Ce canapé est trop court pour s'allonger : ajoute un module à côté"), true);
                return false;
            }
            x += f.getStepX() * .16 - pieds.getStepX() * .12;
            z += f.getStepZ() * .16 - pieds.getStepZ() * .12;
        } else if (d.bain) { // tête à l'opposé du robinet, hanches en avant du rebord où repose la nuque
            double[] c = Def.tourne(0, -.76, f);
            if (!SeatEntity.bath(l, new Vec3(x + c[0], y, z + c[1]), pl, f.getOpposite().toYRot())) return false;
            ((SeatEntity) pl.getVehicle()).hint(Component.keybind("key.sneak").append(" : sortir du bain"));
            Mental.change(pl, 1);
            return true;
        } else {
            double[] o = Def.detourne(touche.getX() - p.getX(), touche.getZ() - p.getZ(), f);
            boolean large = false;
            for (int[] q : d.parties) large |= q[0] == 1 && q[2] == 0;
            double[] c = Def.tourne(large ? (o[0] >= .5 ? 1 : 0) + (o[0] >= .5 ? -.08 : .08) : 0, .12, f);
            x += c[0];
            z += c[1];
        }
        if (!SeatEntity.lie(l, new Vec3(x, y, z), pl, pieds.toYRot())) return false;
        ((SeatEntity) pl.getVehicle()).hint(Component.keybind("key.left").append(" / ").append(Component.keybind("key.right")).append(" : changer de position · ")
                .append(Component.keybind(com.cinematv.entity.Sit.KEY_NAME)).append(" : se redresser"));
        return true;
    }

    // ------------------------------------------------------------------ divers

    @Override
    public void randomTick(BlockState s, net.minecraft.server.level.ServerLevel l, BlockPos p, RandomSource r) {
        if (l.getBlockEntity(p) instanceof MeubleEntity e) e.pousse(l, r);
    }

    @Override
    public void animateTick(BlockState s, Level l, BlockPos p, RandomSource r) {
        if (!s.getValue(LIT)) return;
        if (def.douche && !Mobilier.FLOWCRAFT) for (int i = 0; i < 14; i++)
            l.addParticle(ParticleTypes.FALLING_WATER, p.getX() + .3 + r.nextDouble() * .4, p.getY() + 1.86, p.getZ() + .3 + r.nextDouble() * .4, 0, 0, 0);
        else if (def.chaleur && !def.courant && !def.four && r.nextInt(3) == 0) {
            l.addParticle(ParticleTypes.SMOKE, p.getX() + .5, p.getY() + 1, p.getZ() + .5, 0, .03, 0);
            if (r.nextInt(6) == 0) l.playLocalSound(p.getX(), p.getY(), p.getZ(), SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, .5f, 1, false);
        }
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState s) {
        return def.cases > 0;
    }

    @Override
    public int getAnalogOutputSignal(BlockState s, Level l, BlockPos p) {
        return net.minecraft.world.inventory.AbstractContainerMenu.getRedstoneSignalFromBlockEntity(l.getBlockEntity(p));
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter l, BlockPos p, BlockState s) {
        return "craft".equals(def.atelier) ? new ItemStack(Items.CRAFTING_TABLE) : super.getCloneItemStack(l, p, s);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return MeubleEntity.cree(p, s);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide || !(def.courant || def.four || def.laver || def.douche) ? null : createTickerHelper(t, Mobilier.MEUBLE_ENTITE, MeubleEntity::tick);
    }
}

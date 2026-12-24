package fr.lapapeterie.mobilier;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Borne d'accueil : la cinématique de présentation se joue quand un joueur entre dans sa zone, une fois par entrée. Tout se passe chez le joueur ; le serveur ne garde que la taille de la zone. */
public final class Accueil {
    private Accueil() {}

    public static final ResourceLocation REGLAGE = Mobilier.id("accueil");
    public static final SoundEvent MUSIQUE = SoundEvent.createVariableRangeEvent(Mobilier.id("accueil"));
    public static final Borne BLOC = new Borne();
    public static BlockEntityType<Entite> ENTITE;

    static void init() {
        Registry.register(BuiltInRegistries.BLOCK, Mobilier.id("borne_accueil"), BLOC);
        Registry.register(BuiltInRegistries.ITEM, Mobilier.id("borne_accueil"), new BlockItem(BLOC, new Item.Properties()));
        Registry.register(BuiltInRegistries.SOUND_EVENT, Mobilier.id("accueil"), MUSIQUE);
        ENTITE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Mobilier.id("borne_accueil"), FabricBlockEntityTypeBuilder.create(Entite::new, BLOC).build());
        ServerPlayNetworking.registerGlobalReceiver(REGLAGE, (srv, p, h, b, r) -> {
            BlockPos pos = b.readBlockPos();
            int rayon = b.readVarInt(), haut = b.readVarInt();
            srv.execute(() -> {
                if (!admin(p) || p.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) > 100 || !(p.level().getBlockEntity(pos) instanceof Entite e)) return;
                e.rayon = Mth.clamp(rayon, 1, 64);
                e.hauteur = Mth.clamp(haut, 1, 64);
                e.setChanged();
                p.level().sendBlockUpdated(pos, e.getBlockState(), e.getBlockState(), 3);
            });
        });
    }

    public static boolean admin(Player p) {
        return p.canUseGameMasterBlocks() || p.hasPermissions(2);
    }

    public static final class Borne extends BaseEntityBlock {
        private static final VoxelShape FORME = Block.box(1.5, 0, 3, 14.5, 30.6, 13), COTE = Block.box(3, 0, 1.5, 13, 30.6, 14.5);

        Borne() { // comme la bedrock : seul un joueur en créatif l'enlève
            super(BlockBehaviour.Properties.of().strength(-1, 3600000).noLootTable().noOcclusion().sound(SoundType.METAL).lightLevel(s -> 9));
            registerDefaultState(stateDefinition.any().setValue(MeubleBlock.FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(MeubleBlock.FACING);
        }

        @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
        @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(MeubleBlock.FACING, c.getHorizontalDirection().getOpposite()); }
        @Override public BlockState rotate(BlockState s, Rotation r) { return s.setValue(MeubleBlock.FACING, r.rotate(s.getValue(MeubleBlock.FACING))); }
        @Override public BlockState mirror(BlockState s, Mirror m) { return s.rotate(m.getRotation(s.getValue(MeubleBlock.FACING))); }
        @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return s.getValue(MeubleBlock.FACING).getAxis() == Direction.Axis.Z ? FORME : COTE; }
        @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new Entite(p, s); }

        /** Celui qui pose la borne est déjà dans la zone : elle ne se lance pas sur lui. */
        @Override
        public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity e, ItemStack it) {
            if (l.isClientSide && l.getBlockEntity(p) instanceof Entite x) x.dedans = true;
        }

        @Override
        public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand hand, BlockHitResult hit) {
            if (!admin(pl) || !(l.getBlockEntity(p) instanceof Entite e)) return InteractionResult.PASS;
            if (l.isClientSide) fr.lapapeterie.mobilier.client.AccueilVue.regle(e);
            return InteractionResult.sidedSuccess(l.isClientSide);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
            return l.isClientSide ? createTickerHelper(t, ENTITE, (w, p, x, e) -> fr.lapapeterie.mobilier.client.AccueilVue.surveille(e)) : null;
        }
    }

    public static final class Entite extends BlockEntity {
        /** Zone : cylindre autour de la borne, en blocs. */
        public int rayon = 6, hauteur = 4;
        /** Chez le joueur : il est dans la zone et la cinématique a déjà été lancée ; elle ne repart qu'après une sortie. */
        public boolean dedans;

        public Entite(BlockPos p, BlockState s) {
            super(ENTITE, p, s);
        }

        public boolean contient(net.minecraft.world.phys.Vec3 v) {
            double x = v.x - worldPosition.getX() - .5, z = v.z - worldPosition.getZ() - .5;
            return x * x + z * z <= rayon * rayon && Math.abs(v.y - worldPosition.getY()) <= hauteur;
        }

        @Override
        protected void saveAdditional(CompoundTag t) {
            t.putInt("Rayon", rayon);
            t.putInt("Hauteur", hauteur);
        }

        @Override
        public void load(CompoundTag t) {
            super.load(t);
            if (t.contains("Rayon")) rayon = Mth.clamp(t.getInt("Rayon"), 1, 64);
            if (t.contains("Hauteur")) hauteur = Mth.clamp(t.getInt("Hauteur"), 1, 64);
        }

        @Override public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }
        @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    }
}

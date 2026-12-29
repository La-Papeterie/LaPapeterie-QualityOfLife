package fr.lapapeterie.vehicules.block;

import fr.lapapeterie.vehicules.config.VehiclesConfig;
import fr.lapapeterie.vehicules.registry.ModBlockEntities;
import fr.lapapeterie.vehicules.service.PumpService;
import fr.lapapeterie.vehicules.station.StationPrices;
import fr.lapapeterie.vehicules.station.StationRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Pompe : prix (ceux du totem de la station s'il y en a un, sinon les siens),
 * distribution progressive et afficheur synchronisé avec les clients.
 */
public class PompeBlockEntity extends OwnedBlockEntity {
    /** Distribution en cours (côté serveur uniquement). */
    public static final class Session {
        public UUID player;
        public String playerName;
        public boolean byCard;
        @Nullable
        public UUID cardOwner;
        public long prepaidCash;
        public UUID vehicle;
        public String product;
        public String fluid;
        public String unit;
        public long unitPrice;
        public double targetMb;
        public double dispensedMb;
        public int mbPerUnit;
        /** Ticks depuis la dernière étape du pistolet, et trappe du véhicule quand il a été branché. */
        public int attente;
        @Nullable
        public net.minecraft.world.phys.Vec3 trappe;
    }

    /** Étapes du pistolet : accroché, porté au véhicule, branché, rapporté. */
    public static final int RANGE = 0, EN_MAIN = 1, BRANCHE = 2, RETOUR = 3;

    private final StationPrices ownPrices = new StationPrices();
    /** Totem de la station à laquelle la pompe est reliée (outil de liaison), ou null. */
    @Nullable
    private BlockPos linkedTotem;
    private long turnover;
    @Nullable
    private Session session;

    // ---- Afficheur (synchronisé)
    private List<StationPrices.Display> display = new ArrayList<>();
    private String stationName = "";
    private boolean dispActive;
    private String dispProduct = "";
    private String dispUnit = "L";
    private long dispUnitPrice;
    private double dispUnits;
    private long dispAmount;

    // ---- Pistolet (synchronisé)
    private int etape;
    @Nullable
    private UUID client;
    @Nullable
    private UUID vehicule;
    private int retour;

    private int ticks;
    private boolean dirtyDisplay;

    public PompeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.POMPE.get(), pos, state);
    }

    // ------------------------------------------------------------------ Prix

    @Nullable
    public PriceBoardBlockEntity totem() {
        if (level == null || linkedTotem == null || !level.isLoaded(linkedTotem)) {
            return null;
        }
        return level.getBlockEntity(linkedTotem) instanceof PriceBoardBlockEntity totem ? totem : null;
    }

    @Nullable
    public BlockPos getLinkedTotem() {
        return linkedTotem;
    }

    public void linkTo(BlockPos totem) {
        linkedTotem = totem.immutable();
        setChanged();
        refreshDisplay();
    }

    /** Délie la pompe de sa station. */
    public boolean unlink() {
        if (linkedTotem == null) {
            return false;
        }
        linkedTotem = null;
        setChanged();
        refreshDisplay();
        return true;
    }

    /** Prix en vigueur : ceux du totem de la station, sinon ceux de la pompe. */
    public StationPrices prices() {
        PriceBoardBlockEntity totem = totem();
        return totem != null ? totem.prices() : ownPrices;
    }

    public long getPrice(VehiclesConfig.FuelProduct product) {
        return prices().get(product);
    }

    public long getTurnover() {
        return turnover;
    }

    public void addTurnover(long cents) {
        turnover += cents;
        setChanged();
    }

    /** Couleur choisie au totem de la station (ARGB), 0 sans totem. */
    private int stationColor;

    public int getStationColor() {
        return stationColor;
    }

    /** Met à jour les prix affichés (appelé après un changement au totem ou à la pompe). */
    public void refreshDisplay() {
        PriceBoardBlockEntity totem = totem();
        List<StationPrices.Display> list = (totem != null ? totem.prices() : ownPrices).displayList();
        String name = totem != null ? totem.getStationName() : "";
        int color = totem != null ? totem.getAccentColor() : 0;
        if (!list.equals(display) || !name.equals(stationName) || color != stationColor) {
            stationColor = color;
            display = list;
            stationName = name;
            sync();
        }
    }

    // ------------------------------------------------------------- Session

    @Nullable
    public Session getSession() {
        return session;
    }

    public void startSession(Session newSession) {
        session = newSession;
        dispActive = true;
        dispProduct = newSession.product;
        dispUnit = newSession.unit;
        dispUnitPrice = newSession.unitPrice;
        dispUnits = 0;
        dispAmount = 0;
        etape = EN_MAIN;
        client = newSession.player;
        vehicule = newSession.vehicle;
        sync();
    }

    public int getEtape() {
        return etape;
    }

    /** Qui tient le pistolet. */
    @Nullable
    public UUID getClient() {
        return client;
    }

    @Nullable
    public UUID getVehicule() {
        return vehicule;
    }

    public void setEtape(int e) {
        etape = e;
        retour = 0;
        sync();
    }

    /** Valeurs de l'afficheur pendant la distribution. */
    public void updateDispense(double units, long amount) {
        dispUnits = units;
        dispAmount = amount;
        dirtyDisplay = true;
    }

    public void endSession() {
        session = null;
        dispActive = false;
        etape = etape == RANGE ? RANGE : RETOUR;
        retour = 0;
        sync();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PompeBlockEntity pump) {
        pump.ticks++;
        if (pump.refreshDisplay) {
            pump.refreshDisplay = false;
            pump.refreshDisplay();
        }
        if (pump.session != null) {
            PumpService.tickSession(pump, pump.session);
        } else if (pump.etape != RANGE && PumpService.rapporte(pump, pump.retour++)) {
            pump.setEtape(RANGE);
        }
        if (pump.dirtyDisplay && pump.ticks % 2 == 0) {
            pump.dirtyDisplay = false;
            pump.sync();
        }
        if (pump.ticks % 100 == 0) {
            pump.refreshDisplay();
        }
    }

    // --------------------------------------------------------- Afficheur (client)

    public List<StationPrices.Display> getDisplay() {
        return display;
    }

    public String getStationName() {
        return stationName;
    }

    public boolean isDispensing() {
        return dispActive;
    }

    public String getDispProduct() {
        return dispProduct;
    }

    public String getDispUnit() {
        return dispUnit;
    }

    public long getDispUnitPrice() {
        return dispUnitPrice;
    }

    public double getDispUnits() {
        return dispUnits;
    }

    public long getDispAmount() {
        return dispAmount;
    }

    // ---------------------------------------------------------------- Cycle de vie

    
    public void onLoad() {
        if (level != null && !level.isClientSide) {
            StationRegistry.addPump(level, worldPosition);
            // Pas de lecture du totem ici : onLoad est appelé pendant le chargement du chunk, et lire un
            // bloc d'un chunk en cours de chargement bloque le serveur (Watchdog). Fait au premier tick.
            refreshDisplay = true;
        }
    }

    /** Affichage à recalculer au prochain tick (après chargement du chunk). */
    private boolean refreshDisplay;

    @Override
    public void setRemoved() {
        if (level != null && !level.isClientSide) {
            StationRegistry.removePump(level, worldPosition);
            if (session != null) {
                PumpService.finishSession(this, session, "Distribution interrompue.");
            }
        }
        super.setRemoved();
    }

    
    public void onChunkUnloaded() {
        if (level != null && !level.isClientSide) {
            StationRegistry.removePump(level, worldPosition);
            if (session != null) {
                PumpService.finishSession(this, session, "Distribution interrompue.");
            }
        }
    }

    
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).expandTowards(0, 1, 0);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Prix", ownPrices.save());
        if (linkedTotem != null) {
            tag.putLong("Totem", linkedTotem.asLong());
        }
        tag.putLong("ChiffreAffaires", turnover);
        tag.put("Affichage", StationPrices.saveDisplay(display));
        tag.putInt("Couleur", stationColor);
        tag.putString("NomStation", stationName);
        tag.putBoolean("EnCours", dispActive);
        tag.putString("Produit", dispProduct);
        tag.putString("Unite", dispUnit);
        tag.putLong("PrixUnitaire", dispUnitPrice);
        tag.putDouble("Quantite", dispUnits);
        tag.putLong("Montant", dispAmount);
        tag.putInt("Pistolet", etape);
        if (client != null && vehicule != null) {
            tag.putUUID("Client", client);
            tag.putUUID("Vehicule", vehicule);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        ownPrices.load(tag.getCompound("Prix"));
        linkedTotem = tag.contains("Totem") ? BlockPos.of(tag.getLong("Totem")) : null;
        turnover = tag.getLong("ChiffreAffaires");
        display = StationPrices.loadDisplay(tag, "Affichage");
        stationName = tag.getString("NomStation");
        stationColor = tag.getInt("Couleur");
        dispActive = tag.getBoolean("EnCours");
        dispProduct = tag.getString("Produit");
        dispUnit = tag.contains("Unite") ? tag.getString("Unite") : "L";
        dispUnitPrice = tag.getLong("PrixUnitaire");
        dispUnits = tag.getDouble("Quantite");
        dispAmount = tag.getLong("Montant");
        etape = tag.getInt("Pistolet");
        client = tag.hasUUID("Client") ? tag.getUUID("Client") : null;
        vehicule = tag.hasUUID("Vehicule") ? tag.getUUID("Vehicule") : null;
    }

    /** Prix propres à la pompe (utilisés seulement sans totem). */
    public StationPrices ownPrices() {
        return ownPrices;
    }
}

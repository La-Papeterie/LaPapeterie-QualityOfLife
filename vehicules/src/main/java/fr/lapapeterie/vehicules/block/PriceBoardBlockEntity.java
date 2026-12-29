package fr.lapapeterie.vehicules.block;

import fr.lapapeterie.vehicules.registry.ModBlockEntities;
import fr.lapapeterie.vehicules.station.StationPrices;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/** Totem de prix : prix de la station et nom affiché, partagés avec les pompes du même gérant. */
public class PriceBoardBlockEntity extends OwnedBlockEntity {
    public static final int MAX_NAME = 20;
    public static final int MIN_WIDTH = 1;
    public static final int MAX_WIDTH = 4;
    public static final int MIN_HEIGHT = 2;
    public static final int MAX_HEIGHT = 12;
    /** Couleurs d'accent proposées (enseigne, bandeau, chapeau du totem). */
    public static final int[] ACCENTS = {0xF29100, 0x1F6FD1, 0xD32F2F, 0x2E9D4A, 0xF2C200, 0x7E57C2, 0x8A8F96};
    public static final String[] ACCENT_NAMES = {"Orange", "Bleu", "Rouge", "Vert", "Jaune", "Violet", "Gris"};

    /** Taille du totem en blocs (le bloc principal est en bas à gauche, vu de face). */
    private int width = 2;
    private int height = 5;
    /** Prix affichés sur les deux faces. */
    private boolean doubleSided;
    private int accent;

    private final StationPrices prices = new StationPrices();
    private String stationName = "LA PAPETERIE";
    /** Entreprise MineBusiness propriétaire de la station (vide = le gérant). */
    private String business = "";
    /** Joueur qui a relié les pompes : lui seul (ou un admin) peut changer les prix. */
    @org.jetbrains.annotations.Nullable
    private java.util.UUID linker;
    /** Réseau de totems reliés (prix et nom communs), ou null si le totem est seul. */
    @org.jetbrains.annotations.Nullable
    private java.util.UUID network;
    /** Liste affichée (synchronisée vers les clients). */
    private List<StationPrices.Display> display = new ArrayList<>();

    public PriceBoardBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TOTEM.get(), pos, state);
    }

    public StationPrices prices() {
        return prices;
    }

    public void setLinker(net.minecraft.world.entity.player.Player player) {
        linker = player.getUUID();
        setChanged();
    }

    /** Changer les prix : le joueur qui a relié la station (à défaut le poseur), ou un admin. */
    public boolean canEditPrices(net.minecraft.server.level.ServerPlayer player) {
        if (player.hasPermissions(2)) {
            return true;
        }
        java.util.UUID manager = linker != null ? linker : owner;
        return manager != null && manager.equals(player.getUUID());
    }

    @org.jetbrains.annotations.Nullable
    public java.util.UUID getNetwork() {
        return network;
    }

    public void setNetwork(@org.jetbrains.annotations.Nullable java.util.UUID network) {
        this.network = network;
        setChanged();
        fr.lapapeterie.vehicules.station.StationsGps.inscrit(this);
    }

    /** Reprend les prix et le nom du réseau. */
    public void applyNetworkState(CompoundTag state) {
        prices.load(state.getCompound("Prix"));
        setStationName(state.getString("NomStation"));
        setChanged();
        refreshDisplay();
    }

    public String getBusiness() {
        return business;
    }

    public void setBusiness(String id) {
        business = id == null ? "" : id;
        setChanged();
    }

    public String getStationName() {
        return stationName;
    }

    public void setStationName(String name) {
        String trimmed = name.trim();
        stationName = trimmed.isEmpty() ? "LA PAPETERIE" : trimmed.substring(0, Math.min(MAX_NAME, trimmed.length()));
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public boolean isDoubleSided() {
        return doubleSided;
    }

    public int getAccentIndex() {
        return accent;
    }

    public int getAccentColor() {
        return 0xFF000000 | ACCENTS[accent];
    }

    /** Nouvelle taille (les blocs de structure doivent déjà avoir été posés). */
    public void setSize(int width, int height) {
        this.width = clampWidth(width);
        this.height = clampHeight(height);
    }

    public void setStyle(boolean doubleSided, int accent) {
        this.doubleSided = doubleSided;
        this.accent = Math.floorMod(accent, ACCENTS.length);
    }

    public static int clampWidth(int w) {
        return Math.max(MIN_WIDTH, Math.min(MAX_WIDTH, w));
    }

    public static int clampHeight(int h) {
        return Math.max(MIN_HEIGHT, Math.min(MAX_HEIGHT, h));
    }

    public List<StationPrices.Display> getDisplay() {
        return display;
    }

    /** Recalcule la liste affichée (après un changement de prix ou de config). */
    public void refreshDisplay() {
        display = prices.displayList();
        sync();
        fr.lapapeterie.vehicules.station.StationsGps.inscrit(this);
    }

    
    public void onLoad() {
        if (level != null && !level.isClientSide) {
            fr.lapapeterie.vehicules.station.StationNetworks.addLoaded(this);
            CompoundTag state = network != null && level.getServer() != null
                    ? fr.lapapeterie.vehicules.station.StationNetworks.get(level.getServer()).state(network) : null;
            if (state != null) {
                prices.load(state.getCompound("Prix"));
                setStationName(state.getString("NomStation"));
                // Pas de setChanged() : onLoad tourne pendant le chargement du chunk et setChanged relit ce chunk -> blocage (Watchdog).
                // Inutile de toute façon : l'état du réseau est réappliqué à chaque chargement.
            }
            display = prices.displayList();
            fr.lapapeterie.vehicules.station.StationsGps.inscrit(this);
        }
    }

    @Override
    public void setRemoved() {
        fr.lapapeterie.vehicules.station.StationNetworks.removeLoaded(this);
        super.setRemoved();
    }

    
    public void onChunkUnloaded() {
        fr.lapapeterie.vehicules.station.StationNetworks.removeLoaded(this);
    }

    
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(MAX_WIDTH + 0.5, 0, MAX_WIDTH + 0.5).expandTowards(0, height, 0);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Prix", prices.save());
        tag.putString("NomStation", stationName);
        tag.putString("Entreprise", business);
        if (linker != null) {
            tag.putUUID("Lieur", linker);
        }
        if (network != null) {
            tag.putUUID("Reseau", network);
        }
        tag.put("Affichage", StationPrices.saveDisplay(display));
        tag.putInt("Largeur", width);
        tag.putInt("Hauteur", height);
        tag.putBoolean("DoubleFace", doubleSided);
        tag.putInt("Couleur", accent);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        prices.load(tag.getCompound("Prix"));
        business = tag.getString("Entreprise");
        linker = tag.hasUUID("Lieur") ? tag.getUUID("Lieur") : null;
        network = tag.hasUUID("Reseau") ? tag.getUUID("Reseau") : null;
        if (tag.contains("NomStation")) {
            stationName = tag.getString("NomStation");
        }
        display = StationPrices.loadDisplay(tag, "Affichage");
        // Anciens totems (avant la personnalisation) : 2 × 5, une seule face
        width = tag.contains("Largeur") ? clampWidth(tag.getInt("Largeur")) : 2;
        height = tag.contains("Hauteur") ? clampHeight(tag.getInt("Hauteur")) : 5;
        doubleSided = tag.getBoolean("DoubleFace");
        accent = Math.floorMod(tag.getInt("Couleur"), ACCENTS.length);
    }
}

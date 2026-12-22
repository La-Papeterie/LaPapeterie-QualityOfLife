package fr.lapapeterie.economie.shop;

import fr.lapapeterie.economie.block.ShopBlock;
import fr.lapapeterie.economie.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Données d'un équipement de magasin. La caisse porte le panier en cours ; le TPE, le monnayeur
 * et le portique sont reliés à une caisse ({@link #getLink()}).
 */
public class ShopBlockEntity extends BlockEntity {
    /** Ligne du panier. {@code tagged} : article antivol scanné (sinon montant saisi à la main). */
    public record Line(String label, long cents, boolean tagged) {}

    public enum Status { IDLE, WAITING, PAID, REFUSED }

    // Caisse
    @Nullable private UUID owner;
    private String ownerName = "";
    private final Map<UUID, String> staff = new LinkedHashMap<>();
    /** Catalogue : prix connu de chaque article (id de l'objet), appliqué automatiquement en rayon. */
    private final Map<String, Long> catalog = new java.util.HashMap<>();
    private String businessId = "";
    private String businessName = "";
    private String shopName = "";
    /** Mode « boîte de nuit » : la caisse sert de carte au bar (barman de CinemaTV), avec ses prix. */
    private boolean club;
    /** Option « cinéma » : la caisse vend les places des séances et les snacks (prix dans barPrices). */
    private boolean cinema;
    /** Prix du bar (centimes) : « G_&lt;boisson&gt; » pour un verre, « B_&lt;boisson&gt; » pour une bouteille ; 0 = pas à la carte. */
    private final Map<String, Long> barPrices = new java.util.HashMap<>();
    private final List<Line> cart = new ArrayList<>();
    @Nullable private UUID customer;
    private String customerName = "";
    private Status status = Status.IDLE;
    private String statusText = "";
    private long statusTime;
    private long lastTotal;

    // TPE, monnayeur, portique
    @Nullable private BlockPos link;
    private long alarmUntil;

    public ShopBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SHOP.get(), pos, state);
    }

    public ShopKind kind() {
        return getBlockState().getBlock() instanceof ShopBlock block ? block.kind() : ShopKind.CAISSE;
    }

    // ------------------------------------------------------------------ Accès

    @Nullable public UUID getOwner() { return owner; }
    public String getOwnerName() { return ownerName; }
    public Map<UUID, String> getStaff() { return staff; }
    public Map<String, Long> getCatalog() { return catalog; }

    public static String key(net.minecraft.world.item.ItemStack stack) {
        return String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /** Prix connu d'un article, 0 si inconnu. */
    public long catalogPrice(net.minecraft.world.item.ItemStack stack) {
        return catalog.getOrDefault(key(stack), 0L);
    }

    public void learnPrice(net.minecraft.world.item.ItemStack stack, long cents) {
        if (stack.isEmpty()) {
            return;
        }
        if (cents > 0) {
            catalog.put(key(stack), cents);
        } else {
            catalog.remove(key(stack));
        }
        setChanged();
    }
    public String getBusinessId() { return businessId; }
    public String getBusinessName() { return businessName; }
    public String getShopName() { return shopName; }
    public boolean isClub() { return club; }
    public boolean isCinema() { return cinema; }
    /** Fonction de la caisse : magasin, boîte de nuit (carte du bar) puis cinéma (places et snacks). */
    public void nextMode() {
        boolean wasClub = club;
        club = !club && !cinema;
        cinema = wasClub;
        changed();
    }
    public Map<String, Long> getBarPrices() { return barPrices; }
    /** Prix d'un article du bar, ou {@code def} s'il n'a jamais été réglé. */
    public long barPrice(String key, long def) { return barPrices.getOrDefault(key, def); }
    public void setBarPrice(String key, long cents) {
        if (key.length() <= 40) barPrices.put(key, Math.max(0L, Math.min(100_000_000L, cents)));
    }
    public List<Line> getCart() { return cart; }
    @Nullable public UUID getCustomer() { return customer; }
    public String getCustomerName() { return customerName; }
    public Status getStatus() { return status; }
    public String getStatusText() { return statusText; }
    public long getStatusTime() { return statusTime; }
    public long getLastTotal() { return lastTotal; }
    @Nullable public BlockPos getLink() { return link; }
    public long getAlarmUntil() { return alarmUntil; }

    public long total() {
        long t = 0;
        for (Line l : cart) {
            t += l.cents();
        }
        return t;
    }

    public long taggedTotal() {
        long t = 0;
        for (Line l : cart) {
            if (l.tagged()) {
                t += l.cents();
            }
        }
        return t;
    }

    public boolean isStaff(UUID player) {
        return player.equals(owner) || staff.containsKey(player);
    }

    public void setOwner(UUID owner, String name) {
        this.owner = owner;
        this.ownerName = name;
        changed();
    }

    public void setBusiness(String id, String name) {
        this.businessId = id == null ? "" : id;
        this.businessName = name == null ? "" : name;
        changed();
    }

    public void setShopName(String name) {
        this.shopName = name;
        changed();
    }

    public void setLink(@Nullable BlockPos link) {
        this.link = link;
        changed();
    }

    public void setAlarmUntil(long tick) {
        this.alarmUntil = tick;
        changed();
    }

    public void setCart(@Nullable UUID customer, String customerName, List<Line> lines) {
        this.customer = customer;
        this.customerName = customerName;
        cart.clear();
        cart.addAll(lines);
        setStatus(cart.isEmpty() ? Status.IDLE : Status.WAITING, "");
    }

    public void setStatus(Status status, String text) {
        this.status = status;
        this.statusText = text;
        this.statusTime = level == null ? 0 : level.getGameTime();
        if (status == Status.PAID) {
            lastTotal = total();
            cart.clear();
            customer = null;
        }
        changed();
    }

    public void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // ------------------------------------------------------------ Sauvegarde

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        write(tag, true);
    }

    private void write(CompoundTag tag, boolean full) {
        if (owner != null) {
            tag.putUUID("owner", owner);
        }
        tag.putString("ownerName", ownerName);
        tag.putString("business", businessId);
        tag.putString("businessName", businessName);
        tag.putString("shopName", shopName);
        tag.putBoolean("club", club);
        tag.putBoolean("cinema", cinema);
        CompoundTag bar = new CompoundTag();
        barPrices.forEach(bar::putLong);
        tag.put("barPrices", bar);
        if (full) {
            ListTag staffTag = new ListTag();
            staff.forEach((id, name) -> {
                CompoundTag s = new CompoundTag();
                s.putUUID("id", id);
                s.putString("name", name);
                staffTag.add(s);
            });
            tag.put("staff", staffTag);
            CompoundTag cat = new CompoundTag();
            catalog.forEach(cat::putLong);
            tag.put("catalog", cat);
        }
        ListTag cartTag = new ListTag();
        for (Line l : cart) {
            CompoundTag c = new CompoundTag();
            c.putString("label", l.label());
            c.putLong("cents", l.cents());
            c.putBoolean("tagged", l.tagged());
            cartTag.add(c);
        }
        tag.put("cart", cartTag);
        if (customer != null) {
            tag.putUUID("customer", customer);
        }
        tag.putString("customerName", customerName);
        tag.putString("status", status.name());
        tag.putString("statusText", statusText);
        tag.putLong("statusTime", statusTime);
        tag.putLong("lastTotal", lastTotal);
        if (link != null) {
            tag.put("link", NbtUtils.writeBlockPos(link));
        }
        tag.putLong("alarmUntil", alarmUntil);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        ownerName = tag.getString("ownerName");
        businessId = tag.getString("business");
        businessName = tag.getString("businessName");
        shopName = tag.getString("shopName");
        club = tag.getBoolean("club");
        cinema = tag.getBoolean("cinema");
        barPrices.clear();
        CompoundTag bar = tag.getCompound("barPrices");
        for (String k : bar.getAllKeys()) barPrices.put(k, bar.getLong(k));
        if (tag.contains("staff")) {
            staff.clear();
            for (Tag t : tag.getList("staff", Tag.TAG_COMPOUND)) {
                CompoundTag s = (CompoundTag) t;
                staff.put(s.getUUID("id"), s.getString("name"));
            }
        }
        if (tag.contains("catalog")) {
            catalog.clear();
            CompoundTag cat = tag.getCompound("catalog");
            for (String k : cat.getAllKeys()) {
                catalog.put(k, cat.getLong(k));
            }
        }
        cart.clear();
        for (Tag t : tag.getList("cart", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            cart.add(new Line(c.getString("label"), c.getLong("cents"), c.getBoolean("tagged")));
        }
        customer = tag.hasUUID("customer") ? tag.getUUID("customer") : null;
        customerName = tag.getString("customerName");
        try {
            status = Status.valueOf(tag.getString("status"));
        } catch (IllegalArgumentException e) {
            status = Status.IDLE;
        }
        statusText = tag.getString("statusText");
        statusTime = tag.getLong("statusTime");
        lastTotal = tag.getLong("lastTotal");
        link = tag.contains("link") ? NbtUtils.readBlockPos(tag.getCompound("link")) : null;
        alarmUntil = tag.getLong("alarmUntil");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        write(tag, false);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

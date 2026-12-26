package com.cinematv.block;

import com.cinematv.CinemaTV;
import fr.lapapeterie.qualityoflife.courant.Appareil;
import fr.lapapeterie.qualityoflife.courant.Branchement;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.UUID;

/** Données d'un écran, synchronisées pour que tous les joueurs voient la même chose. */
public class ScreenBlockEntity extends BlockEntity implements NamedDevice, BrowserHost, Appareil {
    public static final int MAX_SIZE = 16;
    public static final int MAX_URL = 2048;
    public static final int[] EQ_BANDS = {60, 250, 1000, 4000, 12000};
    public static final String[] EQ_LABELS = {"60 Hz", "250 Hz", "1 kHz", "4 kHz", "12 kHz"};

    private String url = "";
    private String deviceName = "";

    @Override
    public String getDeviceName() {
        return deviceName;
    }

    @Override
    public void setDeviceName(String name) {
        deviceName = NamedDevice.clean(name);
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }
    private int width = 4;
    private int height = 2;
    private int volume = 80;
    private boolean powered = false;
    private final Branchement branchement = new Branchement();

    @Override public Branchement branchement() { return branchement; }
    /** Les télés seulement : les écrans de cinéma et de DJ n'ont pas besoin d'une prise. */
    @Override public boolean electrique() { return getBlockState().getBlock() instanceof TvBlock; }
    @Override public double watts() { return powered ? 90 : 1; }

    /** Une télé coupée se rallume seule quand le courant revient. */
    @Override
    public void courantChange() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public boolean sansCourant() { return electrique() && !branchement.sous_tension(); }

    /** Joueur qui contrôle l'écran : son navigateur est le seul à tourner, et il diffuse image et son aux autres. */
    private UUID controller;

    // Effets audio (identiques pour tous les joueurs) : gain par bande en dB, réverbération %, vitesse %
    /** Effets sonores de l'écran (appliqués par le mixeur). {@code eq} est le même tableau que {@code fx.eq}. */
    public final SoundFx fx = new SoundFx();
    public int[] eq = fx.eq;
    public int reverb = 0;
    public int speed = 100;

    // Vidéo envoyée par une table DJ : l'écran affiche alors la platine choisie (sans son propre navigateur)
    public BlockPos sourceBooth;
    public int sourceDeck = -1;

    public boolean hasSource() {
        return sourceBooth != null && sourceDeck >= 0;
    }

    /** Côté serveur : affiche la platine {@code deck} de la table {@code booth} (deck < 0 = rien). */
    public void setSource(BlockPos booth, int deck) {
        sourceBooth = deck < 0 ? null : booth.immutable();
        sourceDeck = deck < 0 ? -1 : deck;
        if (deck >= 0) powered = true;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // ---- Lecture chez chaque spectateur : vidéo regardée par celui qui contrôle l'écran, calée sur l'heure du serveur
    /** "yt:identifiant", "media:fichier", ou "" quand la page n'est pas une vidéo qu'on peut relire ailleurs. */
    public String replay = "";
    /** Heure du serveur où la vidéo était à 0 s, et position (ms) si elle est en pause, sinon -1. */
    public long replayT0, replayPaused = -1;
    /** Au moins un joueur proche n'arrive pas à la lire lui-même : l'image et le son lui sont diffusés comme avant. */
    public boolean relay = true;
    public final ReplayHost replayHost = new ReplayHost();

    public static String cleanReplay(String k) {
        if (k.matches("yt:[A-Za-z0-9_-]{6,20}")) return k;
        String m = k.startsWith("media:") ? com.cinematv.media.MediaStore.clean(k.substring(6)) : null;
        return m == null ? "" : "media:" + m;
    }

    /** Côté serveur. */
    public void setReplay(String key, long t0, long paused, boolean relay) {
        replay = cleanReplay(key);
        replayT0 = t0;
        replayPaused = paused;
        this.relay = relay;
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public final class ReplayHost implements BrowserHost {
        public static final int SLOT = 6;

        public ScreenBlockEntity screen() { return ScreenBlockEntity.this; }

        @Override public boolean shared() { return true; }
        @Override public BlockPos hostPos() { return worldPosition; }
        @Override public int slot() { return SLOT; }
        @Override public boolean browserActive() { return isPowered() && !hasSource() && !replay.isEmpty(); }
        @Override public String browserUrl() { return replay.startsWith("yt:") ? "https://www.youtube.com/watch?v=" + replay.substring(3) : "cinema:player"; }
        @Override public int aspectW() { return width; }
        @Override public int aspectH() { return height; }
        @Override public BlockPos audioCenter() { return worldPosition; }
        @Override public int masterVolume() { return volume; }
        @Override public float mixGain() { return 1f; }
        @Override public SoundFx soundFx() { return ScreenBlockEntity.this.soundFx(); }
        @Override public int fxSpeed() { return 100; }
        @Override public boolean cleanVideo() { return replay.startsWith("yt:"); }
        @Override public UUID playController() { return null; }
    }

    // ---- BrowserHost
    @Override public BlockPos hostPos() { return worldPosition; }
    @Override public int slot() { return 0; }
    @Override public boolean browserActive() { return isPowered() && !url.isEmpty() && !hasSource(); }
    @Override public String browserUrl() { return url; }
    @Override public int aspectW() { return width; }
    @Override public int aspectH() { return height; }
    @Override public BlockPos audioCenter() { return worldPosition; }
    @Override public int masterVolume() { return volume; }
    @Override public float mixGain() { return 1f; }
    @Override public SoundFx soundFx() { fx.reverb = reverb; return fx; }
    @Override public int fxSpeed() { return speed; }
    @Override public boolean cleanVideo() { return false; }
    @Override public UUID playController() { return controller; }

    public ScreenBlockEntity(BlockPos pos, BlockState state) {
        super(CinemaTV.SCREEN_BE.get(), pos, state);
    }

    public String getUrl() { return url; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getVolume() { return volume; }
    public boolean isPowered() { return powered && !sansCourant(); }
    public UUID getController() { return controller; }

    /** Côté client : on prend la main tout de suite (le serveur confirme via la mise à jour du bloc). */
    public void clientClaim(UUID player) { controller = player; }

    /**
     * Côté client : applique tout de suite ce qu'on vient d'envoyer au serveur, pour que la suite
     * (écran de contrôle, prise de contrôle) parte de la nouvelle page et pas de l'ancienne.
     */
    public void clientApply(String url, int width, int height, int volume, boolean powered) {
        this.url = sanitizeUrl(url);
        this.width = Mth.clamp(width, 1, MAX_SIZE);
        this.height = Mth.clamp(height, 1, MAX_SIZE);
        this.volume = Mth.clamp(volume, 0, 100);
        this.powered = powered;
    }

    /** Côté serveur : nouveaux effets audio. */
    public void setFx(int[] eq, int reverb, int speed) {
        for (int i = 0; i < this.eq.length; i++) this.eq[i] = i < eq.length ? Mth.clamp(eq[i], -12, 12) : 0;
        this.reverb = Mth.clamp(reverb, 0, 100);
        this.speed = Mth.clamp(speed, 50, 150);
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Appelé côté serveur après validation du paquet. */
    public void apply(String url, int width, int height, int volume, boolean powered, UUID by) {
        String clean = sanitizeUrl(url);
        if (by != null) controller = by; // celui qui contrôle devient le diffuseur
        this.url = clean;
        this.width = Mth.clamp(width, 1, MAX_SIZE);
        this.height = Mth.clamp(height, 1, MAX_SIZE);
        this.volume = Mth.clamp(volume, 0, 100);
        this.powered = powered;
        if (!powered) replay = "";
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** N'accepte que http(s) : pas de file://, javascript:, etc. */
    public static String sanitizeUrl(String url) {
        if (url == null) return "";
        url = url.trim();
        if (url.length() > MAX_URL) return "";
        String lower = url.toLowerCase();
        if (lower.startsWith("media:")) {
            String n = com.cinematv.media.MediaStore.clean(url.substring(6));
            return n == null ? "" : "media:" + n;
        }
        if (lower.matches("tvos:[a-z]{0,16}")) return lower; // OS de la télé (page locale)
        if (com.cinematv.Tnt.de(lower) != null) return lower; // chaîne de la TNT
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return "";
        return url;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!deviceName.isEmpty()) tag.putString("DevName", deviceName);
        tag.putString("Url", url);
        tag.putInt("W", width);
        tag.putInt("H", height);
        tag.putInt("Vol", volume);
        tag.putBoolean("On", powered);
        branchement.save(tag);
        if (controller != null) tag.putUUID("Ctrl", controller);
        tag.putIntArray("EQ", eq);
        tag.putInt("Rev", reverb);
        tag.putInt("Spd", speed);
        if (!replay.isEmpty()) {
            tag.putString("Replay", replay);
            tag.putLong("ReplayT0", replayT0);
            tag.putLong("ReplayP", replayPaused);
        }
        tag.putBoolean("Relay", relay);
        if (hasSource()) {
            tag.putLong("SrcBooth", sourceBooth.asLong());
            tag.putInt("SrcDeck", sourceDeck);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        deviceName = NamedDevice.clean(tag.getString("DevName"));
        url = sanitizeUrl(tag.getString("Url"));
        width = tag.contains("W") ? Mth.clamp(tag.getInt("W"), 1, MAX_SIZE) : 4;
        height = tag.contains("H") ? Mth.clamp(tag.getInt("H"), 1, MAX_SIZE) : 2;
        volume = tag.contains("Vol") ? Mth.clamp(tag.getInt("Vol"), 0, 100) : 80;
        powered = tag.getBoolean("On");
        branchement.load(tag);
        controller = tag.hasUUID("Ctrl") ? tag.getUUID("Ctrl") : null;
        int[] e = tag.getIntArray("EQ");
        for (int i = 0; i < eq.length; i++) eq[i] = i < e.length ? Mth.clamp(e[i], -12, 12) : 0;
        reverb = Mth.clamp(tag.getInt("Rev"), 0, 100);
        replay = cleanReplay(tag.getString("Replay"));
        replayT0 = tag.getLong("ReplayT0");
        replayPaused = tag.contains("ReplayP") ? tag.getLong("ReplayP") : -1;
        relay = !tag.contains("Relay") || tag.getBoolean("Relay");
        speed = tag.contains("Spd") ? Mth.clamp(tag.getInt("Spd"), 50, 150) : 100;
        sourceBooth = tag.contains("SrcBooth") ? BlockPos.of(tag.getLong("SrcBooth")) : null;
        sourceDeck = tag.contains("SrcDeck") ? Mth.clamp(tag.getInt("SrcDeck"), 0, 2) : -1;
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public AABB getRenderBoundingBox() {
        // L'image dépasse du bloc : on élargit la zone pour qu'elle ne disparaisse pas.
        return new AABB(worldPosition).inflate(MAX_SIZE / 2.0 + 1, 0, MAX_SIZE / 2.0 + 1).expandTowards(0, MAX_SIZE, 0);
    }
}

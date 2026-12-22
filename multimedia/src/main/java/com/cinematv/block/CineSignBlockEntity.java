package com.cinematv.block;

import com.cinematv.CinemaTV;
import com.cinematv.cinema.CinemaBook;
import com.minephone.api.BusinessApi;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Réglages d'une affiche ou d'un panneau de cinéma, et ce qu'affiche le panneau de salle. */
public class CineSignBlockEntity extends BlockEntity {
    public static final int MAX_SIZE = 32, MAX_IMAGES = 6, MAX_URL = 512, MAX_TEXT = 40, MAX_SHIFT = 16, MAX_LEGS = 12;
    /** Cadre : aucun, noir, doré, caisson lumineux. */
    public static final int BARE = 0, BLACK = 1, GOLD = 2, LIGHTBOX = 3;
    /** Panneau de salle : salle et séance, numéro seul, programme de toutes les salles. */
    public static final int ROOM = 0, NUMBER = 1, PROGRAMME = 2;

    /** Tailles, décalages et pieds en demi-blocs. */
    public int width = 2, height = 3, dx, dy, legs;
    public boolean both;
    public int style = BLACK;

    // Affiches
    public final List<String> urls = new ArrayList<>();
    /** Images côte à côte ; sinon elles défilent, {@code every} secondes chacune. */
    public boolean side;
    public int every = 10;
    /** L'image remplit le cadre (bords coupés) ; sinon elle est entière. */
    public boolean cover = true;
    /** Bandeau au-dessus : « Prochainement »… */
    public String text = "";

    // Panneau de salle
    /** Salle affichée (clé de {@link CinemaBook}), numéro écrit à la main ("" : d'après le nom de la salle), couleur. */
    public String room = "", label = "";
    public int mode, color;
    /** Contenu calculé par le serveur ({@link CinemaBook#board}), jamais sauvegardé. */
    public CompoundTag board = new CompoundTag();

    public UUID owner;
    /** Côté joueur : textures de ce panneau, libérées avec lui. */
    public AutoCloseable view;

    public CineSignBlockEntity(BlockPos pos, BlockState s) {
        super(CinemaTV.CINE_SIGN_BE.get(), pos, s);
        switch (kind()) {
            case BILLBOARD -> {
                width = 4;
                height = 6;
                style = LIGHTBOX;
            }
            case BOARD -> {
                width = 4;
                height = 2;
            }
            default -> {}
        }
    }

    public CineSignBlock.Kind kind() {
        return getBlockState().getBlock() instanceof CineSignBlock b ? b.kind : CineSignBlock.Kind.POSTER;
    }

    public boolean free() {
        return both || legs > 0;
    }

    /** Propriétaire, admin, ou associé dans une entreprise de cinéma. */
    public boolean allows(ServerPlayer p) {
        if (!p.mayBuild() || !level.mayInteract(p, worldPosition)) return false;
        if (owner == null || owner.equals(p.getUUID()) || p.hasPermissions(2)) return true;
        var mine = BusinessApi.businessesOf(p.server, p.getUUID());
        return BusinessApi.businessesOf(p.server, owner).stream().anyMatch(b -> b.type().equals("cinema") && mine.stream().anyMatch(m -> m.id().equals(b.id())));
    }

    /** Recalcule le contenu d'un panneau de salle ; les joueurs ne sont prévenus que s'il a changé. */
    public void refresh(ServerLevel l) {
        if (kind() != CineSignBlock.Kind.BOARD) return;
        CompoundTag t = CinemaBook.board(l, worldPosition, room, mode == PROGRAMME);
        if (t.equals(board)) return;
        board = t;
        l.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    // ------------------------------------------------------------------ réglages

    public CompoundTag config() {
        CompoundTag t = new CompoundTag();
        t.putInt("W", width);
        t.putInt("H", height);
        t.putInt("Dx", dx);
        t.putInt("Dy", dy);
        t.putInt("Legs", legs);
        t.putBoolean("Both", both);
        t.putInt("Style", style);
        ListTag l = new ListTag();
        for (String u : urls) l.add(StringTag.valueOf(u));
        t.put("Urls", l);
        t.putBoolean("Side", side);
        t.putInt("Every", every);
        t.putBoolean("Cover", cover);
        t.putString("Text", text);
        t.putString("Room", room);
        t.putString("Label", label);
        t.putInt("Mode", mode);
        t.putInt("Color", color);
        return t;
    }

    /** Applique des réglages venus d'un joueur ou d'une sauvegarde : tout est borné. */
    public void configure(CompoundTag t) {
        width = Mth.clamp(t.getInt("W"), 1, MAX_SIZE);
        height = Mth.clamp(t.getInt("H"), 1, MAX_SIZE);
        dx = Mth.clamp(t.getInt("Dx"), -MAX_SHIFT, MAX_SHIFT);
        dy = Mth.clamp(t.getInt("Dy"), -MAX_SHIFT, MAX_SHIFT);
        legs = Mth.clamp(t.getInt("Legs"), 0, MAX_LEGS);
        both = t.getBoolean("Both");
        style = Mth.clamp(t.getInt("Style"), BARE, LIGHTBOX);
        urls.clear();
        for (Tag x : t.getList("Urls", Tag.TAG_STRING)) {
            String u = url(x.getAsString());
            if (!u.isEmpty() && urls.size() < MAX_IMAGES) urls.add(u);
        }
        side = t.getBoolean("Side");
        every = Mth.clamp(t.getInt("Every"), 3, 120);
        cover = t.getBoolean("Cover");
        text = cut(t.getString("Text"));
        room = t.getString("Room").length() > 120 ? "" : t.getString("Room");
        label = cut(t.getString("Label"));
        mode = Mth.clamp(t.getInt("Mode"), ROOM, PROGRAMME);
        color = Mth.clamp(t.getInt("Color"), 0, 7);
        setChanged();
        if (level == null || level.isClientSide) return;
        BlockState s = getBlockState().setValue(CineSignBlock.STANDING, free()).setValue(CineSignBlock.LIT, kind() == CineSignBlock.Kind.BOARD || style == LIGHTBOX);
        if (s != getBlockState()) level.setBlock(worldPosition, s, 3);
        refresh((ServerLevel) level);
        level.sendBlockUpdated(worldPosition, s, s, 2);
    }

    /** Adresse d'image acceptable, sinon "". */
    public static String url(String u) {
        u = u.strip();
        String low = u.toLowerCase(java.util.Locale.ROOT);
        return u.length() <= MAX_URL && (low.startsWith("https://") || low.startsWith("http://")) ? u : "";
    }

    private static String cut(String s) {
        s = s.replaceAll("[\\p{Cntrl}§]", "").strip();
        return s.length() > MAX_TEXT ? s.substring(0, MAX_TEXT) : s;
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.merge(config());
        if (owner != null) t.putUUID("Owner", owner);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        if (t.contains("W")) configure(t);
        owner = t.hasUUID("Owner") ? t.getUUID("Owner") : null;
        if (t.contains("Board")) board = t.getCompound("Board");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = saveWithoutMetadata();
        t.remove("Owner");
        t.put("Board", board);
        return t;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (view == null) return;
        try {
            view.close();
        } catch (Exception ignored) {
            // rien à rattraper : la texture part avec le jeu
        }
        view = null;
    }
}

package fr.lapapeterie.vehicules.network;

import fr.lapapeterie.vehicules.fines.FineService;
import fr.lapapeterie.vehicules.fines.PhotoStore;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** Paquets réseau des avis de contravention et des photos radar. */
public final class FinePackets {
    private FinePackets() {}

    private static void client(Runnable runnable) {
        ((Runnable) (runnable)).run();
    }

    // ------------------------------------------------------------------ S → C

    /** Liste des avis du joueur (et, pour la police, des avis à traiter). */
    public record FinesList(List<FineView> mine, List<FineView> police, boolean isPolice, boolean open,
                            String message, boolean error, long serverNow) {
        public static FinesList decode(FriendlyByteBuf buf) {
            return new FinesList(readList(buf), readList(buf), buf.readBoolean(), buf.readBoolean(),
                    buf.readUtf(), buf.readBoolean(), buf.readLong());
        }

        private static List<FineView> readList(FriendlyByteBuf buf) {
            int size = buf.readVarInt();
            List<FineView> list = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                list.add(FineView.decode(buf));
            }
            return list;
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(mine.size());
            mine.forEach(v -> v.encode(buf));
            buf.writeVarInt(police.size());
            police.forEach(v -> v.encode(buf));
            buf.writeBoolean(isPolice);
            buf.writeBoolean(open);
            buf.writeUtf(message);
            buf.writeBoolean(error);
            buf.writeLong(serverNow);
        }

        public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> ctx) {
            client(() -> fr.lapapeterie.vehicules.client.fines.FinesClient.receive(this));
        }
    }

    /** Notification d'un nouvel avis (bannière MinePhone si présent, sinon chat). */
    public record FineNotice(String title, String body) {
        public static FineNotice decode(FriendlyByteBuf buf) {
            return new FineNotice(buf.readUtf(), buf.readUtf());
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeUtf(title);
            buf.writeUtf(body);
        }

        public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> ctx) {
            client(() -> fr.lapapeterie.vehicules.client.fines.FinesClient.notice(title, body));
        }
    }

    /** Demande au client de prendre la photo depuis le radar. */
    public record TakePhoto(long fineId, Vec3 eye, Vec3 target, UUID vehicle, String caption1, String caption2) {
        public static TakePhoto decode(FriendlyByteBuf buf) {
            return new TakePhoto(buf.readLong(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                    new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readUUID(), buf.readUtf(), buf.readUtf());
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeLong(fineId);
            buf.writeDouble(eye.x);
            buf.writeDouble(eye.y);
            buf.writeDouble(eye.z);
            buf.writeDouble(target.x);
            buf.writeDouble(target.y);
            buf.writeDouble(target.z);
            buf.writeUUID(vehicle);
            buf.writeUtf(caption1);
            buf.writeUtf(caption2);
        }

        public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> ctx) {
            client(() -> fr.lapapeterie.vehicules.client.fines.RadarCamera.request(this));
        }
    }

    /** Photo d'un avis (JPEG). Tableau vide = photo indisponible. */
    public record PhotoData(long fineId, byte[] jpeg) {
        public static PhotoData decode(FriendlyByteBuf buf) {
            return new PhotoData(buf.readLong(), buf.readByteArray(PhotoStore.MAX_SIZE));
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeLong(fineId);
            buf.writeByteArray(jpeg);
        }

        public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> ctx) {
            client(() -> fr.lapapeterie.vehicules.client.fines.FinesClient.receivePhoto(fineId, jpeg));
        }
    }

    // ------------------------------------------------------------------ C → S

    /** Demande la liste des avis (open = ouvrir l'écran). */
    public record RequestList(boolean open) {
        public static RequestList decode(FriendlyByteBuf buf) {
            return new RequestList(buf.readBoolean());
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeBoolean(open);
        }

        public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                FineService.sendList(player, open, "", false);
            }
        }
    }

    /** Action sur un avis : payer, désigner le conducteur, attribuer (police). */
    public record Action(long fineId, Kind kind, String text) {
        public enum Kind { PAY, DESIGNATE, ASSIGN }

        public static Action decode(FriendlyByteBuf buf) {
            return new Action(buf.readLong(), buf.readEnum(Kind.class), buf.readUtf(32));
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeLong(fineId);
            buf.writeEnum(kind);
            buf.writeUtf(text, 32);
        }

        public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                FineService.handleAction(player, this);
            }
        }
    }

    public record RequestPhoto(long fineId) {
        public static RequestPhoto decode(FriendlyByteBuf buf) {
            return new RequestPhoto(buf.readLong());
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeLong(fineId);
        }

        public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                FineService.sendPhoto(player, fineId);
            }
        }
    }

    /** Morceau de la photo envoyée par le client photographe. */
    public record PhotoChunk(long fineId, int index, int total, byte[] data) {
        public static final int CHUNK_SIZE = 30_000;

        public static PhotoChunk decode(FriendlyByteBuf buf) {
            return new PhotoChunk(buf.readLong(), buf.readVarInt(), buf.readVarInt(), buf.readByteArray(CHUNK_SIZE));
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeLong(fineId);
            buf.writeVarInt(index);
            buf.writeVarInt(total);
            buf.writeByteArray(data);
        }

        public void handle(Supplier<fr.lapapeterie.vehicules.fabric.PacketContext> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                PhotoStore.receive(player, this);
            }
        }
    }
}

package fr.lapapeterie.vehicules.fines;

import com.mojang.authlib.GameProfile;
import fr.lapapeterie.economie.bank.EconomyAPI;
import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.vehicules.LaPapeterieVehicules;
import fr.lapapeterie.vehicules.config.VehiclesConfig;
import fr.lapapeterie.vehicules.network.FinePackets;
import fr.lapapeterie.vehicules.network.FineView;
import fr.lapapeterie.vehicules.network.ModNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/** Gestion des avis de contravention : émission, paiement, désignation, attribution, échéances. */
public final class FineService {
    private static final long HOUR = 3_600_000L;

    private FineService() {}

    // ------------------------------------------------------------------ Rôles

    /** Policier : opérateur du serveur ou joueur ajouté avec /amendes police ajouter. */
    public static boolean isPolice(ServerPlayer player) {
        return player.hasPermissions(2) || FineData.get(player.server).isPolice(player.getUUID());
    }

    // ---------------------------------------------------------------- Émission

    /** Adresse l'avis au titulaire et démarre le délai de paiement. */
    public static void address(MinecraftServer server, Fine fine, UUID holder, String holderName) {
        fine.holder = holder;
        fine.holderName = holderName;
        fine.status = Fine.Status.EN_ATTENTE;
        fine.amount = fine.baseAmount;
        fine.dueAt = System.currentTimeMillis() + VehiclesConfig.PAYMENT_DELAY_HOURS.get() * HOUR;
        FineData.get(server).setDirty();
        notify(server, holder, "Avis de contravention",
                fine.retained + " km/h pour " + fine.limit + " — " + MoneyFormat.format(fine.amount)
                        + ". À régler sous " + formatDuration(fine.dueAt - System.currentTimeMillis()) + ".");
    }

    public static void notify(MinecraftServer server, @Nullable UUID player, String title, String body) {
        if (player == null) {
            return;
        }
        ServerPlayer online = server.getPlayerList().getPlayer(player);
        if (online != null) {
            ModNetwork.sendTo(online, new FinePackets.FineNotice(title, body));
        }
    }

    public static void notifyPolice(MinecraftServer server, String title, String body) {
        FineData data = FineData.get(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.hasPermissions(2) || data.isPolice(player.getUUID())) {
                ModNetwork.sendTo(player, new FinePackets.FineNotice(title, body));
            }
        }
    }

    // ---------------------------------------------------------------- Actions

    public static void handleAction(ServerPlayer player, FinePackets.Action action) {
        MinecraftServer server = player.server;
        FineData data = FineData.get(server);
        Fine fine = data.get(action.fineId());
        if (fine == null) {
            sendList(player, false, "Avis introuvable.", true);
            return;
        }
        switch (action.kind()) {
            case PAY -> pay(player, fine, action.text());
            case DESIGNATE -> designate(player, fine, action.text());
            case ASSIGN -> assign(player, fine, action.text());
        }
    }

    private static void pay(ServerPlayer player, Fine fine, String pin) {
        if (!player.getUUID().equals(fine.holder) || !(fine.status == Fine.Status.EN_ATTENTE || fine.status == Fine.Status.MAJOREE)) {
            sendList(player, false, "Vous ne pouvez pas payer cet avis.", true);
            return;
        }
        EconomyAPI.PaymentResult result = EconomyAPI.payByCard(player, fine.amount, "Amende n° " + fine.id, pin);
        if (result != EconomyAPI.PaymentResult.OK) {
            sendList(player, false, EconomyAPI.describe(result, player), true);
            return;
        }
        close(player.server, fine, Fine.Status.PAYEE);
        LaPapeterieVehicules.LOGGER.info("[Amendes] Avis n° {} payé par {} ({})", fine.id, fr.lapapeterie.economie.util.RpNames.of(player), MoneyFormat.format(fine.amount));
        sendList(player, false, "Amende n° " + fine.id + " payée : " + MoneyFormat.format(fine.amount) + ".", false);
    }

    /** Désignation vérifiée : le joueur désigné doit être celui qui était réellement au volant. */
    private static void designate(ServerPlayer player, Fine fine, String name) {
        if (!player.getUUID().equals(fine.holder) || fine.designated || fine.status != Fine.Status.EN_ATTENTE) {
            sendList(player, false, "La désignation n'est plus possible pour cet avis.", true);
            return;
        }
        String target = name.trim();
        if (target.isEmpty()) {
            sendList(player, false, "Indiquez le pseudo du conducteur.", true);
            return;
        }
        if (fine.driver == null || !fine.driverName.equalsIgnoreCase(target)) {
            sendList(player, false, "Désignation refusée : " + target + " n'était pas au volant lors de l'infraction.", true);
            return;
        }
        if (fine.driver.equals(player.getUUID())) {
            sendList(player, false, "C'est vous qui conduisiez : vous ne pouvez pas vous désigner.", true);
            return;
        }
        fine.designated = true;
        String previous = fine.holderName;
        address(player.server, fine, fine.driver, fine.driverName);
        LaPapeterieVehicules.LOGGER.info("[Amendes] Avis n° {} : {} désigne {}", fine.id, previous, fine.driverName);
        sendList(player, false, "Désignation acceptée : l'avis est transmis à " + fine.driverName + ".", false);
    }

    /** Attribution par la police d'un avis (véhicule sans carte grise, identifié grâce à la photo). */
    private static void assign(ServerPlayer player, Fine fine, String name) {
        if (!isPolice(player)) {
            sendList(player, false, "Réservé à la police.", true);
            return;
        }
        if (fine.status != Fine.Status.A_IDENTIFIER) {
            sendList(player, false, "Cet avis est déjà attribué.", true);
            return;
        }
        Optional<GameProfile> profile = player.server.getProfileCache() == null ? Optional.empty()
                : player.server.getProfileCache().get(name.trim());
        if (profile.isEmpty()) {
            sendList(player, false, "Joueur inconnu : " + name.trim() + ".", true);
            return;
        }
        address(player.server, fine, profile.get().getId(), profile.get().getName());
        LaPapeterieVehicules.LOGGER.info("[Amendes] Avis n° {} attribué à {} par {}", fine.id, profile.get().getName(), fr.lapapeterie.economie.util.RpNames.of(player));
        sendList(player, false, "Avis n° " + fine.id + " attribué à " + profile.get().getName() + ".", false);
    }

    // ------------------------------------------------------------ Administration

    /** Ajoute un délai (en heures) à l'échéance en cours. */
    public static boolean extend(MinecraftServer server, Fine fine, int hours) {
        if (!(fine.status == Fine.Status.EN_ATTENTE || fine.status == Fine.Status.MAJOREE)) {
            return false;
        }
        fine.dueAt = Math.max(fine.dueAt, System.currentTimeMillis()) + hours * HOUR;
        FineData.get(server).setDirty();
        notify(server, fine.holder, "Délai accordé", "Avis n° " + fine.id + " : nouvelle échéance dans "
                + formatDuration(fine.dueAt - System.currentTimeMillis()) + ".");
        return true;
    }

    public static boolean cancel(MinecraftServer server, Fine fine) {
        if (!fine.status.isOpen()) {
            return false;
        }
        close(server, fine, Fine.Status.ANNULEE);
        notify(server, fine.holder, "Avis annulé", "L'avis n° " + fine.id + " a été annulé.");
        return true;
    }

    private static void close(MinecraftServer server, Fine fine, Fine.Status status) {
        fine.status = status;
        fine.dueAt = 0;
        fine.closedAt = System.currentTimeMillis();
        FineData.get(server).setDirty();
    }

    // ---------------------------------------------------------------- Échéances

    /** Appelé régulièrement : majoration puis prélèvement automatique. */
    public static void processDeadlines(MinecraftServer server) {
        long now = System.currentTimeMillis();
        for (Fine fine : FineData.get(server).all()) {
            if (fine.dueAt == 0 || now < fine.dueAt) {
                continue;
            }
            if (fine.status == Fine.Status.EN_ATTENTE) {
                fine.status = Fine.Status.MAJOREE;
                fine.amount = fine.majoredAmount;
                fine.dueAt = now + VehiclesConfig.MAJORATION_DELAY_HOURS.get() * HOUR;
                FineData.get(server).setDirty();
                notify(server, fine.holder, "Amende majorée", "L'avis n° " + fine.id + " passe à "
                        + MoneyFormat.format(fine.amount) + " faute de paiement.");
                LaPapeterieVehicules.LOGGER.info("[Amendes] Avis n° {} majoré ({})", fine.id, fine.holderName);
            } else if (fine.status == Fine.Status.MAJOREE && VehiclesConfig.AUTO_DEBIT.get() && fine.holder != null) {
                EconomyAPI.forceWithdraw(fine.holder, fine.amount, "Prélèvement amende majorée n° " + fine.id);
                close(server, fine, Fine.Status.PRELEVEE);
                notify(server, fine.holder, "Prélèvement", MoneyFormat.format(fine.amount)
                        + " prélevés sur votre compte (avis n° " + fine.id + ").");
                LaPapeterieVehicules.LOGGER.info("[Amendes] Avis n° {} prélevé sur le compte de {}", fine.id, fine.holderName);
            }
        }
    }

    // ------------------------------------------------------------------ Vues

    public static void sendList(ServerPlayer player, boolean open, String message, boolean error) {
        FineData data = FineData.get(player.server);
        boolean police = isPolice(player);
        List<FineView> mine = new ArrayList<>();
        for (Fine fine : data.addressedTo(player.getUUID())) {
            mine.add(view(fine, player, false));
        }
        List<FineView> policeList = new ArrayList<>();
        if (police) {
            for (Fine fine : data.all()) {
                if (fine.status.isOpen()) {
                    policeList.add(0, view(fine, player, true));
                }
            }
        }
        ModNetwork.sendTo(player, new FinePackets.FinesList(mine, policeList, police, open, message, error,
                System.currentTimeMillis()));
    }

    private static FineView view(Fine fine, ServerPlayer viewer, boolean policeView) {
        boolean isHolder = viewer.getUUID().equals(fine.holder);
        return new FineView(fine.id, fine.time, fine.plate, fine.model, fine.measured, fine.retained, fine.limit,
                fine.amount, fine.baseAmount, fine.status.name(), fine.status.label, fine.dueAt, fine.hasPhoto,
                fine.holderName, policeView ? fine.driverName : "",
                "Radar " + fine.radarPos.getX() + " / " + fine.radarPos.getY() + " / " + fine.radarPos.getZ(),
                fine.designated,
                isHolder && (fine.status == Fine.Status.EN_ATTENTE || fine.status == Fine.Status.MAJOREE),
                isHolder && !fine.designated && fine.status == Fine.Status.EN_ATTENTE && fine.isRegistered(),
                policeView && fine.status == Fine.Status.A_IDENTIFIER);
    }

    /** Peut voir la photo : le destinataire de l'avis ou la police. */
    public static boolean canSee(ServerPlayer player, Fine fine) {
        return player.getUUID().equals(fine.holder) || isPolice(player);
    }

    public static void sendPhoto(ServerPlayer player, long fineId) {
        Fine fine = FineData.get(player.server).get(fineId);
        if (fine == null || !canSee(player, fine)) {
            return;
        }
        byte[] jpeg = fine.hasPhoto ? PhotoStore.read(player.server, fineId) : null;
        ModNetwork.sendTo(player, new FinePackets.PhotoData(fineId, jpeg == null ? new byte[0] : jpeg));
    }

    // ---------------------------------------------------------------- Formats

    public static String formatDuration(long millis) {
        long minutes = Math.max(0, millis) / 60_000L;
        long days = minutes / (60 * 24);
        long hours = (minutes / 60) % 24;
        if (days > 0) {
            return days + " j " + hours + " h";
        }
        if (hours > 0) {
            return hours + " h " + (minutes % 60) + " min";
        }
        return (minutes % 60) + " min";
    }

    public static String formatDate(long time) {
        return fr.lapapeterie.vehicules.util.GameDate.format(time, true);
    }
}

package fr.lapapeterie.vehicules.api;

import fr.lapapeterie.vehicules.client.fines.FinesClient;
import fr.lapapeterie.vehicules.client.fines.FinesView;
import fr.lapapeterie.vehicules.network.FinePackets;
import fr.lapapeterie.vehicules.network.FineView;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.BiConsumer;

/**
 * API côté client des avis de contravention, destinée aux autres mods (par exemple l'appli
 * « Amendes » de MinePhone). À n'appeler que sur le client.
 *
 * <h2>Utilisation rapide</h2>
 * <pre>{@code
 * // À l'ouverture de l'appli : demander la liste au serveur
 * AmendesClientApi.refresh();
 *
 * // Soit réutiliser l'interface toute faite, dessinée dans un rectangle :
 * FinesView view = AmendesClientApi.newView();
 * view.render(graphics, font, x, y, w, h, (hx, hy, hw, hh, action) -> registerClickZone(hx, hy, hw, hh, action));
 * view.scroll(delta); view.charTyped(c); view.keyPressed(key); view.back();
 *
 * // Soit construire sa propre interface avec les données :
 * List<FineView> avis = AmendesClientApi.myFines();
 * AmendesClientApi.pay(avis.get(0).id(), "1234");
 *
 * // Recevoir les notifications de nouveaux avis (bannière du téléphone, etc.)
 * AmendesClientApi.setNotifier((titre, texte) -> ...);
 * }</pre>
 */
public final class AmendesClientApi {
    private AmendesClientApi() {}

    /** Redemande au serveur la liste des avis (réponse asynchrone : surveiller {@link #revision()}). */
    public static void refresh() {
        FinesClient.requestList();
    }

    /** Change à chaque réponse du serveur. */
    public static int revision() {
        return FinesClient.revision;
    }

    /** Avis adressés au joueur, les plus récents en premier. */
    public static List<FineView> myFines() {
        return FinesClient.mine;
    }

    /** Avis à traiter par la police (vide si le joueur n'est pas policier). */
    public static List<FineView> policeFines() {
        return FinesClient.police;
    }

    public static boolean isPolice() {
        return FinesClient.isPolice;
    }

    /** Dernier message du serveur (résultat d'un paiement, d'une désignation...). */
    public static String lastMessage() {
        return FinesClient.message;
    }

    public static boolean lastMessageIsError() {
        return FinesClient.error;
    }

    /** Heure du serveur (ms), pour afficher les échéances. */
    public static long serverNow() {
        return FinesClient.serverNow();
    }

    /** Payer un avis avec la carte bancaire portée par le joueur. */
    public static void pay(long fineId, String pin) {
        FinesClient.action(fineId, FinePackets.Action.Kind.PAY, pin);
    }

    /** Désigner le conducteur (vérifié par le serveur). */
    public static void designate(long fineId, String playerName) {
        FinesClient.action(fineId, FinePackets.Action.Kind.DESIGNATE, playerName);
    }

    /** Police : attribuer un avis « à identifier ». */
    public static void assign(long fineId, String playerName) {
        FinesClient.action(fineId, FinePackets.Action.Kind.ASSIGN, playerName);
    }

    /** Texture de la photo du radar (384×216), ou null tant qu'elle n'est pas chargée. */
    @Nullable
    public static ResourceLocation photo(FineView fine) {
        return FinesClient.photo(fine);
    }

    /** Interface « Amendes » prête à l'emploi. */
    public static FinesView newView() {
        return new FinesView();
    }

    /** Remplace la notification par défaut (message dans le chat seulement). */
    public static void setNotifier(@Nullable BiConsumer<String, String> notifier) {
        FinesClient.phoneNotifier = notifier;
    }
}

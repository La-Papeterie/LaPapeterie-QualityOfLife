package fr.lapapeterie.qualityoflife.client;

import com.cinematv.block.CineSignBlock;
import com.cinematv.block.ClubDeviceBlock;
import com.cinematv.block.DecorBlock;
import com.cinematv.block.MicStandBlock;
import com.cinematv.block.ScreenBlock;
import com.cinematv.block.ScreenBlockEntity;
import com.cinematv.block.StageLightBlock;
import com.cinematv.block.TvBlock;
import com.cinematv.drink.BottleItem;
import com.cinematv.drink.GlassItem;
import com.cinematv.item.ConfigToolItem;
import com.cinematv.item.MicrophoneItem;
import com.cinematv.item.RemoteItem;
import com.cinematv.item.SoundToolItem;
import com.minephone.block.PhotoFrameBlock;
import com.minephone.block.SpeakerBlock;
import fr.lapapeterie.economie.item.CleGerantItem;
import fr.lapapeterie.qualityoflife.client.Visee.Cible;
import fr.lapapeterie.qualityoflife.client.Visee.Vue;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** Texte du viseur pour les blocs de Multimédia, PersoManager, Économie et Véhicules. */
final class Actions {
    /** Blocs dont le clic fait toujours la même chose. */
    private static final Map<String, String> FIXES = Map.ofEntries(
            Map.entry("pc_laptop", "Utiliser l'ordinateur"), Map.entry("box_internet", "Lire l'étiquette de la box"), Map.entry("imprimante", "Imprimer ou photocopier"), Map.entry("video_screen", "Régler l'écran"), Map.entry("imax_screen", "Régler l'écran"),
            Map.entry("ticket_machine", "Acheter un billet"), Map.entry("ticket_scanner", "Présenter son billet"), Map.entry("popcorn_machine", "Prendre du popcorn"), Map.entry("snack_machine", "Choisir une friandise"),
            Map.entry("toilettes", "S'asseoir"), Map.entry("pupitre", "S'asseoir"), Map.entry("tapis_de_course", "Courir"), Map.entry("sac_de_frappe", "Boxer"), Map.entry("barre_de_traction", "Faire des tractions"), Map.entry("banc_de_musculation", "Soulever la barre"),
            Map.entry("drink_glass", "Prendre le verre"), Map.entry("distributeur", "Utiliser le distributeur"), Map.entry("borne_dab", "Utiliser le distributeur"), Map.entry("caisse", "Utiliser la caisse"), Map.entry("caisse_tpe", "Utiliser la caisse"), Map.entry("caisse_auto", "Passer à la caisse"),
            Map.entry("tpe", "Payer"), Map.entry("monnayeur", "Payer"), Map.entry("etagere", "Prendre l'article visé"), Map.entry("gondole", "Prendre l'article visé"), Map.entry("rayonnage_mural", "Prendre l'article visé"), Map.entry("portant", "Prendre l'article visé"), Map.entry("etal", "Prendre l'article visé"),
            Map.entry("pompe_a_essence", "Faire le plein"), Map.entry("borne_prefecture", "Faire ses papiers"), Map.entry("totem_prix", "Voir les prix"), Map.entry("radar_tourelle", "Voir le radar"), Map.entry("radar_double", "Voir le radar"), Map.entry("radar_fixe", "Voir le radar"),
            Map.entry("radar_pedagogique", "Changer la limite"));

    private Actions() {}

    static void init() {
        Visee.ajoute(v -> Cible.de(texte(v)));
    }

    private static String texte(Vue v) {
        Block b = v.etat().getBlock();
        Item m = v.main().getItem();
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(b);
        switch (id.getNamespace()) {
            case "multimedia", "persomanager", "lapapeterie_economie", "lapapeterie_vehicules" -> {}
            default -> { return null; }
        }
        if (b instanceof TvBlock || b.getClass() == ScreenBlock.class) {
            if (v.monde().getBlockEntity(v.pos()) instanceof ScreenBlockEntity e && e.sansCourant()) return e.branchement().prise == 0 ? "À brancher sur une prise" : "Pas de courant";
            return m instanceof RemoteItem ? "Lier la télécommande" : "Se commande avec la télécommande";
        }
        if (b instanceof ClubDeviceBlock || b instanceof StageLightBlock) {
            if (m instanceof ConfigToolItem) return "Régler l'appareil";
            if (m instanceof SoundToolItem) return "Régler le son";
        }
        if (b instanceof ClubDeviceBlock d) return switch (d.kind) {
            case DJ_BOOTH -> "Mixer";
            case COMPUTER, CINEMA_COMPUTER -> "Ouvrir la gestion";
            case MONITOR -> "Voir les caméras";
            case BAR_SHELF -> m instanceof BottleItem ? "Poser la bouteille" : v.main().isEmpty() ? "Prendre une bouteille" : null;
            case GLASS_SHELF -> m instanceof GlassItem ? "Poser le verre" : v.main().isEmpty() ? "Prendre un verre" : null;
            default -> null;
        };
        if (b instanceof DecorBlock d) return d.kind == DecorBlock.Kind.URINAL ? "Se soulager" : d.kind.seatHeight > 0 ? "S'asseoir" : null;
        if (b instanceof MicStandBlock) return v.etat().getValue(MicStandBlock.HAS_MIC) ? v.main().isEmpty() ? "Prendre le micro" : null : m instanceof MicrophoneItem ? "Poser le micro" : null;
        if (b instanceof SpeakerBlock) return v.etat().getValue(SpeakerBlock.ON) ? "Éteindre l'enceinte" : "Allumer l'enceinte";
        if (b instanceof CineSignBlock) return "Régler le panneau";
        if (b instanceof PhotoFrameBlock) return v.main().is(com.minephone.MinePhone.PRINT_PHOTO.get()) ? "Encadrer la photo" : v.main().isEmpty() && v.monde().getBlockEntity(v.pos()) instanceof PhotoFrameBlock.Entity e && !e.photo.isEmpty() ? "Reprendre la photo" : "Il faut une photo imprimée";
        if (b instanceof fr.lapapeterie.economie.block.FridgeBlock) return m instanceof CleGerantItem ? "Gérer le rayon" : v.etat().getValue(fr.lapapeterie.economie.block.FridgeBlock.OPEN) ? "Prendre l'article visé" : "Ouvrir le frigo";
        if (b instanceof fr.lapapeterie.vehicules.block.StructurePartBlock) return null;
        if (id.getNamespace().equals("lapapeterie_economie") && m instanceof CleGerantItem) return "Gérer le rayon";
        return id.getNamespace().equals("persomanager") ? "Choisir une tenue" : FIXES.get(id.getPath());
    }
}

package com.minephone.client;

import com.minephone.MinePhone;
import com.minephone.client.web.Web;
import com.minephone.client.web.WebBrowser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.util.List;

/**
 * Radios en direct. Le flux est une page comme les autres pour {@link BackgroundMedia} : volume du téléphone, enceintes,
 * autoradio et passagers marchent sans rien de plus. Que des flux MP3 : le navigateur intégré ne lit pas l'AAC.
 */
public final class Radios {
    public record Station(String nom, String genre, int couleur, String url) {}

    private static final String RF = "https://icecast.radiofrance.fr/", IM = ".ice.infomaniak.ch/";

    public static final List<Station> TOUTES = List.of(
            new Station("NRJ", "Hits", 0xFFE2001A, "https://scdn.nrjaudio.fm/adwz2/fr/30001/mp3_128.mp3"),
            new Station("Skyrock", "Rap, R'n'B", 0xFF1B4FD8, "https://icecast.skyrock.net/s/natio_mp3_128k"),
            new Station("Fun Radio", "Dance, hits", 0xFFE6007E, "https://icecast.funradio.fr/fun-1-44-128"),
            new Station("RTL", "Généraliste", 0xFFD9001B, "https://icecast.rtl.fr/rtl-1-44-128"),
            new Station("RTL2", "Pop-rock", 0xFF0067B1, "https://icecast.rtl2.fr/rtl2-1-44-128"),
            new Station("RFM", "Variétés", 0xFFE4002B, "https://stream.rfm.fr/rfm.mp3"),
            new Station("RMC", "Info, sport", 0xFF0A4DA2, "https://audio.bfmtv.com/rmcradio_128.mp3"),
            new Station("Europe 1", "Généraliste", 0xFF0B6FB8, "https://stream.europe1.fr/europe1.mp3"),
            new Station("M Radio", "Chanson française", 0xFFEC6608, "https://mfm" + IM + "mfm-128.mp3"),
            new Station("OUI FM", "Rock", 0xFF222222, "https://ouifm" + IM + "ouifm-high.mp3"),
            new Station("Générations", "Hip-hop", 0xFFF39200, "https://generationfm" + IM + "generationfm-high.mp3"),
            new Station("Mouv'", "Hip-hop", 0xFF00A86B, RF + "mouv-midfi.mp3"),
            new Station("Swigg", "Urbain", 0xFF6A1B9A, "https://start-adofm" + IM + "start-adofm-high.mp3"),
            new Station("Voltage", "Hits", 0xFFD81B60, "https://start-voltage" + IM + "start-voltage-high.mp3"),
            new Station("Vibration", "Hits, région", 0xFFE53935, "https://vibration" + IM + "vibration-high.mp3"),
            new Station("Radio FG", "Électro", 0xFF111111, "https://radiofg.impek.com/fg"),
            new Station("Latina", "Musique latine", 0xFFE65100, "https://start-latina" + IM + "start-latina-high.mp3"),
            new Station("Tropiques FM", "Antilles, zouk", 0xFF2E7D32, "https://listen.radioking.com/radio/8916/stream/19088"),
            new Station("Africa Radio", "Afrique", 0xFF558B2F, "https://african1paris" + IM + "african1paris-128.mp3"),
            new Station("Radio Nova", "Grand mix", 0xFFFFB300, "https://novazz" + IM + "novazz-128.mp3"),
            new Station("France Inter", "Généraliste", 0xFFE20134, RF + "franceinter-midfi.mp3"),
            new Station("franceinfo", "Info en continu", 0xFFFFB800, RF + "franceinfo-midfi.mp3"),
            new Station("France Culture", "Culture", 0xFF6B2A8C, RF + "franceculture-midfi.mp3"),
            new Station("France Musique", "Classique", 0xFFA0006D, RF + "francemusique-midfi.mp3"),
            new Station("FIP", "Éclectique", 0xFFE2007A, RF + "fip-midfi.mp3"),
            new Station("FIP Rock", "Rock", 0xFFC62828, RF + "fiprock-midfi.mp3"),
            new Station("FIP Électro", "Électro", 0xFF00838F, RF + "fipelectro-midfi.mp3"),
            new Station("FIP Groove", "Funk, soul", 0xFF6D4C41, RF + "fipgroove-midfi.mp3"),
            new Station("FIP Hip-Hop", "Hip-hop", 0xFF37474F, RF + "fiphiphop-midfi.mp3"),
            new Station("FIP Reggae", "Reggae", 0xFF2E7D32, RF + "fipreggae-midfi.mp3"),
            new Station("FIP Jazz", "Jazz", 0xFF283593, RF + "fipjazz-midfi.mp3"),
            new Station("Jazz Radio", "Jazz, soul", 0xFF1A237E, "https://jazzradio" + IM + "jazzradio-high.mp3"),
            new Station("TSF Jazz", "Jazz", 0xFF212121, "https://tsfjazz" + IM + "tsfjazz-high.mp3"),
            new Station("Radio Classique", "Classique", 0xFF7B1E3A, "https://radioclassique" + IM + "radioclassique-high.mp3"),
            new Station("Radio Meuh", "Funk, électro", 0xFF795548, "https://radiomeuh" + IM + "radiomeuh-128.mp3"),
            new Station("Hotmix 80", "Années 80", 0xFFAD1457, "https://streaming.hotmixradio.fr/hotmixradio-80-128.mp3"),
            new Station("Hotmix Rock", "Rock", 0xFF424242, "https://streaming.hotmixradio.fr/hotmixradio-rock-128.mp3"),
            new Station("Sud Radio", "Débats", 0xFFD32F2F, "https://start-sud" + IM + "start-sud-high.mp3"),
            new Station("BFM Business", "Économie", 0xFF0D47A1, "https://audio.bfmtv.com/bfmbusiness_128.mp3"),
            new Station("RFI", "Info monde", 0xFFC2185B, "https://rfimonde64k" + IM + "rfimonde-64.mp3"),
            new Station("BBC World", "Info, anglais", 0xFF8B0000, "https://stream.live.vc.bbcmedia.co.uk/bbc_world_service"));

    public static final String CLE = "radio";
    private static int station = -1;

    private Radios() {}

    /** Station écoutée, ou -1. */
    public static int station() {
        return BackgroundMedia.get(CLE) == null ? -1 : station;
    }

    /** Faux si le navigateur intégré n'est pas prêt. */
    public static boolean joue(int i) {
        if (!Web.isInitialized()) return false;
        station = Math.floorMod(i, TOUTES.size());
        Station s = TOUTES.get(station);
        for (String k : BackgroundMedia.all().keySet().toArray(new String[0])) if (!k.equals(CLE)) BackgroundMedia.stop(k);
        BackgroundMedia.Entry e = BackgroundMedia.get(CLE);
        if (e != null) e.browser.loadURL(s.url);
        else {
            WebBrowser b = Web.createBrowser(s.url, false, 64, 64);
            ResourceLocation tex = new ResourceLocation(MinePhone.MODID, "phone_browser/radio" + System.nanoTime());
            Minecraft.getInstance().getTextureManager().register(tex, new AbstractTexture() {
                @Override public int getId() { return b.getRenderer().getTextureID(); }
                @Override public void load(ResourceManager m) {}
                @Override public void releaseId() {}
            });
            BackgroundMedia.put(CLE, b, tex, 64, 64, CLE);
            e = BackgroundMedia.get(CLE);
        }
        e.title = s.nom;
        e.artist = "En direct · " + s.genre;
        e.paused = false;
        return true;
    }

    public static void suivante(int pas) {
        joue((station < 0 ? 0 : station) + pas);
    }
}

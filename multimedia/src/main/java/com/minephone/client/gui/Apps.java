package com.minephone.client.gui;

import com.minephone.client.gui.apps.*;
import net.minecraft.client.gui.GuiGraphics;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Catalogue des applications (préinstallées et disponibles sur le Store) et leurs icônes. */
public final class Apps {
    public record Info(String id, String name, String dev, String desc, String category, float sizeMo, boolean system,
                       Supplier<App> factory) {}

    public static final Map<String, Info> ALL = new LinkedHashMap<>();

    static {
        add("messages", "iMessage", "Apple", "Messages, photos et liens", "Réseaux", 0, true, MessagesApp::new);
        add("phone", "Téléphone", "Apple", "Appels et contacts", "Utilitaires", 0, true, PhoneApp::new);
        add("internet", "Safari", "Apple", "Navigateur web", "Utilitaires", 0, true, IntranetApp::new);
        add("camera", "Appareil photo", "Apple", "Photos et selfies", "Photo", 0, true, CameraApp::new);
        add("photos", "Photos", "Apple", "Ta galerie", "Photo", 0, true, PhotosApp::new);
        add("settings", "Réglages", "Apple", "Réglages du téléphone", "Utilitaires", 0, true, SettingsApp::new);
        add("store", "Store", "Apple", "Télécharger des applications", "Utilitaires", 0, true, StoreApp::new);
        add("calculator", "Calculette", "Apple", "Calculatrice", "Utilitaires", 0, false, CalculatorApp::new);
        add("lumi", "Lumi", "Apple", "Ton assistante vocale : dis « Lumi » !", "Utilitaires", 0, true, LumiApp::new);
        add("torch", "Lampe", "Apple", "Lampe torche", "Utilitaires", 0, true, TorchApp::new);
        add("notes", "Notes", "Apple", "Prends des notes", "Productivité", 0, false, NotesApp::new);
        add("minechats", "MineChats", "Mine Inc.", "Envoie des snaps éphémères et partage ta story. Les photos disparaissent après lecture !",
                "Réseaux", 84.2f, false, MineChatsApp::new);
        add("minegram", "MineGram", "Mine Inc.", "Partage tes plus belles photos, like et commente celles de tes amis, abonne-toi aux autres joueurs.",
                "Réseaux", 196.8f, false, MineGramApp::new);
        add("ytmusic", "YouTube Music", "Google", "Écoute ta musique, même téléphone rangé : la lecture continue en arrière-plan.",
                "Musique", 118.9f, false, () -> new BrowserApp("https://music.youtube.com", true, "ytmusic"));
        add("mail", "Mail", "MineMail", "Ta boîte MineMail : lire, écrire, et ton compte MineConnect.", "Productivité", 8.5f, false, MailApp::new);
        add("creditcraft", "CréditCraft", "CréditCraft", "Ta banque : solde, RIB et virements entre joueurs par IBAN.",
                "Finance", 64.2f, false, BankApp::new);
        add("minebusiness", "MineBusiness", "Mairie", "Crée ton entreprise, gère son compte bancaire, ses membres et ses ventes.",
                "Finance", 22.6f, false, MineBusinessApp::new);
        add("chrome", "Chrome", "Google", "Le vrai navigateur Internet : tous les sites du web (Wi-Fi ou données nécessaires).",
                "Utilitaires", 128.3f, false, () -> new BrowserApp("https://www.google.com", false));
        add("youtube", "YouTube", "Google", "Regarde des vidéos du monde entier.", "Vidéo", 142.5f, false,
                () -> new BrowserApp("https://m.youtube.com", true));
        add("serpent", "Serpent", "Pixel Studio", "Mange les pommes, grandis, et ne te mords pas la queue.", "Jeux", 12.1f, false, SnakeApp::new);
        add("fusion", "Fusion", "Pixel Studio", "Fais glisser les tuiles et fusionne-les jusqu'à 2048.", "Jeux", 9.8f, false, FusionApp::new);
        add("aligne4", "Aligne 4", "Pixel Studio", "Fais tomber tes jetons et aligne-en quatre. Seul contre le téléphone ou contre un ami.",
                "Jeux", 6.2f, false, com.minephone.client.gui.apps.games.Aligne4App::new);
        add("ultimo", "Ultimo", "Pixel Studio", "Le jeu de cartes de couleurs : +2, Passe, Joker… Vide ta main le premier ! Solo ou avec un ami.",
                "Jeux", 11.4f, false, com.minephone.client.gui.apps.games.UltimoApp::new);
        add("croixronds", "Croix & Ronds", "Pixel Studio", "Trois symboles alignés pour gagner. Solo ou avec un ami.",
                "Jeux", 3.9f, false, com.minephone.client.gui.apps.games.MorpionApp::new);
        add("envol", "Envol", "Pixel Studio", "Tape pour voler entre les tuyaux. Combien de points ?", "Jeux", 15.4f, false, FlyApp::new);
        add("calendrier", "Calendrier", "Apple", "La date du monde, les mois et tes événements.", "Productivité", 0, true, CalendarApp::new);
        add("sante", "Santé", "Apple", "Tes muscles, ton cardio, tes compétences et ta limite du jour.", "Forme", 0, true, com.minephone.skills.client.HealthApp::new);
        add("urgences", "Urgences", "Apple", "SAMU, police et pompiers : appelle à l'aide, ta position part avec l'appel.", "Utilitaires", 0, true, UrgencesApp::new);
        add("taxi", "Taxi", "Mairie", "Commande un taxi, suis le compteur et paie à l'arrivée.", "Navigation", 0, true, com.minephone.services.client.TaxiApp::new);
        add("livraison", "Livraison", "Mairie", "Envoie un colis, ou gagne ta vie en livrant ceux des autres.", "Finance", 0, true, com.minephone.services.client.LivraisonApp::new);
        add("auto", "Voiture", "Mairie", "Assurance, contrôle technique, constats et dépannage.", "Navigation", 0, true, com.minephone.services.client.VoitureApp::new);
        add("journal", "Journal", "La Gazette", "Les nouvelles de la ville, écrites par ses journalistes.", "Actualités", 0, true, com.minephone.services.client.JournalApp::new);
        add("police", "Police", "Mairie", "Porte plainte et suis ton dossier. Agents : plaintes, casier et garde à vue.", "Utilitaires", 0, true, com.minephone.justice.client.PoliceApp::new);
        add("conso", "Conso", "Mairie", "L'électricité et l'eau de tes logements, avec des alertes en cas de panne ou de fuite.", "Utilitaires", 0, true, com.minephone.immo.client.ConsoApp::new);
        add("sonnette", "Sonnette", "Mairie", "Vois qui sonne chez toi et ouvre la porte, même de loin.", "Utilitaires", 0, true, com.minephone.immo.client.SonnetteApp::new);
        add("bugs", "Bugs", "Mairie", "Signale un bug aux administrateurs et suis leur réponse.", "Utilitaires", 0, true, BugsApp::new);
        add("immobilier", "Immobilier", "Mairie", "Achète, loue ou mets en vente un logement ; clés, colocataires et loyers.", "Finance", 0, true, com.minephone.immo.client.ImmobilierApp::new);
        add("meteo", "Météo", "Apple", "La météo de ton monde Minecraft.", "Utilitaires", 6.3f, false, WeatherApp::new);
        add("gps", "GPS", "MineMaps", "Itinéraire jusqu'à des coordonnées : durée, distance, heure d'arrivée et guidage vocal.",
                "Navigation", 54.7f, false, GpsApp::new);
        add("minetravail", "MineTravail", "Mairie", "Les offres d'emploi de la ville : postule, suis tes candidatures et ton poste.",
                "Productivité", 18.4f, false, MineTravailApp::new);
        add("minecine", "Mineciné", "Mineciné", "Les séances des cinémas de la ville : choisis ton film et tes places, et garde tes billets sur toi.",
                "Vidéo", 31.5f, false, MineCineApp::new);
        add("boussole", "Boussole", "Apple", "Orientation et coordonnées.", "Utilitaires", 3.1f, false, CompassApp::new);
    }

    private static void add(String id, String name, String dev, String desc, String cat, float size, boolean sys, Supplier<App> f) {
        ALL.put(id, new Info(id, name, dev, desc, cat, size, sys, f));
    }

    public static App create(String id) {
        Info i = ALL.get(id);
        return i == null ? null : i.factory().get();
    }

    public static String name(String id) {
        Info i = ALL.get(id);
        return i != null ? i.name() : id.equals("radio") ? "Radio" : id;
    }

    // ---------- Icônes dessinées ----------

    public static void drawIcon(GuiGraphics g, String id, int x, int y, int s) {
        if (id.equals("radio")) {
            Ui.roundRectV(g, x, y, s, s, s * 23 / 100, 0xFFFF8A3C, 0xFFE0402A);
            Icons.draw(g, "signal", x + s / 2f, y + s / 2f, s * .62f, 0xFFFFFFFF);
            return;
        }
        String art = switch (id) {
            case "bank" -> "creditcraft";
            case "torch" -> com.minephone.client.ClientPhone.torch ? "torch_on" : "torch";
            default -> id;
        };
        if (!Icons.app(g, art, x, y, s)) Icons.app(g, "default", x, y, s);
        if (id.equals("calendrier")) {
            float k = s / 32f;
            var cd = fr.lapapeterie.temps.WorldCalendar.today(net.minecraft.client.Minecraft.getInstance().level);
            String wn = cd.weekdayName().toUpperCase(java.util.Locale.ROOT);
            Ui.scaled(g, wn.length() > 3 ? wn.substring(0, 3) : wn, x + s / 2f, y + 4.5f * k, 0.8f * k, 0xFFFF3B30, true);
            Ui.scaled(g, String.valueOf(cd.day()), x + s / 2f, y + 13 * k, 1.7f * k, 0xFF1C1C1E, true);
        }
    }

    private Apps() {}
}

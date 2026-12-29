package fr.lapapeterie.mobilier.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.persomanager.client.PersoClientApi;
import fr.lapapeterie.mobilier.Accueil;
import fr.lapapeterie.mobilier.Mobilier;
import fr.lapapeterie.qualityoflife.client.menu.Rendu;
import fr.lapapeterie.qualityoflife.client.menu.ui.Toile;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/**
 * Cinématique d'arrivée : trois minutes pour montrer tout ce qu'on peut faire. Rien n'est filmé d'avance : la ville, le nom et les touches sont ceux du joueur.
 * Une voix raconte chaque chapitre (tools/accueil/voix.py) : changer une durée ici, c'est la changer là-bas.
 */
final class Cinematique extends Screen {
    private static final int NUIT = 0xFF0B1220, BLEU = 0xFF1F4E79, SOLEIL = 0xFFF0B429, BLANC = 0xFFFFFFFF, CLAIR = 0xFFC9D3E0, GRIS = 0xFF8C98AB, VERT = 0xFF5FD08A;
    private static final float FONDU = .5f, TENIR = .9f;

    private interface Dessin { void image(GuiGraphics g, float t, float d); }

    /** {@code lignes} : « [touche] texte » montre la touche du joueur ; {@code droite} : texte à droite. */
    private record Chapitre(float duree, String theme, String titre, boolean droite, List<String> lignes, Dessin dessin) {}

    private final List<Chapitre> chapitres = List.of(
            new Chapitre(9.6f, "", "", false, List.of(), this::arrivee),
            new Chapitre(9.6f, "Toi", "Deviens quelqu'un", false, List.of("Un prénom, un nom, une carte d'identité", "Ton visage, ta coiffure, ta taille", "Des centaines de vêtements à assortir", "[key.persomanager.hood] Mets ta capuche"), this::personnage),
            new Chapitre(9.6f, "Ton téléphone", "Tout est dans ta poche", true, List.of("[key.multimedia.open] Ouvre ton téléphone", "Appels, messages, photos et vidéos", "GPS, banque, météo, réseaux sociaux", "Il te faut une carte SIM"), this::telephone),
            new Chapitre(7.2f, "Ton argent", "Chaque euro compte", false, List.of("Un compte en banque à ton nom", "Une carte et son code secret", "Des distributeurs, des magasins, des caisses"), this::argent),
            new Chapitre(9.6f, "Ton métier", "Travaille, ou deviens patron", true, List.of("Les offres sont dans l'appli MineTravail", "Forme-toi à l'école avec les livres de métier", "Taxi, livraison, soins, dépannage…", "Ou crée ton entreprise avec MineBusiness"), this::metier),
            new Chapitre(9.6f, "La route", "Prends le volant", false, List.of("Voitures, motos, vélos, camions", "Carte grise, assurance, contrôle technique", "Fais le plein, gare aux radars", "Ta musique passe sur le CarPlay"), this::route),
            new Chapitre(9.6f, "Ton logement", "Achète ou loue", false, List.of("Visite, signe, reçois tes clés", "Tes portes et tes coffres sont protégés", "Une sonnette et une boîte aux lettres", "Vends ou loue à ton tour"), this::logement),
            new Chapitre(9.6f, "Ton chez-toi", "Fais-en ta maison", true, List.of("Près de 200 meubles qui servent vraiment", "Portes et tiroirs s'ouvrent à la main", "Peins tes murs, choisis tes lumières"), this::maison),
            new Chapitre(7.2f, "Eau et courant", "Branche, raccorde, allume", false, List.of("Production, câbles, tableau, prises", "Robinets, tuyaux, évacuations", "Sans courant ni eau, rien ne marche"), this::reseaux),
            new Chapitre(9.6f, "Fabriquer", "De tes mains", true, List.of("[key.inventory] Ouvre le livre des objets", "Un établi, de vrais outils", "Ta liste de courses reste à l'écran"), this::etabli),
            new Chapitre(7.2f, "Au fil des saisons", "Plante, arrose, récolte", false, List.of("Quatre saisons et une vraie météo", "Des fleurs, des légumes, des vergers", "Et de quoi cuisiner tout ça"), this::saisons),
            new Chapitre(9.6f, "Sortir", "La ville ne dort jamais", true, List.of("Cinéma, boîte de nuit, bar, casino", "Salle de sport, parc d'attractions", "Trains, métros et bateaux"), this::sorties),
            new Chapitre(7.2f, "Ta santé", "Prends soin de toi", false, List.of("Mange, bois, dors, passe aux toilettes", "Garde le moral : sors, vois du monde", "Muscle-toi, apprends, progresse"), this::sante),
            new Chapitre(9.6f, "Urgences", "Les secours arrivent", true, List.of("Le 15, le 17, le 18 ou le 112", "Ta position part avec l'appel", "[key.multimedia.secourir] Secours un blessé", "Bandage, attelle, défibrillateur"), this::secours),
            new Chapitre(9.6f, "Police", "La loi, c'est la loi", false, List.of("Porte plainte depuis ton téléphone", "Contrôles, fouilles, amendes", "Casier judiciaire et garde à vue"), this::police),
            new Chapitre(9.6f, "", "", false, List.of(), this::choix),
            new Chapitre(14.4f, "Ta colonie", "Fonde ta propre ville", true, List.of("Pose ton camp ou ton bateau de ravitaillement", "Puis l'hôtel de ville : le terrain est à toi", "Des colons arrivent : loge-les, nourris-les", "Donne à chacun un métier", "Le bâtisseur construit, tu fournis les blocs", "Des pillards attaquent : forme des gardes"), this::colonie),
            new Chapitre(9.6f, "Tes premiers pas", "On commence ?", true, List.of(), this::debut),
            new Chapitre(7.2f, "", "", false, List.of(), this::fin));

    /** Ce que dit la voix, un texte par chapitre, et le temps qu'elle y met (écarts de COUPES dans tools/accueil/voix.py). */
    private static final String[] PAROLES = {
            "Bonjour ! Je suis Claude, et je vais vous expliquer votre potentiel dans votre nouvelle vie ! Bienvenue à Los Peritos !",
            "Alors, qui allez-vous devenir ? Nom, visage, coiffure, style : amusez-vous, c'est vous qui décidez !",
            "Votre téléphone, c'est votre meilleur ami ! Appelez, repérez-vous, et gérez même votre argent !",
            "Et oui, vous avez un vrai compte en banque, avec une carte pour vous faire plaisir !",
            "Côté travail, vous avez le choix ! Conduisez un taxi, livrez des colis, ou lancez votre propre entreprise !",
            "Envie de bouger ? Allez, en voiture ! Pensez juste à l'immatriculer, et souriez aux radars !",
            "Vous voulez un chez-vous ? Achetez ou louez votre logement ! Les clés sont à vous, et personne n'entre sans votre accord !",
            "Et le soir, quel bonheur de rentrer chez soi, dans une maison décorée exactement comme vous l'aimez !",
            "Pensez à l'eau et au courant, sinon la soirée sera un peu sombre !",
            "Vous aimez bricoler ? Super ! À l'établi, un livre vous guide pas à pas, et tout devient facile !",
            "Dehors, les saisons défilent, et votre jardin change avec elles !",
            "Et pour s'amuser, la ville ne dort jamais ! Cinéma, casino, boîte de nuit, il y en a pour tous les goûts !",
            "Mais prenez soin de vous ! Mangez bien, dormez bien, et voyez du monde !",
            "Un accident ? Appelez le 15, et les secours arrivent ! Et vous aussi, vous pouvez sauver des vies !",
            "Et attention, la police veille ! Une bêtise, et ce sera l'amende, ou la garde à vue !",
            "Et maintenant, le grand choix ! Rester vivre à Los Peritos, ou partir fonder votre propre ville !",
            "Vous rêvez d'une colonie ? MineColonies est là pour ça ! Posez votre hôtel de ville, et des colons vous rejoindront ! Offrez-leur un toit et un métier, et ils feront grandir la ville avec vous ! Et prévoyez quelques gardes !",
            "Pour bien démarrer, allez à la banque, puis à la mairie pour faire vos papiers ! Ensuite, explorez le monde, et faites votre choix !",
            "Voilà, vous savez tout ! Amusez-vous bien, et très belle vie à vous !"};
    private static final float[] VOIX = {6.3f, 6, 5.2f, 4.2f, 7.5f, 6.1f, 6, 5.3f, 3.4f, 5.5f, 3.8f, 6, 4, 5.4f, 4.9f, 5.6f, 10.9f, 6.2f, 4.2f};
    private static final float AVANT = .6f;

    /** Une phrase à la fois, en bas de l'image ; chacune reste le temps que la voix met à la dire, selon sa longueur. */
    private void sousTitre(int i, float u) {
        String s = PAROLES[i];
        float v = (u - AVANT) / VOIX[i] * s.length();
        if (v < 0 || v > s.length() * 1.1f) return;
        int de = 0, a = 0;
        for (int k = 1; k <= s.length(); k++) {
            if (k < s.length() && (k - de < 35 || s.length() - k < 20 || s.charAt(k) != ' ' || "!?.".indexOf(s.charAt(k - 1)) < 0)) continue;
            a = k;
            if (v < k || k == s.length()) break;
            de = k + 1;
        }
        List<String> l = t.lignes(s.substring(de, a), 25, 600, Math.min(980, t.w - 120));
        float w = 0, y = t.h - 58 - 24 - l.size() * 34;
        for (String x : l) w = Math.max(w, t.largeur(x, 25, 600));
        t.rond((t.w - w) / 2 - 18, y - 4, w + 36, l.size() * 34 + 8, 10, 0xB0000000);
        for (String x : l) {
            t.centre(x, t.w / 2, y + 17, 25, 600, BLANC);
            y += 34;
        }
    }

    private final float total;
    private final CameraType vueAvant;
    private Toile t;
    private long depart, avant;
    private float temps, dt, passe;
    private int prepare, tics;
    private SoundInstance voix;
    private boolean finie;

    Cinematique() {
        super(Component.literal("Bienvenue à La Papeterie"));
        float s = 0;
        for (Chapitre c : chapitres) s += c.duree;
        total = s;
        vueAvant = Minecraft.getInstance().options.getCameraType();
        Engin.charge("vehicles/voitures/clio5");
        Engin.charge("parts/ground/roue_clio5");
        Engin.charge("vehicles/deux_roues/moto_sport");
        Engin.charge("parts/ground/roue_moto_sport");
        Engin.charge("parts/ground/roue_moto_sport_ar");
    }

    // ------------------------------------------------------------------ déroulement

    @Override
    protected void init() {
        if (depart != 0) return; // la fenêtre a seulement changé de taille
        depart = avant = System.nanoTime();
        minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK); // le joueur se voit dans le premier plan
        minecraft.getMusicManager().stopPlaying();
        // volume général : aucun autre curseur ne doit la couper
        voix = new SimpleSoundInstance(Accueil.VOIX.getLocation(), SoundSource.MASTER, 1, 1, SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        minecraft.getSoundManager().play(voix);
    }

    @Override
    public void removed() {
        minecraft.options.setCameraType(vueAvant);
        if (voix != null) minecraft.getSoundManager().stop(voix);
        AtelierVue.finDemonstration();
        com.minephone.quetes.client.ClientQuetes.finCinematique();
    }

    /** La musique du jeu reviendrait d'elle-même : chaque appel la retarde de 100 tics. */
    @Override
    public void tick() {
        if (++tics % 90 == 0) minecraft.getMusicManager().stopPlaying();
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    private float debutDe(int i) {
        float s = 0;
        for (int k = 0; k < i; k++) s += chapitres.get(k).duree;
        return s;
    }

    private int chapitre() {
        float s = 0;
        for (int i = 0; i < chapitres.size(); i++) if (temps < (s += chapitres.get(i).duree)) return i;
        return chapitres.size() - 1;
    }

    private static boolean enfonce(int touche) {
        return InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), touche);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (finie) return;
        try {
            t = Rendu.toile();
            long n = System.nanoTime();
            dt = Math.min(.1f, (n - avant) / 1e9f);
            avant = n;
            temps = (n - depart) / 1e9f;
            passe = enfonce(GLFW.GLFW_KEY_SPACE) || enfonce(GLFW.GLFW_KEY_ESCAPE) ? passe + dt : Math.max(0, passe - dt * 2);
            if (temps >= total || passe >= TENIR || !minecraft.player.isAlive()) {
                sort();
                return;
            }
            if (temps > 1.5f + prepare * .7f && prepare < 12) PersoClientApi.figurant(null, prepare < 6 ? 101 + prepare : 201 + prepare - 6, prepare < 6 ? prepare % 2 == 0 : prepare == 7 || prepare == 8, prepare++ < 6 ? null : tenue(prepare - 7), 0, 0, 0, 0, 0);
            nouveau();
            int i = chapitre();
            Chapitre c = chapitres.get(i);
            float u = temps - debutDe(i);
            c.dessin.image(g, u, c.duree);
            if (!c.titre.isEmpty()) texte(c, u);
            cadre(i);
            sousTitre(i, u);
            rideau(i, u, c.duree);
            envoie(g);
        } catch (Exception | LinkageError e) {
            Mobilier.LOG.error("Cinématique d'accueil", e);
            sort();
        }
    }

    private void sort() {
        finie = true;
        minecraft.execute(() -> { if (minecraft.screen == this) minecraft.setScreen(null); });
    }

    private void nouveau() {
        t.debut(minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight());
    }

    private void envoie(GuiGraphics g) {
        Rendu.envoie(g, t);
        nouveau();
    }

    // ------------------------------------------------------------------ outils de dessin

    /** Prénom et nom du personnage ; le pseudo s'il n'est pas encore créé. */
    private String[] nom() {
        var d = com.persomanager.CharacterStore.get(minecraft.player);
        if (d != null && d.created && !d.rpName().isBlank()) return new String[]{d.firstName, d.lastName};
        return new String[]{minecraft.player.getGameProfile().getName(), ""};
    }

    /** Avancement adouci entre deux instants. */
    private static float k(float t, float de, float duree) {
        float x = Mth.clamp((t - de) / duree, 0, 1);
        return 1 - (1 - x) * (1 - x) * (1 - x);
    }

    private static float vague(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Dépasse un peu puis revient : objets et cartes qui se posent. */
    private static float rebond(float t, float de, float duree) {
        float x = Mth.clamp((t - de) / duree, 0, 1) - 1;
        return 1 + 2.7f * x * x * x + 1.7f * x * x;
    }

    /** Titre dont les lettres montent l'une après l'autre. */
    private void lettres(String s, float x, float y, float taille, int couleur, float u) {
        for (int i = 0; i < s.length(); i++) {
            float a = k(u, i * .028f, .55f);
            if (a <= 0) break;
            t.alpha = a;
            t.texte(s.substring(i, i + 1), x + t.largeur(s.substring(0, i), taille, 600), y + (1 - a) * taille * .7f, taille, 600, couleur);
        }
        t.alpha = 1;
    }

    private void texte(Chapitre c, float u) {
        float w = Math.min(720, t.w * .4f), x = c.droite ? t.w - w - 90 : 120, y = t.h * .5f - 60 - c.lignes.size() * 27;
        float a = k(u, .35f, .5f);
        t.rond(x, y - 4, 54 * a, 5, 2.5f, SOLEIL);
        t.alpha = a;
        t.texte(c.theme.toUpperCase(java.util.Locale.FRENCH), x + 70, y, 21, 600, SOLEIL);
        t.alpha = 1;
        float taille = Math.min(68, 68 * w / Math.max(1, t.largeur(c.titre, 68, 600)));
        lettres(c.titre, x, y + 62, taille, BLANC, u - .5f);
        float ly = y + 142;
        for (int i = 0; i < c.lignes.size(); i++, ly += 54) {
            float b = k(u, 1.2f + i * .45f, .6f);
            if (b <= 0) break;
            t.alpha = b;
            ligne(c.lignes.get(i), x + (1 - b) * (c.droite ? 60 : -60), ly);
        }
        t.alpha = 1;
    }

    private void ligne(String s, float x, float y) {
        if (s.startsWith("[")) {
            x = touche(s.substring(1, s.indexOf(']')), x, y) + 16;
            s = s.substring(s.indexOf(']') + 2);
        } else {
            t.disque(x + 6, y, 5, SOLEIL);
            x += 28;
        }
        t.texte(s, x, y, 27, 400, CLAIR);
    }

    /** Touche du clavier telle que le joueur l'a réglée ; rend le bord droit. */
    private float touche(String nom, float x, float y) {
        String s = "?";
        for (KeyMapping m : minecraft.options.keyMappings) if (m.getName().equals(nom)) s = m.getTranslatedKeyMessage().getString().toUpperCase(java.util.Locale.FRENCH);
        float w = Math.max(44, t.largeur(s, 23, 600) + 26);
        t.rond(x, y - 20, w, 44, 10, 0xFF9AA6B8);
        t.rond(x, y - 22, w, 42, 10, 0xFFF4F6FA);
        t.centre(s, x + w / 2, y - 1, 23, 600, 0xFF1C2230);
        return x + w;
    }

    /** Bandes de cinéma, avancement et rappel pour passer. */
    private void cadre(int i) {
        float h = 58 * k(temps, 0, 1.2f) * (1 - k(temps, total - 1, 1));
        t.rect(0, 0, t.w + 1, h, 0xFF000000);
        t.rect(0, t.h - h, t.w + 1, h + 1, 0xFF000000);
        t.rect(0, t.h - h, t.w * temps / total, 3, SOLEIL);
        t.alpha = Math.max(.55f * k(temps, 2, 1), Math.min(1, passe * 3));
        String s = "Maintiens Espace pour passer";
        float w = t.largeur(s, 17, 400), x = t.w - w - 40, y = t.h - 28;
        t.texte(s, x, y, 17, 400, CLAIR);
        if (passe > 0) t.rond(x, y + 14, w * Math.min(1, passe / TENIR), 4, 2, SOLEIL);
        t.alpha = 1;
    }

    /** Lames qui balaient l'écran d'un chapitre à l'autre. */
    private void rideau(int i, float u, float d) {
        boolean sort = i < chapitres.size() - 1 && u > d - FONDU, entre = i > 0 && u < FONDU;
        if (!sort && !entre) return;
        int n = 7;
        float w = t.w / n;
        for (int c = 0; c < n; c++) {
            float r = c * .035f, x = sort ? vague((u - d + FONDU - r) / (FONDU - .22f)) : 1 - vague((u - r) / (FONDU - .22f));
            if (x <= 0) continue;
            float h = (t.h + 2) * x, y = sort == (c % 2 == 0) ? 0 : t.h + 1 - h;
            t.rect(c * w, y, w + 1, h, i % 2 == (sort ? 0 : 1) ? 0xFF14304C : 0xFF102A43);
            t.rect(c * w, y == 0 ? h - 6 : y, w + 1, 6, SOLEIL);
        }
    }

    private void fond(int haut, int bas) {
        t.degrade(0, 0, t.w + 1, t.h + 1, haut, bas, bas, haut);
    }

    private static ItemStack objet(String id) {
        Item i = BuiltInRegistries.ITEM.get(new ResourceLocation(id));
        return new ItemStack(i);
    }

    /** Objet en grand, centré ; {@code tour} : bascule sur le côté, en degrés. */
    private void objet(GuiGraphics g, ItemStack s, float cx, float cy, float taille, float tour) {
        if (s.isEmpty() || taille <= 1) return;
        float e = t.u / (float) minecraft.getWindow().getGuiScale();
        g.pose().pushPose();
        g.pose().translate(cx * e, cy * e, 100);
        g.pose().mulPose(Axis.ZP.rotationDegrees(tour));
        g.pose().scale(taille * e / 16, taille * e / 16, 1);
        g.renderItem(s, -8, -8);
        g.pose().popPose();
        g.flush();
    }

    private void figurant(GuiGraphics g, long numero, boolean femme, String[] tenue, float cx, float pieds, float taille, float tour, float marche) {
        float e = t.u / (float) minecraft.getWindow().getGuiScale();
        PersoClientApi.figurant(g, numero, femme, tenue, cx * e, pieds * e, taille * e, tour, marche);
    }

    private static String[] tenue(int i) {
        return switch (i) {
            case 0 -> new String[]{"casque_chantier", "tshirt_orange", null, "rangers"};
            case 2 -> new String[]{"", "veste_tech_orange", "jean_noir", "rangers"}; // secouriste
            case 4 -> new String[]{"casquette_noire", "veste_tech_bleu", "jean_noir", "rangers"}; // policier
            default -> new String[]{"", null, null, null};
        };
    }

    private void decor(GuiGraphics g, Decor d, Vector3f oeil, Vector3f but, float focale, float ouvert, java.util.function.BiConsumer<PoseStack, MultiBufferSource.BufferSource> plus) {
        t.rect(0, 0, t.w + 1, t.h + 1, d.dehors ? 0xFF000000 | d.mur : NUIT); // la pièce est ouverte sur un côté
        envoie(g);
        d.dessine(0, 0, minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight(), oeil, but, focale, ouvert, plus);
    }

    private static Vector3f entre(Vector3f a, Vector3f b, float k) {
        return new Vector3f(a).lerp(b, vague(k));
    }

    /** Voile sombre du côté du texte. */
    private void voile(boolean droite) {
        float w = t.w * .36f, p = t.w * .3f;
        if (droite) {
            t.rect(t.w - w, 0, w + 1, t.h + 1, 0xE00B1220);
            t.degrade(t.w - w - p, 0, p, t.h + 1, 0x000B1220, 0x000B1220, 0xE00B1220, 0xE00B1220);
        } else {
            t.rect(0, 0, w, t.h + 1, 0xE00B1220);
            t.degrade(w, 0, p, t.h + 1, 0xE00B1220, 0xE00B1220, 0x000B1220, 0x000B1220);
        }
    }

    // ------------------------------------------------------------------ la ville, avec la caméra du jeu

    /** x, y, z, lacet, tangage ; null hors des plans de la ville. */
    double[] camera(Entity e, float pt) {
        if (depart == 0) return null;
        float s = (System.nanoTime() - depart) / 1e9f, df = debutDe(chapitres.size() - 1), a, r, h;
        if (s < chapitres.get(0).duree + .1f) { // s'éloigne du joueur en tournant
            float q = vague(s / 9.6f);
            a = 25 + s * 13;
            r = Mth.lerp(q, 2.4f, 20);
            h = Mth.lerp(q, .3f, 11);
        } else if (s > df - .1f) { // et revient derrière lui
            float q = vague((s - df) / 7);
            a = Mth.lerp(q, 300, 180);
            r = Mth.lerp(q, 26, 2.2f);
            h = Mth.lerp(q, 15, .3f);
        } else return null;
        Vec3 c = e.getPosition(pt).add(0, e.getEyeHeight(), 0);
        double rad = Math.toRadians(e.getViewYRot(pt) + a);
        Vec3 but = c.add(-Math.sin(rad) * r, h, Math.cos(rad) * r);
        var mur = e.level().clip(new ClipContext(c, but, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, e));
        if (mur.getType() != HitResult.Type.MISS) but = c.lerp(mur.getLocation(), .92);
        Vec3 d = c.subtract(but);
        double plat = Math.hypot(d.x, d.z);
        float lacet = plat < .12 ? e.getViewYRot(pt) : (float) Math.toDegrees(Math.atan2(-d.x, d.z)), tangage = plat < .12 ? e.getViewXRot(pt) : (float) -Math.toDegrees(Math.atan2(d.y, plat));
        return new double[]{but.x, but.y, but.z, lacet, tangage};
    }

    private void arrivee(GuiGraphics g, float u, float d) {
        t.degrade(0, 0, t.w + 1, t.h + 1, 0x300B1220, 0x900B1220, 0x900B1220, 0x300B1220);
        float cx = t.w / 2, cy = t.h * (u < 3.6f ? .78f : .34f); // le personnage est au centre
        String nom = String.join(" ", nom()).trim();
        if (u < 3.6f) {
            t.alpha = k(u, .8f, .8f) * (1 - k(u, 3, .5f));
            t.centre("Bienvenue,", cx, cy - 40, 34, 400, CLAIR);
            t.centre(nom, cx, cy + 22, 66, 600, BLANC);
            t.alpha = 1;
            return;
        }
        float v = u - 3.6f, w = t.largeur("La Papeterie", 150, 600);
        lettres("La Papeterie", cx - w / 2, cy - 20, 150, BLANC, v);
        float a = k(v, .7f, .8f);
        t.rond(cx - 160 * a, cy + 78, 320 * a, 6, 3, SOLEIL);
        t.alpha = k(v, 1.1f, .8f);
        t.centre("Une ville entière, et ta vie à y construire.", cx, cy + 122, 33, 400, CLAIR);
        t.alpha = 1;
    }

    private void fin(GuiGraphics g, float u, float d) {
        float v = 1 - k(u, d - 1.6f, 1.4f);
        t.degrade(0, 0, t.w + 1, t.h + 1, Toile.voile(0x500B1220, v), Toile.voile(0xA00B1220, v), Toile.voile(0xA00B1220, v), Toile.voile(0x500B1220, v));
        if (u > d - 1.7f) {
            t.rect(0, 0, t.w + 1, t.h + 1, Toile.voile(0xFF000000, vague((u - d + .7f) / .6f)));
            return;
        }
        float cx = t.w / 2, cy = t.h * .34f, w = t.largeur("À toi de jouer.", 118, 600);
        lettres("À toi de jouer.", cx - w / 2, cy - 10, 118, BLANC, u - .6f);
        t.alpha = k(u, 1.8f, .7f);
        t.centre("Bonne vie, " + nom()[0] + ".", cx, cy + 82, 34, 400, SOLEIL);
        t.centre("Musique : Funin and Sunin, Kevin MacLeod (incompetech.com), licence CC BY 4.0", cx, t.h * .87f, 19, 400, CLAIR);
        t.alpha = 1;
    }

    // ------------------------------------------------------------------ chapitres

    private void personnage(GuiGraphics g, float u, float d) {
        fond(0xFF1B3550, 0xFF0B1220);
        float cx = t.w * .7f, sol = t.h * .84f;
        t.ombre(cx - 330, t.h * .16f, 660, t.h * .5f, 300, 260, 0x50F0D9A0);
        t.ombre(cx - 380, sol - 14, 760, 30, 15, 60, 0x90000000);
        envoie(g);
        int serie = Math.min(1, (int) (u / 4.8f));
        float v = u - serie * 4.8f;
        for (int i = 0; i < 3; i++) { // trois inconnus, puis trois autres
            float a = rebond(v, .25f + i * .18f, .7f), x = cx + (i == 0 ? 0 : i == 1 ? -250 : 250);
            if (a > .02f) figurant(g, 101 + serie * 3 + i, (serie * 3 + i) % 2 == 0, null, x, sol + (1 - Math.min(1, a)) * 260, (i == 0 ? 300 : 255) * Math.min(1.04f, .6f + .4f * a), (float) Math.sin(u * .9f + i * 2) * 32, 0);
        }
        // carte d'identité au nom du joueur
        float a = rebond(u, 2.2f, .8f), x = t.w * .5f - 60, y = t.h * .67f + (1 - a) * 420;
        if (a <= .01f) return;
        t.ombre(x, y + 10, 400, 236, 18, 26, 0x90000000);
        t.rond(x, y, 400, 236, 18, 0xFFE9F1FA, 0xFFC7D9EC);
        t.rond(x, y, 400, 46, 18, BLEU);
        t.rect(x, y + 26, 400, 20, BLEU);
        t.texte("CARTE D'IDENTITÉ", x + 22, y + 24, 19, 600, BLANC);
        t.rond(x + 22, y + 64, 112, 146, 10, 0xFFB4C6DA);
        String[] nom = nom();
        t.texte("Prénom", x + 156, y + 76, 15, 400, 0xFF5A6A80);
        t.texte(t.coupe(nom[0], 23, 600, 220), x + 156, y + 100, 23, 600, 0xFF1C2230);
        t.texte("Nom", x + 156, y + 134, 15, 400, 0xFF5A6A80);
        t.texte(t.coupe(nom[1].isEmpty() ? "…" : nom[1], 23, 600, 220), x + 156, y + 158, 23, 600, 0xFF1C2230);
        t.texte("La Papeterie", x + 156, y + 198, 16, 600, BLEU);
        envoie(g);
        float e = t.u / (float) minecraft.getWindow().getGuiScale();
        PersoClientApi.portrait(g, minecraft.player.getUUID(), (x + 78) * e, (y + 146) * e, 74 * e);
        g.flush();
    }

    private static final ResourceLocation APPLIS = new ResourceLocation("multimedia", "textures/gui/app_icons.png");

    private void appli(int i, float x, float y, float s) {
        t.image(APPLIS, false, x, y, s, s, (i % 6 + .01f) / 6f, (i / 6 + .01f) / 6f, (i % 6 + .99f) / 6f, (i / 6 + .99f) / 6f, BLANC);
    }

    private void appli(String nom, float x, float y, float s) {
        t.image(new ResourceLocation("multimedia", "textures/gui/app_" + nom + ".png"), false, x, y, s, s, 0, 0, 1, 1, BLANC);
    }

    private void telephone(GuiGraphics g, float u, float d) {
        fond(0xFF2A1F55, 0xFF0D1024);
        t.ombre(t.w * .12f, t.h * .2f, 700, 500, 240, 260, 0x406E8BFF);
        float w = 372, h = 760, x = t.w * .27f - w / 2, y = (t.h - h) / 2 + (1 - rebond(u, .2f, .9f)) * 900 + (float) Math.sin(u * 1.3f) * 7;
        t.ombre(x, y + 24, w, h, 58, 60, 0xC0000000);
        t.rond(x - 3, y - 3, w + 6, h + 6, 61, 0xFF8E95A3, 0xFF4A505E);
        t.rond(x, y, w, h, 58, 0xFF050608);
        float ex = x + 14, ey = y + 14, ew = w - 28, eh = h - 28;
        int page = u < 4 ? 0 : u < 6.7f ? 1 : 2;
        t.rond(ex, ey, ew, eh, 46, page == 0 ? 0xFF5B7BE8 : page == 1 ? 0xFFF4F5F8 : 0xFFE8EDE2, page == 0 ? 0xFFE58FB8 : page == 1 ? 0xFFF4F5F8 : 0xFFDDE6D6);
        t.entre(ex, ey, ew, eh);
        int encre = page == 0 ? BLANC : 0xFF1C2230;
        if (page == 0) {
            int[] a = {0, 1, 3, 4, 12, 13, 14, 19, 30, 29, 16, 17, 18, 28, 8, 32, 15, 35, 6, 5};
            for (int i = 0; i < a.length; i++) {
                float s = 66 * Math.max(0, rebond(u, .9f + i * .06f, .45f)), px = ex + 47 + i % 4 * 83.5f, py = ey + 142 + i / 4 * 98;
                if (s > 1) appli(a[i], px - s / 2, py - s / 2, s);
            }
            float n = rebond(u, 2.5f, .6f);
            if (n > 0) bulle(ex + 12, ey + 54 - (1 - n) * 130, ew - 24, 0, "Lina", "On se retrouve au ciné à 20 h ?");
        } else if (page == 1) {
            float v = u - 4;
            t.rect(ex, ey, ew, 104, 0xFFE7EAF0);
            t.centre("Lina", ex + ew / 2, ey + 78, 23, 600, encre);
            String[] m = {"On se retrouve au ciné à 20 h ?", "Oui ! Je passe te chercher.", "Tu as ton permis ?", "Depuis ce matin."};
            float my = ey + 140;
            for (int i = 0; i < m.length; i++, my += 78) {
                float a = rebond(v, .2f + i * .5f, .4f);
                if (a <= 0) break;
                float bw = t.largeur(m[i], 19, 400) + 34, bx = i % 2 == 0 ? ex + 14 : ex + ew - 14 - bw;
                t.rond(bx, my + (1 - a) * 40, bw, 50, 24, i % 2 == 0 ? 0xFFE1E4EA : 0xFF2F8CFF);
                t.texte(m[i], bx + 17, my + 25 + (1 - a) * 40, 19, 400, i % 2 == 0 ? encre : BLANC);
            }
        } else {
            float v = u - 6.7f, p = Mth.clamp(v / 2.4f, 0, 1);
            for (int i = 0; i < 6; i++) t.rect(ex + i * 78 - 20, ey, 13, eh, 0xFFFFFFFF);
            for (int i = 0; i < 9; i++) t.rect(ex, ey + 40 + i * 92, ew, 13, 0xFFFFFFFF);
            t.rond(ex + 150, ey + 330, 66, 78, 8, 0xFFB9DDA8);
            float[][] r = {{ex + 64.5f, ey + 598}, {ex + 64.5f, ey + 414.5f}, {ex + 220.5f, ey + 414.5f}, {ex + 220.5f, ey + 230.5f}, {ex + 298.5f, ey + 230.5f}};
            float reste = p * 602, bx = r[0][0], by = r[0][1];
            for (int i = 1; i < r.length && reste > 0; i++) {
                float lx = r[i][0] - r[i - 1][0], ly = r[i][1] - r[i - 1][1], l = Math.abs(lx) + Math.abs(ly), q = Math.min(1, reste / l);
                bx = r[i - 1][0] + lx * q;
                by = r[i - 1][1] + ly * q;
                t.rond(Math.min(r[i - 1][0], bx) - 7, Math.min(r[i - 1][1], by) - 7, Math.abs(bx - r[i - 1][0]) + 14, Math.abs(by - r[i - 1][1]) + 14, 7, 0xFF2F8CFF);
                reste -= l;
            }
            t.disque(r[4][0], r[4][1], 15, 0xFFE5484D);
            t.disque(r[4][0], r[4][1], 6, BLANC);
            t.ombre(bx - 14, by - 10, 28, 28, 14, 10, 0x80000000);
            t.disque(bx, by, 16, BLANC);
            t.disque(bx, by, 11, 0xFF2F8CFF);
            t.rond(ex + 14, ey + eh - 130, ew - 28, 110, 24, 0xFF12161F);
            t.texte("Cinéma", ex + 36, ey + eh - 92, 24, 600, BLANC);
            t.texte("Tourne à droite dans 80 m", ex + 36, ey + eh - 58, 17, 400, CLAIR);
        }
        t.texte("20:14", ex + 30, ey + 28, 19, 600, encre);
        t.rond(ex + ew / 2 - 54, ey + 13, 108, 31, 15.5f, 0xFF050608);
        t.sort();
    }

    private void bulle(float x, float y, float w, int icone, String qui, String quoi) {
        t.ombre(x, y + 6, w, 82, 24, 18, 0x60000000);
        t.rond(x, y, w, 82, 24, 0xF5F7F8FB);
        appli(icone, x + 14, y + 16, 50);
        t.texte(qui, x + 78, y + 28, 18, 600, 0xFF1C2230);
        t.texte(t.coupe(quoi, 16, 400, w - 92), x + 78, y + 54, 16, 400, 0xFF4A5568);
    }

    private void argent(GuiGraphics g, float u, float d) {
        fond(0xFF0F4438, 0xFF07201C);
        float cx = t.w * .7f, cy = t.h * .47f;
        t.ombre(cx - 260, cy - 200, 520, 400, 200, 240, 0x5058D8A0);
        envoie(g);
        String[] b = {"5", "10", "20", "50", "100", "200"};
        for (int i = 0; i < 14; i++) { // pluie de billets
            float v = u - .3f - i * .33f;
            if (v < 0) continue;
            float x = cx - 430 + i * 367 % 860, y = -90 + v * (210 + i * 37 % 90);
            if (y < t.h + 90) objet(g, objet("lapapeterie_economie:billet_" + b[i % 6] + "_euros"), x + (float) Math.sin(v * 2 + i) * 40, y, 92, (float) Math.sin(v * 2.4f + i) * 30);
        }
        objet(g, objet("lapapeterie_economie:borne_dab"), cx + 230, cy + 40 + (1 - rebond(u, .5f, .8f)) * 700, 400, 0);
        float a = rebond(u, 1.1f, .8f), x = cx - 400, y = cy - 120 + (1 - a) * 800 + (float) Math.sin(u * 1.5f) * 6;
        t.ombre(x, y + 16, 430, 270, 24, 36, 0xA0000000);
        t.rond(x, y, 430, 270, 24, 0xFF1D7F6A, 0xFF0C3B33);
        t.texte("CréditCraft", x + 30, y + 44, 28, 600, BLANC);
        t.rond(x + 32, y + 88, 62, 46, 8, 0xFFE6C67A, 0xFFB8903C);
        t.trait(x + 32, y + 111, 62, 0x60000000);
        t.texte("••••  ••••  ••••  4207", x + 32, y + 176, 27, 400, BLANC);
        t.texte(t.coupe(String.join(" ", nom()).trim().toUpperCase(java.util.Locale.FRENCH), 19, 600, 250), x + 32, y + 228, 19, 600, 0xFFD6F0E6);
        t.disque(x + 352, y + 222, 24, 0xB0F0B429);
        t.disque(x + 380, y + 222, 24, 0xB0E5735F);
        float p = rebond(u, 2.6f, .7f);
        if (p > 0) {
            float py = y + 310 + (1 - p) * 300;
            t.rond(x + 40, py, 350, 92, 22, 0xF2FFFFFF);
            appli(16, x + 56, py + 18, 56);
            t.texte("Virement reçu", x + 130, py + 32, 18, 400, 0xFF4A5568);
            t.texte("+ " + Math.round(k(u, 3, 1.4f) * 85) + ",00 €", x + 130, py + 62, 27, 600, 0xFF1D7F6A);
        }
    }

    private void metier(GuiGraphics g, float u, float d) {
        fond(0xFF4A2C16, 0xFF1A1009);
        t.ombre(t.w * .1f, t.h * .2f, 760, 520, 240, 260, 0x50F0A050);
        t.ombre(t.w * .05f, t.h * .88f, 460, 26, 13, 50, 0x90000000);
        envoie(g);
        float a = rebond(u, .2f, .8f);
        figurant(g, 201, false, tenue(0), t.w * .11f, t.h * .9f + (1 - Math.min(1, a)) * 500, 330, 18 + (float) Math.sin(u) * 14, 0);
        figurant(g, 202, true, tenue(1), t.w * .215f, t.h * .9f + (1 - Math.min(1, rebond(u, .4f, .8f))) * 500, 300, -14 + (float) Math.sin(u + 2) * 14, 0);
        String[][] o = {{"Électricien", "Mairie", "Raccorder les nouvelles maisons", ""}, {"Médecin", "Mairie", "Soigner et sauver des vies", "urgences"}, {"Chauffeur de taxi", "Entreprise d'un joueur", "Conduire les clients, au compteur", "taxi"}, {"Livreur", "Entreprise d'un joueur", "Déposer les colis à temps", "livraison"}};
        for (int i = 0; i < o.length; i++) {
            float b = rebond(u, .9f + i * .35f, .6f);
            if (b <= 0) break;
            float w = 470, x = t.w * .29f, y = t.h * .2f + i * 150 + (1 - b) * 260;
            t.alpha = Math.min(1, b);
            t.ombre(x, y + 8, w, 128, 20, 22, 0x80000000);
            t.rond(x, y, w, 128, 20, 0xFFFDF8F0);
            if (o[i][3].isEmpty()) appli(17, x + 20, y + 30, 68);
            else appli(o[i][3], x + 20, y + 30, 68);
            t.texte(o[i][0], x + 108, y + 34, 26, 600, 0xFF1C2230);
            t.texte(o[i][1], x + 108, y + 64, 17, 600, 0xFFC4701E);
            t.texte(t.coupe(o[i][2], 17, 400, w - 126), x + 108, y + 92, 17, 400, 0xFF5A6A80);
            t.alpha = 1;
        }
    }

    // ---- route

    private static void boite(VertexConsumer c, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, int rgb) {
        float[][][] f = {{{x0, y0, z0}, {x0, y1, z0}, {x1, y1, z0}, {x1, y0, z0}}, {{x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}}, {{x0, y0, z0}, {x0, y0, z1}, {x0, y1, z1}, {x0, y1, z0}}, {{x1, y0, z0}, {x1, y1, z0}, {x1, y1, z1}, {x1, y0, z1}}, {{x0, y1, z0}, {x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}}};
        float[] o = {.8f, .8f, .62f, .92f, 1};
        for (int i = 0; i < 5; i++) for (float[] p : f[i]) c.vertex(m, p[0], p[1], p[2]).color((int) ((rgb >> 16 & 255) * o[i]), (int) ((rgb >> 8 & 255) * o[i]), (int) ((rgb & 255) * o[i]), 255).endVertex();
    }

    private void route(GuiGraphics g, float u, float d) {
        // ciel du soir
        t.degrade(0, 0, t.w + 1, t.h * .56f, 0xFF27315E, 0xFFF0A066, 0xFFF0A066, 0xFF27315E);
        t.degrade(0, t.h * .56f, t.w + 1, t.h * .45f, 0xFFF0A066, 0xFF5A4A52, 0xFF5A4A52, 0xFFF0A066);
        t.ombre(t.w * .62f, t.h * .4f, 130, 130, 65, 170, 0xB0FFE3A8);
        t.disque(t.w * .62f + 65, t.h * .4f + 65, 62, 0xFFFFE9BE);
        envoie(g);
        float w = minecraft.getWindow().getWidth(), h = minecraft.getWindow().getHeight(), v = u * 19;
        boolean moto = u > 5.6f;
        float q = moto ? (u - 5.6f) / 4 : u / 5.6f, a = (float) Math.toRadians(moto ? Mth.lerp(q, 120, 62) : Mth.lerp(vague(q), 38, 108)), r = moto ? 4.7f : Mth.lerp(vague(q), 8.4f, 7);
        Matrix4f proj = new Matrix4f().perspective((float) Math.toRadians(38), w / h, .1f, 220);
        // la voiture reste à droite de l'image : on vise à côté
        Vector3f oeil = new Vector3f((float) Math.sin(a) * r, moto ? 1.15f : Mth.lerp(q, 1.1f, 1.9f), 1.5f + (float) Math.cos(a) * r), but = new Vector3f(0, .75f, 1.5f), cote = new Vector3f(but).sub(oeil).cross(0, 1, 0).normalize();
        but.sub(cote.mul(r * .27f));
        Vue3D.dans(0, 0, w, h, proj, new Matrix4f().lookAt(oeil, but, new Vector3f(0, 1, 0)), (pose, buf) -> {
            VertexConsumer c = buf.getBuffer(RenderType.debugQuads());
            Matrix4f m = pose.last().pose();
            boite(c, m, -140, -.4f, -150, 140, -.06f, 150, 0x4F5A3E);
            boite(c, m, -5.2f, -.3f, -150, 5.2f, 0, 150, 0x3B3D44);
            for (int s = -1; s <= 1; s += 2) {
                boite(c, m, s * 4.8f - .07f, -.2f, -150, s * 4.8f + .07f, .012f, 150, 0xE8E4D8);
                boite(c, m, s * 6.4f - 1.1f, -.2f, -150, s * 6.4f + 1.1f, .16f, 150, 0x8C8A88);
            }
            for (int i = -20; i < 20; i++) {
                float z = i * 7 - v % 7;
                boite(c, m, 2.25f, -.2f, z, 2.39f, .012f, z + 3, 0xF0ECE0);
            }
            for (int i = -14; i < 14; i++) for (int s = -1; s <= 1; s += 2) { // immeubles et réverbères qui défilent
                int n = Math.floorMod(i + (int) (v / 11), 64) * 7 + (s > 0 ? 3 : 0);
                float z = i * 11 - v % 11, x = s * (13 + n % 5), haut = 6 + n * 13 % 13;
                int mur = new int[]{0x6E5A68, 0x7C6A64, 0x5B5570, 0x84705E}[n % 4];
                boite(c, m, Math.min(x, x + s * 7), -.1f, z, Math.max(x, x + s * 7), haut, z + 8.6f, mur);
                for (float y = 1.6f; y < haut - 1; y += 1.9f) for (int f = 0; f < 4; f++) if ((n * 31 + f * 17 + (int) (y * 7)) % 3 != 0) {
                    float fx = x - s * .04f, fz = z + .9f + f * 1.95f;
                    boite(c, m, Math.min(fx, x), y, fz, Math.max(fx, x), y + 1.1f, fz + 1, 0xFFD58A);
                }
                if (i % 2 == 0) {
                    boite(c, m, s * 5.7f - .06f, 0, z, s * 5.7f + .06f, 5, z + .12f, 0x2B2D33);
                    boite(c, m, Math.min(s * 4.3f, s * 5.7f), 4.9f, z - .06f, Math.max(s * 4.3f, s * 5.7f), 5.02f, z + .18f, 0xFFF0C8);
                }
            }
            buf.endBatch();
            Lighting.setupLevel(new Matrix4f());
            pose.pushPose();
            pose.translate(0, (float) Math.sin(u * 31) * .004f, 0);
            float tour = v / .36f % Mth.TWO_PI;
            if (moto) engin(pose, buf, "vehicles/deux_roues/moto_sport", "vehicles/deux_roues/moto_sport_rouge", new String[][]{{"parts/ground/roue_moto_sport", "parts/ground/roue_moto_sport"}, {"parts/ground/roue_moto_sport_ar", "parts/ground/roue_moto_sport_ar"}}, MOTO, tour);
            else engin(pose, buf, "vehicles/voitures/clio5", "vehicles/voitures/clio5_rouge", new String[][]{{"parts/ground/roue_clio5", "parts/ground/roue_clio5"}}, CLIO, tour);
            pose.popPose();
            Lighting.setupFor3DItems();
        });
        voile(false);
        // radar, puis pompe
        float p = u < 5.6f ? rebond(u, 2.4f, .6f) * (1 - k(u, 5, .4f)) : 0;
        if (p > 0) {
            t.rond(t.w - 330, t.h * .15f - (1 - p) * 200, 270, 84, 20, 0xF012161F);
            t.texte("50", t.w - 292, t.h * .15f + 42 - (1 - p) * 200, 42, 600, BLANC);
            t.texte("km/h : bien vu !", t.w - 226, t.h * .15f + 42 - (1 - p) * 200, 18, 400, VERT);
        }
    }

    private static final float[][] CLIO = {{.9405f, .3624f, 3.0996f, 0, 0}, {-.9405f, .3624f, 3.0996f, 0, 1}, {.9405f, .3624f, 0, 0, 0}, {-.9405f, .3624f, 0, 0, 1}};
    /** x, y, z, modèle de roue, retournée. */
    private static final float[][] MOTO = {{0, .305f, 1.4f, 0, 0}, {0, .315f, 0, 1, 0}};

    private static void engin(PoseStack pose, MultiBufferSource.BufferSource buf, String corps, String image, String[][] roues, float[][] ou, float tour) {
        Engin e = Engin.charge(corps).getNow(null);
        if (e == null) return;
        for (float[] r : ou) {
            Engin q = Engin.charge(roues[(int) r[3]][0]).getNow(null);
            if (q == null) continue;
            pose.pushPose();
            pose.translate(r[0], r[1], r[2]);
            if (r[4] == 1) pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.mulPose(Axis.XP.rotation(r[4] == 1 ? -tour : tour));
            q.dessine(pose, buf, roues[(int) r[3]][1]);
            pose.popPose();
        }
        e.dessine(pose, buf, image);
    }

    // ---- maison

    private void maison(GuiGraphics g, float u, float d) {
        String[] p = {"Le dimanche, on ne bouge pas.", "Ça mijote, ça discute.", "Encore cinq minutes."};
        int i = Math.min(2, (int) (u / 3.2f));
        float q = (u - i * 3.2f) / 3.2f;
        Vector3f[][] c = {{new Vector3f(-1.6f, 1.7f, -4.6f), new Vector3f(1.2f, 1.45f, -3.2f)}, {new Vector3f(3.4f, 1.5f, -4), new Vector3f(1, 1.6f, -2.6f)}, {new Vector3f(.4f, 2.3f, -4.6f), new Vector3f(1.9f, 1.4f, -3)}};
        decor(g, Decor.de(p[i]), entre(c[i][0], c[i][1], q), new Vector3f(1.3f, 1.05f, 3), 52, vague((float) Math.sin(Math.min(1, q * 1.15f) * Math.PI) * 1.2f), null);
        if (i > 0) t.rect(0, 0, t.w + 1, t.h + 1, Toile.voile(BLANC, .8f * (1 - k(q, 0, .12f))));
        voile(true);
    }

    private void reseaux(GuiGraphics g, float u, float d) {
        int i = u < 3.6f ? 0 : 1;
        float q = (u - i * 3.6f) / 3.6f;
        decor(g, Decor.de(i == 0 ? "Le courant, sans court-circuit." : "L'eau, du robinet au bassin."), entre(new Vector3f(3.9f, 1.8f, -3.6f), new Vector3f(1.4f, 1.6f, -2.5f), q), new Vector3f(2.9f, 1, 3), 50, 0, null);
        if (i == 1) t.rect(0, 0, t.w + 1, t.h + 1, Toile.voile(BLANC, .8f * (1 - k(q, 0, .12f))));
        voile(false);
    }

    private static ItemStack[] pose(String... ids) {
        ItemStack[] l = new ItemStack[9];
        for (int i = 0; i < 9; i++) l[i] = i < ids.length && !ids[i].isEmpty() ? objet(ids[i]) : ItemStack.EMPTY;
        return l;
    }

    private void etabli(GuiGraphics g, float u, float d) {
        String f = "minecraft:iron_ingot", b = "minecraft:stick", p = "minecraft:oak_planks";
        boolean porte = u < 4.2f;
        float v = porte ? u - .9f : u - 5, q = u / d;
        // tapis de l'établi, posé en x = 1,4
        float bx = 1.4f + 23 / 16f, by = 15.79f / 16, bz = 3 + 7.6f / 16;
        decor(g, Decor.de("L'établi"), entre(new Vector3f(bx + 1.2f, 2.5f, .2f), new Vector3f(bx - .5f, 2.05f, 1.35f), q), new Vector3f(bx - .62f, 1.02f, bz), 46, 0, (pose, buf) -> {
            if (v <= 0) return;
            pose.pushPose();
            pose.translate(bx, by, bz);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            if (porte) AtelierVue.demonstration(pose, buf, dt, pose(p, p, "", p, p, "", p, p), objet("minecraft:oak_door"), v);
            else AtelierVue.demonstration(pose, buf, dt, pose(f, f, f, "", b, "", "", b), objet("minecraft:iron_pickaxe"), v);
            pose.popPose();
        });
        voile(true);
        // liste de courses
        float a = rebond(u, 4.4f, .7f);
        if (a <= 0) return;
        float x = 70 - (1 - a) * 420, y = t.h * .16f;
        t.rond(x, y, 330, 172, 18, 0xE012161F);
        t.texte("À fabriquer", x + 20, y + 28, 20, 600, SOLEIL);
        t.texte("Porte en chêne", x + 72, y + 68, 19, 600, BLANC);
        t.droite("0 / 30", x + 310, y + 68, 18, 600, SOLEIL);
        int n = Math.round(60 * k(u, 5.2f, 3));
        t.texte("Planches de chêne", x + 72, y + 116, 17, 400, CLAIR);
        t.droite(n + " / 60", x + 310, y + 116, 17, 600, n == 60 ? VERT : BLANC);
        t.rond(x + 72, y + 138, 238, 7, 3.5f, 0x30FFFFFF);
        t.rond(x + 72, y + 138, Math.max(7, 238 * n / 60f), 7, 3.5f, n == 60 ? VERT : SOLEIL);
        envoie(g);
        objet(g, objet("minecraft:oak_door"), x + 40, y + 68, 38, 0);
        objet(g, objet("minecraft:oak_planks"), x + 40, y + 122, 32, 0);
    }

    private void saisons(GuiGraphics g, float u, float d) {
        int i = Math.min(3, (int) (u / 1.8f));
        float q = u / d;
        decor(g, Decor.de("Le potager et la sieste."), entre(new Vector3f(4.4f, 2.4f, -4.4f), new Vector3f(1, 1.7f, -2.8f), q), new Vector3f(3.2f, .8f, 3.4f), 50, 0, null);
        String[] noms = {"Printemps", "Été", "Automne", "Hiver"};
        int[] teinte = {0x2090E0A0, 0x30FFD070, 0x50D07028, 0x60A8C8F0};
        t.rect(0, 0, t.w + 1, t.h + 1, teinte[i]);
        if (i != 1) for (int n = 0; n < 130; n++) { // pétales, feuilles ou neige
            float s = 60 + n * 37 % 80, x = (n * 173.7f + (float) Math.sin(u * 1.4f + n) * 34 + u * 26) % (t.w + 60) - 30, y = (n * 91.3f + u * s * (i == 3 ? 1.6f : 1.2f)) % (t.h + 40) - 20;
            t.disque(x, y, 3 + n % 4, new int[]{0xD0F7B6CE, 0, 0xE0D9722A, 0xE6FFFFFF}[i] - (n % 3) * 0x060606);
        }
        voile(false);
        float w = 760, x = t.w - w - 90, y = t.h - 220; // au-dessus des sous-titres
        for (int s = 0; s < 4; s++) {
            boolean ici = s == i;
            t.rond(x + s * w / 4, y, w / 4 - 12, 50, 25, ici ? SOLEIL : 0xA012161F);
            t.centre(noms[s], x + s * w / 4 + w / 8 - 6, y + 25, 20, 600, ici ? 0xFF1C2230 : CLAIR);
        }
    }

    // ---- sorties

    private void sorties(GuiGraphics g, float u, float d) {
        fond(0xFF1A0B33, 0xFF05030C);
        envoie(g);
        float w = minecraft.getWindow().getWidth(), h = minecraft.getWindow().getHeight(), battement = 1 - u / .6f % 1;
        Vue3D.dans(0, 0, w, h, new Matrix4f().perspective((float) Math.toRadians(50), w / h, .1f, 60), new Matrix4f().lookAt(0, 0, -6, 0, 0, 0, 0, 1, 0), (pose, buf) -> {
            VertexConsumer c = buf.getBuffer(RenderType.lightning()); // lumière ajoutée : les faisceaux se mélangent
            Matrix4f m = pose.last().pose();
            int[] col = {0xFF3D8B, 0x3DA0FF, 0x7CFF6B, 0xFFC23D, 0xB45CFF, 0x3DFFE0};
            for (int i = 0; i < 12; i++) {
                float x = -6 + i * 1.1f, a = (float) Math.sin(u * (1.1f + i % 3 * .25f) + i * 1.7f) * .8f, l = 9, e = .5f;
                int rgb = col[(i + (int) (u / 2.4f)) % 6], v = (int) (70 + 60 * battement);
                float bx = x + (float) Math.sin(a) * l, by = 3.6f - (float) Math.cos(a) * l;
                c.vertex(m, x - .03f, 3.6f, i * .1f).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, v).endVertex();
                c.vertex(m, bx - e, by, i * .1f).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 0).endVertex();
                c.vertex(m, bx + e, by, i * .1f).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 0).endVertex();
                c.vertex(m, x + .03f, 3.6f, i * .1f).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, v).endVertex();
            }
        });
        String[][] o = {{"multimedia:disco_ball", "Boîte de nuit"}, {"multimedia:popcorn_large", "Cinéma"}, {"roulettecasino:roulette_table", "Casino"}, {"multimedia:halteres", "Salle de sport"}, {"lapapeterie_parc:wagon_tete", "Parc d'attractions"}, {"create:track", "Trains"}};
        float cx = t.w * .29f, cy = t.h * .47f, pas = 1.6f;
        int i = Math.min(o.length - 1, (int) (u / pas));
        float v = u - i * pas, a = rebond(v, 0, .5f), s = i < o.length - 1 ? k(v, pas - .25f, .25f) : 0;
        t.ombre(cx - 200, cy - 200, 400, 400, 200, 200, Toile.voile(0xFF9A5CFF, .22f + .16f * battement));
        envoie(g);
        objet(g, objet(o[i][0]), cx - s * 700, cy, 430 * a * (1 + .035f * battement), (1 - Math.min(1, a)) * 60);
        t.alpha = Math.min(1, Math.max(0, a)) * (1 - s);
        t.centre(o[i][1], cx - s * 300, cy + 300, 46, 600, BLANC);
        t.alpha = 1;
        voile(true);
    }

    private void sante(GuiGraphics g, float u, float d) {
        fond(0xFF14414E, 0xFF081A22);
        float cx = t.w * .63f, sol = t.h * .86f;
        t.ombre(cx - 220, t.h * .2f, 440, t.h * .55f, 200, 220, 0x5070E0E8);
        t.ombre(cx - 160, sol - 12, 320, 24, 12, 44, 0x90000000);
        envoie(g);
        float e = t.u / (float) minecraft.getWindow().getGuiScale();
        var j = minecraft.player;
        float corps = j.yBodyRot, corpsO = j.yBodyRotO, y = j.getYRot(), x = j.getXRot(), xo = j.xRotO, to = j.yHeadRotO, tete = j.yHeadRot;
        j.yBodyRot = j.yBodyRotO = j.yHeadRot = j.yHeadRotO = 180 + (float) Math.sin(u * .8f) * 28;
        j.setYRot(j.yBodyRot);
        j.setXRot(0);
        j.xRotO = 0;
        InventoryScreen.renderEntityInInventory(g, Math.round(cx * e), Math.round(sol * e), Math.round(330 * e), new Quaternionf().rotateZ((float) Math.PI), null, j);
        j.yBodyRot = corps;
        j.yBodyRotO = corpsO;
        j.setYRot(y);
        j.setXRot(x);
        j.xRotO = xo;
        j.yHeadRotO = to;
        j.yHeadRot = tete;
        g.flush();
        Object[][] b = {{"Faim", 0xFFEFA04B, .9f}, {"Soif", 0xFF62B4F0, .75f}, {"Moral", 0xFFF2D15C, .95f}, {"Force", 0xFFE5735F, .55f}, {"Endurance", 0xFF5FD08A, .65f}, {"Intelligence", 0xFFB48CF2, .8f}};
        for (int i = 0; i < b.length; i++) {
            float a = rebond(u, .7f + i * .22f, .55f);
            if (a <= 0) break;
            float w = 300, px = t.w - w - 90 + (1 - a) * 380, py = t.h * .24f + i * 92, v = (float) b[i][2] * k(u, 1.1f + i * .22f, 1.6f);
            t.rond(px, py, w, 74, 18, 0xC812161F);
            t.texte((String) b[i][0], px + 22, py + 26, 20, 600, BLANC);
            t.droite(Math.round(v * 100) + " %", px + w - 22, py + 26, 18, 600, (int) b[i][1]);
            t.rond(px + 22, py + 48, w - 44, 9, 4.5f, 0x30FFFFFF);
            t.rond(px + 22, py + 48, Math.max(9, (w - 44) * v), 9, 4.5f, (int) b[i][1]);
        }
    }

    // ---- logement, secours, police

    /** Fiche blanche qui monte ; rend faux tant qu'elle n'est pas arrivée. */
    private boolean fiche(String icone, String titre, String texte, float x, float y, float w, float a) {
        if (a <= .01f) return false;
        y += (1 - a) * 260;
        t.alpha = Math.min(1, a);
        t.ombre(x, y + 8, w, 112, 22, 24, 0x80000000);
        t.rond(x, y, w, 112, 22, 0xFFFDF8F0);
        appli(icone, x + 20, y + 22, 68);
        t.texte(titre, x + 108, y + 38, 25, 600, 0xFF1C2230);
        t.texte(texte, x + 108, y + 74, 19, 400, 0xFF5A6A80);
        t.alpha = 1;
        return true;
    }

    private void logement(GuiGraphics g, float u, float d) {
        t.degrade(0, 0, t.w + 1, t.h + 1, 0xFF6FA8D6, 0xFFFFDDB0, 0xFFFFDDB0, 0xFF6FA8D6);
        colline(t.w * .75f, t.h * .5f, 1100, 0xFF8DB87C);
        t.degrade(0, t.h * .74f, t.w + 1, t.h * .27f, 0xFF6FA25D, 0xFF477A40, 0xFF477A40, 0xFF6FA25D);
        // la maison : toit, façade, porte, fenêtres qui s'allument une fois les clés reçues
        float a = rebond(u, .2f, .9f), x = t.w * .62f, sol = t.h * .8f, haut = 330 * a;
        for (int i = 0; i < 170; i++) t.rect(x + 280 - 2 * (i + 1), sol - haut - (170 - i) * a, 4 * (i + 1), 1.6f * a, i % 17 < 14 ? 0xFFA6523C : 0xFF8C402A);
        t.rect(x, sol - haut, 560, haut, 0xFFF3E6D0);
        t.rect(x, sol - 26 * a, 560, 26 * a, 0xFFB9A68C);
        boolean cle = u > 5.4f;
        for (int i = 0; i < 2; i++) {
            float fx = x + 50 + i * 330;
            t.rect(fx, sol - 262 * a, 130, 130 * a, 0xFF7A5237);
            t.rect(fx + 9, sol - 253 * a, 112, 112 * a, cle ? 0xFFFFD98A : 0xFF5C7C94);
            t.rect(fx + 61, sol - 253 * a, 8, 112 * a, 0xFF7A5237);
        }
        t.rect(x + 222, sol - 214 * a, 116, 214 * a, 0xFF5E3D28);
        t.rect(x + 231, sol - 205 * a, 98, 205 * a, 0xFF2F6B5B);
        t.disque(x + 312, sol - 96 * a, 7, SOLEIL);
        envoie(g);
        objet(g, objet("lapapeterie_mobilier:boite_lettres"), x + 640, sol - 60, 190 * Math.max(0, rebond(u, 6.2f, .6f)), 0);
        objet(g, objet("multimedia:panneau_immobilier"), x - 90, sol - 90, 290 * Math.max(0, rebond(u, .9f, .7f)) * (1 - k(u, 5.2f, .4f)), (float) Math.sin(u * 1.4f) * 2);
        g.pose().pushPose();
        g.pose().translate(0, 0, 300); // devant la maison
        fiche("immobilier", "Maison, 3 pièces", cle ? "Vendue : bienvenue chez toi" : "À vendre : 85 000 €", x - 60, t.h * .13f, 500, rebond(u, 1.8f, .6f));
        envoie(g);
        float c = rebond(u, 4.4f, .7f);
        if (c > 0) objet(g, objet("malisisdoors:door_key"), x + 280, sol - 130 - (1 - c) * 600, 260 * (1 - .55f * k(u, 5.6f, .8f)), (float) Math.sin(u * 3) * 14);
        g.pose().popPose();
        voile(false);
    }

    /** Personnage couché, la tête vers la gauche. */
    private void couche(GuiGraphics g, long numero, boolean femme, String[] tenue, float x, float y, float taille) {
        float e = t.u / (float) minecraft.getWindow().getGuiScale();
        g.pose().pushPose();
        g.pose().translate(x * e, y * e, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(-90));
        figurant(g, numero, femme, tenue, 0, 0, taille, 0, 0);
        g.pose().popPose();
    }

    private static float pic(float p, float ou, float large) {
        return Math.max(0, 1 - Math.abs(p - ou) / large);
    }

    private void secours(GuiGraphics g, float u, float d) {
        fond(0xFF4A1620, 0xFF14090E);
        float feu = (float) Math.sin(u * 7);
        t.ombre(t.w * .02f, t.h * .1f, 420, 420, 200, 260, Toile.voile(0xFF3D7BFF, .3f * Math.max(0, feu)));
        t.ombre(t.w * .36f, t.h * .1f, 420, 420, 200, 260, Toile.voile(0xFFFF4D4D, .3f * Math.max(0, -feu)));
        float sol = t.h * .84f;
        t.ombre(t.w * .06f, sol - 10, 900, 30, 15, 50, 0x90000000);
        // battements : plats, puis réguliers après le défibrillateur
        float lx = t.w * .19f, ly = t.h * .3f, reprise = 5.2f, avant = 0;
        t.rond(lx, ly - 90, 540, 180, 24, 0xB0081418);
        for (int i = 0; i < 250; i++) {
            float q = u - (250 - i) * .012f, h = 0;
            if (q > reprise) {
                float p = (q - reprise) % 1;
                h = p < .3f ? -58 * pic(p, .1f, .035f) + 30 * pic(p, .15f, .03f) - 14 * pic(p, .24f, .05f) : 0;
            } else if (q > reprise - .25f) h = -66 * (float) Math.sin((q - reprise + .25f) * 38);
            if (q > .3f) t.rond(lx + 20 + i * 2, ly + Math.min(avant, h) - 2.5f, 5, Math.abs(h - avant) + 5, 2.5f, u > reprise ? VERT : 0xFFFF6B6B);
            avant = h;
        }
        envoie(g);
        boolean lit = u > 6.9f;
        if (!lit) {
            couche(g, 204, false, tenue(3), t.w * .4f, sol - 40, 250);
            float a = Math.min(1, rebond(u, 1.5f, .7f));
            figurant(g, 203, true, tenue(2), t.w * .1f - (1 - a) * 500, sol + 20, 270, 48, a < 1 ? 1 : 0);
            String[] o = {"bandage", "attelle", "pommade", "defibrillateur"};
            for (int i = 0; i < 4; i++) {
                float b = Math.max(0, rebond(u, 2.4f + i * .5f, .5f)), v = i == 3 ? k(u, 4.5f, .4f) : 0;
                objet(g, objet("multimedia:" + o[i]), Mth.lerp(v, t.w * (.2f + i * .065f), t.w * .28f), Mth.lerp(v, t.h * .52f, t.h * .68f) + (float) Math.sin(u * 2 + i) * 7, (110 + 50 * v) * b, 0);
            }
        } else {
            float a = Math.max(0, rebond(u, 6.9f, .6f));
            objet(g, objet("lapapeterie_mobilier:lit_hopital"), t.w * .33f, sol - 190, 680 * a, 0);
            figurant(g, 203, true, tenue(2), t.w * .1f, sol + 20, 270, 30, 0);
        }
        fiche("urgences", u < 2 ? "15 : appel en cours…" : lit ? "Hors de danger" : "Secours en route", lit ? "Repos à l'hôpital" : "Position envoyée", t.w * .19f, t.h * .07f + 20, 460, lit ? 1 : rebond(u, .5f, .5f));
        if (u > reprise - .25f && u < reprise + .15f) t.rect(0, 0, t.w + 1, t.h + 1, Toile.voile(BLANC, .5f * (1 - Math.abs(u - reprise + .05f) / .2f)));
    }

    private void police(GuiGraphics g, float u, float d) {
        fond(0xFF15234A, 0xFF070B18);
        float feu = (float) Math.sin(u * 8), sol = t.h * .88f, cx = t.w * .74f;
        t.ombre(cx - 480, t.h * .08f, 420, 420, 200, 280, Toile.voile(0xFF3D7BFF, .45f * Math.max(0, feu)));
        t.ombre(cx + 60, t.h * .08f, 420, 420, 200, 280, Toile.voile(0xFF3D7BFF, .45f * Math.max(0, -feu)));
        t.ombre(cx - 380, sol - 12, 760, 30, 15, 50, 0x90000000);
        envoie(g);
        boolean pris = u > 2.6f;
        float cellule = k(u, 5.6f, .7f), fuite = pris ? 0 : (1 - vague(u / 2.6f)) * 700;
        figurant(g, 206, false, tenue(5), cx - 150 + fuite, sol, 290, pris ? 18 : -70, pris ? -1 : 1);
        figurant(g, 205, false, tenue(4), cx + 160 + fuite * 1.25f + cellule * 90, sol, 305, pris ? -24 : -70, pris ? 0 : 1); // il arrive par la droite, loin du texte
        float m = Math.max(0, rebond(u, 2.5f, .5f)) * (1 - k(u, 4.6f, .4f));
        g.pose().pushPose();
        g.pose().translate(0, 0, 400); // devant les personnages
        objet(g, objet("multimedia:menottes"), cx, t.h * .4f, 260 * m, (float) Math.sin(u * 5) * 12);
        if (cellule > 0) { // la grille descend
            float h = sol + 20 - t.h * .2f, y = t.h * .2f - (1 - cellule) * (h + t.h * .2f);
            for (int i = 0; i < 8; i++) t.degrade(cx - 350 + i * 54, y, 16, h, 0xFF8792A3, 0xFF8792A3, 0xFF4A5362, 0xFF4A5362);
            for (int i = 0; i < 3; i++) t.rond(cx - 364, y + i * (h - 20) / 2, 420, 20, 6, 0xFF6C7788);
        }
        fiche("police", cellule > 0 ? "Garde à vue" : pris ? "Interpellé" : "Plainte enregistrée", cellule > 0 ? "Fin dans " + Math.max(0, 5 - (int) ((u - 5.6f) * 1.3f)) + " min" : pris ? "Fouille en cours" : "Une patrouille arrive", cx - 260, t.h * .07f + 20, 460, rebond(u, .4f, .5f));
        envoie(g);
        g.pose().popPose();
    }

    // ---- rester ou partir

    private void colline(float x, float y, float r, int couleur) {
        t.disque(x, y + r, r, couleur);
    }

    private void choix(GuiGraphics g, float u, float d) {
        // la moitié dont on parle s'élargit
        float part = Mth.lerp(vague((u - 1.2f) / .9f), .5f, .64f) - .28f * vague((u - 4.6f) / .9f) + .14f * vague((u - 8.1f) / .7f), m = t.w * part;
        // Los Peritos, la nuit
        t.entre(0, 0, m, t.h + 1);
        t.degrade(0, 0, t.w * .66f, t.h + 1, 0xFF0E1838, 0xFF5B3B66, 0xFF5B3B66, 0xFF0E1838);
        for (int i = 0; i < 11; i++) {
            float w = 104 + i * 47 % 60, h = 150 + i * 137 % 270, x = i * 122 - 30, y = t.h * .88f - h * k(u, .2f + i * .05f, .8f);
            t.rect(x, y, w, t.h, i % 2 == 0 ? 0xFF1B2447 : 0xFF232C54);
            for (int a = 0; a < (int) (w / 32); a++) for (int b = 0; b < (int) (h / 46); b++) if ((i * 7 + a * 5 + b * 11) % 4 != 0 && u > .8f + (i * 13 + a * 7 + b * 3) % 17 * .07f) t.rect(x + 14 + a * 32, y + 18 + b * 46, 15, 22, 0xFFFFD58A);
        }
        t.rect(0, t.h * .88f, t.w, t.h, 0xFF14182C);
        for (int i = 0; i < 6; i++) { // phares
            float x = (u * (190 + i * 31) + i * 260) % (t.w * .7f);
            t.ombre(x, t.h * .905f + i % 2 * 22, 60, 6, 3, 18, 0xC0FFE9BE);
        }
        t.rect(0, 0, t.w, t.h, 0x500B1220);
        t.sort();
        // les terres, à l'aube
        t.entre(m, 0, t.w - m + 1, t.h + 1);
        t.degrade(0, 0, t.w + 1, t.h + 1, 0xFF6FB3DE, 0xFFFFE0A8, 0xFFFFE0A8, 0xFF6FB3DE);
        t.ombre(t.w * .94f - 70, t.h * .22f - 70, 140, 140, 70, 150, 0xC0FFF2C4);
        t.disque(t.w * .94f, t.h * .22f, 58, 0xFFFFF6D6);
        colline(t.w * .5f, t.h * .56f, 900, 0xFF7FAE6E);
        colline(t.w * .95f, t.h * .52f, 1000, 0xFF6B9E5C);
        colline(t.w * .7f, t.h * .7f, 1300, 0xFF4F8447);
        t.rect(0, 0, t.w, t.h, 0x300B1220);
        t.sort();
        t.degrade(0, 0, t.w + 1, 250, 0xC00B1220, 0x000B1220, 0x000B1220, 0xC00B1220);
        t.rect(m - 3, 190, 6, t.h - 189, SOLEIL);
        envoie(g);
        float gx = m / 2, dx = (m + t.w) / 2, a = rebond(u, 4.9f, .7f);
        objet(g, objet("minecolonies:blockhuttownhall"), dx, t.h * .7f + (1 - Math.min(1, a)) * 60, 210 * Math.max(0, a), 0);
        objet(g, objet("minecolonies:blockhutcitizen"), dx + 200, t.h * .73f, 140 * Math.max(0, rebond(u, 5.4f, .6f)), 0);
        t.alpha = k(u, .4f, .6f);
        t.centre("À toi de choisir", t.w / 2, 130, 58, 600, BLANC);
        cote(gx, "Rester à Los Peritos", new String[]{"Un métier, un logement, des voisins", "Magasins, sorties, transports", "Et ton entreprise, si tu veux"}, u - 1.3f);
        cote(dx, "Partir à la conquête", new String[]{"Trouve une terre et fais-la tienne", "Fonde ta propre ville", "Avec tes habitants et tes amis"}, u - 4.8f);
        float o = rebond(u, .7f, .6f);
        if (o > 0) {
            t.disque(m, t.h * .5f, 54 * o, SOLEIL);
            t.alpha = Math.min(1, o);
            t.centre("OU", m, t.h * .5f, 38, 600, 0xFF1C2230);
        }
        t.alpha = 1;
    }

    private void cote(float cx, String titre, String[] lignes, float u) {
        t.alpha = .45f + .55f * k(u, 0, .6f);
        t.centre(titre, cx, t.h * .29f, 46, 600, BLANC);
        for (int i = 0; i < lignes.length; i++) {
            t.alpha = k(u, .4f + i * .35f, .5f);
            t.centre(lignes[i], cx, t.h * .29f + 62 + i * 44 + (1 - t.alpha) * 20, 27, 400, BLANC);
        }
        t.alpha = 1;
    }

    /** La colonie se bâtit sous les yeux : un bâtiment après l'autre, puis les habitants. */
    private void colonie(GuiGraphics g, float u, float d) {
        t.degrade(0, 0, t.w + 1, t.h + 1, 0xFF7FBBE2, 0xFFFFE6BC, 0xFFFFE6BC, 0xFF7FBBE2);
        colline(t.w * .12f, t.h * .44f, 900, 0xFF8DB87C);
        colline(t.w * .55f, t.h * .47f, 1100, 0xFF7BAA6A);
        t.degrade(0, t.h * .62f, t.w + 1, t.h * .4f, 0xFF5E944F, 0xFF3F7039, 0xFF3F7039, 0xFF5E944F);
        // le terrain de la colonie, qui grandit
        float z = 170 + 330 * k(u, 2.2f, 2) + 40 * k(u, 9.4f, 1.5f), sx = t.w * .29f, sy = t.h * .69f;
        t.rond(sx - z, sy - z * .3f, z * 2, z * .6f, z * .3f, 0x60F0B429);
        t.rond(sx - z + 6, sy - z * .3f + 6, z * 2 - 12, z * .6f - 12, z * .3f - 6, 0xFF6BA15A);
        envoie(g);
        // instant, décalage, taille : du fond vers l'avant
        Object[][] b = {{"blockhutguardtower", 9.6f, -330f, -110f, 150f}, {"blockhutuniversity", 8.6f, -20f, -140f, 150f}, {"blockhutguardtower", 10f, 330f, -100f, 150f}, {"blockhutcitizen", 4.4f, -190f, -50f, 170f}, {"blockhuttownhall", 2f, 20f, -20f, 230f}, {"blockhutcitizen", 4.8f, 220f, -40f, 170f},
                {"blockhutbuilder", 5.6f, -330f, 40f, 180f}, {"blockhutfarmer", 6.2f, -130f, 85f, 180f}, {"blockhutbaker", 6.8f, 130f, 90f, 180f}, {"blockhutbarracks", 10.4f, 330f, 55f, 180f}};
        if (u < 2.4f) objet(g, objet("minecolonies:supplycampdeployer"), sx, sy - 20, 210 * Math.max(0, rebond(u, .4f, .6f)) * (1 - k(u, 1.9f, .4f)), 0);
        for (Object[] o : b) {
            float a = rebond(u, (float) o[1], .55f);
            if (a > 0) objet(g, objet("minecolonies:" + o[0]), sx + (float) o[2], sy + (float) o[3] - (1 - Math.min(1, a)) * 200, (float) o[4] * a, 0);
        }
        int[] n = {102, 103, 105};
        g.pose().pushPose();
        g.pose().translate(0, 0, 400); // devant les bâtiments
        for (int i = 0; i < 3; i++) { // les colons vont et viennent
            float a = k(u, 4.2f + i * .5f, .8f), p = u * (.33f + i * .05f) + i * 2, x = (float) Math.sin(p), sens = (float) Math.cos(p);
            if (a > 0) figurant(g, n[i], n[i] % 2 == 1, null, sx + x * 330 - (1 - a) * 900, t.h * (.86f + i * .025f), 120, sens > 0 ? 62 : -62, 1);
        }
        g.pose().popPose();
        // demande du bâtisseur
        float q = rebond(u, 7.2f, .5f) * (1 - k(u, 11, .4f));
        if (q > .02f) {
            float x = sx - 480, y = t.h * .2f - (1 - Math.min(1, q)) * 260;
            t.ombre(x, y + 8, 470, 112, 22, 24, 0x80000000);
            t.rond(x, y, 470, 112, 22, 0xFFFDF8F0);
            t.texte("Le bâtisseur demande", x + 112, y + 38, 19, 600, 0xFFC4701E);
            t.texte("64 planches, 12 vitres", x + 112, y + 72, 25, 600, 0xFF1C2230);
            envoie(g);
            objet(g, objet("minecolonies:clipboard"), x + 58, y + 56, 70, 0);
        }
        float r = k(u, 11.2f, .5f) * (1 - k(u, d - .9f, .5f));
        if (r > 0) {
            int c = Toile.voile(0xFFB3261E, r * (.3f + .12f * (float) Math.sin(u * 7)));
            t.degrade(0, 0, t.w + 1, t.h * .5f, c, 0, 0, c);
        }
        voile(true);
    }

    private void debut(GuiGraphics g, float u, float d) {
        fond(0xFF16334F, 0xFF0B1220);
        decor(g, Decor.de("Bienvenue chez toi."), entre(new Vector3f(-1.4f, 1.7f, -4.8f), new Vector3f(.6f, 1.6f, -3.6f), u / d), new Vector3f(2.2f, 1.1f, 3), 48, 0, null);
        t.rect(0, 0, t.w + 1, t.h + 1, 0xC80B1220);
        String[][] e = {{"1", "Va à la banque", "Choisis ton code secret et commande ta carte bancaire"}, {"2", "Va à la mairie", "Pour faire tes papiers"}, {"3", "Explore le monde", "La ville d'abord, puis les terres autour"}, {"4", "Fais ton choix", "Rester à Los Peritos, ou fonder ta propre ville"}};
        for (int i = 0; i < 4; i++) {
            float a = rebond(u, .8f + i * 1.1f, .7f);
            if (a <= 0) break;
            float x = 110 - (1 - a) * 500, y = t.h * .19f + i * 162, w = t.w * .46f;
            t.alpha = Math.min(1, a);
            t.rond(x, y, w, 138, 24, 0xE61B2940);
            t.disque(x + 72, y + 69, 40, SOLEIL);
            t.centre(e[i][0], x + 72, y + 69, 42, 600, 0xFF1C2230);
            t.texte(e[i][1], x + 140, y + 48, 32, 600, BLANC);
            t.texte(t.coupe(e[i][2], 22, 400, w - 170), x + 140, y + 94, 22, 400, CLAIR);
            t.alpha = 1;
        }
    }
}

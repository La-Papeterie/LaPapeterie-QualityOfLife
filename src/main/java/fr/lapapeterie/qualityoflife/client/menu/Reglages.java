package fr.lapapeterie.qualityoflife.client.menu;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import fr.lapapeterie.qualityoflife.client.menu.ui.Ligne;
import fr.lapapeterie.qualityoflife.client.menu.ui.PageOptions;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.VideoSettingsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.PlayerModelPart;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Contenu de l'écran des options. Chaque ligne pilote le vrai réglage de Minecraft : rien n'est recalculé ici. */
final class Reglages extends PageOptions {
    private final Screen ecran;
    private KeyMapping ecoute;
    private PackSelectionModel packs;
    private boolean packsChanges;

    Reglages(Screen ecran) { this(ecran, new ArrayList<>()); }

    private Reglages(Screen ecran, List<Categorie> c) {
        super(remplis(c), EcranOptions.derniere, ecran::onClose);
        this.ecran = ecran;
        // les catégories ont besoin de « this » : la liste est remplie juste après
        c.clear();
        c.add(new Categorie("general", "Général", false, this::general));
        c.add(new Categorie("graphismes", "Graphismes", false, this::graphismes));
        c.add(new Categorie("son", "Son", false, this::son));
        c.add(new Categorie("commandes", "Commandes", true, this::commandes));
        c.add(new Categorie("discussion", "Discussion", false, this::discussion));
        c.add(new Categorie("apparence", "Apparence", false, this::apparence));
        c.add(new Categorie("langue", "Langue", true, this::langue));
        c.add(new Categorie("packs", "Packs de ressources", false, this::packs));
        c.add(new Categorie("accessibilite", "Accessibilité", false, this::accessibilite));
        if (FabricLoader.getInstance().isModLoaded("modmenu")) c.add(new Categorie("mods", "Réglages des mods", true, this::mods));
    }

    /** Autant de places que de catégories, pour que la catégorie rouverte soit acceptée. */
    private static List<Categorie> remplis(List<Categorie> c) {
        for (int i = 0; i < 10; i++) c.add(null);
        return c;
    }

    private static Minecraft mc() { return Minecraft.getInstance(); }

    // ---------- Réglages de Minecraft ----------
    /** « Musique : 35 % » : ne garde que « 35 % ». */
    private static String valeur(Component m, String nom) {
        if (m.getContents() instanceof TranslatableContents t && t.getArgs().length == 2) {
            Object v = t.getArgs()[1];
            String s = v instanceof Component c ? c.getString() : String.valueOf(v);
            return switch (t.getKey()) {
                case "options.percent_value" -> s + " %";
                case "options.percent_add_value" -> "+" + s + " %";
                case "options.pixel_value" -> s + " px";
                default -> s;
            };
        }
        String s = m.getString();
        if (s.startsWith(nom)) s = s.substring(nom.length());
        return s.replaceFirst("^[\\s\\u00A0\\u202F]*:[\\s\\u00A0\\u202F]*", "").strip();
    }

    private static String aide(AbstractWidget w) {
        if (w.getTooltip() == null) return null;
        StringBuilder b = new StringBuilder();
        for (FormattedCharSequence s : w.getTooltip().toCharSequence(mc())) {
            if (!b.isEmpty()) b.append(' ');
            s.accept((i, style, c) -> { b.appendCodePoint(c); return true; });
        }
        return b.toString();
    }

    private static Ligne ligne(String nom, AbstractWidget w, Runnable apres) {
        Ligne l;
        if (w instanceof AbstractSliderButton s) l = new Ligne.Curseur(nom, () -> s.value, () -> valeur(s.getMessage(), nom), s::setValue, apres, false);
        else if (w instanceof CycleButton<?> c && c.getValue() instanceof Boolean) l = new Ligne.Bascule(nom, () -> Boolean.TRUE.equals(c.getValue()), () -> { c.onPress(); apres.run(); });
        else if (w instanceof CycleButton<?> c) l = new Ligne.Choix(nom, () -> valeur(c.getMessage(), nom), d -> { c.mouseScrolled(0, 0, -d); apres.run(); });
        else l = new Ligne.Action(nom, "Changer", () -> { if (w instanceof AbstractButton b) b.onPress(); apres.run(); });
        l.aide = () -> aide(w);
        return l;
    }

    /** Curseur lourd (distances) : le nombre suit la souris, le jeu ne recharge qu'en lâchant. */
    private static Ligne auLacher(OptionInstance<?> o) {
        if (!(o.createButton(mc().options, 0, 0, 200) instanceof AbstractSliderButton s)) return ligne(o);
        String nom = o.toString();
        Ligne l = new Ligne.Curseur(nom, () -> s.value, () -> valeur(s.getMessage(), nom), v -> { s.value = v; s.setValue(v); }, () -> { // même valeur : seul le texte change
            double v = s.value;
            s.value = -1; // setValue n'applique que ce qui change
            s.setValue(v);
        }, false);
        l.aide = () -> aide(s);
        return l;
    }

    private static Ligne ligne(OptionInstance<?> o) { return ligne(o.toString(), o.createButton(mc().options, 0, 0, 200), () -> {}); }

    private static List<Ligne> lignes(OptionInstance<?>... o) {
        List<Ligne> l = new ArrayList<>();
        for (OptionInstance<?> i : o) l.add(ligne(i));
        return l;
    }

    private List<Ligne> general() {
        Options o = mc().options;
        List<Ligne> l = lignes(o.fov());
        l.add(ligne(o.guiScale().toString(), o.guiScale().createButton(o, 0, 0, 200), () -> mc().execute(mc()::resizeDisplay)));
        l.addAll(lignes(o.bobView(), o.autoJump(), o.toggleCrouch(), o.toggleSprint(), o.attackIndicator(), o.allowServerListing()));
        if (mc().level != null && mc().hasSingleplayerServer())
            l.add(ligne("Difficulté", OptionsScreen.createDifficultyButton(0, 0, "options.difficulty", mc()), () -> {}));
        return l;
    }

    private List<Ligne> graphismes() {
        Options o = mc().options;
        List<Ligne> l = lignes(o.fullscreen());
        l.add(auLacher(o.renderDistance()));
        l.add(auLacher(o.simulationDistance()));
        l.addAll(lignes(o.framerateLimit(), o.enableVsync(), o.gamma(), o.particles(), o.entityShadows(), o.entityDistanceScaling()));
        if (FabricLoader.getInstance().isModLoaded("iris")) l.add(new Ligne.Action("Shaders (lumières et ombres)", "Choisir", () -> ouvre(() -> {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            return (Screen) api.getMethod("openMainIrisScreenObj", Object.class).invoke(api.getMethod("getInstance").invoke(null), ecran);
        })));
        l.add(new Ligne.Action("Tous les réglages graphiques", "Ouvrir", () -> ouvre(() -> {
            if (FabricLoader.getInstance().isModLoaded("sodium"))
                for (Method m : Class.forName("me.jellysquid.mods.sodium.client.gui.SodiumOptionsGUI").getMethods())
                    if (m.getName().equals("createScreen")) return (Screen) m.invoke(null, ecran);
            return new VideoSettingsScreen(ecran, mc().options);
        })));
        return l;
    }

    private interface Ouverture { Screen cree() throws Exception; }

    /** Écran d'un autre mod : s'il ne s'ouvre pas, on reste où on est. */
    private static void ouvre(Ouverture o) {
        try {
            Screen s = o.cree();
            if (s != null) mc().setScreen(s);
        } catch (Exception | LinkageError e) {
            LogUtils.getLogger().warn("Écran de réglages indisponible", e);
        }
    }

    private List<Ligne> son() {
        Options o = mc().options;
        List<Ligne> l = new ArrayList<>();
        for (SoundSource s : SoundSource.values()) l.add(ligne(o.getSoundSourceOptionInstance(s)));
        l.addAll(lignes(o.soundDevice(), o.showSubtitles(), o.directionalAudio()));
        return l;
    }

    private List<Ligne> discussion() {
        Options o = mc().options;
        return lignes(o.chatVisibility(), o.chatColors(), o.chatLinks(), o.chatLinksPrompt(), o.chatOpacity(), o.textBackgroundOpacity(), o.chatScale(), o.chatLineSpacing(),
                o.chatDelay(), o.chatWidth(), o.chatHeightFocused(), o.chatHeightUnfocused(), o.autoSuggestions(), o.hideMatchedNames(), o.onlyShowSecureChat(), o.reducedDebugInfo());
    }

    private List<Ligne> apparence() {
        Options o = mc().options;
        List<Ligne> l = lignes(o.mainHand());
        for (PlayerModelPart p : PlayerModelPart.values())
            l.add(new Ligne.Bascule(p.getName().getString(), () -> o.isModelPartEnabled(p), () -> o.toggleModelPart(p, !o.isModelPartEnabled(p))));
        return l;
    }

    private List<Ligne> accessibilite() {
        Options o = mc().options;
        return lignes(o.narrator(), o.showSubtitles(), o.highContrast(), o.textBackgroundOpacity(), o.backgroundForChatOnly(), o.notificationDisplayTime(), o.screenEffectScale(),
                o.fovEffectScale(), o.darknessEffectScale(), o.damageTiltStrength(), o.glintSpeed(), o.glintStrength(), o.hideLightningFlash());
    }

    // ---------- Touches ----------
    private List<Ligne> commandes() {
        Options o = mc().options;
        List<Ligne> l = lignes(o.sensitivity(), o.mouseWheelSensitivity(), o.invertYMouse(), o.discreteMouseScroll(), o.rawMouseInput());
        KeyMapping[] touches = o.keyMappings.clone();
        Arrays.sort(touches);
        String groupe = null;
        for (KeyMapping k : touches) {
            if (k.getClass().getName().contains("nmuk")) continue; // doubles ajoutés par « No More Useless Keys »
            if (!k.getCategory().equals(groupe)) l.add(new Ligne.Titre(Component.translatable(groupe = k.getCategory()).getString()));
            l.add(new Ligne.Touche(Component.translatable(k.getName()).getString(), new Ligne.Touche.Etat() {
                @Override public String texte() { return k.getTranslatedKeyMessage().getString(); }
                @Override public boolean ecoute() { return ecoute == k; }
                @Override public boolean doublon() {
                    if (k.isUnbound()) return false;
                    for (KeyMapping a : o.keyMappings) if (a != k && k.same(a)) return true;
                    return false;
                }
                @Override public boolean modifiee() { return !k.isDefault(); }
                @Override public void ecouter() { ecoute = k; }
                @Override public void defaut() { attribue(k, k.getDefaultKey()); }
            }));
        }
        return l;
    }

    private void attribue(KeyMapping k, InputConstants.Key touche) {
        mc().options.setKey(k, touche);
        KeyMapping.resetMapping();
        ecoute = null;
    }

    @Override
    public boolean touche(int code, int scan, boolean maj) {
        if (ecoute == null) return super.touche(code, scan, maj);
        attribue(ecoute, code == 256 ? InputConstants.UNKNOWN : InputConstants.getKey(code, scan)); // Échap : aucune touche
        return true;
    }

    @Override
    public boolean caractere(char c) { return ecoute == null && super.caractere(c); }

    @Override
    public boolean souris(int bouton) {
        if (ecoute == null) return false;
        attribue(ecoute, InputConstants.Type.MOUSE.getOrCreate(bouton));
        return true;
    }

    // ---------- Langue ----------
    private List<Ligne> langue() {
        List<Ligne> l = new ArrayList<>();
        var langues = mc().getLanguageManager();
        for (Map.Entry<String, LanguageInfo> e : langues.getLanguages().entrySet())
            l.add(new Ligne.Element(e.getValue().toComponent().getString(), () -> e.getKey().equals(langues.getSelected()), () -> {
                if (e.getKey().equals(langues.getSelected())) return;
                langues.setSelected(e.getKey());
                mc().options.languageCode = e.getKey();
                mc().options.save();
                mc().reloadResourcePacks().thenRun(() -> mc().execute(this::relis));
            }));
        l.sort(Comparator.comparing((Ligne x) -> !x.nom.startsWith("Français"))); // le français en tête, le reste dans l'ordre
        return l;
    }

    // ---------- Packs de ressources ----------
    private List<Ligne> packs() {
        if (packs == null) {
            packs = new PackSelectionModel(() -> { packsChanges = true; relis(); }, Reglages::icone, mc().getResourcePackRepository(), r -> mc().options.updateResourcePacks(r));
            packs.findNewPacks();
            packsChanges = false;
        }
        List<Ligne> l = new ArrayList<>();
        if (packsChanges) l.add(new Ligne.Action("Les packs ont changé", "Appliquer", this::applique));
        l.add(new Ligne.Action("Dossier des packs", "Ouvrir", () -> Util.getPlatform().openUri(mc().getResourcePackDirectory().toUri())));
        l.add(new Ligne.Titre("Actifs"));
        packs.getSelected().forEach(e -> l.add(pack(e)));
        l.add(new Ligne.Titre("Disponibles"));
        packs.getUnselected().forEach(e -> l.add(pack(e)));
        return l;
    }

    private static String propre(Component c) {
        String s = ChatFormatting.stripFormatting(c.getString());
        return s == null ? "" : s.replace('\n', ' ').strip();
    }

    private static Ligne pack(PackSelectionModel.Entry e) {
        String description = propre(e.getDescription());
        return new Ligne.Pack(propre(e.getTitle()).replaceFirst("\\.zip$", ""), new Ligne.Pack.Etat() {
            @Override public Object icone() { return e.getIconTexture(); }
            @Override public String description() { return e.getCompatibility().isCompatible() ? description : "Prévu pour une autre version du jeu"; }
            @Override public boolean actif() { return e.isSelected(); }
            @Override public boolean ajoutable() { return e.canSelect(); }
            @Override public boolean retirable() { return e.canUnselect(); }
            @Override public boolean monte() { return e.canMoveUp(); }
            @Override public boolean descend() { return e.canMoveDown(); }
            @Override public void bascule() { if (e.isSelected()) e.unselect(); else e.select(); }
            @Override public void deplace(int sens) { if (sens < 0) e.moveUp(); else e.moveDown(); }
        });
    }

    private void applique() {
        if (packs != null && packsChanges) {
            packsChanges = false;
            packs.commit();
        }
        packs = null;
        relis();
    }

    private static final Map<String, ResourceLocation> ICONES = new HashMap<>();
    private static final ResourceLocation SANS_ICONE = new ResourceLocation("textures/misc/unknown_pack.png");

    private static ResourceLocation icone(Pack p) {
        return ICONES.computeIfAbsent(p.getId(), id -> {
            try (PackResources r = p.open()) {
                IoSupplier<InputStream> s = r.getRootResource("pack.png");
                if (s == null) return SANS_ICONE;
                try (InputStream in = s.get()) {
                    DynamicTexture t = new DynamicTexture(NativeImage.read(in));
                    t.setFilter(true, false);
                    ResourceLocation l = new ResourceLocation("lapapeterie_qualityoflife", "menu/pack_" + Integer.toHexString(id.hashCode()));
                    mc().getTextureManager().register(l, t);
                    return l;
                }
            } catch (Exception e) {
                return SANS_ICONE;
            }
        });
    }

    // ---------- Mods ----------
    private List<Ligne> mods() {
        List<Ligne> l = new ArrayList<>();
        try {
            Class<?> menu = Class.forName("com.terraformersmc.modmenu.ModMenu");
            Method f = menu.getMethod("getConfigScreen", String.class, Screen.class);
            f.invoke(null, "lapapeterie_aucun", ecran); // ModMenu ne rassemble sa liste qu'à la première demande
            java.lang.reflect.Field c = menu.getDeclaredField("configScreenFactories");
            c.setAccessible(true);
            Map<?, ?> reglables = (Map<?, ?>) c.get(null);
            for (ModContainer m : FabricLoader.getInstance().getAllMods()) {
                String id = m.getMetadata().getId();
                if (!reglables.containsKey(id) || id.equals("minecraft")) continue;
                l.add(new Ligne.Action(m.getMetadata().getName(), "Régler", () -> ouvre(() -> (Screen) f.invoke(null, id, ecran))));
            }
        } catch (Exception | LinkageError e) {
            LogUtils.getLogger().warn("Liste des mods indisponible", e);
        }
        l.sort(Comparator.comparing((Ligne x) -> x.nom.toLowerCase()));
        if (l.isEmpty()) l.add(new Ligne.Texte("Aucun mod n’a de réglages."));
        return l;
    }

    // ---------- Changement de catégorie ----------
    @Override
    protected void quitte() {
        ecoute = null;
        EcranOptions.derniere = choix;
        if (packs != null) applique();
    }

    @Override
    public void ferme() { quitte(); }
}

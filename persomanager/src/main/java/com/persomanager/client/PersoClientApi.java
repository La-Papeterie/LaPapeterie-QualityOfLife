package com.persomanager.client;

import com.persomanager.CharacterData;
import com.persomanager.api.PersoApi;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/** Côté client de {@link PersoApi} : la texture générée d'un PNJ (null = garder la sienne). */
public final class PersoClientApi {
    private PersoClientApi() {}

    /** Joué une fois, quand un joueur vient de créer son premier personnage. */
    public static Runnable apresCreation = () -> {};

    /** Faux tant que le joueur n'a pas fini de créer son personnage. */
    public static boolean arrive() { return ClientHandlers.arrive(); }

    /**
     * Ouvre l'éditeur de personnage sur un PNJ (prénom/nom, sexe, morphologie, visage, peau, tenue ; sans état civil ni mail).
     * {@code onSave} reçoit l'apparence au format {@link CharacterData} ; au mod appelant de l'envoyer à son serveur.
     */
    public static void openEditor(LivingEntity e, java.util.function.Consumer<net.minecraft.nbt.CompoundTag> onSave) {
        CharacterData d = PersoApi.lookOf(e);
        if (d == null) { d = new CharacterData(); d.created = true; d.sex = "F"; }
        net.minecraft.client.Minecraft.getInstance().setScreen(new CharacterScreen(d, e, onSave));
    }

    /**
     * Photo d'identité : la tête du personnage (coiffure comprise), centrée en (cx, cy) sur {@code width} pixels de large.
     * false si l'apparence de ce joueur n'est pas connue du client (l'appelant garde alors sa propre image).
     */
    public static boolean portrait(net.minecraft.client.gui.GuiGraphics g, java.util.UUID owner, float cx, float cy, float width) {
        CharacterData d = com.persomanager.CharacterStore.getClient(owner);
        ResourceLocation tex = skin(owner);
        if (tex == null) return false;
        return HeadPreview.draw(g, cx, cy, width * 2, d, tex, 0, false, 4); // la tête mesure un demi-bloc
    }

    /** Personnage inventé, en pied, hors du monde ; {@code g} null : seulement préparé. Voir {@link TitleCharacter#extra}. */
    public static void figurant(net.minecraft.client.gui.GuiGraphics g, long numero, boolean femme, String[] tenue, float cx, float pieds, float taille, float tour, float marche) {
        TitleCharacter.extra(g, numero, femme, tenue, cx, pieds, taille, tour, marche);
    }

    /** Skin PersoManager d'un joueur, au format d'un skin Minecraft (coiffure 3D non comprise) ; null si son apparence n'est pas connue du client. */
    public static ResourceLocation skin(java.util.UUID owner) {
        CharacterData d = com.persomanager.CharacterStore.getClient(owner);
        if (d == null || !d.created) return null;
        ResourceLocation base = DefaultPlayerSkin.getDefaultSkin(owner);
        var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
        if (connection != null) {
            var info = connection.getPlayerInfo(owner);
            if (info != null) base = info.getSkinLocation();
        }
        return SkinTinter.get(owner, base, d, d.female(), false);
    }

    public static ResourceLocation skin(LivingEntity e, boolean slim) {
        CharacterData d = PersoApi.lookOf(e);
        if (d == null) return null;
        return SkinTinter.get(e.getUUID(), DefaultPlayerSkin.getDefaultSkin(), d, slim, SkinTinter.near(e));
    }
}

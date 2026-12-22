package com.persomanager.client;

import net.minecraft.client.model.geom.ModelPart;

import java.util.List;

/** Ajouté à ModelPart : le membre qu'il représente dans un modèle humanoïde (voir {@link BodyShape}), et ses boîtes. */
public interface MorphPart {
    int persomanager$zone();
    void persomanager$zone(int zone);
    List<ModelPart.Cube> persomanager$cubes();
    /** Angle du coude ou du genou (radians), dans le sens de xRot : négatif = vers l'avant. */
    float persomanager$bend();
    void persomanager$bend(float angle);
    /** Tronc du même modèle, pour une jambe : le haut de la cuisse reste soudé au bassin. */
    ModelPart persomanager$trunk();
    void persomanager$trunk(ModelPart body);

    static void tag(ModelPart part, int zone) { ((MorphPart) (Object) part).persomanager$zone(zone); }
}

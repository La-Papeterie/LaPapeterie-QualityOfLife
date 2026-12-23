package fr.lapapeterie.mobilier.compat;

import com.mrcrayfish.furniture.refurbished.client.renderer.blockentity.ElectricBlockEntityRenderer;
import com.mrcrayfish.furniture.refurbished.electricity.IElectricityNode;
import fr.lapapeterie.mobilier.MeubleEntity;

/** Point de branchement et câbles de Refurbished sur nos appareils. À n'appeler que si son mod est présent. */
public final class CableVue {
    private CableVue() {}

    public static void dessine(MeubleEntity e) {
        if (e instanceof IElectricityNode n) ElectricBlockEntityRenderer.drawNodeAndConnections(n);
    }
}

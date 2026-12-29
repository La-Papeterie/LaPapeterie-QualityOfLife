package fr.lapapeterie.qualityoflife.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.lapapeterie.vehicules.mts.Voisins;
import minecrafttransportsimulator.baseclasses.BoundingBox;
import minecrafttransportsimulator.baseclasses.VehicleGroundDeviceBox;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.mcinterface.AWrapperWorld;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Une roue ne regarde que ce qui la touche, voir {@link Voisins}. */
@Mixin(value = VehicleGroundDeviceBox.class, remap = false)
public abstract class RouesMtsMixin {
    @Shadow @Final private EntityVehicleF_Physics vehicle;
    @Shadow @Final private BoundingBox solidBox;

    @SuppressWarnings({"unchecked", "rawtypes"})
    @WrapOperation(method = "checkEntityCollisions", at = @At(value = "INVOKE", target = "Lminecrafttransportsimulator/mcinterface/AWrapperWorld;getEntitiesExtendingType(Ljava/lang/Class;)Ljava/util/List;"))
    private List qol$voisins(AWrapperWorld monde, Class<?> genre, Operation<List> op) {
        return Voisins.touchent(vehicle, solidBox, () -> op.call(monde, genre));
    }
}

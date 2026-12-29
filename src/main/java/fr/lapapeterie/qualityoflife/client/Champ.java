package fr.lapapeterie.qualityoflife.client;

import java.lang.reflect.Method;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;

/** Ce que voit la caméra. Les blocs dont le rendu dépasse sont dessinés même dans son dos : à eux de se trier avec {@link #voit}. */
public final class Champ {
    private static final boolean IRIS = FabricLoader.getInstance().isModLoaded("iris");
    private static Object iris;
    private static Method ombre;
    private static Frustum champ;

    private Champ() {}

    static void init() {
        WorldRenderEvents.AFTER_SETUP.register(c -> champ = c.frustum());
    }

    /** Vrai pendant la passe d'ombre des shaders : lumières, fils et textes n'y font pas d'ombre, et tout y serait dessiné deux fois. */
    public static boolean ombre() {
        if (!IRIS) return false;
        try {
            if (ombre == null) {
                Class<?> c = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                iris = c.getMethod("getInstance").invoke(null);
                ombre = c.getMethod("isRenderingShadowPass");
            }
            return (Boolean) ombre.invoke(iris);
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
    }

    /** Vrai sur le fil qui dessine ; les zones du monde se préparent sur d'autres. */
    public static boolean filRendu() {
        return com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread();
    }

    /** Boîte en coordonnées du monde. */
    public static boolean voit(AABB b) {
        return champ == null || champ.isVisible(b);
    }
}

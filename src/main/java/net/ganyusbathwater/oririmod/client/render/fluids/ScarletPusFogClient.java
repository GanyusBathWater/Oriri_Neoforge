package net.ganyusbathwater.oririmod.client.render.fluids;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.fluid.ModFluids;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = OririMod.MOD_ID, value = Dist.CLIENT)
public final class ScarletPusFogClient {
    private ScarletPusFogClient() {
    }

    private static boolean isScarletPus(Fluid f) {
        return f == ModFluids.SCARLET_PUS_SOURCE.get() || f == ModFluids.SCARLET_PUS_FLOWING.get();
    }

    private static boolean isCameraInScarletPus(ViewportEvent event) {
        var camera = event.getCamera();
        if (camera == null)
            return false;

        var level = Minecraft.getInstance().level;
        if (level == null)
            return false;

        FluidState fs = level.getFluidState(camera.getBlockPosition());
        return isScarletPus(fs.getType());
    }

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (!isCameraInScarletPus(event))
            return;

        event.setNearPlaneDistance(0.25F);
        event.setFarPlaneDistance(3.5F);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
        if (!isCameraInScarletPus(event))
            return;

        // Thick sickly golden-yellow pus fog
        event.setRed(0.74F);
        event.setGreen(0.64F);
        event.setBlue(0.14F);
    }
}

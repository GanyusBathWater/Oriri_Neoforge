package net.ganyusbathwater.oririmod.client.render.scarlet;

import net.ganyusbathwater.oririmod.OririMod;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import software.bernie.geckolib.event.GeoRenderEvent;

/**
 * Client-side registration for the universal Scarlet infection overlay:
 * - Attaches ScarletInfectionRenderLayer to every LivingEntityRenderer (vanilla + modded).
 * - Attaches ScarletGeoInfectionLayer to every GeckoLib GeoEntityRenderer.
 * - Invalidates cached DynamicTextures & geometry analyses on F3+T resource reloads.
 */
@EventBusSubscriber(modid = OririMod.MOD_ID, value = Dist.CLIENT)
public final class ScarletClientSetup {

    private ScarletClientSetup() {
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        int attached = 0;
        for (EntityType<?> entityType : event.getEntityTypes()) {
            EntityRenderer<?> renderer = event.getRenderer((EntityType) entityType);
            if (renderer instanceof LivingEntityRenderer livingRenderer) {
                livingRenderer.addLayer(new ScarletInfectionRenderLayer<LivingEntity, EntityModel<LivingEntity>>(livingRenderer));
                attached++;
            }
        }
        // Attach to PlayerRenderer skins (default & slim) so players wearing Scarlet Heart visually appear infected
        for (net.minecraft.client.resources.PlayerSkin.Model skin : event.getSkins()) {
            EntityRenderer<?> skinRenderer = event.getSkin(skin);
            if (skinRenderer instanceof LivingEntityRenderer livingRenderer) {
                livingRenderer.addLayer(new ScarletInfectionRenderLayer<LivingEntity, EntityModel<LivingEntity>>(livingRenderer));
                attached++;
            }
        }
        OririMod.LOGGER.info("[ScarletInfection] Attached procedural Scarlet overlay layer to {} LivingEntityRenderers.", attached);
    }

    @SubscribeEvent
    public static void onRegisterClientReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) (ResourceManager rm) -> ScarletPusTextureCache.clear());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @SubscribeEvent
    public static void onCompileGeoRenderLayers(GeoRenderEvent.Entity.CompileRenderLayers event) {
        event.addLayer(new ScarletGeoInfectionLayer(event.getRenderer()));
    }
}

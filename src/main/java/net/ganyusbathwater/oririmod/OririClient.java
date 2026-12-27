package net.ganyusbathwater.oririmod;

import com.mojang.datafixers.util.Either;
import net.ganyusbathwater.oririmod.client.render.world.CustomDimensionSpecialEffects;
import net.ganyusbathwater.oririmod.effect.ModEffects;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.item.ModItems;
import net.ganyusbathwater.oririmod.particle.ModParticles;
import net.ganyusbathwater.oririmod.particle.custom.ShiningParticle;
import net.ganyusbathwater.oririmod.particle.custom.ElderwoodsCaveParticle;
import net.ganyusbathwater.oririmod.particle.custom.ScarletCaveParticle;
import net.ganyusbathwater.oririmod.particle.custom.ElysianAbyssParticle;
import net.ganyusbathwater.oririmod.particle.custom.AbyssalShroudParticle;
import net.ganyusbathwater.oririmod.client.render.world.AbyssalDarknessManager;
import net.ganyusbathwater.oririmod.potion.ModPotions;
import net.ganyusbathwater.oririmod.util.ModItemProperties;
import net.ganyusbathwater.oririmod.util.ModRarity;
import net.ganyusbathwater.oririmod.util.ModRarityCarrier;
import net.ganyusbathwater.oririmod.util.ModWoodTypes;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.ganyusbathwater.oririmod.client.tooltip.CosmicClientTooltipFactory;
import net.ganyusbathwater.oririmod.client.tooltip.CosmicTooltipSurrogate;
import net.ganyusbathwater.oririmod.client.tooltip.ModTooltipRenderTypes;
import net.ganyusbathwater.oririmod.item.component.ModDataComponents;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;
import java.util.UUID;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
// You can use EventBusSubscriber to automatically register all static methods
// in the class annotated with @SubscribeEvent
@EventBusSubscriber(modid = OririMod.MOD_ID, value = Dist.CLIENT)
public class OririClient {

    @SubscribeEvent
    public static void onAddLayers(net.neoforged.neoforge.client.event.EntityRenderersEvent.AddLayers event) {
        net.ganyusbathwater.oririmod.event.CosmeticPlayerRenderEventHandler.AURORA_COSMETIC_RENDERER = new net.ganyusbathwater.oririmod.client.render.entity.AuroraCosmeticRenderer(event.getContext());
        net.ganyusbathwater.oririmod.event.CosmeticPlayerRenderEventHandler.MERMAID_COSMETIC_RENDERER = new net.ganyusbathwater.oririmod.client.render.entity.MermaidCosmeticRenderer(event.getContext());
        net.ganyusbathwater.oririmod.event.CosmeticPlayerRenderEventHandler.MERMAID_HEADFINS_RENDERER = new net.ganyusbathwater.oririmod.client.render.entity.MermaidHeadfinsRenderer(event.getContext());
        net.ganyusbathwater.oririmod.event.CosmeticPlayerRenderEventHandler.ELVEN_EARS_RENDERER = new net.ganyusbathwater.oririmod.client.render.entity.ElvenEarsRenderer(event.getContext());
        net.ganyusbathwater.oririmod.event.CosmeticPlayerRenderEventHandler.SILENT_NEREID_COSMETIC_RENDERER = new net.ganyusbathwater.oririmod.client.render.entity.SilentNereidCosmeticRenderer(event.getContext());
        net.ganyusbathwater.oririmod.event.CosmeticPlayerRenderEventHandler.SILENT_NEREID_HEADFINS_RENDERER = new net.ganyusbathwater.oririmod.client.render.entity.SilentNereidHeadfinsRenderer(event.getContext());
    }

    @SubscribeEvent
    public static void registerItemColors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item event) {
        event.register((stack, tintIndex) -> tintIndex == 1
                ? (net.ganyusbathwater.oririmod.item.custom.cosmetic.ArachneEssenceItem.getColor(stack) | 0xFF000000)
                : -1, ModItems.ARACHNE_ESSENCE.get(), ModItems.UPGRADED_ARACHNE_ESSENCE.get());
        event.register((stack, tintIndex) -> {
            var colors = stack.getOrDefault(ModDataComponents.LIZARD_TAIL_COLORS.get(),
                    net.ganyusbathwater.oririmod.item.component.LizardTailColors.RABBIT_DEFAULT);
            if (tintIndex == 0) return colors.primary() | 0xFF000000;
            if (tintIndex == 1) return colors.secondary() | 0xFF000000;
            return -1;
        }, ModItems.MAGICAL_CARROT.get(), ModItems.UPGRADED_MAGICAL_CARROT.get());
        event.register((stack, tintIndex) -> {
            var colors = stack.getOrDefault(ModDataComponents.LIZARD_TAIL_COLORS.get(),
                    net.ganyusbathwater.oririmod.item.component.LizardTailColors.DRYAD_DEFAULT);
            if (tintIndex == 0) return colors.primary() | 0xFF000000;
            if (tintIndex == 1) return colors.secondary() | 0xFF000000;
            return -1;
        }, ModItems.DRYAD_BULB.get(), ModItems.UPGRADED_DRYAD_BULB.get());
    }

    @SubscribeEvent
    public static void registerParticleFactories(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.SHINING_PARTICLES.get(), ShiningParticle.Provider::new);
        event.registerSpriteSet(ModParticles.ELDERWOODS_CAVE_PARTICLE.get(), ElderwoodsCaveParticle.Provider::new);
        event.registerSpriteSet(ModParticles.SCARLET_CAVE_PARTICLE.get(), ScarletCaveParticle.Provider::new);
        event.registerSpriteSet(ModParticles.ELYSIAN_ABYSS_PARTICLE.get(), ElysianAbyssParticle.Provider::new);
        event.registerSpriteSet(ModParticles.VILE_CAVE_PARTICLE.get(), net.ganyusbathwater.oririmod.particle.custom.VileCaveParticle.Provider::new);
        event.registerSpriteSet(ModParticles.DEVIARTRAS_SPORE_PARTICLE.get(), net.ganyusbathwater.oririmod.particle.custom.DeviartrasSporeParticle.Provider::new);
        event.registerSpriteSet(ModParticles.ELDER_SPORE_BLOSSOM_SPORE_PARTICLE.get(), net.ganyusbathwater.oririmod.particle.custom.ElderSporeBlossomSporeParticle.Provider::new);
        event.registerSpriteSet(ModParticles.TELEPORTER_VORTEX_PARTICLE.get(), net.ganyusbathwater.oririmod.particle.custom.TeleporterVortexParticle.Provider::new);
        event.registerSpriteSet(ModParticles.ABYSSAL_SHROUD.get(), AbyssalShroudParticle.Provider::new);
        event.registerSpriteSet(ModParticles.LARGE_SONIC_BOOM.get(), net.ganyusbathwater.oririmod.particle.custom.LargeSonicBoomParticle.Provider::new);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        ModItemProperties.addCustomItemProperties();

        Sheets.addWoodType(ModWoodTypes.ELDER_WOOD_TYPE);
        Sheets.addWoodType(ModWoodTypes.SCARLET_WOOD_TYPE);
        Sheets.addWoodType(ModWoodTypes.ABYSS_CROWN_WOOD_TYPE);
        Sheets.addWoodType(ModWoodTypes.EPOCH_WOOD_TYPE);
        Sheets.addWoodType(ModWoodTypes.ELDER_PINE_WOOD_TYPE);
        Sheets.addWoodType(ModWoodTypes.VILE_WOOD_TYPE);
        
    }

    // ── Tooltip Component Factory ─────────────────────────────────────────────
    //
    // Fired on the MOD event bus, CLIENT dist only.
    // Associates our common-side surrogate record class with the factory method
    // that constructs the actual rendering component.
    // After this registration, whenever the game encounters a CosmicTooltipSurrogate
    // inside a tooltip component list it will call CosmicClientTooltipFactory::create.
    @SubscribeEvent
    public static void onRegisterTooltipFactories(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(CosmicTooltipSurrogate.class, CosmicClientTooltipFactory::create);
    }

    // ── Shader Registration ───────────────────────────────────────────────────
    //
    // Fired on the MOD event bus, CLIENT dist only, during resource load.
    // The ShaderInstance is constructed by NeoForge against the JSON descriptor
    // at assets/oririmod/shaders/core/cosmic_tooltip_bg.json.
    //
    // Stage 1: the shader is registered and stored, but ModTooltipRenderTypes
    //          still uses the vanilla RenderType.gui() placeholder.
    // Stage 2: ModTooltipRenderTypes.onShadersRegistered(shader) will be called
    //          here to build the real custom CompositeRenderType.
    @SubscribeEvent
    public static void onRegisterShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            ModTooltipRenderTypes.COSMIC_BG_SHADER_LOC,
                            DefaultVertexFormat.POSITION_COLOR
                    ),
                    // Callback: build the real CompositeRenderType against the compiled shader.
                    ModTooltipRenderTypes::onShadersRegistered
            );
        } catch (java.io.IOException e) {
            OririMod.LOGGER.error("[OririMod] Failed to register cosmic_tooltip_bg shader: {}", e.getMessage());
        }
        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            net.ganyusbathwater.oririmod.client.render.world.haze.GroundHazeRenderer.GROUND_HAZE_SHADER_LOC,
                            DefaultVertexFormat.POSITION_TEX_COLOR
                    ),
                    net.ganyusbathwater.oririmod.client.render.world.haze.GroundHazeRenderer::onShaderRegistered
            );
        } catch (java.io.IOException e) {
            OririMod.LOGGER.error("[OririMod] Failed to register ground_haze shader: {}", e.getMessage());
        }
        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            net.ganyusbathwater.oririmod.client.render.singularity.SingularityShaderHolder.SINGULARITY_SHADER_LOC,
                            DefaultVertexFormat.POSITION
                    ),
                    shader -> {
                        net.ganyusbathwater.oririmod.client.render.singularity.SingularityShaderHolder.onShaderRegistered(shader);
                        net.ganyusbathwater.oririmod.client.render.singularity.SkySingularityRenderer.invalidateBake();
                    }
            );
        } catch (java.io.IOException e) {
            OririMod.LOGGER.error("[OririMod] Failed to register singularity shader: {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public static void registerDimensionEffects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(Level.OVERWORLD.location(), new CustomDimensionSpecialEffects());
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof ModRarityCarrier holder))
            return;

        ModRarity rarity = holder.getModRarity();
        Component line = Component.literal(rarity.displayName())
                .setStyle(Style.EMPTY.withColor(rarity.textColor()));

        event.getToolTip().add(line);
    }

    /**
     * Replaces the vanilla item-name element (position 0) with our
     * CosmicTooltipSurrogate so that CosmicTooltipComponent owns the name row.
     * Description lines stay as vanilla TextComponents and are never touched.
     */
    @SubscribeEvent
    public static void onGatherTooltipCosmic(RenderTooltipEvent.GatherComponents event) {
        ItemStack stack = event.getItemStack();
        var cosmicData = stack.get(ModDataComponents.COSMIC_TOOLTIP.get());
        if (cosmicData == null) return;

        List<Either<FormattedText, TooltipComponent>> list = event.getTooltipElements();
        if (list.isEmpty() || list.get(0).left().isEmpty()) return;

        // Extract the vanilla name text and wrap it in our surrogate.
        FormattedText nameText = list.get(0).left().get();
        Component nameComponent = nameText instanceof Component c
                ? c
                : Component.literal(nameText.getString());

        // Replace element 0 — our component now owns the name row.
        list.set(0, Either.right(new CosmicTooltipSurrogate(cosmicData, nameComponent)));
    }

    @SubscribeEvent
    public static void onGatherTooltip(RenderTooltipEvent.GatherComponents event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof ModRarityCarrier holder))
            return;

        ModRarity rarity = holder.getModRarity();
        List<Either<FormattedText, TooltipComponent>> list = event.getTooltipElements();

        if (!list.isEmpty() && list.get(0).left().isPresent()) {
            FormattedText originalTitle = list.get(0).left().get();
            if (originalTitle instanceof Component component) {
                Component colored = component.copy()
                        .setStyle(Style.EMPTY.withColor(rarity.textColor()));
                list.set(0, Either.left(colored));
            }
        }
    }

    @SubscribeEvent
    public static void onTooltipColor(RenderTooltipEvent.Color event) {
        ItemStack stack = event.getItemStack();
        var cosmicData = stack.get(ModDataComponents.COSMIC_TOOLTIP.get());
        if (cosmicData == null) return;

        // DO NOT modify the vanilla background colors here. 
        // We want the normal Tooltip background to render as usual.

        // Calculate total tooltip dimensions dynamically, identically to GuiGraphics.renderTooltipInternal.
        int width = 0;
        int height = event.getComponents().size() == 1 ? -2 : 0;
        for (var c : event.getComponents()) {
            width = Math.max(width, c.getWidth(event.getFont()));
            height += c.getHeight();
        }

        // In the Color event, event.getX() and event.getY() are the FINAL positioned coordinates.
        int x = event.getX();
        int y = event.getY();

        net.minecraft.client.gui.GuiGraphics graphics = event.getGraphics();
        
        // 1. Draw the Vanilla Background FIRST manually
        net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil.renderTooltipBackground(
                graphics, x, y, width, height, 400,
                event.getBackgroundStart(), event.getBackgroundEnd(),
                event.getBorderStart(), event.getBorderEnd()
        );

        // 2. Force the vanilla background to render to the screen immediately.
        // This guarantees that it sits underneath our Nebula Mist.
        graphics.flush();

        // 3. Draw our Nebula Mist ON TOP of the vanilla background.
        org.joml.Matrix4f pose = graphics.pose().last().pose();
        
        org.joml.Vector4f tl = new org.joml.Vector4f(x, y, 0, 1);
        org.joml.Vector4f br = new org.joml.Vector4f(x + width, y + height, 0, 1);
        pose.transform(tl);
        pose.transform(br);
        
        ModTooltipRenderTypes.setTooltipUniforms(tl.x(), tl.y(), br.x() - tl.x(), br.y() - tl.y(), (float) cosmicData.style());
        
        com.mojang.blaze3d.vertex.VertexConsumer vc = graphics.bufferSource().getBuffer(
                ModTooltipRenderTypes.cosmicBackground());
                
        // Local Z = 400.0f to match the background's Z-level exactly. The Mist will be drawn 
        // strictly on top because it is queued after the flush.
        float z = 400.0f; 
        vc.addVertex(pose, x,         y + height, z).setColor(0xFF, 0xFF, 0xFF, 0xFF);
        vc.addVertex(pose, x + width, y + height, z).setColor(0xFF, 0xFF, 0xFF, 0xFF);
        vc.addVertex(pose, x + width, y,          z).setColor(0xFF, 0xFF, 0xFF, 0xFF);
        vc.addVertex(pose, x,         y,          z).setColor(0xFF, 0xFF, 0xFF, 0xFF);

        ModTooltipRenderTypes.pushCosmicTimeUniform();
        
        // 4. Set the vanilla background and border colors to completely transparent.
        // This effectively "cancels" the vanilla rendering of the background AFTER our Mist,
        // preventing it from drawing another 94% opaque dark box OVER our Nebula Mist.
        event.setBackgroundStart(0);
        event.setBackgroundEnd(0);
        event.setBorderStart(0);
        event.setBorderEnd(0);
    }



    @SubscribeEvent // on the game event bus
    public static void registerBrewingRecipes(RegisterBrewingRecipesEvent event) {
        // Gets the builder to add recipes to
        PotionBrewing.Builder builder = event.getBuilder();

        // Will add brewing recipes for all container potions (e.g. potion, splash
        // potion, lingering potion)
        builder.addMix(
                // The initial potion to apply to
                Potions.AWKWARD,
                // The brewing ingredient. This is the item at the top of the brewing stand.
                ModItems.TORTURED_SOUL.asItem(),
                // The resulting potion
                ModPotions.BROKEN_POTION1);
        builder.addMix(ModPotions.BROKEN_POTION1, Items.GLOWSTONE_DUST, ModPotions.BROKEN_POTION2);
        builder.addMix(ModPotions.BROKEN_POTION2, Items.GLOWSTONE_DUST, ModPotions.BROKEN_POTION3);
        builder.addMix(Potions.AWKWARD, ModItems.DAMNED_SOUL.asItem(), ModPotions.STUNNED_POTION);
        builder.addMix(Potions.NIGHT_VISION, ModItems.ELDERBERRY.asItem(), ModPotions.MOB_SENSE_POTION1);
        builder.addMix(ModPotions.MOB_SENSE_POTION1, Items.GLOWSTONE_DUST, ModPotions.MOB_SENSE_POTION2);
        
        builder.addMix(Potions.AWKWARD, net.ganyusbathwater.oririmod.block.ModBlocks.BLOOD_CAP_BLOCK.get().asItem(), ModPotions.ANTI_HEAL_POTION1);
        builder.addMix(ModPotions.ANTI_HEAL_POTION1, Items.GLOWSTONE_DUST, ModPotions.ANTI_HEAL_POTION2);
        
        builder.addMix(Potions.AWKWARD, ModItems.MANA_MANIFESTATION.get(), ModPotions.MANA_REGEN_POTION1);
        builder.addMix(ModPotions.MANA_REGEN_POTION1, Items.GLOWSTONE_DUST, ModPotions.MANA_REGEN_POTION2);
        
        builder.addMix(ModPotions.TRUE_VISION_POTION1, Items.REDSTONE, ModPotions.TRUE_VISION_POTION2);

        // Pearl -> vanilla Luck potion (includes splash & lingering automatically)
        builder.addMix(Potions.AWKWARD, ModItems.PEARL.get(), Potions.LUCK);
    }

    @SubscribeEvent
    public static void onLivingDamagePre(LivingDamageEvent.Pre event) {
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker))
            return;

        // Check: does attacker have the effect "Charmed"?
        if (attacker.hasEffect(ModEffects.CHARMED_EFFECT)) {
            // UUID from Caster out of PersistentData
            if (attacker.getPersistentData().hasUUID("CharmCaster")) {
                UUID casterId = attacker.getPersistentData().getUUID("CharmCaster");

                // Check: does the attacker attack his own caster?
                if (event.getEntity().getUUID().equals(casterId)) {
                    event.setNewDamage(0); // Block damage
                }
            }
        }
    }

    /**
     * Forces the fog color to pure black when the Lunar Skybox is active.
     *
     * Root cause of the grey-blue sky problem:
     * FogRenderer runs as a completely separate pass from renderSky and composites
     * the biome's atmospheric/sky color as fog on top of the framebuffer, regardless
     * of whether renderSky was cancelled. This is the only correct place to intercept it.
     *
     * Without this, even with a cancelled renderSky and black clearColor, the fog
     * renderer paints a grey-blue layer across the entire view.
     */
    @SubscribeEvent
    public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
        net.ganyusbathwater.oririmod.client.render.singularity.SkySingularityState.updateSmoothState();

        if (net.ganyusbathwater.oririmod.client.skybox.LunarSkyboxState.isEnabled()) {
            event.setRed(0.0f);
            event.setGreen(0.0f);
            event.setBlue(0.0f);
            return;
        }

        // Smoothly dye horizon fog to match the active Sky Black/White Hole color palette
        float skyDye = net.ganyusbathwater.oririmod.client.render.singularity.SkySingularityState.getSkyDyeStrength();
        if (skyDye > 0.002f) {
            float m = net.ganyusbathwater.oririmod.client.render.singularity.SkySingularityState.getLastHoleMorph();
            float oR = net.ganyusbathwater.oririmod.client.render.singularity.SkySingularityState.getOuterR();
            float oG = net.ganyusbathwater.oririmod.client.render.singularity.SkySingularityState.getOuterG();
            float oB = net.ganyusbathwater.oririmod.client.render.singularity.SkySingularityState.getOuterB();
            float iR = net.ganyusbathwater.oririmod.client.render.singularity.SkySingularityState.getInnerR();
            float iG = net.ganyusbathwater.oririmod.client.render.singularity.SkySingularityState.getInnerG();
            float iB = net.ganyusbathwater.oririmod.client.render.singularity.SkySingularityState.getInnerB();
            float rR = net.ganyusbathwater.oririmod.client.render.singularity.SkySingularityState.getRingR();
            float rG = net.ganyusbathwater.oririmod.client.render.singularity.SkySingularityState.getRingG();
            float rB = net.ganyusbathwater.oririmod.client.render.singularity.SkySingularityState.getRingB();

            // Black hole -> deep ominous horizon tint; White hole -> brighter luminous horizon tint
            float bhFogR = oR * 0.45f + iR * 0.55f;
            float bhFogG = oG * 0.45f + iG * 0.55f;
            float bhFogB = oB * 0.45f + iB * 0.55f;
            float whFogR = iR * 0.45f + rR * 0.55f;
            float whFogG = iG * 0.45f + rG * 0.55f;
            float whFogB = iB * 0.45f + rB * 0.55f;

            float targetR = bhFogR + (whFogR - bhFogR) * m;
            float targetG = bhFogG + (whFogG - bhFogG) * m;
            float targetB = bhFogB + (whFogB - bhFogB) * m;

            float blend = Math.min(0.75f, skyDye * 0.75f);
            event.setRed(event.getRed() * (1.0f - blend) + targetR * blend);
            event.setGreen(event.getGreen() * (1.0f - blend) + targetG * blend);
            event.setBlue(event.getBlue() * (1.0f - blend) + targetB * blend);
        }

        if (net.ganyusbathwater.oririmod.events.disaster.ClientDisasterState.isDisasterActive()
                || net.ganyusbathwater.oririmod.events.disaster.ClientDisasterState.getTransitionProgress() > 0.0f) {
            org.joml.Vector3f disasterColor = net.ganyusbathwater.oririmod.events.disaster.ClientDisasterState.getSkyColor();
            if (disasterColor != null) {
                float prog = net.ganyusbathwater.oririmod.events.disaster.ClientDisasterState.getTransitionProgress();
                float r = event.getRed() * (1.0f - prog) + disasterColor.x * prog;
                float g = event.getGreen() * (1.0f - prog) + disasterColor.y * prog;
                float b = event.getBlue() * (1.0f - prog) + disasterColor.z * prog;
                event.setRed(r);
                event.setGreen(g);
                event.setBlue(b);
            }
        }

        AbyssalDarknessManager.onComputeFogColor(event);
        net.ganyusbathwater.oririmod.client.render.world.CraterFogClientManager.onComputeFogColor(event);
    }

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        AbyssalDarknessManager.onRenderFog(event);
        net.ganyusbathwater.oririmod.client.render.world.CraterFogClientManager.onRenderFog(event);
    }

    /**
     * Iris/Oculus compatibility path for the Lunar Skybox.
     *
     * Problem: Iris runs a deferred sky composite pass AFTER our Mixin renders stars,
     * overwriting our framebuffer output entirely. The SkyType.NONE flag in
     * CustomDimensionSpecialEffects tells Iris to skip its sky pass, but we still
     * need to draw our star geometry somewhere Iris won't touch.
     *
     * AFTER_SKY fires after all sky rendering (vanilla AND Iris) is complete.
     * Drawing here guarantees our stars composite on top of whatever Iris did.
     *
     * Without Iris: the Mixin handles rendering and we skip this to avoid double-draw.
     * With Iris: Mixin still runs (draws stars, cancels vanilla), but Iris overwrites.
     *            This listener re-draws after Iris finishes.
     */
    @SubscribeEvent
    public static void onRenderLevelAfterSky(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;

        boolean shaderPackActive = net.ganyusbathwater.oririmod.util.ShaderDetector.isShaderActive();
        boolean oculusLoaded = net.neoforged.fml.ModList.get().isLoaded("oculus");

        if (net.ganyusbathwater.oririmod.client.skybox.LunarSkyboxState.isEnabled()
                && (oculusLoaded || shaderPackActive)) {
            // NeoForge's event.getPoseStack() at AFTER_SKY is identity — camera rotation lives in getModelViewMatrix().
            com.mojang.blaze3d.vertex.PoseStack poseStack = new com.mojang.blaze3d.vertex.PoseStack();
            poseStack.last().pose().set(event.getModelViewMatrix());
            org.joml.Matrix4f projMatrix = event.getProjectionMatrix();
            float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);

            net.ganyusbathwater.oririmod.client.skybox.LunarSkyboxRenderer.render(
                    poseStack, projMatrix, partialTick
            );
        }
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.CRATER_WORKER.get(), net.ganyusbathwater.oririmod.entity.client.CraterWorkerRenderer::new);
        event.registerEntityRenderer(ModEntities.EARTHQUAKE_WORKER.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.DUNGEON_KEEPER.get(),
                net.ganyusbathwater.oririmod.entity.client.DungeonKeeperRenderer::new);
        event.registerEntityRenderer(ModEntities.AIR_SLICE.get(),
                net.ganyusbathwater.oririmod.entity.client.AirSliceRenderer::new);
        event.registerEntityRenderer(ModEntities.TORNADO.get(),
                net.ganyusbathwater.oririmod.entity.client.TornadoRenderer::new);
        event.registerEntityRenderer(ModEntities.DISASTER_TORNADO.get(),
                net.ganyusbathwater.oririmod.client.render.entity.DisasterTornadoRenderer::new);
        event.registerEntityRenderer(ModEntities.MAGIC_BOLT.get(), net.ganyusbathwater.oririmod.client.render.entity.MagicBoltRenderer::new);
        event.registerEntityRenderer(ModEntities.EYE_OF_DESOLATION.get(),
                net.ganyusbathwater.oririmod.entity.client.EyeOfDesolationRenderer::new);
        event.registerEntityRenderer(ModEntities.DEVIARTRAS.get(),
                net.ganyusbathwater.oririmod.entity.client.DeviartrasRenderer::new);
        event.registerEntityRenderer(ModEntities.PATIENTIA.get(),
                net.ganyusbathwater.oririmod.client.render.entity.PatientiaRenderer::new);
        event.registerEntityRenderer(ModEntities.SPORE_BLOSSOM.get(),
                net.ganyusbathwater.oririmod.entity.client.SporeBlossomRenderer::new);
        event.registerBlockEntityRenderer(net.ganyusbathwater.oririmod.block.entity.ModBlockEntities.REVIVAL_SHRINE.get(),
                net.ganyusbathwater.oririmod.client.render.block.RevivalShrineRenderer::new);
        event.registerBlockEntityRenderer(net.ganyusbathwater.oririmod.block.entity.ModBlockEntities.BLOOD_CAP_BE.get(),
                net.ganyusbathwater.oririmod.client.render.block.BloodCapRenderer::new);
        event.registerBlockEntityRenderer(net.ganyusbathwater.oririmod.block.entity.ModBlockEntities.GLOWLINGS_BE.get(),
                net.ganyusbathwater.oririmod.client.render.block.GlowlingsRenderer::new);
        event.registerBlockEntityRenderer(net.ganyusbathwater.oririmod.block.entity.ModBlockEntities.MOONSHROOM_BE.get(),
                net.ganyusbathwater.oririmod.client.render.block.MoonshroomRenderer::new);
        event.registerBlockEntityRenderer(net.ganyusbathwater.oririmod.block.entity.ModBlockEntities.MOD_SIGN.get(),
                net.minecraft.client.renderer.blockentity.SignRenderer::new);
        event.registerBlockEntityRenderer(net.ganyusbathwater.oririmod.block.entity.ModBlockEntities.MOD_HANGING_SIGN.get(),
                net.minecraft.client.renderer.blockentity.HangingSignRenderer::new);
        event.registerBlockEntityRenderer(net.ganyusbathwater.oririmod.block.entity.ModBlockEntities.FORCEFIELD_EMITTER.get(),
                net.ganyusbathwater.oririmod.client.render.block.ForcefieldEmitterRenderer::new);
        event.registerBlockEntityRenderer(net.ganyusbathwater.oririmod.block.entity.ModBlockEntities.TELEPORTER.get(),
                net.ganyusbathwater.oririmod.client.render.block.TeleporterBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(net.ganyusbathwater.oririmod.block.entity.ModBlockEntities.STAR_SKY_BE.get(),
                net.ganyusbathwater.oririmod.client.render.block.StarSkyBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(net.ganyusbathwater.oririmod.block.entity.ModBlockEntities.STAR_HERB_BE.get(),
                net.ganyusbathwater.oririmod.client.render.block.StarHerbBlockEntityRenderer::new);
    }

    private static float blackHoleShakeIntensity = 0f;
    private static float blackHoleTimeBase = 0f;
    private static float swordShakeIntensity = 0f;
    private static float swordTimeBase = 0f;
    private static float earthquakeShakeIntensity = 0f;
    private static float earthquakeTimeBase = 0f;
    private static float tornadoShakeIntensity = 0f;
    private static float tornadoTimeBase = 0f;

    @SubscribeEvent
    public static void onClientTick(net.neoforged.neoforge.client.event.ClientTickEvent.Pre event) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        
        net.ganyusbathwater.oririmod.events.disaster.ClientDisasterState.tick();
        AbyssalDarknessManager.tick();
        
        double maxDist = 64.0;
        
        // Scan for BlackHoleEntities (runs 20 times a second, not every frame pass!)
        java.util.List<net.ganyusbathwater.oririmod.entity.custom.BlackHoleEntity> holes = mc.level.getEntitiesOfClass(
                net.ganyusbathwater.oririmod.entity.custom.BlackHoleEntity.class, 
                mc.player.getBoundingBox().inflate(maxDist));
                
        blackHoleShakeIntensity = 0f;
        if (!holes.isEmpty()) {
            net.ganyusbathwater.oririmod.entity.custom.BlackHoleEntity closest = holes.get(0);
            double dist = mc.player.distanceTo(closest);
            
            if (dist < maxDist && closest.getCurrentRadius() > 0.5f) {
                float intensity = 1.0f - (float)(dist / maxDist);
                blackHoleShakeIntensity = intensity * intensity * intensity;
                blackHoleTimeBase = closest.tickCount;
            }
        }
        
        // Scan for GiantSwordEntities
        java.util.List<net.ganyusbathwater.oririmod.entity.custom.GiantSwordEntity> swords = mc.level.getEntitiesOfClass(
                net.ganyusbathwater.oririmod.entity.custom.GiantSwordEntity.class, 
                mc.player.getBoundingBox().inflate(maxDist));
                
        swordShakeIntensity = 0f;
        for (net.ganyusbathwater.oririmod.entity.custom.GiantSwordEntity sword : swords) {
            if (sword.isImpacted() && sword.clientImpactTicks < 40) {
                double dist = mc.player.distanceTo(sword);
                if (dist < maxDist) {
                    float distIntensity = 1.0f - (float)(dist / maxDist);
                    float timeIntensity = 1.0f - (sword.clientImpactTicks / 40.0f);
                    swordShakeIntensity = distIntensity * timeIntensity * 3.0f;
                    swordTimeBase = sword.tickCount;
                    break;

                }
            }
        }

        // Scan for EarthquakeFaultWorkerEntity
        java.util.List<net.ganyusbathwater.oririmod.entity.custom.EarthquakeFaultWorkerEntity> faults = mc.level.getEntitiesOfClass(
                net.ganyusbathwater.oririmod.entity.custom.EarthquakeFaultWorkerEntity.class,
                mc.player.getBoundingBox().inflate(maxDist));

        earthquakeShakeIntensity = 0f;
        for (net.ganyusbathwater.oririmod.entity.custom.EarthquakeFaultWorkerEntity fault : faults) {
            if (fault.isCarving()) {
                double dist = mc.player.distanceTo(fault);
                float radius = fault.getShakeRadius();
                if (dist < radius) {
                    float distIntensity = 1.0f - (float) (dist / radius);
                    float cfgMult = (float) (double) net.ganyusbathwater.oririmod.config.OririConfig.COMMON.naturalDisasters.earthquakeShakeIntensity.get();
                    earthquakeShakeIntensity = Math.max(earthquakeShakeIntensity, distIntensity * distIntensity * 1.5f * cfgMult);
                    earthquakeTimeBase = fault.tickCount;
                }
            }
        }

        // Scan for DisasterTornadoEntity
        java.util.List<net.ganyusbathwater.oririmod.entity.custom.DisasterTornadoEntity> tornadoes = mc.level.getEntitiesOfClass(
                net.ganyusbathwater.oririmod.entity.custom.DisasterTornadoEntity.class,
                mc.player.getBoundingBox().inflate(64.0));

        tornadoShakeIntensity = 0f;
        for (net.ganyusbathwater.oririmod.entity.custom.DisasterTornadoEntity tornado : tornadoes) {
            double dist = mc.player.distanceTo(tornado);
            float radius = tornado.getSuctionRadius() * 1.5f;
            if (dist < radius) {
                float distIntensity = 1.0f - (float) (dist / radius);
                float cfgMult = (float) (double) net.ganyusbathwater.oririmod.config.OririConfig.COMMON.naturalDisasters.tornadoShakeIntensity.get();
                tornadoShakeIntensity = Math.max(tornadoShakeIntensity, distIntensity * distIntensity * 1.4f * cfgMult);
                tornadoTimeBase = tornado.tickCount;
            }

            // Client-side player suction physics (guarantees local player is whirled up and cannot walk through!)
            if (!mc.player.isCreative() && !mc.player.isSpectator() && mc.player.isAlive() && !tornado.isDissipating()) {
                double dx = tornado.getX() - mc.player.getX();
                double dz = tornado.getZ() - mc.player.getZ();
                double distSq = dx * dx + dz * dz;
                float suctionRad = tornado.getSuctionRadius();

                if (distSq <= suctionRad * suctionRad && distSq > 0.05) {
                    double d = Math.sqrt(distSq);
                    double kbThreshold = net.ganyusbathwater.oririmod.config.OririConfig.COMMON.naturalDisasters.tornadoKnockbackResistanceThreshold.get();
                    double kbRes = mc.player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
                    if (kbRes < kbThreshold) {
                        double vulnerability = 1.0 - (kbRes / kbThreshold);
                        double pullFactor = vulnerability * (1.0 - (d / suctionRad));

                        double tx = -dz / d;
                        double tz = dx / d;

                        net.minecraft.world.phys.Vec3 inward = new net.minecraft.world.phys.Vec3(dx / d, 0, dz / d).scale(0.65 * pullFactor);
                        net.minecraft.world.phys.Vec3 swirl = new net.minecraft.world.phys.Vec3(tx, 0, tz).scale(0.80 * pullFactor);

                        double lift = 0.0;
                        if (mc.player.getY() < tornado.getY() + 30.0) {
                            lift = 0.15 + 0.14 * pullFactor;
                        } else if (mc.player.getY() < tornado.getY() + tornado.getFunnelHeight() * 0.75) {
                            lift = 0.08;
                        } else {
                            lift = -0.15;
                        }
                        mc.player.resetFallDistance();

                        mc.player.push(inward.x + swirl.x, lift, inward.z + swirl.z);
                        mc.player.hasImpulse = true;
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles event) {
        if (blackHoleShakeIntensity > 0f) {
            float time = blackHoleTimeBase + (float)event.getPartialTick();
            float shakePitch = (float)(Math.sin(time * 2.5) * Math.cos(time * 1.5)) * 0.7f * blackHoleShakeIntensity;
            float shakeYaw = (float)(Math.cos(time * 3.0) * Math.sin(time * 1.1)) * 0.7f * blackHoleShakeIntensity;
            float shakeRoll = (float)(Math.sin(time * 2.0)) * 0.5f * blackHoleShakeIntensity;
            
            event.setPitch(event.getPitch() + shakePitch);
            event.setYaw(event.getYaw() + shakeYaw);
            event.setRoll(event.getRoll() + shakeRoll);
        }
        
        if (swordShakeIntensity > 0f) {
            float time = swordTimeBase + (float)event.getPartialTick();
            float shakePitch = (float)(Math.sin(time * 5.0) * Math.cos(time * 3.0)) * swordShakeIntensity;
            float shakeYaw = (float)(Math.cos(time * 6.0) * Math.sin(time * 2.5)) * swordShakeIntensity;
            float shakeRoll = (float)(Math.sin(time * 4.0)) * 0.5f * swordShakeIntensity;
            
            event.setPitch(event.getPitch() + shakePitch);
            event.setYaw(event.getYaw() + shakeYaw);
            event.setRoll(event.getRoll() + shakeRoll);
        }

        if (earthquakeShakeIntensity > 0f) {
            float time = earthquakeTimeBase + (float)event.getPartialTick();
            float shakePitch = (float)(Math.sin(time * 3.8) * Math.cos(time * 2.1)) * 0.85f * earthquakeShakeIntensity;
            float shakeYaw = (float)(Math.cos(time * 4.2) * Math.sin(time * 1.7)) * 0.85f * earthquakeShakeIntensity;
            float shakeRoll = (float)(Math.sin(time * 2.8)) * 0.6f * earthquakeShakeIntensity;
            
            event.setPitch(event.getPitch() + shakePitch);
            event.setYaw(event.getYaw() + shakeYaw);
            event.setRoll(event.getRoll() + shakeRoll);
        }

        if (tornadoShakeIntensity > 0f) {
            float time = tornadoTimeBase + (float)event.getPartialTick();
            float shakePitch = (float)(Math.sin(time * 4.5) * Math.cos(time * 2.8)) * 0.9f * tornadoShakeIntensity;
            float shakeYaw = (float)(Math.cos(time * 5.0) * Math.sin(time * 2.2)) * 0.9f * tornadoShakeIntensity;
            float shakeRoll = (float)(Math.sin(time * 3.5)) * 0.65f * tornadoShakeIntensity;
            
            event.setPitch(event.getPitch() + shakePitch);
            event.setYaw(event.getYaw() + shakeYaw);
            event.setRoll(event.getRoll() + shakeRoll);
        }
    }

    @SubscribeEvent
    public static void registerMenuScreens(net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) {
        event.register(
                net.ganyusbathwater.oririmod.block.menu.ModMenuTypes.EQUINOX_TABLE_MENU.get(),
                net.ganyusbathwater.oririmod.client.screen.EquinoxTableScreen::new);
        event.register(
                net.ganyusbathwater.oririmod.block.menu.ModMenuTypes.SOUL_HARVESTER_MENU.get(),
                net.ganyusbathwater.oririmod.client.screen.SoulHarvesterScreen::new);
        event.register(
                net.ganyusbathwater.oririmod.block.menu.ModMenuTypes.SOUL_COLLECTOR_MENU.get(),
                net.ganyusbathwater.oririmod.client.screen.SoulCollectorScreen::new);
    }

    private static net.ganyusbathwater.oririmod.client.render.item.ElementalChoirItemRenderer choirRenderer;

    @SubscribeEvent(receiveCanceled = true)
    public static void onPlayerRenderPre(net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre event) {
        net.minecraft.world.entity.player.Player player = event.getEntity();
        net.minecraft.world.item.ItemStack stack = player.getMainHandItem();
        
        if (!(stack.getItem() instanceof net.ganyusbathwater.oririmod.item.custom.ElementalChoirItem)) {
            return;
        }
        
        if (choirRenderer == null) {
            choirRenderer = new net.ganyusbathwater.oririmod.client.render.item.ElementalChoirItemRenderer();
        }
        
        com.mojang.blaze3d.vertex.PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        
        // At this point, the PoseStack is lag-free and perfectly at the player's feet, with NO rotation applied.
        // We translate it to the torso height (lowered to 0.3 for a better visual offset) and subtract the 0.5 vanilla item centering offset.
        poseStack.translate(-0.5, (player.getBbHeight() * 0.3) - 0.5, -0.5);
        
        net.ganyusbathwater.oririmod.client.render.item.ElementalChoirItemRenderer.currentRenderEntity = player;
        choirRenderer.renderByItem(stack, net.minecraft.world.item.ItemDisplayContext.NONE, poseStack, event.getMultiBufferSource(), event.getPackedLight(), net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        net.ganyusbathwater.oririmod.client.render.item.ElementalChoirItemRenderer.currentRenderEntity = null;
        
        poseStack.popPose();
    }
}

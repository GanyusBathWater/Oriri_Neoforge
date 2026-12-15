package net.ganyusbathwater.oririmod.worldgen.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.ganyusbathwater.oririmod.worldgen.ElderwoodsBiomeSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

import java.util.HashSet;
import java.util.Set;

public class AbyssSpikeFeature extends Feature<AbyssSpikeFeature.AbyssSpikeConfig> {

    private static final ResourceKey<net.minecraft.world.level.biome.Biome> ELYSIAN_ABYSS_KEY =
            ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "elysian_abyss"));
    private static final ResourceKey<net.minecraft.world.level.biome.Biome> SCARLET_CAVES_KEY =
            ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "scarlet_caves"));

    public AbyssSpikeFeature(Codec<AbyssSpikeConfig> codec) {
        super(codec);
    }

    private static boolean isScarletRock(BlockState state) {
        return state.is(ModBlocks.SCARLET_STONE.get())
                || state.is(ModBlocks.SCARLET_DEEPSLATE.get())
                || state.is(ModBlocks.SCARLET_DRIPSTONE_BLOCK.get())
                || state.is(ModBlocks.POINTED_SCARLET_DRIPSTONE.get())
                || state.is(ModBlocks.SCARLET_MOSS.get());
    }

    private static boolean isNaturalCaveRock(BlockState state) {
        return state.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD) && !isScarletRock(state);
    }

    private boolean isReplaceableBySpike(BlockState state) {
        // Only replace air, water, or natural cave stone/deepslate (never structures, trees, moss, or fluids)
        return (state.isAir() || state.is(Blocks.WATER) || isNaturalCaveRock(state))
                && !state.is(Blocks.BEDROCK)
                && !state.is(net.ganyusbathwater.oririmod.fluid.ModFluids.AETHER_BLOCK.get());
    }

    @Override
    public boolean place(FeaturePlaceContext<AbyssSpikeConfig> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource rng = context.random();
        AbyssSpikeConfig config = context.config();

        ElderwoodsBiomeSource ebs = (context.chunkGenerator().getBiomeSource() instanceof ElderwoodsBiomeSource b) ? b : null;

        if (!level.getBiome(origin).is(ELYSIAN_ABYSS_KEY)
                || (ebs != null && ebs.isScarletCaveAt(origin.getX(), origin.getY(), origin.getZ()))) {
            return false;
        }

        // Search for floor/ceiling to anchor to
        boolean foundAnchor = false;
        BlockPos.MutableBlockPos mPos = new BlockPos.MutableBlockPos();
        
        int startY = origin.getY();
        // Scan up to 16 blocks to find the true surface
        for (int y = startY; Math.abs(y - startY) < 16; y += (config.isCeiling() ? 1 : -1)) {
            mPos.set(origin.getX(), y, origin.getZ());
            BlockState state = level.getBlockState(mPos);
            BlockState next = level.getBlockState(mPos.relative(config.isCeiling() ? Direction.UP : Direction.DOWN));

            if ((state.isAir() || state.is(Blocks.WATER)) && isNaturalCaveRock(next)) {
                // Ensure the anchor is a thick natural cave ceiling/floor (at least 3 blocks of solid stone behind it)
                boolean solidBacking = true;
                for (int b = 1; b <= 3; b++) {
                    BlockState back = level.getBlockState(mPos.relative(config.isCeiling() ? Direction.UP : Direction.DOWN, b));
                    if (!isNaturalCaveRock(back)) {
                        solidBacking = false;
                        break;
                    }
                }
                if (solidBacking) {
                    origin = mPos.immutable();
                    foundAnchor = true;
                    break;
                }
            }
        }

        if (!foundAnchor) return false;

        // Re-verify biome at anchored surface so vertical scans never leak into Scarlet Caves or other biomes
        if (!level.getBiome(origin).is(ELYSIAN_ABYSS_KEY)
                || level.getBiome(origin).is(SCARLET_CAVES_KEY)
                || (ebs != null && ebs.isScarletCaveAt(origin.getX(), origin.getY(), origin.getZ()))) {
            return false;
        }

        // Prevent overlapping: check if there's already a spike or obstacle immediately in front of the anchor
        for (int i = 1; i <= 3; i++) {
            BlockPos checkPos = origin.relative(config.isCeiling() ? Direction.DOWN : Direction.UP, i);
            BlockState checkState = level.getBlockState(checkPos);
            if (!checkState.isAir() && !checkState.is(Blocks.WATER) && !checkState.canBeReplaced()) {
                return false; // Area is occupied, abort to prevent overlapping spikes
            }
        }

        // Dimensions
        int height = 4 + rng.nextInt(13); // 4 to 16 blocks tall
        BlockPos tipPos = origin.relative(config.isCeiling() ? Direction.DOWN : Direction.UP, height);
        if (!level.getBiome(tipPos).is(ELYSIAN_ABYSS_KEY)
                || (ebs != null && ebs.isScarletCaveAt(tipPos.getX(), tipPos.getY(), tipPos.getZ()))) {
            return false;
        }
        
        // Scale base radius by height (taller spikes = thicker bases)
        double maxRadius = (height * 0.15) + 1.5; // 4 height -> 2.1; 16 height -> 3.9
        double baseRadius = maxRadius * (0.8 + rng.nextDouble() * 0.4);

        // Keep tilt small relative to the base radius to prevent diagonal stair-stepping disconnects
        double tiltScale = baseRadius * 0.5; 
        double tiltX = (rng.nextDouble() - 0.5) * 2.0 * tiltScale;
        double tiltZ = (rng.nextDouble() - 0.5) * 2.0 * tiltScale;
        
        // Rare chance for the spike tip to be made of ores!
        boolean isOreSpike = rng.nextDouble() < 0.08; // 8% chance
        
        BlockState oreDeepslate = Blocks.DEEPSLATE.defaultBlockState();
        BlockState oreStone = Blocks.STONE.defaultBlockState();
        
        if (isOreSpike) {
            int oreType = rng.nextInt(10);
            switch (oreType) {
                case 0 -> { oreDeepslate = ModBlocks.DEEPSLATE_JADE_ORE.get().defaultBlockState(); oreStone = ModBlocks.JADE_ORE.get().defaultBlockState(); }
                case 1 -> { oreDeepslate = ModBlocks.DEEPSLATE_DRAGON_IRON_ORE.get().defaultBlockState(); oreStone = ModBlocks.DRAGON_IRON_ORE.get().defaultBlockState(); }
                case 2 -> { oreDeepslate = Blocks.DEEPSLATE_IRON_ORE.defaultBlockState(); oreStone = Blocks.IRON_ORE.defaultBlockState(); }
                case 3 -> { oreDeepslate = Blocks.DEEPSLATE_GOLD_ORE.defaultBlockState(); oreStone = Blocks.GOLD_ORE.defaultBlockState(); }
                case 4 -> { oreDeepslate = Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState(); oreStone = Blocks.DIAMOND_ORE.defaultBlockState(); }
                case 5 -> { oreDeepslate = Blocks.DEEPSLATE_REDSTONE_ORE.defaultBlockState(); oreStone = Blocks.REDSTONE_ORE.defaultBlockState(); }
                case 6 -> { oreDeepslate = Blocks.DEEPSLATE_LAPIS_ORE.defaultBlockState(); oreStone = Blocks.LAPIS_ORE.defaultBlockState(); }
                case 7 -> { oreDeepslate = Blocks.DEEPSLATE_COAL_ORE.defaultBlockState(); oreStone = Blocks.COAL_ORE.defaultBlockState(); }
                case 8 -> { oreDeepslate = Blocks.DEEPSLATE_COPPER_ORE.defaultBlockState(); oreStone = Blocks.COPPER_ORE.defaultBlockState(); }
                case 9 -> { oreDeepslate = Blocks.DEEPSLATE_EMERALD_ORE.defaultBlockState(); oreStone = Blocks.EMERALD_ORE.defaultBlockState(); }
            }
        }

        BlockState deepslateBlock = Blocks.DEEPSLATE.defaultBlockState();
        BlockState stoneBlock = Blocks.STONE.defaultBlockState();

        int directionModifier = config.isCeiling() ? -1 : 1;
        int boundingRadius = (int) Math.ceil(baseRadius) + 2;
        int ridges = 3 + rng.nextInt(3); // 3 to 5 ridges per spike for organic fluting

        // Pre-check: abort if the spike volume would intersect any structure, tree, or non-natural block
        for (int i = -5; i < height; i++) {
            int checkY = origin.getY() + (i * directionModifier);
            int checkR = (i < 0) ? (int) Math.ceil(baseRadius) : boundingRadius;
            for (int x = -checkR; x <= checkR; x += Math.max(1, checkR)) {
                for (int z = -checkR; z <= checkR; z += Math.max(1, checkR)) {
                    BlockState s = level.getBlockState(new BlockPos(origin.getX() + x, checkY, origin.getZ() + z));
                    if (!isReplaceableBySpike(s)) {
                        return false;
                    }
                }
            }
            BlockState centerS = level.getBlockState(new BlockPos(origin.getX(), checkY, origin.getZ()));
            if (!isReplaceableBySpike(centerS)) {
                return false;
            }
        }

        // 3. Generate the spike (including a 5-block root in the opposite direction)
        for (int i = -5; i < height; i++) {
            int y = origin.getY() + (i * directionModifier);

            double progress;
            double currentRadius;
            
            if (i < 0) {
                // Taper the root over 5 blocks
                progress = 0.0;
                double baseR = baseRadius;
                double taper = 1.0 - (Math.abs(i) / 5.0); // tapers to 0 at i = -5
                currentRadius = baseR * Math.max(0.0, taper);
            } else {
                progress = (double) i / height;
                currentRadius = baseRadius * (1.0 - Math.pow(progress, 1.5));
            }

            // Continuous center coordinates for smooth translation
            double cx = tiltX * progress;
            double cz = tiltZ * progress;

            for (int x = -boundingRadius; x <= boundingRadius; x++) {
                for (int z = -boundingRadius; z <= boundingRadius; z++) {
                    double dx = x - cx;
                    double dz = z - cz;
                    double dist = Math.sqrt(dx * dx + dz * dz);
                    
                    // Elegant angle-based ridging (2D noise) instead of chaotic 3D noise
                    double angle = Math.atan2(dz, dx);
                    double noise = Math.sin(angle * ridges) * 0.2 * currentRadius;

                    if (dist + noise <= currentRadius) {
                        int worldX = origin.getX() + x;
                        int worldZ = origin.getZ() + z;
                        BlockPos targetPos = new BlockPos(worldX, y, worldZ);
                        
                        BlockState existing = level.getBlockState(targetPos);
                        if (isReplaceableBySpike(existing)) {
                            // If it's an ore spike, the tip (progress >= 0.6) is made of ore
                            boolean useOre = isOreSpike && progress >= 0.6;
                            BlockState baseDeepslate = useOre ? oreDeepslate : deepslateBlock;
                            BlockState baseStone = useOre ? oreStone : stoneBlock;
                            
                            // Deepslate under Y=0, Stone above Y=0
                            BlockState toPlace = (y < 0) ? baseDeepslate : baseStone;
                            
                            // Blend zone between Y=-3 and Y=3
                            if (y >= -3 && y <= 3) {
                                double deepslateChance = (3.0 - y) / 6.0; // 1.0 at -3, 0.0 at 3
                                if (rng.nextDouble() > deepslateChance) {
                                    toPlace = baseStone;
                                } else {
                                    toPlace = baseDeepslate;
                                }
                            }
                            
                            
                            level.setBlock(targetPos, toPlace, 2);
                        }
                    }
                }
            }
        }

        return true;
    }

    public record AbyssSpikeConfig(boolean isCeiling) implements FeatureConfiguration {
        public static final Codec<AbyssSpikeConfig> CODEC = RecordCodecBuilder.create((builder) -> {
            return builder.group(Codec.BOOL.fieldOf("is_ceiling").forGetter(AbyssSpikeConfig::isCeiling)).apply(builder, AbyssSpikeConfig::new);
        });
    }
}

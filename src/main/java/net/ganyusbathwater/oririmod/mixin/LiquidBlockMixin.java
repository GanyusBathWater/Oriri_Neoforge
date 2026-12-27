package net.ganyusbathwater.oririmod.mixin;

import net.ganyusbathwater.oririmod.fluid.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LiquidBlock.class)
public abstract class LiquidBlockMixin {

    @Inject(method = "onPlace", at = @At("TAIL"))
    private void oririmod$onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState,
            boolean movedByPiston, CallbackInfo ci) {
        if (!(level instanceof ServerLevel serverLevel))
            return;
        oririmod$tryFluidMixingConvertTarget(serverLevel, pos);
    }

    @Inject(method = "neighborChanged", at = @At("TAIL"))
    private void oririmod$neighborChanged(BlockState state, Level level, BlockPos pos,
            net.minecraft.world.level.block.Block neighborBlock, BlockPos neighborPos, boolean movedByPiston,
            CallbackInfo ci) {
        if (!(level instanceof ServerLevel serverLevel))
            return;
        oririmod$tryFluidMixingConvertTarget(serverLevel, pos);
        oririmod$tryFluidMixingConvertTarget(serverLevel, neighborPos);
    }

    @Unique
    private static void oririmod$tryFluidMixingConvertTarget(ServerLevel level, BlockPos pos) {
        FluidState fsHere = level.getFluidState(pos);
        Fluid here = fsHere.getType();
        if (here == Fluids.EMPTY)
            return;

        boolean hereAether = (here == ModFluids.AETHER_SOURCE.get() || here == ModFluids.AETHER_FLOWING.get());
        boolean hereBloodWater = (here == ModFluids.BLOOD_WATER_SOURCE.get()
                || here == ModFluids.BLOOD_WATER_FLOWING.get());
        boolean hereScarletPus = (here == ModFluids.SCARLET_PUS_SOURCE.get()
                || here == ModFluids.SCARLET_PUS_FLOWING.get());
        boolean hereWater = (here == Fluids.WATER || here == Fluids.FLOWING_WATER);
        boolean hereLava = (here == Fluids.LAVA || here == Fluids.FLOWING_LAVA);

        for (Direction dir : Direction.values()) {
            BlockPos otherPos = pos.relative(dir);

            FluidState fsOther = level.getFluidState(otherPos);
            Fluid other = fsOther.getType();
            if (other == Fluids.EMPTY)
                continue;

            boolean otherAether = (other == ModFluids.AETHER_SOURCE.get() || other == ModFluids.AETHER_FLOWING.get());
            boolean otherBloodWater = (other == ModFluids.BLOOD_WATER_SOURCE.get()
                    || other == ModFluids.BLOOD_WATER_FLOWING.get());
            boolean otherScarletPus = (other == ModFluids.SCARLET_PUS_SOURCE.get()
                    || other == ModFluids.SCARLET_PUS_FLOWING.get());
            boolean otherWater = (other == Fluids.WATER || other == Fluids.FLOWING_WATER);
            boolean otherLava = (other == Fluids.LAVA || other == Fluids.FLOWING_LAVA);

            // ------ SPECIFIC MIXING RULES ------
            // When Aether is involved
            if (hereAether && otherWater) {
                level.setBlock(otherPos, Blocks.BLACKSTONE.defaultBlockState(), 3);
                level.levelEvent(1501, otherPos, 0);
                return;
            }
            if (otherAether && hereWater) {
                level.setBlock(pos, Blocks.BLACKSTONE.defaultBlockState(), 3);
                level.levelEvent(1501, pos, 0);
                return;
            }
            if (hereAether && otherLava) {
                level.setBlock(otherPos, Blocks.COBBLESTONE.defaultBlockState(), 3);
                level.levelEvent(1501, otherPos, 0);
                return;
            }
            if (otherAether && hereLava) {
                level.setBlock(pos, Blocks.COBBLESTONE.defaultBlockState(), 3);
                level.levelEvent(1501, pos, 0);
                return;
            }

            // When Blood Water + Scarlet Pus meet -> Blood Sludge
            if (hereBloodWater && otherScarletPus) {
                level.setBlock(otherPos,
                        net.ganyusbathwater.oririmod.block.ModBlocks.BLOOD_SLUDGE.get().defaultBlockState(), 3);
                level.levelEvent(1501, otherPos, 0);
                return;
            }
            if (otherBloodWater && hereScarletPus) {
                level.setBlock(pos,
                        net.ganyusbathwater.oririmod.block.ModBlocks.BLOOD_SLUDGE.get().defaultBlockState(), 3);
                level.levelEvent(1501, pos, 0);
                return;
            }

            // When Blood Water is involved
            if (hereBloodWater && otherLava) {
                if (dir == Direction.UP) {
                    BlockState scarletStone = net.ganyusbathwater.oririmod.block.ModBlocks.SCARLET_STONE.get().defaultBlockState();
                    level.setBlock(pos, net.neoforged.neoforge.event.EventHooks.fireFluidPlaceBlockEvent(level, pos, otherPos, scarletStone), 3);
                    level.levelEvent(1501, pos, 0);
                } else {
                    BlockState result = fsOther.isSource()
                            ? Blocks.OBSIDIAN.defaultBlockState()
                            : net.ganyusbathwater.oririmod.block.ModBlocks.COBBLED_SCARLET_DEEPSLATE.get().defaultBlockState();
                    level.setBlock(otherPos, net.neoforged.neoforge.event.EventHooks.fireFluidPlaceBlockEvent(level, otherPos, pos, result), 3);
                    level.levelEvent(1501, otherPos, 0);
                }
                return;
            }
            if (otherBloodWater && hereLava) {
                if (dir == Direction.DOWN) {
                    BlockState scarletStone = net.ganyusbathwater.oririmod.block.ModBlocks.SCARLET_STONE.get().defaultBlockState();
                    level.setBlock(otherPos, net.neoforged.neoforge.event.EventHooks.fireFluidPlaceBlockEvent(level, otherPos, pos, scarletStone), 3);
                    level.levelEvent(1501, otherPos, 0);
                } else {
                    BlockState result = fsHere.isSource()
                            ? Blocks.OBSIDIAN.defaultBlockState()
                            : net.ganyusbathwater.oririmod.block.ModBlocks.COBBLED_SCARLET_DEEPSLATE.get().defaultBlockState();
                    level.setBlock(pos, net.neoforged.neoforge.event.EventHooks.fireFluidPlaceBlockEvent(level, pos, otherPos, result), 3);
                    level.levelEvent(1501, pos, 0);
                }
                return;
            }
            if (hereBloodWater && otherWater) {
                level.setBlock(otherPos,
                        net.ganyusbathwater.oririmod.block.ModBlocks.BLOOD_SLUDGE.get().defaultBlockState(), 3);
                level.levelEvent(1501, otherPos, 0);
                return;
            }
            if (otherBloodWater && hereWater) {
                level.setBlock(pos, net.ganyusbathwater.oririmod.block.ModBlocks.BLOOD_SLUDGE.get().defaultBlockState(),
                        3);
                level.levelEvent(1501, pos, 0);
                return;
            }
            if (hereBloodWater && otherAether) {
                level.setBlock(otherPos, Blocks.BLACKSTONE.defaultBlockState(), 3);
                level.levelEvent(1501, otherPos, 0);
                return;
            }
            if (otherBloodWater && hereAether) {
                level.setBlock(pos, Blocks.BLACKSTONE.defaultBlockState(), 3);
                level.levelEvent(1501, pos, 0);
                return;
            }

            // When Scarlet Pus is involved
            if (hereScarletPus && otherLava) {
                if (dir == Direction.UP) {
                    BlockState scarletStone = net.ganyusbathwater.oririmod.block.ModBlocks.SCARLET_STONE.get().defaultBlockState();
                    level.setBlock(pos, net.neoforged.neoforge.event.EventHooks.fireFluidPlaceBlockEvent(level, pos, otherPos, scarletStone), 3);
                    level.levelEvent(1501, pos, 0);
                } else {
                    BlockState result = fsOther.isSource()
                            ? Blocks.OBSIDIAN.defaultBlockState()
                            : net.ganyusbathwater.oririmod.block.ModBlocks.COBBLED_SCARLET_DEEPSLATE.get().defaultBlockState();
                    level.setBlock(otherPos, net.neoforged.neoforge.event.EventHooks.fireFluidPlaceBlockEvent(level, otherPos, pos, result), 3);
                    level.levelEvent(1501, otherPos, 0);
                }
                return;
            }
            if (otherScarletPus && hereLava) {
                if (dir == Direction.DOWN) {
                    BlockState scarletStone = net.ganyusbathwater.oririmod.block.ModBlocks.SCARLET_STONE.get().defaultBlockState();
                    level.setBlock(otherPos, net.neoforged.neoforge.event.EventHooks.fireFluidPlaceBlockEvent(level, otherPos, pos, scarletStone), 3);
                    level.levelEvent(1501, otherPos, 0);
                } else {
                    BlockState result = fsHere.isSource()
                            ? Blocks.OBSIDIAN.defaultBlockState()
                            : net.ganyusbathwater.oririmod.block.ModBlocks.COBBLED_SCARLET_DEEPSLATE.get().defaultBlockState();
                    level.setBlock(pos, net.neoforged.neoforge.event.EventHooks.fireFluidPlaceBlockEvent(level, pos, otherPos, result), 3);
                    level.levelEvent(1501, pos, 0);
                }
                return;
            }
            if (hereScarletPus && otherWater) {
                level.setBlock(otherPos,
                        net.ganyusbathwater.oririmod.block.ModBlocks.PUS_SLUDGE.get().defaultBlockState(), 3);
                level.levelEvent(1501, otherPos, 0);
                return;
            }
            if (otherScarletPus && hereWater) {
                level.setBlock(pos,
                        net.ganyusbathwater.oririmod.block.ModBlocks.PUS_SLUDGE.get().defaultBlockState(), 3);
                level.levelEvent(1501, pos, 0);
                return;
            }
            if (hereScarletPus && otherAether) {
                level.setBlock(otherPos, Blocks.BLACKSTONE.defaultBlockState(), 3);
                level.levelEvent(1501, otherPos, 0);
                return;
            }
            if (otherScarletPus && hereAether) {
                level.setBlock(pos, Blocks.BLACKSTONE.defaultBlockState(), 3);
                level.levelEvent(1501, pos, 0);
                return;
            }

            // ------ FAILSAFE RULES FOR UNKNOWN FLUIDS ------
            boolean otherKnown = otherWater || otherLava || otherBloodWater || otherAether || otherScarletPus;
            boolean hereKnown = hereWater || hereLava || hereBloodWater || hereAether || hereScarletPus;

            if (hereAether && !otherKnown) {
                level.setBlock(otherPos, Blocks.COBBLESTONE.defaultBlockState(), 3);
                level.levelEvent(1501, otherPos, 0);
                return;
            }
            if (hereBloodWater && !otherKnown) {
                FluidType type = other.getFluidType();
                if (other.is(net.minecraft.tags.FluidTags.WATER) || type.getTemperature() <= 500) {
                    level.setBlock(otherPos,
                            net.ganyusbathwater.oririmod.block.ModBlocks.BLOOD_SLUDGE.get().defaultBlockState(), 3);
                    level.levelEvent(1501, otherPos, 0);
                    return;
                } else if (other.is(net.minecraft.tags.FluidTags.LAVA) || type.getTemperature() > 500) {
                    level.setBlock(otherPos, Blocks.COBBLESTONE.defaultBlockState(), 3);
                    level.levelEvent(1501, otherPos, 0);
                    return;
                }
            }
            if (hereScarletPus && !otherKnown) {
                FluidType type = other.getFluidType();
                if (other.is(net.minecraft.tags.FluidTags.WATER) || type.getTemperature() <= 500) {
                    level.setBlock(otherPos,
                            net.ganyusbathwater.oririmod.block.ModBlocks.PUS_SLUDGE.get().defaultBlockState(), 3);
                    level.levelEvent(1501, otherPos, 0);
                    return;
                } else if (other.is(net.minecraft.tags.FluidTags.LAVA) || type.getTemperature() > 500) {
                    level.setBlock(otherPos, Blocks.COBBLESTONE.defaultBlockState(), 3);
                    level.levelEvent(1501, otherPos, 0);
                    return;
                }
            }

            if (otherAether && !hereKnown) {
                level.setBlock(pos, Blocks.COBBLESTONE.defaultBlockState(), 3);
                level.levelEvent(1501, pos, 0);
                return;
            }
            if (otherBloodWater && !hereKnown) {
                FluidType type = here.getFluidType();
                if (here.is(net.minecraft.tags.FluidTags.WATER) || type.getTemperature() <= 500) {
                    level.setBlock(pos,
                            net.ganyusbathwater.oririmod.block.ModBlocks.BLOOD_SLUDGE.get().defaultBlockState(), 3);
                    level.levelEvent(1501, pos, 0);
                    return;
                } else if (here.is(net.minecraft.tags.FluidTags.LAVA) || type.getTemperature() > 500) {
                    level.setBlock(pos, Blocks.COBBLESTONE.defaultBlockState(), 3);
                    level.levelEvent(1501, pos, 0);
                    return;
                }
            }
            if (otherScarletPus && !hereKnown) {
                FluidType type = here.getFluidType();
                if (here.is(net.minecraft.tags.FluidTags.WATER) || type.getTemperature() <= 500) {
                    level.setBlock(pos,
                            net.ganyusbathwater.oririmod.block.ModBlocks.PUS_SLUDGE.get().defaultBlockState(), 3);
                    level.levelEvent(1501, pos, 0);
                    return;
                } else if (here.is(net.minecraft.tags.FluidTags.LAVA) || type.getTemperature() > 500) {
                    level.setBlock(pos, Blocks.COBBLESTONE.defaultBlockState(), 3);
                    level.levelEvent(1501, pos, 0);
                    return;
                }
            }
        }
    }
}

package net.ganyusbathwater.oririmod.block.custom;

import net.ganyusbathwater.oririmod.fluid.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

/**
 * Shared hydration check for Flesh Stone, Necrotic Flesh Stone, and Sepsis Ore Block.
 * A block is hydrated if Scarlet Pus or Blood Water exists within 4 blocks horizontally
 * (matching vanilla farmland) and within [-2, +2] vertically.
 */
public final class FleshHydrationHelper {

    public static final int HORIZONTAL_RADIUS = 4;
    public static final int VERTICAL_RADIUS = 2;

    private FleshHydrationHelper() {
    }

    public static boolean isHydrated(LevelReader level, BlockPos pos) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dy = -VERTICAL_RADIUS; dy <= VERTICAL_RADIUS; dy++) {
            for (int dx = -HORIZONTAL_RADIUS; dx <= HORIZONTAL_RADIUS; dx++) {
                for (int dz = -HORIZONTAL_RADIUS; dz <= HORIZONTAL_RADIUS; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    cursor.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    if (isScarletFluid(level.getFluidState(cursor))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static boolean isScarletFluid(FluidState fs) {
        if (fs.isEmpty()) {
            return false;
        }
        Fluid f = fs.getType();
        return f == ModFluids.SCARLET_PUS_SOURCE.get()
                || f == ModFluids.SCARLET_PUS_FLOWING.get()
                || f == ModFluids.BLOOD_WATER_SOURCE.get()
                || f == ModFluids.BLOOD_WATER_FLOWING.get();
    }
}

package net.ganyusbathwater.oririmod.block.custom;

import net.ganyusbathwater.oririmod.fluid.ModFluids;
import net.ganyusbathwater.oririmod.scarlet.AbscessCoreSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

/**
 * Shared Hybrid life-support check for Flesh Stone, Necrotic Flesh Stone, and Sepsis Ore Block:
 * 1) Living Core: while inside an Abscess Cave pocket whose central Abscess Heart miniboss is alive,
 *    the entire biome pocket stays lush living Flesh Stone & viable Sepsis Ore.
 * 2) Local Liquid Hydration: Scarlet Pus or Blood Water within 4 blocks horizontally and [-2, +2] vertically
 *    also keeps Flesh Stone & Sepsis Ore alive (and rehydrates Necrotic Flesh Stone), even after the Core
 *    dies or when built by players outside Abscess Caves.
 */
public final class FleshHydrationHelper {

    public static final int HORIZONTAL_RADIUS = 4;
    public static final int VERTICAL_RADIUS = 2;

    private FleshHydrationHelper() {
    }

    /**
     * Hybrid sustainability check: returns true if sustained by a living Abscess Heart Core OR local Scarlet liquid.
     */
    public static boolean isSustained(LevelReader level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel
                && AbscessCoreSavedData.isSustainedByLivingCore(serverLevel, pos)) {
            return true;
        }
        return isHydrated(level, pos);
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

package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.block.entity.ForcefieldEmitterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Colossal super-crater carver variant created for Paleborn Retribution (e.g. radius 80 / 160-block diameter).
 *
 * <h2>Upgrades over {@link CraterWorkerEntity}</h2>
 * <ul>
 *   <li><b>Equal-area shell progression</b> ({@code r * sqrt(tick / maxTicks)}) + loaded-chunk guard
 *       so outer shells never spike MSPT or force-load chunks even at an 80-block radius.</li>
 *   <li><b>Cascade-free block updates</b> ({@code UPDATE_KNOWN_SHAPE | UPDATE_SUPPRESS_DROPS}).</li>
 *   <li><b>Molten aftermath:</b> pools sealed lava pockets in the deepest central caldera
 *       and scatters organic glowing {@link Blocks#MAGMA_BLOCK} veins across the crater floor and walls.</li>
 *   <li>Respects {@code mobGriefing}, dungeon protection, and {@link ForcefieldEmitterBlockEntity} shields
 *       while rendering the towering mushroom cloud &amp; volumetric ash smoke!</li>
 * </ul>
 */
public class MoltenCraterWorkerEntity extends CraterWorkerEntity {

    private static final int FAST_CARVE_FLAGS =
            Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_KNOWN_SHAPE;

    public MoltenCraterWorkerEntity(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    public void tick() {
        int carveTicks = getMaxTicks();
        int lifeTime = carveTicks + 140;

        if (this.tickCount > lifeTime) {
            if (!this.level().isClientSide()) {
                this.discard();
            }
            return;
        }

        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();
        this.firstTick = false;

        if (!this.level().isClientSide() && this.tickCount >= 1 && this.tickCount <= carveTicks) {
            carveMoltenCraterShell();
        }
    }

    private void carveMoltenCraterShell() {
        Level level = this.level();
        int r = getRadius();
        int max = Math.max(1, getMaxTicks());
        BlockPos center = this.blockPosition();

        // Respect mobGriefing, dungeon protection, and overlapping Protective Forcefield Emitters
        if (!ForcefieldEmitterBlockEntity.canDestroyBlocksInArea(level, center, r)) {
            return;
        }

        // Equal-area radial progression: pi * (currR^2 - prevR^2) is constant every tick!
        double prevFrac = Math.sqrt((double) (this.tickCount - 1) / max);
        double currFrac = Math.sqrt((double) this.tickCount / max);
        double prevR = prevFrac * r;
        double currR = currFrac * r;

        int boxMax = (int) Math.ceil(currR);
        int boxMin = -boxMax;

        // Lava pockets in the deepest central caldera basin
        int lavaSurfaceY = center.getY() - (int) Math.round(r * 0.68);
        double lavaZoneRadius = r * 0.24;

        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();

        for (int x = boxMin; x <= boxMax; x++) {
            for (int z = boxMin; z <= boxMax; z++) {
                double dist = Math.sqrt((double) x * x + (double) z * z);
                boolean includeCenter = (this.tickCount == 1 && dist == 0.0);
                if (!includeCenter && (dist <= prevR || dist > currR)) {
                    continue;
                }

                int wx = center.getX() + x;
                int wz = center.getZ() + z;
                mpos.set(wx, center.getY(), wz);

                // Never force-load unloaded rim chunks or breach an active Protective Emitter
                if (!level.hasChunkAt(mpos) || ForcefieldEmitterBlockEntity.isProtectionNearby(level, mpos)) {
                    continue;
                }

                // Wide, dramatic apocalyptic caldera bowl (~0.78 depth-to-radius ratio so even Y=64 plains don't hit void prematurely)
                double depthRatio = 0.78;
                int maxDepth = (int) Math.round(Math.sqrt(Math.max(0.0, (double) r * r - (double) x * x - (double) z * z)) * depthRatio);
                int topY = Math.min(level.getMaxBuildHeight() - 1, center.getY() + Math.min(r, 48));
                int bottomY = Math.max(level.getMinBuildHeight() + 2, center.getY() - maxDepth);

                int lowestCarvedY = Integer.MAX_VALUE;

                for (int y = topY; y >= bottomY; y--) {
                    double dy = (y > center.getY()) ? 0.0 : (center.getY() - y) / depthRatio;
                    double dist3D = Math.sqrt((double) x * x + dy * dy + (double) z * z);

                    if (dist3D > r * 0.58) {
                        double nx = wx * 0.36;
                        double ny = y * 0.44;
                        double nz = wz * 0.36;
                        double noise = (Math.sin(nx) * Math.cos(ny)
                                + Math.sin(nz) * Math.cos(nx)
                                + Math.sin(ny) * Math.cos(nz)) * 3.2;
                        noise += (Math.sin(nx * 1.6) + Math.sin(ny * 1.7) + Math.sin(nz * 1.6)) * 1.1;
                        if (dist3D + noise > r) {
                            continue;
                        }
                    }

                    mpos.set(wx, y, wz);
                    BlockState state = level.getBlockState(mpos);
                    if (!state.isAir() && state.getDestroySpeed(level, mpos) >= 0
                            && state.getBlock().getExplosionResistance() < 1200f) {
                        level.setBlock(mpos, Blocks.AIR.defaultBlockState(), FAST_CARVE_FLAGS);
                        if (y < lowestCarvedY) {
                            lowestCarvedY = y;
                        }
                    } else if (state.isAir() && y <= center.getY() && y < lowestCarvedY) {
                        lowestCarvedY = y;
                    }
                }

                // Dress the newly exposed crater floor with scattered Magma veins & bottom Lava pockets
                if (lowestCarvedY == Integer.MAX_VALUE || dist > r * 0.92) {
                    continue;
                }

                double patchNoise = Math.sin(wx * 0.27) * Math.cos(wz * 0.25)
                        + 0.55 * Math.sin((wx + wz) * 0.58)
                        + 0.30 * Math.cos((wx - wz) * 0.83);

                // 1. Small molten lava pockets pooled in the deepest central caldera floor
                if (dist <= lavaZoneRadius && lowestCarvedY <= lavaSurfaceY && patchNoise > 0.12) {
                    // Seal floor & sides underneath with magma so lava stays contained cleanly
                    mpos.set(wx, lowestCarvedY - 1, wz);
                    BlockState under = level.getBlockState(mpos);
                    if (under.getDestroySpeed(level, mpos) >= 0 && under.getBlock().getExplosionResistance() < 1200f) {
                        level.setBlock(mpos, Blocks.MAGMA_BLOCK.defaultBlockState(), FAST_CARVE_FLAGS);
                    }
                    mpos.set(wx, lowestCarvedY, wz);
                    level.setBlock(mpos, Blocks.LAVA.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
                    continue;
                }

                // 2. Glowing veins & flecks of Magma Block across the scorched crater floor and walls
                double radialFactor = 1.0 - (dist / (r * 0.92));
                double magmaThreshold = 0.88 - 0.58 * radialFactor;
                if (patchNoise > magmaThreshold) {
                    mpos.set(wx, lowestCarvedY - 1, wz);
                    BlockState floorState = level.getBlockState(mpos);
                    if (!floorState.isAir() && floorState.getDestroySpeed(level, mpos) >= 0
                            && floorState.getBlock().getExplosionResistance() < 1200f) {
                        level.setBlock(mpos, Blocks.MAGMA_BLOCK.defaultBlockState(), FAST_CARVE_FLAGS);
                    }
                }
            }
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distSq) {
        return distSq < 512.0 * 512.0;
    }
}

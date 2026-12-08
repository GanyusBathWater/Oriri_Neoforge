package net.ganyusbathwater.oririmod.entity.custom;

import net.ganyusbathwater.oririmod.block.entity.ForcefieldEmitterBlockEntity;
import net.ganyusbathwater.oririmod.util.CataclysmChunkTicketHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Colossal super-crater carver variant created for Paleborn Retribution (radius 80 / 160-block diameter).
 *
 * <h2>High-FPS &amp; Low-Render-Distance Upgrades</h2>
 * <ul>
 *   <li><b>3-Tick Batched Equal-Area Shells:</b> Carves once every 3 ticks (36 shells over 108 ticks)
 *       instead of every single tick, cutting client chunk-section remesh &amp; Iris shadow-map rebuild
 *       frequency by ~67% while {@code CraterFogClientManager} shrouds the crater in thick ash fog!</li>
 *   <li><b>Dynamic Chunk Ticketing:</b> Uses {@link CataclysmChunkTicketHelper} so 100% of the 160-block
 *       caldera carves consistently even when the player has a tiny render/simulation distance.</li>
 *   <li><b>Molten Aftermath:</b> Leaves glowing {@link Blocks#MAGMA_BLOCK} veins across the floor/walls
 *       and sealed {@link Blocks#LAVA} pockets at the bottom of the central caldera.</li>
 * </ul>
 */
public class MoltenCraterWorkerEntity extends CraterWorkerEntity {

    private static final int FAST_CARVE_FLAGS =
            Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_KNOWN_SHAPE;
    private static final int SHELL_STEP_TICKS = 3;

    private final java.util.Set<Long> moltenCarvedChunks = new java.util.HashSet<>();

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
            // Carve in 3-tick batched shells so each chunk section remeshes 3x less often on the client!
            if (this.tickCount % SHELL_STEP_TICKS == 1 || this.tickCount == carveTicks) {
                carveMoltenCraterBatch(carveTicks);
            }
            if (this.tickCount == carveTicks && this.level() instanceof ServerLevel sl) {
                resyncCarvedChunks(sl, this.moltenCarvedChunks);
            }
        }
    }

    private void carveMoltenCraterBatch(int max) {
        Level level = this.level();
        if (!(level instanceof ServerLevel sl)) return;

        int r = getRadius();
        BlockPos center = this.blockPosition();

        if (!ForcefieldEmitterBlockEntity.canDestroyBlocksInArea(sl, center, r)) {
            return;
        }

        int batchStartTick = Math.max(0, this.tickCount - 1);
        int batchEndTick = Math.min(max, batchStartTick + SHELL_STEP_TICKS);

        double prevR = Math.sqrt((double) batchStartTick / max) * r;
        double currR = Math.sqrt((double) batchEndTick / max) * r;

        // Keep all chunks in this shell + next shell loaded & ticking even on tiny render distances!
        CataclysmChunkTicketHelper.keepCraterShellEntityTicking(sl, center, prevR, Math.min(r, currR + 18.0));

        int boxMax = (int) Math.ceil(currR);
        int boxMin = -boxMax;

        int lavaSurfaceY = center.getY() - (int) Math.round(r * 0.68);
        double lavaZoneRadius = r * 0.24;
        double depthRatio = 0.78;

        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();

        for (int x = boxMin; x <= boxMax; x++) {
            for (int z = boxMin; z <= boxMax; z++) {
                double dist = Math.sqrt((double) x * x + (double) z * z);
                boolean includeCenter = (batchStartTick == 0 && dist == 0.0);
                if (!includeCenter && (dist <= prevR || dist > currR)) {
                    continue;
                }

                int wx = center.getX() + x;
                int wz = center.getZ() + z;
                // Force chunk load synchronously via getChunk(cx, cz) only within ticketed crater bounds
                int cx = wx >> 4;
                int cz = wz >> 4;
                sl.getChunk(cx, cz);
                this.moltenCarvedChunks.add(net.minecraft.world.level.ChunkPos.asLong(cx, cz));

                int maxDepth = (int) Math.round(Math.sqrt(Math.max(0.0, (double) r * r - (double) x * x - (double) z * z)) * depthRatio);
                int topY = Math.min(sl.getMaxBuildHeight() - 1, center.getY() + Math.min(r, 44));
                int bottomY = Math.max(sl.getMinBuildHeight() + 2, center.getY() - maxDepth);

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
                    if (ForcefieldEmitterBlockEntity.isProtectionNearby(sl, mpos)) {
                        continue;
                    }
                    BlockState state = sl.getBlockState(mpos);
                    if (!state.isAir() && state.getDestroySpeed(sl, mpos) >= 0
                            && state.getBlock().getExplosionResistance() < 1200f) {
                        sl.setBlock(mpos, Blocks.AIR.defaultBlockState(), FAST_CARVE_FLAGS);
                        if (y < lowestCarvedY) {
                            lowestCarvedY = y;
                        }
                    } else if (state.isAir() && y <= center.getY() && y < lowestCarvedY) {
                        lowestCarvedY = y;
                    }
                }

                if (lowestCarvedY == Integer.MAX_VALUE || dist > r * 0.92) {
                    continue;
                }

                double patchNoise = Math.sin(wx * 0.27) * Math.cos(wz * 0.25)
                        + 0.55 * Math.sin((wx + wz) * 0.58)
                        + 0.30 * Math.cos((wx - wz) * 0.83);

                // 1. Sealed molten lava pockets at the bottom of the central caldera
                if (dist <= lavaZoneRadius && lowestCarvedY <= lavaSurfaceY && patchNoise > 0.12) {
                    mpos.set(wx, lowestCarvedY - 1, wz);
                    if (!ForcefieldEmitterBlockEntity.isProtectionNearby(sl, mpos)) {
                        BlockState under = sl.getBlockState(mpos);
                        if (under.getDestroySpeed(sl, mpos) >= 0 && under.getBlock().getExplosionResistance() < 1200f) {
                            sl.setBlock(mpos, Blocks.MAGMA_BLOCK.defaultBlockState(), FAST_CARVE_FLAGS);
                        }
                    }
                    mpos.set(wx, lowestCarvedY, wz);
                    if (!ForcefieldEmitterBlockEntity.isProtectionNearby(sl, mpos)) {
                        sl.setBlock(mpos, Blocks.LAVA.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
                    }
                    continue;
                }

                // 2. Scattered glowing Magma Block veins across the crater floor and walls
                double radialFactor = 1.0 - (dist / (r * 0.92));
                double magmaThreshold = 0.88 - 0.58 * radialFactor;
                if (patchNoise > magmaThreshold) {
                    mpos.set(wx, lowestCarvedY - 1, wz);
                    if (!ForcefieldEmitterBlockEntity.isProtectionNearby(sl, mpos)) {
                        BlockState floorState = sl.getBlockState(mpos);
                        if (!floorState.isAir() && floorState.getDestroySpeed(sl, mpos) >= 0
                                && floorState.getBlock().getExplosionResistance() < 1200f) {
                            sl.setBlock(mpos, Blocks.MAGMA_BLOCK.defaultBlockState(), FAST_CARVE_FLAGS);
                        }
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

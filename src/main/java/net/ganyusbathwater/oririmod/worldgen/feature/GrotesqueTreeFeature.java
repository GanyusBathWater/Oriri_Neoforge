package net.ganyusbathwater.oririmod.worldgen.feature;

import com.mojang.serialization.Codec;
import net.ganyusbathwater.oririmod.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Grotesque Tree Feature (~9 blocks tall):
 * Generates on exposed, open-to-sky Flesh Stone / Necrotic Flesh Stone surfaces where Abscess Caves
 * breach onto the surface.
 * - Stem & twisted branches: Bone Blocks (with splayed rib-like roots at the base).
 * - Canopy / leaves: Clotted, organic lumps of Blood Sludge.
 * - Vines: Hanging strands of Purulent Membrane + glowing Pus Veins clinging to bones & sludge.
 */
public class GrotesqueTreeFeature extends Feature<NoneFeatureConfiguration> {

    private static final Direction[] HORIZONTAL = new Direction[]{
            Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST
    };

    public GrotesqueTreeFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();

        Block fleshStone = ModBlocks.FLESH_STONE.get();
        Block necroticStone = ModBlocks.NECROTIC_FLESH_STONE.get();

        // Walk cleanly down/up a few blocks in case heightmap landed on an overhang or slightly above an open crater floor
        BlockPos basePos = findOpenFleshGround(level, origin, fleshStone, necroticStone);
        if (basePos == null) {
            return false;
        }

        // Must be open to the surface sky (only spawns where Abscess Caves open onto the surface!)
        if (!hasOpenSkyAbove(level, basePos, 12)) {
            return false;
        }

        // Keep grotesque trees nicely spaced so they form eerie groves rather than clumping into walls
        if (hasNearbyBoneTrunk(level, basePos, 6)) {
            return false;
        }

        return buildGrotesqueTree(level, random, basePos);
    }

    private static BlockPos findOpenFleshGround(WorldGenLevel level, BlockPos origin, Block fleshStone, Block necroticStone) {
        BlockPos.MutableBlockPos cursor = origin.mutable();
        // First ensure we start in air
        if (!level.getBlockState(cursor).isAir()) {
            for (int up = 1; up <= 4; up++) {
                cursor.set(origin.getX(), origin.getY() + up, origin.getZ());
                if (level.getBlockState(cursor).isAir()) {
                    break;
                }
            }
            if (!level.getBlockState(cursor).isAir()) {
                return null;
            }
        }
        // Walk downward to solid ground (handles deep open Abscess sinkholes too)
        for (int down = 0; down <= 24; down++) {
            BlockPos below = cursor.below();
            BlockState belowState = level.getBlockState(below);
            if (!belowState.isAir()) {
                if (belowState.is(fleshStone) || belowState.is(necroticStone)) {
                    return cursor.immutable();
                }
                return null;
            }
            cursor.move(Direction.DOWN);
        }
        return null;
    }

    private static boolean hasOpenSkyAbove(WorldGenLevel level, BlockPos basePos, int minHeadroom) {
        int maxY = Math.min(level.getMaxBuildHeight() - 1, basePos.getY() + 64);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(basePos.getX(), basePos.getY(), basePos.getZ());
        for (int y = basePos.getY(); y <= maxY; y++) {
            p.setY(y);
            BlockState s = level.getBlockState(p);
            if (!s.isAir()) {
                return false;
            }
            if (y == basePos.getY() + minHeadroom && level.canSeeSky(p)) {
                return true;
            }
        }
        return true;
    }

    private static boolean hasNearbyBoneTrunk(WorldGenLevel level, BlockPos basePos, int radius) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx == 0 && dz == 0) continue;
                for (int dy = -2; dy <= 4; dy++) {
                    p.set(basePos.getX() + dx, basePos.getY() + dy, basePos.getZ() + dz);
                    if (level.getBlockState(p).is(Blocks.BONE_BLOCK)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static boolean buildGrotesqueTree(WorldGenLevel level, RandomSource random, BlockPos basePos) {
        BlockState boneY = Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState boneX = Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState boneZ = Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        BlockState bloodSludge = ModBlocks.BLOOD_SLUDGE.get().defaultBlockState();
        BlockState membraneBase = ModBlocks.PURULENT_MEMBRANE.get().defaultBlockState();
        BlockState pusVeinsBase = ModBlocks.PUS_VEINS.get().defaultBlockState();

        // Total height ~8-10 blocks (centered right around 9 blocks!)
        int trunkHeight = 6 + random.nextInt(3); // 6..8 block tall bone stem, +2..3 canopy crown = ~8..10 blocks total
        int bendY = 3 + random.nextInt(2);
        Direction bendDir = HORIZONTAL[random.nextInt(HORIZONTAL.length)];

        Set<BlockPos> boneBlocks = new HashSet<>();
        Set<BlockPos> sludgeBlocks = new HashSet<>();
        List<BlockPos> branchTips = new ArrayList<>();

        // 1. Splayed skeletal rib-roots anchoring the bone stem into the fleshy floor
        for (Direction dir : HORIZONTAL) {
            if (random.nextFloat() < 0.65F) {
                BlockPos rootPos = basePos.relative(dir);
                BlockState rootFloor = level.getBlockState(rootPos.below());
                if (canReplace(level, rootPos) && !rootFloor.isAir()) {
                    BlockState rootBone = (dir.getAxis() == Direction.Axis.X) ? boneX : boneZ;
                    level.setBlock(rootPos, rootBone, 2);
                    boneBlocks.add(rootPos);
                }
            }
        }

        // 2. Twisted Bone Block stem
        BlockPos cur = basePos;
        for (int y = 0; y < trunkHeight; y++) {
            if (y == bendY) {
                BlockPos shifted = cur.relative(bendDir);
                if (canReplace(level, shifted)) {
                    // Place diagonal bone knuckle so the crook connects solidly
                    level.setBlock(cur, (bendDir.getAxis() == Direction.Axis.X) ? boneX : boneZ, 2);
                    boneBlocks.add(cur);
                    cur = shifted;
                }
            }
            if (canReplace(level, cur)) {
                level.setBlock(cur, boneY, 2);
                boneBlocks.add(cur);
            }
            cur = cur.above();
        }
        BlockPos crownCenter = cur.below();
        branchTips.add(crownCenter.above());

        // 3. 2-3 crooked skeletal upper branches reaching outward
        int branchCount = 2 + random.nextInt(2);
        int startDirIdx = random.nextInt(4);
        for (int b = 0; b < branchCount; b++) {
            Direction bDir = HORIZONTAL[(startDirIdx + b * (b == 1 ? 2 : 1)) & 3];
            int branchStartY = Math.max(3, trunkHeight - 2 - random.nextInt(2));
            BlockPos bPos = (branchStartY >= bendY ? basePos.relative(bendDir) : basePos).above(branchStartY);
            BlockState branchBone = (bDir.getAxis() == Direction.Axis.X) ? boneX : boneZ;

            int branchLen = 1 + random.nextInt(2); // 1-2 blocks out
            for (int step = 1; step <= branchLen; step++) {
                bPos = bPos.relative(bDir);
                if (step == 2 && random.nextBoolean()) {
                    bPos = bPos.above();
                }
                if (canReplace(level, bPos)) {
                    level.setBlock(bPos, branchBone, 2);
                    boneBlocks.add(bPos);
                }
            }
            branchTips.add(bPos.above());
        }

        // 4. Organic, lumpy Blood Sludge canopy draped over the crown and branches
        for (int idx = 0; idx < branchTips.size(); idx++) {
            BlockPos tip = branchTips.get(idx);
            boolean isMainCrown = (idx == 0);
            int rx = isMainCrown ? 2 : 1;
            int ryUp = isMainCrown ? 1 : 1;
            int ryDown = isMainCrown ? 1 : 1;

            for (int dy = -ryDown; dy <= ryUp; dy++) {
                for (int dx = -rx; dx <= rx; dx++) {
                    for (int dz = -rx; dz <= rx; dz++) {
                        int manhattan = Math.abs(dx) + Math.abs(dz);
                        if (isMainCrown) {
                            if (dy == ryUp && manhattan > 2) continue;
                            if (dy == 0 && Math.abs(dx) == 2 && Math.abs(dz) == 2 && random.nextFloat() < 0.75F) continue;
                            if (dy == -ryDown && manhattan > 2 && random.nextFloat() < 0.65F) continue;
                        } else {
                            if (dy != 0 && manhattan > 1) continue;
                            if (Math.abs(dx) == 1 && Math.abs(dz) == 1 && random.nextFloat() < 0.45F) continue;
                        }

                        BlockPos lp = tip.offset(dx, dy, dz);
                        if (!boneBlocks.contains(lp) && canReplace(level, lp)) {
                            level.setBlock(lp, bloodSludge, 2);
                            sludgeBlocks.add(lp);
                        }
                    }
                }
            }
        }

        // 5. Hanging Purulent Membrane vine strands draped beneath Blood Sludge canopy edges
        List<BlockPos> placedMembranes = new ArrayList<>();
        for (BlockPos sludgePos : sludgeBlocks) {
            BlockPos under = sludgePos.below();
            if (!level.getBlockState(under).isAir()) {
                continue;
            }
            // Prefer outer/exposed sludge overhangs for hanging membrane drapes
            if (random.nextFloat() < 0.20F) {
                int len = 1 + random.nextInt(4); // 1..4 blocks long hanging strand
                for (int i = 0; i < len; i++) {
                    BlockPos mp = under.below(i);
                    if (!level.getBlockState(mp).isAir()) {
                        break;
                    }
                    level.setBlock(mp, membraneBase, 2);
                    placedMembranes.add(mp);
                }
            }
        }

        // Stitch Purulent Membrane pane connections cleanly
        for (BlockPos mp : placedMembranes) {
            BlockState connected = membraneBase
                    .setValue(IronBarsBlock.NORTH, canMembraneConnect(level, mp.north(), Direction.SOUTH))
                    .setValue(IronBarsBlock.SOUTH, canMembraneConnect(level, mp.south(), Direction.NORTH))
                    .setValue(IronBarsBlock.EAST, canMembraneConnect(level, mp.east(), Direction.WEST))
                    .setValue(IronBarsBlock.WEST, canMembraneConnect(level, mp.west(), Direction.EAST));
            level.setBlock(mp, connected, 2);
        }

        // 6. Glowing Pus Veins clinging occasionally to the Bone stem and Blood Sludge canopy
        Set<BlockPos> veinCandidates = new HashSet<>();
        for (BlockPos bp : boneBlocks) {
            for (Direction d : HORIZONTAL) {
                veinCandidates.add(bp.relative(d));
            }
        }
        for (BlockPos sp : sludgeBlocks) {
            for (Direction d : HORIZONTAL) {
                veinCandidates.add(sp.relative(d));
            }
            veinCandidates.add(sp.below());
        }

        for (BlockPos airPos : veinCandidates) {
            if (!level.getBlockState(airPos).isAir() || random.nextFloat() > 0.24F) {
                continue;
            }
            BlockState veinState = pusVeinsBase;
            boolean attached = false;
            for (Direction d : Direction.values()) {
                BlockPos attach = airPos.relative(d);
                if (boneBlocks.contains(attach) || sludgeBlocks.contains(attach)) {
                    veinState = veinState.setValue(MultifaceBlock.getFaceProperty(d), true);
                    attached = true;
                }
            }
            if (attached) {
                level.setBlock(airPos, veinState, 2);
            }
        }

        return true;
    }

    private static boolean canReplace(WorldGenLevel level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        return st.isAir() || st.is(ModBlocks.PUS_VEINS.get()) || st.is(ModBlocks.PURULENT_MEMBRANE.get());
    }

    private static boolean canMembraneConnect(WorldGenLevel level, BlockPos neighborPos, Direction dirToMembrane) {
        BlockState ns = level.getBlockState(neighborPos);
        if (ns.is(ModBlocks.PURULENT_MEMBRANE.get())) {
            return true;
        }
        return !ns.isAir() && ns.isFaceSturdy(level, neighborPos, dirToMembrane);
    }
}

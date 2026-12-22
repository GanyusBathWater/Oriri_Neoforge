package net.ganyusbathwater.oririmod.item.custom.magic;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.TooltipFlag;
import java.util.List;
import java.util.UUID;

public class BossAttackDebugWandItem extends Item {

    public enum BossAttackType {
        SWORD_PROJECTILE, SWORD_CIRCLE, METEOR_SHOWER, LASERBEAM_NORMAL, LASERBEAM_CYLINDER, LASERBEAM_CIRCLE,
        LASERBEAM_GROUND, LASERBEAM_STARBURST, INSTA_DEATH, ROOT_ATTACK, GROUND_SLAM,
        WAVE_CIRCULAR, WAVE_CONE, WAVE_PLAIN, WAVE_VORTEX, ILLAGER_SPECIAL, EYE_OF_THE_STORM, LASERBEAM_GRID, HEAVENLY_EXECUTION,
        GIANT_SWORD_SLICE_GRID, GIANT_SWORD_SLICE_CIRCLE, PALEBORN_RETRIBUTION,
        PLANET_SUN, PLANET_SATURN, PLANET_FROST_GIANT, PLANET_VORTEX, PLANET_SOLAR_SYSTEM;
    }

    private static final String NBT_SELECTED = "ActiveAttack";
    private static final String NBT_TARGET_UUID = "TargetUUID";

    public BossAttackDebugWandItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return getSelected(stack) == BossAttackType.WAVE_VORTEX ? 72000 : 0;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return getSelected(stack) == BossAttackType.WAVE_VORTEX ? UseAnim.BOW : UseAnim.NONE;
    }

    @Override
    public void onUseTick(Level level, LivingEntity livingEntity, ItemStack stack, int remainingUseDuration) {
        if (level.isClientSide || !(level instanceof net.minecraft.server.level.ServerLevel serverLevel)) {
            return;
        }
        if (getSelected(stack) != BossAttackType.WAVE_VORTEX) {
            return;
        }

        int usedTicks = getUseDuration(stack, livingEntity) - remainingUseDuration;
        if (usedTicks < 0) {
            return;
        }

        UUID targetId = getTargetUUID(stack);
        Entity target = targetId != null ? serverLevel.getEntity(targetId) : null;
        Vec3 origin = (target != null && target.isAlive()) ? target.position() : livingEntity.position();

        boolean isGodsTrial = net.ganyusbathwater.oririmod.world.GodsTrialData.get(serverLevel).isActive();

        if (usedTicks % 40 == 0) {
            net.ganyusbathwater.oririmod.util.MagicWaveUtil.spawnVortexGroundCircle(
                    serverLevel, origin, 0xFF_4FC3F7, 45);
        }

        // Emit from 2 opposite points every single tick with a tight angular step so the spiral arms stay continuous outward
        float angleStepDeg = isGodsTrial ? 3.8f : 3.2f;
        int color = ((usedTicks / 6) % 2 == 0) ? 0xFF_4FC3F7 : 0xFF_B3E5FC;
        net.ganyusbathwater.oririmod.util.MagicWaveUtil.spawnVortexPulse(
                serverLevel, origin, usedTicks, 2, angleStepDeg,
                color, 5.5f, 0.13f, livingEntity.getId(), false, 1);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (player.isShiftKeyDown()) {
            if (level.isClientSide) {
                net.minecraft.client.Minecraft.getInstance().setScreen(new net.ganyusbathwater.oririmod.client.screen.BossAttackSelectionScreen(stack, hand));
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        BossAttackType current = getSelected(stack);

        // Holdable attack: keep channeling Blizza's slow wave vortex for as long as right-click is held
        if (current == BossAttackType.WAVE_VORTEX) {
            player.startUsingItem(hand);
            if (!level.isClientSide) {
                player.displayClientMessage(Component
                        .literal("Channeling " + prettyName(current) + " (hold right-click)")
                        .withStyle(net.minecraft.ChatFormatting.AQUA), true);
            }
            return InteractionResultHolder.consume(stack);
        }

        if (!level.isClientSide) {
            UUID targetId = getTargetUUID(stack);

            Entity target = null;
            if (targetId != null && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                target = serverLevel.getEntity(targetId);
            }

            BlockPos targetPos = null;
            if (target != null) {
                targetPos = target.blockPosition();
            } else {
                BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
                if (hit.getType() == HitResult.Type.BLOCK) {
                    targetPos = hit.getBlockPos();
                }
            }

            player.displayClientMessage(Component
                    .literal("Triggering " + prettyName(current) + " at "
                            + (target != null ? target.getName().getString()
                                    : (targetPos != null ? targetPos.toShortString() : "nowhere")))
                    .withStyle(net.minecraft.ChatFormatting.GREEN), true);

            if (current == BossAttackType.SWORD_PROJECTILE
                    && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                net.ganyusbathwater.oririmod.entity.SwordProjectileEntity sword = new net.ganyusbathwater.oririmod.entity.SwordProjectileEntity(
                        level, player);

                // Spawn the sword somewhere in the air with random offset
                Vec3 look = player.getLookAngle();

                // Random position logic:
                double offsetX = (level.random.nextDouble() - 0.5) * 16.0; // -8 to +8
                double offsetZ = (level.random.nextDouble() - 0.5) * 16.0; // -8 to +8
                double offsetY = 10.0 + (level.random.nextDouble() * 4.0); // 10 to 14

                sword.setPos(player.getX() + look.x * 5 + offsetX, player.getY() + offsetY,
                        player.getZ() + look.z * 5 + offsetZ);

                // Initialize downwards directly inside the entity so it bypasses scope
                // protections
                sword.initializeRotationDown();

                if (targetId != null) {
                    sword.setTargetId(targetId);
                }
                serverLevel.addFreshEntity(sword);
                net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                        serverLevel, sword.position().add(0, 1.0, 0), new Vec3(0, -1, 0),
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.LIGHT,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.PORTAL_GATE,
                        1.45f, 48, 12);
            } else if (current == BossAttackType.SWORD_CIRCLE
                    && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                net.ganyusbathwater.oririmod.entity.SwordCircleEntity circle = new net.ganyusbathwater.oririmod.entity.SwordCircleEntity(
                        net.ganyusbathwater.oririmod.entity.ModEntities.SWORD_CIRCLE.get(), level);
                if (targetId != null) {
                    circle.setTargetId(targetId);
                } else {
                    circle.setTargetId(player.getUUID()); // Default to testing on self if no target
                }
                circle.setPos(player.getX(), player.getY() + 3.0, player.getZ());
                serverLevel.addFreshEntity(circle);
                Vec3 lookDir = player.getLookAngle().multiply(1, 0, 1).normalize();
                if (lookDir.lengthSqr() < 1e-4) lookDir = new Vec3(0, 0, 1);
                net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                        serverLevel, player.position().add(0, 2.5, 0).subtract(lookDir.scale(0.8)), lookDir,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.LIGHT,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.PORTAL_GATE,
                        2.5f, 60, 14);
            } else if (current == BossAttackType.METEOR_SHOWER
                    && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                BlockPos meteorTarget = targetPos != null ? targetPos : player.blockPosition();
                net.ganyusbathwater.oririmod.util.MeteorShowerUtil.unleash(serverLevel, meteorTarget, player.getId());
            } else if (current == BossAttackType.ROOT_ATTACK
                    && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                BlockPos rootTarget = targetPos != null ? targetPos : player.blockPosition();
                net.ganyusbathwater.oririmod.util.RootAttackUtil.unleash(serverLevel, rootTarget, player.getId());
            } else if (current == BossAttackType.LASERBEAM_NORMAL
                    && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                // Short high-impact variant matching Pandemonius's laser beams (14t active, 28t charge)
                Vec3 look = player.getLookAngle();
                Vec3 beamStart = player.getEyePosition().add(look.scale(1.5));
                Vec3 beamEnd = target != null ? target.getEyePosition()
                        : (targetPos != null ? Vec3.atCenterOf(targetPos) : beamStart.add(look.scale(44.0)));
                var config = new net.ganyusbathwater.oririmod.util.LaserBeamUtil.LaserBeamConfig(
                        beamStart, beamEnd, 0.42F, 0xFF00E5FF, 14, 8.0F, 14, player.getId(), 28, false);
                net.ganyusbathwater.oririmod.entity.LaserBeamEntity beam =
                        net.ganyusbathwater.oririmod.util.LaserBeamUtil.unleash(serverLevel, config);
                if (beam != null) {
                    beam.setIndicatorType((byte) 6, 0f, 0f, 0f);
                }
            } else if (current == BossAttackType.LASERBEAM_CYLINDER
                    && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                Vec3 center = target != null ? target.position() : player.position();
                // Random start angle so multiple spawns don't overlap perfectly
                float startRot = player.getRandom().nextFloat() * ((float) Math.PI * 2);
                net.ganyusbathwater.oririmod.util.LaserBeamUtil.orbitingCylinder(
                        serverLevel, center, 5.0f, 100.0f, 380.0f / 160.0f, 0xFF_FF0000, 160, startRot);
            } else if (current == BossAttackType.LASERBEAM_CIRCLE
                    && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                Vec3 center = target != null ? target.position().add(0, 1, 0) : player.position().add(0, 1, 0); // sweep at waist height
                float startRot = player.getRandom().nextFloat() * ((float) Math.PI * 2);
                net.ganyusbathwater.oririmod.util.LaserBeamUtil.orbitingClockAngle(
                        serverLevel, center, 100.0f, 380.0f / 160.0f, 0xFF_AA00FF, 160, startRot);
            } else if (current == BossAttackType.LASERBEAM_GROUND
                    && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                Vec3 base = target != null ? target.position() : player.position();
                BlockPos groundPos = BlockPos.containing(base);
                // Search downwards for solid ground up to typical cavern depth
                while (groundPos.getY() > level.getMinBuildHeight() && !level.getBlockState(groundPos).isSolidRender(level, groundPos)) {
                    groundPos = groundPos.below();
                }
                net.ganyusbathwater.oririmod.util.LaserBeamUtil.unleash(serverLevel,
                        net.ganyusbathwater.oririmod.util.LaserBeamUtil.LaserBeamConfig.upward(Vec3.atBottomCenterOf(groundPos.above()), 100.0f, 0xFF_00FF00));
            } else if (current == BossAttackType.LASERBEAM_STARBURST
                    && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                Vec3 center = target != null ? target.position().add(0, 1.5, 0) : player.position().add(0, 1.5, 0); // chest height
                int numBeams = 20;
                int duration = 300; // 15 seconds perfectly
                float spinSpeedDeg = 720.0f / 300.0f; // 2 full rotations mathematically guaranteed!
                int laserColor = 0xFF_880000; // Bloody red

                for (int i = 0; i < numBeams; i++) {
                    float startYaw = player.getRandom().nextFloat() * ((float) Math.PI * 2);
                    // Native spherical constraints:
                    // Range of exactly -70.0 to +70.0 mathematically guarantees the 40° empty gap zones!
                    float pitchDeg = -70.0f + (player.getRandom().nextFloat() * 140.0f);
                    float staticPitch = (float) Math.toRadians(pitchDeg);
                    boolean isSilent = (i > 0);

                    net.ganyusbathwater.oririmod.util.LaserBeamUtil.orbitSphere(
                            serverLevel, center, 100.0f, staticPitch, spinSpeedDeg, laserColor, duration, startYaw, isSilent);
                }
            } else if (current == BossAttackType.INSTA_DEATH
                    && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                net.ganyusbathwater.oririmod.entity.DoomClockEntity clock = new net.ganyusbathwater.oririmod.entity.DoomClockEntity(
                        net.ganyusbathwater.oririmod.entity.ModEntities.DOOM_CLOCK.get(), level);
                clock.setPos(player.getX(), player.getY() + 3.0, player.getZ());
                clock.setOwnerId(player.getId());
                serverLevel.addFreshEntity(clock);
                net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                        serverLevel, player.position().add(0, 0.12, 0), new Vec3(0, 1, 0),
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.DARKNESS,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                        4.0f, 120, 16);
            } else if (current == BossAttackType.WAVE_CIRCULAR || current == BossAttackType.WAVE_CONE || current == BossAttackType.WAVE_PLAIN) {
                if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                    Vec3 origin = target != null ? target.position() : player.position();

                    // Generate a vibrant random color! (Bounding RGB above 100 to prevent ultra-dark invisible waves)
                    int r = 100 + level.random.nextInt(156);
                    int g = 100 + level.random.nextInt(156);
                    int b = 100 + level.random.nextInt(156);
                    int randomColor = (0xFF << 24) | (r << 16) | (g << 8) | b;

                    if (current == BossAttackType.WAVE_CIRCULAR) {
                        net.ganyusbathwater.oririmod.util.MagicWaveUtil.spawnCircular(
                                serverLevel, origin, 32, randomColor, 6f, player.getId(), 40);
                    } else if (current == BossAttackType.WAVE_CONE) {
                        float facingYaw = (float) Math.toRadians(-player.getYRot());
                        net.ganyusbathwater.oririmod.util.MagicWaveUtil.spawnCone(
                                serverLevel, origin, facingYaw, randomColor, 6f, player.getId(), 40);
                    } else if (current == BossAttackType.WAVE_PLAIN) {
                        float facingYaw = (float) Math.toRadians(-player.getYRot());
                        net.ganyusbathwater.oririmod.util.MagicWaveUtil.spawnPlainWave(
                                serverLevel, origin, facingYaw, randomColor, 6f, player.getId(), 40);
                    }
                }
            } else if (current == BossAttackType.ILLAGER_SPECIAL
                    && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                Vec3 origin = target != null ? target.position() : player.position();
                float facingYaw = (float) Math.toRadians(-player.getYRot());
                net.ganyusbathwater.oririmod.util.MagicWaveUtil.spawnIllagerSpecial(
                        serverLevel, origin, facingYaw, player.getId(), 40);
            } else if (current == BossAttackType.EYE_OF_THE_STORM
                    && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                Vec3 origin = target != null ? target.position() : player.position();
                net.ganyusbathwater.oririmod.entity.EyeOfTheStormEntity storm = new net.ganyusbathwater.oririmod.entity.EyeOfTheStormEntity(
                        net.ganyusbathwater.oririmod.entity.ModEntities.EYE_OF_THE_STORM.get(), serverLevel
                );
                storm.setPos(origin);
                serverLevel.addFreshEntity(storm);
                net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                        serverLevel, origin.add(0, 0.12, 0), new Vec3(0, 1, 0),
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.WATER,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.GROUND_SEAL,
                        4.4f, 260, 16);
                net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                        serverLevel, origin.add(0, 12.0, 0), new Vec3(0, -1, 0),
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.WATER,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.SKY_GATE,
                        6.5f, 260, 18);
            } else if (current == BossAttackType.LASERBEAM_GRID
                    && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                Vec3 center = target != null ? target.position().add(0, 0.5, 0) : player.position().add(0, 0.5, 0);
                // Cycle through 6, 8, 10, 12 beams randomly for testing
                int[] possibleBeams = {6, 8, 10, 12};
                int beamCount = possibleBeams[level.random.nextInt(possibleBeams.length)];
                double arenaSize = 20.0; // Dynamic arena size (20x20 blocks)
                net.ganyusbathwater.oririmod.util.LaserBeamUtil.spawnMagicGrid(serverLevel, center, beamCount, arenaSize, player.getId());
            } else if (current == BossAttackType.HEAVENLY_EXECUTION
                    && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                BlockPos targetPosFinal = targetPos != null ? targetPos : player.blockPosition();
                net.ganyusbathwater.oririmod.entity.custom.GiantSwordEntity sword = new net.ganyusbathwater.oririmod.entity.custom.GiantSwordEntity(
                        net.ganyusbathwater.oririmod.entity.ModEntities.GIANT_SWORD.get(), serverLevel
                );
                // Spawns 15 Blocks in the sky above the target
                sword.setPos(targetPosFinal.getX() + 0.5, targetPosFinal.getY() + 15.0, targetPosFinal.getZ() + 0.5);
                sword.ownerId = player.getUUID();

                // Set default configs (dynamic behavior)
                sword.delayTicks = 60; // 3 seconds
                sword.fallSpeed = -3.5f;
                sword.impactDamage = 20.0f; // 10 hearts
                sword.explosionDamage = 10.0f; // 5 hearts
                sword.impactRadius = 7.0f;
                sword.explosionRadius = 5.0f;
                sword.embeddedTicks = 80; // 4 seconds

                serverLevel.addFreshEntity(sword);
                net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                        serverLevel, new Vec3(targetPosFinal.getX() + 0.5, targetPosFinal.getY() + 15.6, targetPosFinal.getZ() + 0.5),
                        new Vec3(0, -1, 0),
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.LIGHT,
                        net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.SKY_GATE,
                        6.5f, 84, 18);
            } else if (current == BossAttackType.GIANT_SWORD_SLICE_GRID && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                BlockPos centerPos = targetPos != null ? targetPos : player.blockPosition();
                double radius = 20.0;
                double gap = 4.0;
                double yLevel = centerPos.getY();

                boolean isGodsTrial = net.ganyusbathwater.oririmod.world.GodsTrialData.get(serverLevel).isActive();
                boolean isHard = serverLevel.getDifficulty() == net.minecraft.world.Difficulty.HARD;
                int chargeDelay = isGodsTrial ? 22 : 28;
                int gridInterval = isGodsTrial ? 16 : (isHard ? 20 : 24);
                float sliceSpeed = 3.0f;

                // Row 1: South to North
                for (double x = -radius; x <= radius; x += gap) {
                    spawnDebugSlice(serverLevel, player, centerPos.getX() + x + 0.5, yLevel, centerPos.getZ() + radius + 0.5,
                            0, chargeDelay, sliceSpeed, 42.0f, new Vec3(0, 0, -1));
                }
                // Row 2: West to East
                for (double z = -radius; z <= radius; z += gap) {
                    spawnDebugSlice(serverLevel, player, centerPos.getX() - radius + 0.5, yLevel, centerPos.getZ() + z + 0.5,
                            gridInterval, chargeDelay, sliceSpeed, 42.0f, new Vec3(1, 0, 0));
                }
                // Row 3: North to South
                for (double x = -radius; x <= radius; x += gap) {
                    spawnDebugSlice(serverLevel, player, centerPos.getX() + x + 0.5, yLevel, centerPos.getZ() - radius + 0.5,
                            gridInterval * 2, chargeDelay, sliceSpeed, 42.0f, new Vec3(0, 0, 1));
                }
                // Row 4: East to West
                for (double z = -radius; z <= radius; z += gap) {
                    spawnDebugSlice(serverLevel, player, centerPos.getX() + radius + 0.5, yLevel, centerPos.getZ() + z + 0.5,
                            gridInterval * 3, chargeDelay, sliceSpeed, 42.0f, new Vec3(-1, 0, 0));
                }

                // Staggered Sword Projectiles hitting empty safe cells between grid lines
                int cellWaves = isGodsTrial ? 5 : 4;
                for (int w = 0; w < cellWaves; w++) {
                    int hover = 42 + w * 22;
                    for (int s = 0; s < 2; s++) {
                        int cellX = serverLevel.random.nextInt(5) - 2; // -2 .. +2
                        int cellZ = serverLevel.random.nextInt(5) - 2;
                        double wx = centerPos.getX() + cellX * 4.0 + 2.5;
                        double wz = centerPos.getZ() + cellZ * 4.0 + 2.5;
                        net.ganyusbathwater.oririmod.entity.SwordProjectileEntity proj =
                                new net.ganyusbathwater.oririmod.entity.SwordProjectileEntity(serverLevel, player);
                        proj.setPos(wx, yLevel + 10.5, wz);
                        proj.setFixedTargetPos(BlockPos.containing(wx, yLevel - 0.5, wz), hover);
                        serverLevel.addFreshEntity(proj);
                        net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                                serverLevel, new Vec3(wx, yLevel + 11.4, wz), new Vec3(0, -1, 0),
                                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.LIGHT,
                                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.PORTAL_GATE,
                                1.3f, hover + 10, 10);
                    }
                }
            } else if (current == BossAttackType.GIANT_SWORD_SLICE_CIRCLE && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                BlockPos centerPos = targetPos != null ? targetPos : player.blockPosition();
                double radius = 18.0;
                double yLevel = centerPos.getY();

                boolean isGodsTrial = net.ganyusbathwater.oririmod.world.GodsTrialData.get(serverLevel).isActive();
                boolean isHard = serverLevel.getDifficulty() == net.minecraft.world.Difficulty.HARD;
                int diameters = (isGodsTrial || isHard) ? 4 : 3;
                int waves = isGodsTrial ? 5 : 4;
                int chargeDelay = isGodsTrial ? 22 : 28;
                int waveInterval = isGodsTrial ? 28 : 34;
                float sliceSpeed = 3.0f;
                double halfStepAngle = Math.PI / (diameters * 2.0);

                for (int wave = 0; wave < waves; wave++) {
                    double waveOffset = wave * halfStepAngle;
                    for (int d = 0; d < diameters; d++) {
                        double angle = (Math.PI * d) / diameters + waveOffset;
                        double spawnX = centerPos.getX() + 0.5 + Math.cos(angle) * radius;
                        double spawnZ = centerPos.getZ() + 0.5 + Math.sin(angle) * radius;
                        Vec3 dir = new Vec3(-Math.cos(angle), 0, -Math.sin(angle));
                        spawnDebugSlice(serverLevel, player, spawnX, yLevel, spawnZ,
                                wave * waveInterval, chargeDelay, sliceSpeed, (float) (radius * 2.0), dir);
                        net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                                serverLevel, new Vec3(spawnX, yLevel + 1.6, spawnZ), dir,
                                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.LIGHT,
                                net.ganyusbathwater.oririmod.util.ElementalMagicCircleType.Mode.PORTAL_GATE,
                                2.0f, chargeDelay + 14, 10, wave * waveInterval);
                    }
                }
            } else if (current == BossAttackType.PALEBORN_RETRIBUTION
                    && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                BlockPos groundCenter = targetPos;
                if (groundCenter == null) {
                    Vec3 eye = player.getEyePosition();
                    Vec3 end = eye.add(player.getLookAngle().scale(140.0));
                    BlockHitResult longHit = serverLevel.clip(new ClipContext(
                            eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
                    if (longHit.getType() == HitResult.Type.BLOCK) {
                        groundCenter = longHit.getBlockPos();
                    } else {
                        groundCenter = player.blockPosition();
                        while (groundCenter.getY() > serverLevel.getMinBuildHeight() + 1
                                && serverLevel.getBlockState(groundCenter).isAir()) {
                            groundCenter = groundCenter.below();
                        }
                    }
                }
                net.ganyusbathwater.oririmod.entity.custom.PalebornRetributionEntity retribution =
                        net.ganyusbathwater.oririmod.entity.ModEntities.PALEBORN_RETRIBUTION.get().create(serverLevel);
                if (retribution != null) {
                    retribution.configure(groundCenter, player.getId(), serverLevel.random.nextInt());
                    serverLevel.addFreshEntity(retribution);
                }
            } else if ((current == BossAttackType.PLANET_SUN
                    || current == BossAttackType.PLANET_SATURN
                    || current == BossAttackType.PLANET_FROST_GIANT
                    || current == BossAttackType.PLANET_VORTEX)
                    && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                net.ganyusbathwater.oririmod.entity.custom.PlanetaryVariant variant = switch (current) {
                    case PLANET_SATURN -> net.ganyusbathwater.oririmod.entity.custom.PlanetaryVariant.SATURN;
                    case PLANET_FROST_GIANT -> net.ganyusbathwater.oririmod.entity.custom.PlanetaryVariant.FROST_GIANT;
                    case PLANET_VORTEX -> net.ganyusbathwater.oririmod.entity.custom.PlanetaryVariant.VORTEX;
                    default -> net.ganyusbathwater.oririmod.entity.custom.PlanetaryVariant.SUN;
                };
                Vec3 aimTarget = resolvePlanetaryTarget(serverLevel, player, target, targetPos);
                // Spawn The Sun high in the sky (50 blocks up) so it charges, bursts to 15b radius,
                // and descends slowly and menacingly onto the target!
                double spawnHeight = (variant == net.ganyusbathwater.oririmod.entity.custom.PlanetaryVariant.SUN) ? 50.0 : 18.0;
                Vec3 spawnPos = aimTarget.add(0, spawnHeight, 0);
                if (variant != net.ganyusbathwater.oririmod.entity.custom.PlanetaryVariant.SUN) {
                    Vec3 lookFlat = player.getLookAngle().multiply(1, 0, 1);
                    if (lookFlat.lengthSqr() > 1e-4) {
                        lookFlat = lookFlat.normalize();
                    } else {
                        lookFlat = new Vec3(0, 0, 1);
                    }
                    spawnPos = player.position().add(lookFlat.scale(10.0)).add(0, spawnHeight, 0);
                }
                // For Boss Attack Debug Wand testing, Vortex has null owner so you can test its
                // outrunnable suction and debris knockback on yourself in Survival mode!
                Entity planetOwner = (variant == net.ganyusbathwater.oririmod.entity.custom.PlanetaryVariant.VORTEX)
                        ? null : player;
                net.ganyusbathwater.oririmod.entity.custom.PlanetaryEntity planet =
                        new net.ganyusbathwater.oririmod.entity.custom.PlanetaryEntity(
                                serverLevel, spawnPos.x, spawnPos.y, spawnPos.z, variant, planetOwner, aimTarget);
                serverLevel.addFreshEntity(planet);
            } else if (current == BossAttackType.PLANET_SOLAR_SYSTEM
                    && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                net.ganyusbathwater.oririmod.entity.custom.SolarSystemControllerEntity solar =
                        new net.ganyusbathwater.oririmod.entity.custom.SolarSystemControllerEntity(
                                serverLevel, player, targetId);
                serverLevel.addFreshEntity(solar);
            }
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static void spawnDebugSlice(net.minecraft.server.level.ServerLevel serverLevel, Player player,
                                        double x, double y, double z, int delay, int chargeDelay,
                                        float speed, float travelDist, Vec3 dir) {
        net.ganyusbathwater.oririmod.entity.custom.GiantSwordSliceEntity sword =
                new net.ganyusbathwater.oririmod.entity.custom.GiantSwordSliceEntity(
                        net.ganyusbathwater.oririmod.entity.ModEntities.GIANT_SWORD_SLICE.get(), serverLevel);
        sword.setPos(x, y, z);
        sword.ownerId = player.getUUID();
        sword.configureSlice(delay, chargeDelay, speed, travelDist);
        sword.setDirection(dir);
        serverLevel.addFreshEntity(sword);
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity entity) {
        if (!player.level().isClientSide) {
            setTargetUUID(stack, entity.getUUID());
            player.displayClientMessage(Component.literal("Locked target: " + entity.getName().getString())
                    .withStyle(net.minecraft.ChatFormatting.AQUA), true);
        }
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents,
            TooltipFlag tooltipFlag) {
        BossAttackType current = getSelected(stack);
        tooltipComponents.add(Component.literal("Selected Attack: " + prettyName(current))
                .withStyle(net.minecraft.ChatFormatting.GRAY));
        UUID targetId = getTargetUUID(stack);
        if (targetId != null) {
            tooltipComponents
                    .add(Component.literal("Target Locked: Yes").withStyle(net.minecraft.ChatFormatting.DARK_GREEN));
        } else {
            tooltipComponents
                    .add(Component.literal("Target Locked: No").withStyle(net.minecraft.ChatFormatting.DARK_RED));
        }
        tooltipComponents.add(Component.literal("Shift+Right Click: Switch Attack")
                .withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        tooltipComponents.add(
                Component.literal("Left Click Entity: Lock target").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }

    private static BossAttackType getSelected(ItemStack stack) {
        net.minecraft.world.item.component.CustomData data = stack
                .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (data != null) {
            String name = data.copyTag().getString(NBT_SELECTED);
            try {
                return name.isEmpty() ? BossAttackType.SWORD_PROJECTILE : BossAttackType.valueOf(name);
            } catch (IllegalArgumentException e) {
                return BossAttackType.SWORD_PROJECTILE;
            }
        }
        return BossAttackType.SWORD_PROJECTILE;
    }

    public static void setSelected(ItemStack stack, BossAttackType type) {
        net.minecraft.world.item.component.CustomData data = stack
                .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        net.minecraft.nbt.CompoundTag tag = data != null ? data.copyTag() : new net.minecraft.nbt.CompoundTag();
        tag.putString(NBT_SELECTED, type.name());
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.of(tag));
    }

    private static UUID getTargetUUID(ItemStack stack) {
        net.minecraft.world.item.component.CustomData data = stack
                .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (data != null && data.copyTag().hasUUID(NBT_TARGET_UUID)) {
            return data.copyTag().getUUID(NBT_TARGET_UUID);
        }
        return null;
    }

    private static void setTargetUUID(ItemStack stack, UUID uuid) {
        net.minecraft.world.item.component.CustomData data = stack
                .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        net.minecraft.nbt.CompoundTag tag = data != null ? data.copyTag() : new net.minecraft.nbt.CompoundTag();
        tag.putUUID(NBT_TARGET_UUID, uuid);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.of(tag));
    }

    private static BossAttackType nextAttack(BossAttackType current) {
        BossAttackType[] vals = BossAttackType.values();
        return vals[(current.ordinal() + 1) % vals.length];
    }

    public static String prettyName(BossAttackType type) {
        return switch (type) {
            case SWORD_PROJECTILE -> "Sword Projectile";
            case SWORD_CIRCLE -> "Sword Circle";
            case METEOR_SHOWER -> "Meteor Shower";
            case LASERBEAM_NORMAL -> "Laserbeam Normal";
            case LASERBEAM_CYLINDER -> "Laserbeam Cylinder";
            case LASERBEAM_CIRCLE -> "Laserbeam Circle";
            case LASERBEAM_GROUND -> "Laserbeam Ground";
            case LASERBEAM_STARBURST -> "Laserbeam Starburst";
            case INSTA_DEATH -> "Insta Death";
            case ROOT_ATTACK -> "Root Attack";
            case GROUND_SLAM -> "Ground Slam";
            case WAVE_CIRCULAR -> "Wave: Circular";
            case WAVE_CONE -> "Wave: Cone";
            case WAVE_PLAIN -> "Wave: Plain";
            case WAVE_VORTEX -> "Wave: Vortex (Hold)";
            case ILLAGER_SPECIAL -> "Illager Special";
            case EYE_OF_THE_STORM -> "Eye of the Storm";
            case LASERBEAM_GRID -> "Laserbeam Grid";
            case HEAVENLY_EXECUTION -> "Heavenly Execution";
            case GIANT_SWORD_SLICE_GRID -> "Giant Sword Slice: Grid";
            case GIANT_SWORD_SLICE_CIRCLE -> "Giant Sword Slice: Circle";
            case PALEBORN_RETRIBUTION -> "Paleborn Retribution";
            case PLANET_SUN -> "Planet: The Sun";
            case PLANET_SATURN -> "Planet: The Saturn";
            case PLANET_FROST_GIANT -> "Planet: Frost Giant";
            case PLANET_VORTEX -> "Planet: The Vortex";
            case PLANET_SOLAR_SYSTEM -> "Planet: Solar System";
        };
    }

    private static Vec3 resolvePlanetaryTarget(net.minecraft.server.level.ServerLevel level, Player player,
                                               Entity lockedTarget, BlockPos targetPos) {
        if (lockedTarget != null && lockedTarget.isAlive()) {
            return lockedTarget.position();
        }
        if (targetPos != null) {
            return Vec3.atCenterOf(targetPos);
        }
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(110.0));
        BlockHitResult hit = level.clip(new ClipContext(
                eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.BLOCK) {
            return hit.getLocation();
        }
        return eye.add(player.getLookAngle().scale(55.0));
    }
}

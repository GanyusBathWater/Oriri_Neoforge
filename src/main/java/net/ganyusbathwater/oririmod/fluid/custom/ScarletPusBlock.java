package net.ganyusbathwater.oririmod.fluid.custom;

import net.ganyusbathwater.oririmod.effect.ModEffects;
import net.ganyusbathwater.oririmod.effect.ScarletSicknessEffect;
import net.ganyusbathwater.oririmod.scarlet.ScarletInfectionManager;
import net.ganyusbathwater.oririmod.util.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.phys.Vec3;

/**
 * Scarlet Pus LiquidBlock:
 * - Water-like viscosity with surface-hop assist so entities can easily exit 1-block deep pools.
 * - Any non-infected LivingEntity inside immediately receives Scarlet Sickness Level 1
 *   (or preserves their higher tier if already afflicted) and its countdown is frozen while submerged.
 */
public class ScarletPusBlock extends LiquidBlock {

    public ScarletPusBlock(FlowingFluid fluid, BlockBehaviour.Properties properties) {
        super(fluid, properties);
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        super.entityInside(state, level, pos, entity);

        if (!(entity instanceof LivingEntity living)) {
            return;
        }

        // Surface-hop assist so entities don't get stuck bobbing in 1-block pools
        Vec3 movement = living.getDeltaMovement();
        if (movement.y > 0.0 && movement.y < 0.1) {
            living.setDeltaMovement(movement.add(0.0D, 0.06D, 0.0D));
        }

        if (level.isClientSide || !living.isAlive()) {
            return;
        }
        if (ScarletInfectionManager.isInfected(living)) {
            return;
        }
        if (living instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return;
        }

        MobEffectInstance existing = living.getEffect(ModEffects.SCARLET_SICKNESS_EFFECT);
        if (existing == null) {
            living.addEffect(new MobEffectInstance(
                    ModEffects.SCARLET_SICKNESS_EFFECT,
                    ScarletSicknessEffect.DURATION_TICKS,
                    0,
                    false,
                    true,
                    true
            ));
        } else {
            // Freeze the countdown at its current remaining duration (or full 1:00 for fresh Lv1)
            int amp = existing.getAmplifier();
            int frozenDuration = (amp == 0)
                    ? Math.max(existing.getDuration() + 1, ScarletSicknessEffect.DURATION_TICKS)
                    : existing.getDuration() + 1;

            living.addEffect(new MobEffectInstance(
                    ModEffects.SCARLET_SICKNESS_EFFECT,
                    frozenDuration,
                    amp,
                    existing.isAmbient(),
                    existing.isVisible(),
                    existing.showIcon()
            ));

            // Keep Level 4 Anti-Heal frozen too if non-boss is at Level 4
            if (amp >= ScarletSicknessEffect.MAX_AMPLIFIER && !ModTags.Entities.isScarletBossOrMiniboss(living)) {
                MobEffectInstance antiHeal = living.getEffect(ModEffects.ANTI_HEAL_EFFECT);
                int frozenAntiHeal = (antiHeal != null)
                        ? Math.max(antiHeal.getDuration() + 1, frozenDuration)
                        : frozenDuration;
                living.addEffect(new MobEffectInstance(
                        ModEffects.ANTI_HEAL_EFFECT,
                        frozenAntiHeal,
                        0,
                        false,
                        true,
                        true
                ));
            }
        }
    }
}

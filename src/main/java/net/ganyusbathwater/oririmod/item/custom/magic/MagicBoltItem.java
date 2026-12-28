package net.ganyusbathwater.oririmod.item.custom.magic;

import net.ganyusbathwater.oririmod.entity.FireballProjectileEntity;
import net.ganyusbathwater.oririmod.entity.MagicBoltEntity;
import net.ganyusbathwater.oririmod.entity.MeteorEntity;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.mana.ModManaUtil;
import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.ganyusbathwater.oririmod.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;

public class MagicBoltItem extends Item implements ModRarityCarrier {
    private final MagicBoltAbility ability;
    private final int cooldown;
    private final ModRarity rarity;
    private final int manaCost;

    private static final float METEOR_OUTER_RADIUS_PLAYER = 1.2f;
    private static final float METEOR_OUTER_DISTANCE_PLAYER = 1.6f;
    private static final float METEOR_MID_RADIUS_GROUND = 7.0f;
    private static final float METEOR_INNER_RADIUS_GROUND = 5.0f;

    // Ice staff constants (ice-blue tint)
    private static final int ICE_COLOR = 0xCC88DDFF;
    private static final float ICE_OUTER_RADIUS_PLAYER = 1.2f;
    private static final float ICE_OUTER_DISTANCE_PLAYER = 1.6f;
    private static final float ICE_MID_RADIUS_GROUND = 5.0f;
    private static final float ICE_INNER_RADIUS_GROUND = 3.5f;

    public MagicBoltItem(Properties props, MagicBoltAbility ability, int cooldown, int manaCost, ModRarity rarity) {
        super(props);
        this.ability = ability;
        this.cooldown = cooldown;
        this.rarity = rarity;
        this.manaCost = manaCost;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity living, ItemStack stack, int remainingUseDuration) {
        if (!level.isClientSide)
            return;

        ElementalMagicCircleType el = ElementalMagicCircleType.forAbility(this.ability);
        Vec3 look = living.getViewVector(1.0f).normalize();
        Vec3 handPortalPos = living.getEyePosition(1.0f).add(look.scale(1.55)).add(0, -0.15, 0);

        int usedTicks = getUseDuration(stack, living) - remainingUseDuration;
        int castingLevel = getCastingLevel(stack, level);
        int requiredCharge = castingLevel > 0
                ? Math.max(1, (int) (10 * (1.0f - (castingLevel * 0.15f))))
                : 10;

        // Hollow outer elemental aiming reticle directly in front of the player (unobstructed crosshair!)
        net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState.updateChargingCircle(
                living.getId() + ":hand", handPortalPos, look, el,
                ElementalMagicCircleType.Mode.AIM_RING, 0.62f, usedTicks, requiredCharge);

        if (this.ability == MagicBoltAbility.METEOR || this.ability == MagicBoltAbility.ETERNAL_ICE) {
            BlockHitResult hit = raycastToGround(level, living, 96.0);
            if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
                BlockPos ground = findGround(level, hit.getBlockPos().above(), 12);
                if (ground != null) {
                    double topY = getTopSurfaceY(level, ground);
                    Vec3 groundCenter = new Vec3(ground.getX() + 0.5, topY + 0.08, ground.getZ() + 0.5);
                    float groundR = (this.ability == MagicBoltAbility.ETERNAL_ICE) ? 4.8f : 6.2f;
                    net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState.updateChargingCircle(
                            living.getId() + ":ground", groundCenter, new Vec3(0, 1, 0), el,
                            ElementalMagicCircleType.Mode.GROUND_SEAL, groundR);
                }
            }
        }

        MagicIndicatorClientState.spawnChargingParticles(level, living);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity living, int timeLeft) {
        if (level.isClientSide) {
            MagicIndicatorClientState.stopFor(living);
            net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState.stopChargingCirclesFor(living.getId());
            return;
        }

        int usedTicks = getUseDuration(stack, living) - timeLeft;
        int castingLevel = getCastingLevel(stack, level);
        int minCharge = 10;
        if (castingLevel > 0) {
            minCharge = Math.max(1, (int)(minCharge * (1.0f - (castingLevel * 0.15f))));
        }
        
        if (usedTicks < minCharge)
            return;

        int actualCooldown = cooldown;
        if (castingLevel > 0) {
            actualCooldown = Math.max(1, (int)(cooldown * (1.0f - (castingLevel * 0.15f))));
        }

        if (living instanceof Player p) {
            // Spieler muss Mana besitzen
            if (!ModManaUtil.tryConsumeMana(p, manaCost, stack))
                return;
            
            InteractionHand hand = p.getItemInHand(InteractionHand.MAIN_HAND) == stack ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            stack.hurtAndBreak(1, p, LivingEntity.getSlotForHand(hand));
        }

        if (this.ability == MagicBoltAbility.ETERNAL_ICE) {
            BlockHitResult hit = raycastToGround(level, living, 96.0);
            if (hit == null || hit.getType() != HitResult.Type.BLOCK)
                return;

            BlockPos ground = findGround(level, hit.getBlockPos().above(), 12);
            if (ground == null)
                return;

            int upgradeLevel = getUnlockedLevel(stack);
            ServerLevel sl = (ServerLevel) level;
            IcicleStormUtil.unleash(sl, ground.immutable(), living, upgradeLevel);
            NetworkHandler.sendAoEIndicatorToPlayersAround(sl, ground.immutable(), 12.0f, 100,
                    0x8888DDFF);
            NetworkHandler.sendElementalCircle(sl,
                    new Vec3(ground.getX() + 0.5, ground.getY() + 1.08, ground.getZ() + 0.5),
                    new Vec3(0, 1, 0), ElementalMagicCircleType.WATER,
                    ElementalMagicCircleType.Mode.GROUND_SEAL, 5.2f, 95, 14);

            if (living instanceof Player p && cooldown > 0) {
                p.getCooldowns().addCooldown(this, actualCooldown);
            }
            return;
        }

        if (this.ability == MagicBoltAbility.METEOR) {
            BlockHitResult hit = raycastToGround(level, living, 96.0);
            if (hit == null || hit.getType() != HitResult.Type.BLOCK)
                return;

            BlockPos ground = findGround(level, hit.getBlockPos().above(), 12);
            if (ground == null)
                return;

            MeteorEntity meteor = (MeteorEntity) ModEntities.METEOR.get().create(level);
            if (meteor == null)
                return;

            int upgradeLevel = getUnlockedLevel(stack);
            float explosionRadius = 15.0f; // Level 1
            float visualScale = 4.5f;
            if (upgradeLevel == 2) {
                explosionRadius = 25.0f;
                visualScale = 6.0f;
            } else if (upgradeLevel >= 3) {
                explosionRadius = 40.0f;
                visualScale = 8.0f;
            }

            meteor.configure(ground.immutable(), explosionRadius, 7);
            meteor.setMeteorScale(visualScale);
            meteor.setOwnerId(living.getId());
            meteor.setOwner(living);
            meteor.setLaunchDelayTicks(24); // Let the gigantic FIRE Sky Gate etch open before plunging!
            meteor.spawnAtRandomAngle(ground, 78.0);

            level.addFreshEntity(meteor);

            if (level instanceof ServerLevel sl) {
                Vec3 groundCenter = new Vec3(ground.getX() + 0.5, ground.getY() + 1.12, ground.getZ() + 0.5);
                float skyGateRadius = (upgradeLevel >= 3) ? 30.0f : (upgradeLevel == 2 ? 23.0f : 17.0f);
                NetworkHandler.sendElementalCircle(sl, groundCenter, new Vec3(0, 1, 0),
                        ElementalMagicCircleType.FIRE, ElementalMagicCircleType.Mode.GROUND_SEAL,
                        Math.min(12.0f, explosionRadius * 0.45f), 140, 18);
                Vec3 skyPos = meteor.position();
                Vec3 toGround = groundCenter.subtract(skyPos).normalize();
                NetworkHandler.sendElementalCircle(sl, skyPos, toGround,
                        ElementalMagicCircleType.FIRE, ElementalMagicCircleType.Mode.SKY_GATE,
                        skyGateRadius, 110, 22);
            }

            if (living instanceof Player p) {
                p.getCooldowns().addCooldown(this, actualCooldown);
            }
            return;
        }

        if (this.ability == MagicBoltAbility.AMATEUR_FIREBALL ||
                this.ability == MagicBoltAbility.APPRENTICE_FIREBALL ||
                this.ability == MagicBoltAbility.JOURNEYMAN_FIREBALL ||
                this.ability == MagicBoltAbility.WISE_FIREBALL) {

            FireballProjectileEntity fireball = new FireballProjectileEntity(level, living);
            fireball.configureForGrade(this.ability);
            fireball.launchStraight(living, 1.6F); // Base speed
            level.addFreshEntity(fireball);

            if (level instanceof ServerLevel sl) {
                Vec3 look = living.getLookAngle().normalize();
                NetworkHandler.sendElementalCircle(sl,
                        living.getEyePosition().add(look.scale(1.5)), look,
                        ElementalMagicCircleType.FIRE, ElementalMagicCircleType.Mode.PORTAL_GATE,
                        1.05f, 22, 6);
            }

            BlockHitResult hit = raycastToGround(level, living, 96.0);
            if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
                BlockPos ground = findGround(level, hit.getBlockPos().above(), 12);
                if (ground != null) {
                    NetworkHandler.sendAoEIndicatorToPlayersAround((ServerLevel) level, ground.immutable(),
                            fireball.getExplosionRadius() + 6.0f, 30, 0x88FF3300);
                }
            }

            if (living instanceof Player p) {
                p.getCooldowns().addCooldown(this, actualCooldown);
            }
            return;
        }

        if (this.ability == MagicBoltAbility.SEPSIS) {
            int upgradeLevel = getUnlockedLevel(stack);
            float radiusMult = (upgradeLevel >= 2) ? 3.0F : 1.0F;
            float damageMult = (upgradeLevel >= 3) ? 2.0F : 1.0F;
            float visualScale = (upgradeLevel >= 3) ? 1.40F : (upgradeLevel == 2 ? 1.22F : 1.0F);

            Vec3 look = living.getLookAngle().normalize();
            Vec3 spawnPos = living.getEyePosition().add(look.scale(1.1D)).add(0.0D, -0.15D, 0.0D);
            net.ganyusbathwater.oririmod.entity.custom.PusMineEntity mine =
                    new net.ganyusbathwater.oririmod.entity.custom.PusMineEntity(level, spawnPos.x, spawnPos.y, spawnPos.z, null);
            mine.configurePlayerFired(living, radiusMult, damageMult, visualScale);
            mine.setDeltaMovement(look.scale(1.25D).add(0.0D, 0.14D, 0.0D));
            level.addFreshEntity(mine);

            level.playSound(null, living.blockPosition(), net.minecraft.sounds.SoundEvents.SLIME_SQUISH,
                    net.minecraft.sounds.SoundSource.PLAYERS, 0.9F, 1.15F);

            if (level instanceof ServerLevel sl) {
                NetworkHandler.sendElementalCircle(sl,
                        living.getEyePosition().add(look.scale(1.5)), look,
                        ElementalMagicCircleType.LIGHT,
                        ElementalMagicCircleType.Mode.PORTAL_GATE,
                        0.95f, 20, 6);
            }

            if (living instanceof Player p && actualCooldown > 0) {
                p.getCooldowns().addCooldown(this, actualCooldown);
            }
            return;
        }

        if (this.ability == MagicBoltAbility.BLAZE) {
            int upgradeLevel = getUnlockedLevel(stack);
            HellStaffBurstUtil.unleash((ServerLevel) level, living, upgradeLevel);
        } else {
            MagicBoltEntity bolt = new MagicBoltEntity(level, living);
            bolt.setAbility(this.ability);
            bolt.setUpgradeLevel(getUnlockedLevel(stack));

            float speed = switch (this.ability) {
                case SONIC -> 5.0F;
                case BLAZE -> 2.2F;
                case ENDER -> 1.3F;
                case NORMAL -> 1.6F;
                case EXPLOSIVE -> 2.0F;
                case METEOR -> 1.0F;
                default -> 1.6F;
            };

            bolt.launchStraight(living, speed);
            level.addFreshEntity(bolt);

            if (level instanceof ServerLevel sl) {
                Vec3 look = living.getLookAngle().normalize();
                NetworkHandler.sendElementalCircle(sl,
                        living.getEyePosition().add(look.scale(1.5)), look,
                        ElementalMagicCircleType.forAbility(this.ability),
                        ElementalMagicCircleType.Mode.PORTAL_GATE,
                        0.95f, 20, 6);
            }
        }

        if (living instanceof Player p) {
            p.getCooldowns().addCooldown(this, actualCooldown);
        }
    }

    @Override
    public ModRarity getModRarity() {
        return rarity;
    }

    private int getCastingLevel(ItemStack stack, Level level) {
        var enchants = stack.getOrDefault(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
        return level.registryAccess()
                .registry(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .flatMap(reg -> reg.getHolder(net.ganyusbathwater.oririmod.enchantment.ModEnchantments.CASTING))
                .map(enchants::getLevel)
                .orElse(0);
    }

    private static BlockHitResult raycastToGround(Level level, LivingEntity living, double range) {
        Vec3 eye = living.getEyePosition(1.0f);
        Vec3 look = living.getViewVector(1.0f);
        Vec3 end = eye.add(look.scale(range));
        return level.clip(new ClipContext(
                eye, end,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.ANY,
                living));
    }

    private static BlockPos findGround(Level level, BlockPos start, int maxDrop) {
        BlockPos p = start;
        for (int i = 0; i < maxDrop; i++) {
            if (!level.isEmptyBlock(p) && level.isEmptyBlock(p.above())) {
                return p;
            }
            p = p.below();
        }
        return null;
    }

    // Oberkante des Blocks (inkl. Slabs/Stufen) als Welt-Y ermitteln
    private static double getTopSurfaceY(Level level, BlockPos pos) {
        var state = level.getBlockState(pos);
        var shape = state.getCollisionShape(level, pos);
        if (shape.isEmpty())
            return pos.getY() + 1.0; // Fallback: Blockoberseite
        return pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
    }

    private String getDamageTooltip(ItemStack stack) {
        return switch (this.ability) {
            case SONIC -> {
                int level = getUnlockedLevel(stack);
                if (level >= 3) yield "15.0";
                yield "10.0";
            }
            case BLAZE -> "5.0";
            case NORMAL -> "6.0";
            case AMATEUR_FIREBALL -> "5.0 (Splash)";
            case APPRENTICE_FIREBALL -> "7.5 (Splash)";
            case JOURNEYMAN_FIREBALL -> "10.0 (Splash)";
            case WISE_FIREBALL -> "15.0 (Splash)";
            case EXPLOSIVE -> "3.0 (Radius)";
            case METEOR -> {
                int level = getUnlockedLevel(stack);
                if (level == 2) yield "52.8 (Impact)";
                if (level >= 3) yield "84.3 (Impact)";
                yield "31.8 (Impact)";
            }
            case ETERNAL_ICE -> "Area Magic";
            case SEPSIS -> {
                int level = getUnlockedLevel(stack);
                yield (level >= 3) ? "16.0 (Blast)" : "8.0 (Blast)";
            }
            case ENDER -> "0.0";
            default -> "0.0";
        };
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext context, java.util.List<Component> tooltipComponents, net.minecraft.world.item.TooltipFlag tooltipFlag) {
        String descriptionId = this.getDescriptionId();
        // Element
        String elementKey = descriptionId + ".element";
        // Element is handled by TooltipHandler
        // Mana Cost
        int actualManaCost = ModManaUtil.getActualManaCost(this.manaCost, stack, context);
        if (this.ability != MagicBoltAbility.ENDER) {
        }
        // Level info if METEOR (Staff of Cosmos), ETERNAL_ICE (Staff of Eternal Ice), BLAZE (Staff of Hell), or SONIC (One Thousand Screams)
        // Lore
        String loreKey = descriptionId + ".lore";
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        if (this.ability == MagicBoltAbility.METEOR || this.ability == MagicBoltAbility.ETERNAL_ICE
                || this.ability == MagicBoltAbility.BLAZE || this.ability == MagicBoltAbility.SONIC
                || this.ability == MagicBoltAbility.SEPSIS) {
            int unlockedLevel = getUnlockedLevel(stack);
            net.ganyusbathwater.oririmod.util.TooltipHelper.addLevelInfo(tooltipComponents, descriptionId, unlockedLevel);
        }
        if (this.ability != MagicBoltAbility.BLAZE && this.ability != MagicBoltAbility.ETERNAL_ICE
                && this.ability != MagicBoltAbility.SEPSIS) {
            net.ganyusbathwater.oririmod.util.TooltipHelper.addAbility(tooltipComponents, descriptionId.replace("item", "tooltip") + ".ability");
        }
        net.ganyusbathwater.oririmod.util.TooltipHelper.addManaCost(tooltipComponents, actualManaCost);
        net.ganyusbathwater.oririmod.util.TooltipHelper.addLore(tooltipComponents, loreKey);
        tooltipComponents.addAll(buildModTooltip(stack, context, tooltipFlag));
    }

    @Override
    public int getEnchantmentValue() {
        return 18; // High enchantability for magic weapons
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
    }

    public static int getUnlockedLevel(ItemStack stack) {
        if (stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA)) {
            net.minecraft.nbt.CompoundTag customData = stack
                    .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag();
            if (customData.contains("oriri_level")) {
                return customData.getInt("oriri_level");
            }
        }
        return 1;
    }
}

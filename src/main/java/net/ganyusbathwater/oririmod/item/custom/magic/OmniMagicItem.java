package net.ganyusbathwater.oririmod.item.custom.magic;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.entity.MagicBoltEntity;
import net.ganyusbathwater.oririmod.entity.MeteorEntity;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.mana.ModManaUtil;
import net.ganyusbathwater.oririmod.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class OmniMagicItem extends Item implements ModRarityCarrier {

    private static final ResourceLocation TEX_ARCANE_OUTER = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "textures/effect/magic_circles/blood_outer.png");
    private static final ResourceLocation TEX_ARCANE_MID = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "textures/effect/magic_circles/blood_mid.png");
    private static final ResourceLocation TEX_ARCANE_INNER = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID,
            "textures/effect/magic_circles/blood_inner.png");

    public enum OmniAbility {
        BOLT_NORMAL, BOLT_SONIC, BOLT_BLAZE, BOLT_ENDER, BOLT_EXPLOSIVE, BOLT_METEOR,
        STAFF_GROW, STAFF_REGEN, STAFF_HASTE;

        public boolean isBolt() {
            return this.name().startsWith("BOLT_");
        }

        public boolean isStaff() {
            return this.name().startsWith("STAFF_");
        }

        public MagicBoltAbility toBolt() {
            return switch (this) {
                case BOLT_SONIC -> MagicBoltAbility.SONIC;
                case BOLT_BLAZE -> MagicBoltAbility.BLAZE;
                case BOLT_ENDER -> MagicBoltAbility.ENDER;
                case BOLT_EXPLOSIVE -> MagicBoltAbility.EXPLOSIVE;
                case BOLT_METEOR -> MagicBoltAbility.METEOR;
                default -> MagicBoltAbility.NORMAL;
            };
        }

        public MagicStaffAction toStaff() {
            return switch (this) {
                case STAFF_GROW -> MagicStaffAction.GROW;
                case STAFF_REGEN -> MagicStaffAction.REGEN;
                case STAFF_HASTE -> MagicStaffAction.HASTE;
                default -> null;
            };
        }

        public int getManaCost() {
            return switch (this) {
                case BOLT_SONIC -> 12;
                case BOLT_BLAZE -> 8;
                case BOLT_ENDER -> 18;
                case BOLT_EXPLOSIVE -> 20;
                case BOLT_METEOR -> 40;
                case BOLT_NORMAL -> 5;
                case STAFF_GROW -> 6;
                case STAFF_REGEN -> 20;
                case STAFF_HASTE -> 12;
            };
        }
    }

    public enum MagicStaffAction {
        GROW, REGEN, HASTE
    }

    private static final String NBT_SELECTED = "OmniAbility";

    private final ModRarity rarity;
    private final int cooldown;
    private final int effectDuration;
    private final int effectAmplifier;

    private static final float METEOR_OUTER_RADIUS_PLAYER = 1.2f;
    private static final float METEOR_OUTER_DISTANCE_PLAYER = 1.6f;
    private static final float METEOR_MID_RADIUS_GROUND = 7.0f;
    private static final float METEOR_INNER_RADIUS_GROUND = 5.0f;

    public OmniMagicItem(Properties props, ModRarity rarity, int cooldown, int effectDuration, int effectAmplifier) {
        super(props);
        this.rarity = rarity;
        this.cooldown = cooldown;
        this.effectDuration = effectDuration;
        this.effectAmplifier = effectAmplifier;
    }

    @Override
    public ModRarity getModRarity() {
        return rarity;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        OmniAbility ab = getSelected(stack);
        return (ab.isBolt() ? UseAnim.BOW : UseAnim.NONE);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        OmniAbility ab = getSelected(stack);

        int castingLevel = getCastingLevel(stack, level);
        int actualCooldown = cooldown;
        if (castingLevel > 0) {
            actualCooldown = Math.max(1, (int)(cooldown * (1.0f - (castingLevel * 0.15f))));
        }

        // Fähigkeit durchschalten mit Shift
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                OmniAbility next = nextAbility(ab);
                setSelected(stack, next);
                player.displayClientMessage(Component.literal("Fähigkeit: " + prettyName(next)), true);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        // Bolt-Fähigkeiten werden "aufgeladen"
        if (ab.isBolt()) {
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }

        // Staff-Fähigkeiten wirken sofort
        MagicStaffAction sa = ab.toStaff();
        if (sa == null)
            return InteractionResultHolder.pass(stack);

        switch (sa) {
            case GROW -> {
                BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
                if (!level.isClientSide && hit.getType() == HitResult.Type.BLOCK) {
                    BlockPos pos = hit.getBlockPos();
                    ServerLevel sl = (ServerLevel) level;
                    boolean ok = tryBonemeal(sl, pos) || tryBonemeal(sl, pos.above());
                    if (ok && ModManaUtil.tryConsumeMana(player, ab.getManaCost(), stack)) {
                        net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                                sl, new Vec3(pos.getX() + 0.5, pos.getY() + 1.08, pos.getZ() + 0.5),
                                new Vec3(0, 1, 0), ElementalMagicCircleType.NATURE,
                                ElementalMagicCircleType.Mode.GROUND_SEAL, 1.45f, 30, 8);
                        player.getCooldowns().addCooldown(this, actualCooldown);
                        stack.hurtAndBreak(1, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
                    }
                }
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
            case REGEN -> {
                if (!level.isClientSide && level instanceof ServerLevel sl) {
                    if (ModManaUtil.tryConsumeMana(player, ab.getManaCost(), stack)) {
                        player.addEffect(
                                new MobEffectInstance(MobEffects.REGENERATION, effectDuration, effectAmplifier));
                        net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                                sl, player.position().add(0, 0.10, 0), new Vec3(0, 1, 0),
                                ElementalMagicCircleType.LIGHT, ElementalMagicCircleType.Mode.GROUND_SEAL,
                                1.85f, 36, 10);
                        player.getCooldowns().addCooldown(this, actualCooldown);
                        stack.hurtAndBreak(1, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
                    }
                }
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
            case HASTE -> {
                if (!level.isClientSide && level instanceof ServerLevel sl) {
                    if (ModManaUtil.tryConsumeMana(player, ab.getManaCost(), stack)) {
                        player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, effectDuration, effectAmplifier));
                        net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                                sl, player.position().add(0, 0.10, 0), new Vec3(0, 1, 0),
                                ElementalMagicCircleType.EARTH, ElementalMagicCircleType.Mode.GROUND_SEAL,
                                1.85f, 36, 10);
                        player.getCooldowns().addCooldown(this, actualCooldown);
                        stack.hurtAndBreak(1, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
                    }
                }
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
            default -> {
                return InteractionResultHolder.pass(stack);
            }
        }
    }

    @Override
    public void onUseTick(Level level, LivingEntity living, ItemStack stack, int remainingUseDuration) {
        OmniAbility ab = getSelected(stack);
        if (!level.isClientSide || !ab.isBolt())
            return;

        ElementalMagicCircleType el = ElementalMagicCircleType.forAbility(ab.toBolt());
        Vec3 look = living.getViewVector(1.0f).normalize();
        Vec3 handPortalPos = living.getEyePosition(1.0f).add(look.scale(1.55)).add(0, -0.15, 0);
        int usedTicks = getUseDuration(stack, living) - remainingUseDuration;
        int castingLevel = getCastingLevel(stack, level);
        int requiredCharge = castingLevel > 0
                ? Math.max(1, (int) (10 * (1.0f - (castingLevel * 0.15f))))
                : 10;
        net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState.updateChargingCircle(
                living.getId() + ":hand", handPortalPos, look, el,
                ElementalMagicCircleType.Mode.AIM_RING, 0.62f, usedTicks, requiredCharge);

        if (ab == OmniAbility.BOLT_METEOR) {
            BlockHitResult hit = raycastToGround(level, living, 96.0);
            if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
                BlockPos ground = findGround(level, hit.getBlockPos().above(), 12);
                if (ground != null) {
                    double topY = getTopSurfaceY(level, ground);
                    Vec3 groundCenter = new Vec3(ground.getX() + 0.5, topY + 0.08, ground.getZ() + 0.5);
                    net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState.updateChargingCircle(
                            living.getId() + ":ground", groundCenter, new Vec3(0, 1, 0),
                            ElementalMagicCircleType.FIRE, ElementalMagicCircleType.Mode.GROUND_SEAL, 6.4f);
                }
            }
        }
        MagicIndicatorClientState.spawnChargingParticles(level, living);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity living, int timeLeft) {
        OmniAbility ab = getSelected(stack);

        if (level.isClientSide) {
            MagicIndicatorClientState.stopFor(living);
            net.ganyusbathwater.oririmod.client.render.BossMagicCircleClientState.stopChargingCirclesFor(living.getId());
            return;
        }

        // Server: Aktion ausführen
        int usedTicks = getUseDuration(stack, living) - timeLeft;
        int castingLevel = getCastingLevel(stack, level);
        int minCharge = 10;
        int actualCooldown = cooldown;
        if (castingLevel > 0) {
            minCharge = Math.max(1, (int)(minCharge * (1.0f - (castingLevel * 0.15f))));
            actualCooldown = Math.max(1, (int)(cooldown * (1.0f - (castingLevel * 0.15f))));
        }

        if (ab.isBolt()) {
            if (usedTicks < minCharge)
                return;

            if (living instanceof Player p) {
                if (!ModManaUtil.tryConsumeMana(p, ab.getManaCost(), stack))
                    return;
                InteractionHand hand = p.getItemInHand(InteractionHand.MAIN_HAND) == stack ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
                stack.hurtAndBreak(1, p, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
            }

            if (ab == OmniAbility.BOLT_METEOR) {
                BlockHitResult hit = raycastToGround(level, living, 96.0);
                if (hit == null || hit.getType() != HitResult.Type.BLOCK)
                    return;

                BlockPos ground = findGround(level, hit.getBlockPos().above(), 12);
                if (ground == null)
                    return;

                MeteorEntity meteor = (MeteorEntity) ModEntities.METEOR.get().create(level);
                if (meteor == null)
                    return;

                meteor.configure(ground.immutable(), 40.0f, 7);
                meteor.setMeteorScale(8.0f);
                meteor.setOwnerId(living.getId());
                meteor.setLaunchDelayTicks(24);
                meteor.spawnAtRandomAngle(ground, 78.0);

                level.addFreshEntity(meteor);

                if (level instanceof ServerLevel sl) {
                    Vec3 groundCenter = new Vec3(ground.getX() + 0.5, ground.getY() + 1.12, ground.getZ() + 0.5);
                    net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(sl, groundCenter, new Vec3(0, 1, 0),
                            ElementalMagicCircleType.FIRE, ElementalMagicCircleType.Mode.GROUND_SEAL, 12.0f, 140, 18);
                    Vec3 skyPos = meteor.position();
                    net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(sl, skyPos,
                            groundCenter.subtract(skyPos).normalize(),
                            ElementalMagicCircleType.FIRE, ElementalMagicCircleType.Mode.SKY_GATE, 30.0f, 110, 22);
                }

                if (living instanceof Player p) {
                    p.getCooldowns().addCooldown(this, actualCooldown);
                }
                return;
            }

            MagicBoltEntity bolt = new MagicBoltEntity(level, living);
            bolt.setAbility(ab.toBolt());

            float speed = switch (ab) {
                case BOLT_SONIC -> 5.0F;
                case BOLT_BLAZE -> 2.2F;
                case BOLT_ENDER -> 1.3F;
                case BOLT_NORMAL -> 1.6F;
                case BOLT_EXPLOSIVE -> 2.0F;
                case BOLT_METEOR -> 1.0F;
                default -> 1.6F;
            };

            bolt.launchStraight(living, speed);
            level.addFreshEntity(bolt);

            if (level instanceof ServerLevel sl) {
                Vec3 look = living.getLookAngle().normalize();
                net.ganyusbathwater.oririmod.network.NetworkHandler.sendElementalCircle(
                        sl, living.getEyePosition().add(look.scale(1.5)), look,
                        ElementalMagicCircleType.forAbility(ab.toBolt()),
                        ElementalMagicCircleType.Mode.PORTAL_GATE, 0.95f, 20, 6);
            }

            if (living instanceof Player p) {
                p.getCooldowns().addCooldown(this, actualCooldown);
            }
        }
    }

    // ---------- Data Components: Auswahl speichern ----------

    private int getCastingLevel(ItemStack stack, Level level) {
        return stack.getOrDefault(net.minecraft.core.component.DataComponents.ENCHANTMENTS, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY)
                .getLevel(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                        .getHolderOrThrow(net.ganyusbathwater.oririmod.enchantment.ModEnchantments.CASTING));
    }

    private static OmniAbility getSelected(ItemStack stack) {
        net.minecraft.world.item.component.CustomData data = stack
                .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);

        String name = "";
        if (data != null) {
            net.minecraft.nbt.CompoundTag tag = data.copyTag();
            name = tag.getString(NBT_SELECTED);
        }

        try {
            return name.isEmpty() ? OmniAbility.BOLT_NORMAL : OmniAbility.valueOf(name);
        } catch (IllegalArgumentException ex) {
            return OmniAbility.BOLT_NORMAL;
        }
    }

    private static void setSelected(ItemStack stack, OmniAbility ab) {
        net.minecraft.world.item.component.CustomData data = stack
                .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);

        net.minecraft.nbt.CompoundTag tag = (data != null) ? data.copyTag() : new net.minecraft.nbt.CompoundTag();

        tag.putString(NBT_SELECTED, ab.name());
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.of(tag));
    }

    private static OmniAbility nextAbility(OmniAbility current) {
        OmniAbility[] vals = OmniAbility.values();
        int idx = (current.ordinal() + 1) % vals.length;
        return vals[idx];
    }

    private static String prettyName(OmniAbility ab) {
        return switch (ab) {
            case BOLT_NORMAL -> "Bolt: Normal";
            case BOLT_SONIC -> "Bolt: Sonic";
            case BOLT_BLAZE -> "Bolt: Blaze";
            case BOLT_ENDER -> "Bolt: Ender";
            case BOLT_EXPLOSIVE -> "Bolt: Explosiv";
            case BOLT_METEOR -> "Bolt: Meteor";
            case STAFF_GROW -> "Stab: Wachsen";
            case STAFF_REGEN -> "Stab: Regeneration";
            case STAFF_HASTE -> "Stab: Eile";
        };
    }

    // ---------- Utils (Raycast / Bonemeal) ----------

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

    private static double getTopSurfaceY(Level level, BlockPos pos) {
        var state = level.getBlockState(pos);
        var shape = state.getCollisionShape(level, pos);
        if (shape.isEmpty())
            return pos.getY() + 1.0;
        return pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
    }

    private static boolean tryBonemeal(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof BonemealableBlock growable) {
            if (growable.isValidBonemealTarget(level, pos, state)) {
                if (growable.isBonemealSuccess(level, level.random, pos, state)) {
                    growable.performBonemeal(level, level.random, pos, state);
                }
                return true;
            }
        }
        return false;
    }

    private String getDamageTooltip(OmniAbility ab) {
        if (!ab.isBolt()) return "0.0";
        return switch (ab.toBolt()) {
            case SONIC -> "10.0";
            case BLAZE -> "5.0";
            case NORMAL -> "6.0";
            case AMATEUR_FIREBALL -> "5.0 (Splash)";
            case APPRENTICE_FIREBALL -> "7.5 (Splash)";
            case JOURNEYMAN_FIREBALL -> "10.0 (Splash)";
            case WISE_FIREBALL -> "15.0 (Splash)";
            case EXPLOSIVE -> "3.0 (Radius)";
            case METEOR -> "4.0 (Power)";
            case ETERNAL_ICE -> "Area Magic";
            case ENDER -> "0.0";
            default -> "0.0";
        };
    }

    private String getAbilityElementKey(OmniAbility ab) {
        return switch (ab) {
            case BOLT_SONIC -> "item.oririmod.one_thousand_screams.element";
            case BOLT_BLAZE -> "item.oririmod.staff_of_hell.element";
            case BOLT_ENDER -> "item.oririmod.staff_of_void.element";
            case BOLT_EXPLOSIVE -> "item.oririmod.dodoco.element";
            case BOLT_METEOR -> "item.oririmod.staff_of_cosmos.element";
            case BOLT_NORMAL -> "item.oririmod.book_of_amateur.element";
            case STAFF_GROW -> "item.oririmod.staff_of_forest.element";
            case STAFF_REGEN -> "item.oririmod.staff_of_wise.element";
            case STAFF_HASTE -> "item.oririmod.staff_of_earth.element";
        };
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext context, java.util.List<Component> tooltipComponents, net.minecraft.world.item.TooltipFlag tooltipFlag) {
        OmniAbility ab = getSelected(stack);
        // Active Ability
        tooltipComponents.add(Component.literal("Selected: " + prettyName(ab)).withStyle(net.minecraft.ChatFormatting.GOLD));
        // Element is handled by TooltipHandler
        // Mana Cost
        int actualManaCost = net.ganyusbathwater.oririmod.mana.ModManaUtil.getActualManaCost(ab.getManaCost(), stack, context);
        if (ab.isBolt() && ab.toBolt() != MagicBoltAbility.ENDER) {
        }
        // We do not append the lore as per the markdown instructions.
        net.ganyusbathwater.oririmod.util.TooltipHelper.addAbility(tooltipComponents, "tooltip.oririmod.staff_of_almighty.ability");
        net.ganyusbathwater.oririmod.util.TooltipHelper.addManaCost(tooltipComponents, actualManaCost);
        net.ganyusbathwater.oririmod.util.TooltipHelper.addLore(tooltipComponents, "tooltip.oririmod.staff_of_almighty.lore");
        tooltipComponents.addAll(buildModTooltip(stack, context, tooltipFlag));
    }

    @Override
    public int getEnchantmentValue() {
        return 18; // High enchantability for magic weapons
    }

    @Override
    public boolean isEnchantable(net.minecraft.world.item.ItemStack stack) {
        return true;
    }
}
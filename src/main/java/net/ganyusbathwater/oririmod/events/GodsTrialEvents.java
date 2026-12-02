package net.ganyusbathwater.oririmod.events;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.world.GodsTrialData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = OririMod.MOD_ID)
public class GodsTrialEvents {

    /**
     * Stores the 25% True Damage portion of a Creeper's raw damage during God's Trial,
     * keyed to the active DamageContainer so the remaining 75% is reduced by armor,
     * Blast Protection / explosion resistance, Resistance effect, and elemental resistances
     * before the unmitigated 25% portion is added back in LivingDamageEvent.Pre.
     */
    private static final Map<DamageContainer, Float> CREEPER_TRUE_DAMAGE =
            Collections.synchronizedMap(new WeakHashMap<>());

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onCreeperIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (!(target.level() instanceof ServerLevel serverLevel)) return;
        if (!GodsTrialData.get(serverLevel).isActive()) return;

        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof Creeper) && !(source.getDirectEntity() instanceof Creeper)) {
            return;
        }
        if (target.isInvulnerableTo(source)) {
            return;
        }

        float rawDamage = event.getAmount();
        if (rawDamage <= 0.0f) return;

        float truePortion = rawDamage * 0.25f;
        float normalPortion = rawDamage * 0.75f;

        CREEPER_TRUE_DAMAGE.put(event.getContainer(), truePortion);
        event.setAmount(normalPortion);
    }

    private static boolean isGodsTrialMob(LivingEntity entity) {
        if (entity.getPersistentData().getBoolean("OririSummoned")) {
            return false;
        }
        return entity instanceof Monster
                || entity instanceof net.minecraft.world.entity.monster.Enemy
                || net.ganyusbathwater.oririmod.util.ModTags.Entities.isNoxus(entity)
                || net.ganyusbathwater.oririmod.util.ModTags.Entities.isMachine(entity)
                || net.ganyusbathwater.oririmod.util.ModTags.Entities.isDemiHuman(entity);
    }

    @SubscribeEvent
    public static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        Level level = event.getLevel().getLevel();
        if (level instanceof ServerLevel serverLevel && event.getEntity() instanceof LivingEntity mob && isGodsTrialMob(mob)) {
            GodsTrialData data = GodsTrialData.get(serverLevel);
            if (data.isActive()) {
                // Buff Health by 50%
                var maxHealth = mob.getAttribute(Attributes.MAX_HEALTH);
                if (maxHealth != null) {
                    maxHealth.setBaseValue(maxHealth.getBaseValue() * 1.5);
                    mob.setHealth(mob.getMaxHealth());
                }

                // Buff Attack Damage by 75%
                var attackDamage = mob.getAttribute(Attributes.ATTACK_DAMAGE);
                if (attackDamage != null) {
                    attackDamage.setBaseValue(attackDamage.getBaseValue() * 1.75);
                }

                // Add 0.25 Knockback Resistance
                var knockbackResistance = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
                if (knockbackResistance != null) {
                    knockbackResistance.setBaseValue(knockbackResistance.getBaseValue() + 0.25);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDamage(LivingDamageEvent.Pre event) {
        Float creeperTruePortion = CREEPER_TRUE_DAMAGE.remove(event.getContainer());
        if (creeperTruePortion != null && creeperTruePortion > 0.0f) {
            event.setNewDamage(event.getNewDamage() + creeperTruePortion);
        }

        LivingEntity target = event.getEntity();
        if (!isGodsTrialMob(target)) return;
        if (!(target.level() instanceof ServerLevel serverLevel)) return;

        GodsTrialData data = GodsTrialData.get(serverLevel);
        if (data.isActive()) {
            // Anti-Kill command & Bypasses Invulnerability immunity
            if (event.getSource().is(DamageTypes.GENERIC_KILL) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                event.setNewDamage(0.0f);
                return;
            }

            // One-Shot Protection from players
            if (event.getSource().getEntity() instanceof Player) {
                if (event.getNewDamage() > target.getMaxHealth()) {
                    event.setNewDamage(1.0f);
                }
            }
        }
    }
}

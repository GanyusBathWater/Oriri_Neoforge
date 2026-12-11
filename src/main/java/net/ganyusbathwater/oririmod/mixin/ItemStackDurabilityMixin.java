package net.ganyusbathwater.oririmod.mixin;

import net.ganyusbathwater.oririmod.race.PlayerRace;
import net.ganyusbathwater.oririmod.race.RaceHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Consumer;

@Mixin(ItemStack.class)
public abstract class ItemStackDurabilityMixin {

    @ModifyVariable(
            method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"),
            argsOnly = true
    )
    private int oririmod$doubleDurabilityLoss(int amount, int orig, ServerLevel level, LivingEntity entity, Consumer<Item> onBreak) {
        if (amount > 0 && entity instanceof Player player) {
            PlayerRace race = RaceHelper.getPlayerRace(player);
            if ((race == PlayerRace.KITSUNE || race == PlayerRace.ORC) && player.getRandom().nextFloat() < 0.25F) {
                return amount * 2;
            }
        }
        return amount;
    }
}

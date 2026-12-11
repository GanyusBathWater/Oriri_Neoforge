package net.ganyusbathwater.oririmod.race;

import net.ganyusbathwater.oririmod.item.ModItems;
import net.ganyusbathwater.oririmod.item.custom.cosmetic.RacialEssenceItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;

public final class RaceHelper {

    private RaceHelper() {}

    public static ItemStack getEquippedRaceStack(Player player) {
        if (player == null) return ItemStack.EMPTY;
        return CuriosApi.getCuriosInventory(player)
                .flatMap(inv -> inv.findFirstCurio(stack -> stack.getItem() instanceof RacialEssenceItem))
                .map(slotResult -> slotResult.stack())
                .orElse(ItemStack.EMPTY);
    }

    public static PlayerRace getPlayerRace(Player player) {
        ItemStack stack = getEquippedRaceStack(player);
        if (!stack.isEmpty() && stack.getItem() instanceof RacialEssenceItem racialItem) {
            return racialItem.getRace();
        }
        return PlayerRace.HUMAN;
    }

    public static boolean hasRace(Player player, PlayerRace race) {
        return getPlayerRace(player) == race;
    }

    public static boolean hasCurio(Player player, Item item) {
        if (player == null) return false;
        return CuriosApi.getCuriosInventory(player)
                .map(inv -> inv.findFirstCurio(item).isPresent())
                .orElse(false);
    }

    public static boolean hasCosmeticOrRace(Player player, Item cosmeticItem, PlayerRace race) {
        return hasRace(player, race) || hasCurio(player, cosmeticItem);
    }

    public static ItemStack getCosmeticOrRaceStack(Player player, Item cosmeticItem, PlayerRace race) {
        ItemStack raceStack = getEquippedRaceStack(player);
        if (!raceStack.isEmpty() && raceStack.getItem() instanceof RacialEssenceItem r && r.getRace() == race) {
            return raceStack;
        }
        if (player == null) return ItemStack.EMPTY;
        return CuriosApi.getCuriosInventory(player)
                .flatMap(inv -> inv.findFirstCurio(cosmeticItem))
                .map(slotResult -> slotResult.stack())
                .orElse(ItemStack.EMPTY);
    }

    public static boolean shouldShowElvenEars(Player player) {
        if (player == null) return false;
        if (getPlayerRace(player).hasElvenEars()) {
            return true;
        }
        return hasCurio(player, ModItems.ELVEN_JEWLERY.get())
                || hasCurio(player, ModItems.ARACHNE_ESSENCE.get())
                || hasCurio(player, ModItems.FAIRY_ESSENCE.get())
                || hasCurio(player, ModItems.DRYAD_BULB.get())
                || hasCurio(player, ModItems.FUNGUS_ESSENCE.get());
    }
}

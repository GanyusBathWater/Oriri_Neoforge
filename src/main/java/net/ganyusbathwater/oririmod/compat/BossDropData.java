package net.ganyusbathwater.oririmod.compat;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.entity.ModEntities;
import net.ganyusbathwater.oririmod.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * Canonical registry of Boss Drops for EMI and JEI recipe viewers.
 * Necessary because OririMod bosses use custom multi-tick defeat sequences
 * and Vanilla bosses receive extra drops via NeoForge Global Loot Modifiers.
 */
public final class BossDropData {

    private BossDropData() {
    }

    public record DropEntry(
            Item item,
            int minCount,
            int maxCount,
            float chance,
            boolean perNearbyPlayer,
            boolean requiresGodsTrial
    ) {
        public boolean hasRange() {
            return minCount != maxCount;
        }

        public String rangeBadge() {
            return minCount + "-" + maxCount;
        }

        public String chanceBadge() {
            if (requiresGodsTrial) {
                return "Trial";
            }
            int pct = Math.round(chance * 100.0f);
            return pct + "%";
        }

        public int chanceBadgeColor() {
            if (requiresGodsTrial) {
                return 0xFF55FF;
            }
            return chance >= 1.0f ? 0x55FF55 : 0xFFFF55;
        }

        public List<Component> buildTooltipLines() {
            List<Component> lines = new ArrayList<>();
            int pct = Math.round(chance * 100.0f);
            lines.add(Component.translatable("gui.oririmod.boss_drops.chance", pct + "%")
                    .withStyle(chance >= 1.0f ? ChatFormatting.GREEN : ChatFormatting.YELLOW));

            if (hasRange()) {
                lines.add(Component.translatable("gui.oririmod.boss_drops.amount_range", minCount, maxCount)
                        .withStyle(ChatFormatting.AQUA));
            }
            if (perNearbyPlayer) {
                lines.add(Component.translatable("gui.oririmod.boss_drops.per_player")
                        .withStyle(ChatFormatting.GRAY));
            }
            if (requiresGodsTrial) {
                lines.add(Component.translatable("gui.oririmod.boss_drops.gods_trial")
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            return lines;
        }
    }

    public record BossEntry(
            ResourceLocation id,
            EntityType<?> entityType,
            Item spawnEgg,
            List<DropEntry> drops
    ) {
    }

    public static List<BossEntry> getAllBossDrops() {
        return List.of(
                // --- OririMod Bosses ---
                new BossEntry(
                        ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "boss_drops/blizza"),
                        ModEntities.BLIZZA.get(),
                        ModItems.BLIZZA_SPAWN_EGG.get(),
                        List.of(
                                new DropEntry(ModItems.POWER_SOUL.get(), 1, 1, 1.0f, false, false),
                                new DropEntry(ModItems.BLUE_ICE_INGOT.get(), 10, 32, 1.0f, true, false),
                                new DropEntry(ModItems.STAFF_OF_ETERNAL_ICE.get(), 1, 1, 1.0f, false, true)
                        )
                ),
                new BossEntry(
                        ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "boss_drops/deviartras"),
                        ModEntities.DEVIARTRAS.get(),
                        ModItems.DEVIARTRAS_SPAWN_EGG.get(),
                        List.of(
                                new DropEntry(ModItems.POWER_SOUL.get(), 1, 1, 1.0f, false, false),
                                new DropEntry(ModItems.ANCIENT_INGOT.get(), 10, 32, 1.0f, true, false),
                                new DropEntry(ModItems.IVY_BOTANIC_GUIDE.get(), 1, 1, 1.0f, false, true)
                        )
                ),
                new BossEntry(
                        ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "boss_drops/patientia"),
                        ModEntities.PATIENTIA.get(),
                        ModItems.PATIENTIA_SPAWN_EGG.get(),
                        List.of(
                                new DropEntry(ModItems.POWER_SOUL.get(), 1, 1, 1.0f, false, false),
                                new DropEntry(ModItems.CRYSTAL_INGOT.get(), 10, 32, 1.0f, true, false),
                                new DropEntry(ModItems.ORAPHIM_BOW.get(), 1, 1, 1.0f, false, true)
                        )
                ),

                // --- Vanilla Bosses (with OririMod drops) ---
                new BossEntry(
                        ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "boss_drops/ender_dragon"),
                        EntityType.ENDER_DRAGON,
                        Items.ENDER_DRAGON_SPAWN_EGG,
                        List.of(
                                new DropEntry(ModItems.POWER_SOUL.get(), 1, 1, 1.0f, false, false),
                                new DropEntry(ModItems.IRAS_SOUL_FRAGMENT.get(), 1, 1, 1.0f, false, false)
                        )
                ),
                new BossEntry(
                        ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "boss_drops/wither"),
                        EntityType.WITHER,
                        Items.WITHER_SPAWN_EGG,
                        List.of(
                                new DropEntry(Items.NETHER_STAR, 1, 1, 1.0f, false, false),
                                new DropEntry(ModItems.POWER_SOUL.get(), 1, 1, 1.0f, false, false)
                        )
                ),
                new BossEntry(
                        ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "boss_drops/warden"),
                        EntityType.WARDEN,
                        Items.WARDEN_SPAWN_EGG,
                        List.of(
                                new DropEntry(Items.SCULK_CATALYST, 1, 1, 1.0f, false, false),
                                new DropEntry(ModItems.POWER_SOUL.get(), 1, 1, 1.0f, false, false),
                                new DropEntry(ModItems.ONE_THOUSAND_SCREAMS.get(), 1, 1, 0.25f, false, false)
                        )
                ),
                new BossEntry(
                        ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "boss_drops/elder_guardian"),
                        EntityType.ELDER_GUARDIAN,
                        Items.ELDER_GUARDIAN_SPAWN_EGG,
                        List.of(
                                new DropEntry(Items.WET_SPONGE, 1, 1, 1.0f, false, false),
                                new DropEntry(ModItems.POWER_SOUL.get(), 1, 1, 1.0f, false, false)
                        )
                ),
                new BossEntry(
                        ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "boss_drops/pandemonius"),
                        ModEntities.PANDEMONIUS.get(),
                        ModItems.PANDEMONIUS_SPAWN_EGG.get(),
                        List.of(
                                new DropEntry(ModItems.POWER_SOUL.get(), 1, 1, 1.0f, false, false),
                                new DropEntry(ModItems.SOUL_SHARD.get(), 2, 4, 1.0f, false, false),
                                new DropEntry(Items.OMINOUS_TRIAL_KEY, 1, 1, 1.0f, false, false),
                                new DropEntry(ModItems.SOUL_COLLECTOR.get(), 1, 1, 0.25f, false, false)
                        )
                ),
                new BossEntry(
                        ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "boss_drops/pandemonia"),
                        ModEntities.PANDEMONIA.get(),
                        ModItems.PANDEMONIA_SPAWN_EGG.get(),
                        List.of(
                                new DropEntry(ModItems.POWER_SOUL.get(), 1, 1, 1.0f, false, false),
                                new DropEntry(ModItems.SOUL_SHARD.get(), 2, 4, 1.0f, false, false),
                                new DropEntry(Items.OMINOUS_TRIAL_KEY, 1, 1, 1.0f, false, false),
                                new DropEntry(ModItems.SOUL_COLLECTOR.get(), 1, 1, 0.25f, false, false)
                        )
                ),
                new BossEntry(
                        ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "boss_drops/abscess_heart"),
                        ModEntities.ABSCESS_HEART.get(),
                        ModItems.ABSCESS_HEART_SPAWN_EGG.get(),
                        List.of(
                                new DropEntry(ModItems.SEPSIS_ORE.get(), 30, 34, 1.0f, false, false),
                                new DropEntry(ModItems.SCARLET_HEART.get(), 1, 1, 0.25f, false, false),
                                new DropEntry(ModItems.STAFF_OF_SEPSIS.get(), 1, 1, 0.05f, false, false)
                        )
                )
        );
    }
}

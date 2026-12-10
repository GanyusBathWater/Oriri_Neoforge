package net.ganyusbathwater.oririmod.loot;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

public class AddBlockTagLootModifier extends LootModifier {
    public static final MapCodec<AddBlockTagLootModifier> CODEC = RecordCodecBuilder.mapCodec(inst ->
            codecStart(inst).and(inst.group(
                    TagKey.codec(Registries.BLOCK).fieldOf("block_tag").forGetter(m -> m.blockTag),
                    ResourceKey.codec(Registries.LOOT_TABLE).fieldOf("table").forGetter(m -> m.table)
            )).apply(inst, AddBlockTagLootModifier::new)
    );

    private final TagKey<Block> blockTag;
    private final ResourceKey<LootTable> table;

    public AddBlockTagLootModifier(LootItemCondition[] conditionsIn, TagKey<Block> blockTag, ResourceKey<LootTable> table) {
        super(conditionsIn);
        this.blockTag = blockTag;
        this.table = table;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        if (state != null && state.is(this.blockTag)) {
            LootTable lootTable = context.getResolver().get(Registries.LOOT_TABLE, this.table)
                    .map(net.minecraft.core.Holder::value)
                    .orElse(null);
            if (lootTable != null) {
                lootTable.getRandomItemsRaw(context, generatedLoot::add);
            }
        }
        return generatedLoot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return ModLootModifiers.ADD_BLOCK_TAG_LOOT.get();
    }
}

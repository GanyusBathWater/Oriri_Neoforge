package net.ganyusbathwater.oririmod.loot;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.ganyusbathwater.oririmod.race.PlayerRace;
import net.ganyusbathwater.oririmod.race.RaceHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

public class DryadCropLootModifier extends LootModifier {
    public static final MapCodec<DryadCropLootModifier> CODEC = RecordCodecBuilder.mapCodec(inst ->
            codecStart(inst).apply(inst, DryadCropLootModifier::new)
    );

    public DryadCropLootModifier(LootItemCondition[] conditionsIn) {
        super(conditionsIn);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        Entity entity = context.getParamOrNull(LootContextParams.THIS_ENTITY);
        BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);

        if (entity instanceof Player player
                && RaceHelper.hasRace(player, PlayerRace.DRYAD)
                && state != null
                && state.getBlock() instanceof CropBlock crop
                && crop.isMaxAge(state)
                && context.getRandom().nextFloat() < 0.50F) {
            int size = generatedLoot.size();
            for (int i = 0; i < size; i++) {
                generatedLoot.add(generatedLoot.get(i).copy());
            }
        }
        return generatedLoot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return ModLootModifiers.DRYAD_CROP_LOOT.get();
    }
}

package net.ganyusbathwater.oririmod.worldgen.structure;

import com.mojang.serialization.MapCodec;
import net.ganyusbathwater.oririmod.OririMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModStructureTypes {
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, OririMod.MOD_ID);

    public static final Supplier<StructureType<CenteredJigsawStructure>> CENTERED_JIGSAW = STRUCTURE_TYPES.register("centered_jigsaw", () -> type(CenteredJigsawStructure.CODEC));
    public static final Supplier<StructureType<GridStructure>> GRID = STRUCTURE_TYPES.register("grid", () -> type(GridStructure.CODEC));
    public static final Supplier<StructureType<SafeUndergroundJigsawStructure>> SAFE_UNDERGROUND_JIGSAW = STRUCTURE_TYPES.register("safe_underground_jigsaw", () -> type(SafeUndergroundJigsawStructure.CODEC));
    public static final Supplier<StructureType<ElysianOutpostStructure>> ELYSIAN_OUTPOST = STRUCTURE_TYPES.register("elysian_outpost", () -> type(ElysianOutpostStructure.CODEC));
    public static final Supplier<StructureType<ElderwoodsVillageStructure>> ELDERWOODS_VILLAGE = STRUCTURE_TYPES.register("elderwoods_village", () -> type(ElderwoodsVillageStructure.CODEC));

    private static <S extends Structure> StructureType<S> type(MapCodec<S> codec) {
        return () -> codec;
    }

    public static void register(IEventBus eventBus) {
        STRUCTURE_TYPES.register(eventBus);
    }
}

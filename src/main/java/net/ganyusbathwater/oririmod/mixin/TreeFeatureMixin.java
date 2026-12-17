package net.ganyusbathwater.oririmod.mixin;

import com.mojang.serialization.Codec;
import net.ganyusbathwater.oririmod.block.custom.UpgradedSaplingBlock;
import net.ganyusbathwater.oririmod.worldgen.structure.StructureAvoidanceUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelSimulatedReader;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.BiConsumer;
import net.minecraft.world.level.LevelWriter;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LevelAccessor;

@Mixin(TreeFeature.class)
public abstract class TreeFeatureMixin extends Feature<TreeConfiguration> {

    public TreeFeatureMixin(Codec<TreeConfiguration> p_65786_) {
        super(p_65786_);
    }

    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void skipWorldgenTreesNearVillages(FeaturePlaceContext<TreeConfiguration> context,
            CallbackInfoReturnable<Boolean> cir) {
        if (context.level() instanceof WorldGenLevel wgl
                && !(wgl instanceof ServerLevel)
                && !UpgradedSaplingBlock.IS_FORCING_GROWTH.get()
                && StructureAvoidanceUtil.isNearVillage(wgl, context.origin(), 7)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "isAirOrLeaves", at = @At("HEAD"), cancellable = true)
    private static void alwaysReturnTrueIfForced(LevelSimulatedReader level, BlockPos pos,
            CallbackInfoReturnable<Boolean> cir) {
        if (UpgradedSaplingBlock.IS_FORCING_GROWTH.get()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "validTreePos", at = @At("HEAD"), cancellable = true)
    private static void alwaysValidIfForced(LevelSimulatedReader level, BlockPos pos,
            CallbackInfoReturnable<Boolean> cir) {
        if (UpgradedSaplingBlock.IS_FORCING_GROWTH.get()) {
            cir.setReturnValue(true);
        }
    }
}

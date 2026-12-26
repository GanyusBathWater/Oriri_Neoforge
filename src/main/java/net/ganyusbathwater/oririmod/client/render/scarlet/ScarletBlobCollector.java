package net.ganyusbathwater.oririmod.client.render.scarlet;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;

import java.util.ArrayList;
import java.util.List;

/**
 * Lightweight active-pass collector used by ModelPartMixin during ScarletInfectionRenderLayer.
 * Captures every visible bone's exact animated, baby-scaled PoseStack.Pose with zero reflection over EntityModel subclasses.
 */
public final class ScarletBlobCollector {

    public record RecordedPart(ModelPart part, List<ModelPart.Cube> cubes, PoseStack.Pose pose) {
    }

    private static boolean collecting = false;
    private static final List<RecordedPart> RECORDED = new ArrayList<>(32);

    private ScarletBlobCollector() {
    }

    public static boolean isCollecting() {
        return collecting;
    }

    public static void begin() {
        RECORDED.clear();
        collecting = true;
    }

    public static void recordPart(ModelPart part, List<ModelPart.Cube> cubes, PoseStack.Pose pose) {
        if (!collecting) {
            return;
        }
        RECORDED.add(new RecordedPart(part, cubes, pose.copy()));
    }

    public static List<RecordedPart> end() {
        collecting = false;
        return RECORDED;
    }
}

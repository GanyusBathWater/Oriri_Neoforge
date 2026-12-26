package net.ganyusbathwater.oririmod.scarlet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record ScarletInfectionData(boolean infected, long visualSeed) {
    public static final ScarletInfectionData NONE = new ScarletInfectionData(false, 0L);

    public static final Codec<ScarletInfectionData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("infected", false).forGetter(ScarletInfectionData::infected),
            Codec.LONG.optionalFieldOf("visual_seed", 0L).forGetter(ScarletInfectionData::visualSeed)
    ).apply(instance, ScarletInfectionData::new));
}

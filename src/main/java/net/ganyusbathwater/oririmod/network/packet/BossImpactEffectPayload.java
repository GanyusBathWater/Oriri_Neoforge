package net.ganyusbathwater.oririmod.network.packet;

import net.ganyusbathwater.oririmod.OririMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * S2C payload triggering a signature boss impact frame (via {@code AnimeImpactState}) and/or
 * subtle distance-attenuated camera shake for players inside the boss arena.
 */
public record BossImpactEffectPayload(
        double originX, double originY, double originZ,
        float maxRange,
        int impactFrameMs,
        float shakeStrength,
        int shakeDurationMs
) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<BossImpactEffectPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "boss_impact_effect"));

    public static final StreamCodec<FriendlyByteBuf, BossImpactEffectPayload> STREAM_CODEC = StreamCodec.of(
            BossImpactEffectPayload::encode,
            BossImpactEffectPayload::decode
    );

    private static void encode(FriendlyByteBuf buf, BossImpactEffectPayload p) {
        buf.writeDouble(p.originX);
        buf.writeDouble(p.originY);
        buf.writeDouble(p.originZ);
        buf.writeFloat(p.maxRange);
        buf.writeVarInt(p.impactFrameMs);
        buf.writeFloat(p.shakeStrength);
        buf.writeVarInt(p.shakeDurationMs);
    }

    private static BossImpactEffectPayload decode(FriendlyByteBuf buf) {
        return new BossImpactEffectPayload(
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(),
                buf.readVarInt(),
                buf.readFloat(),
                buf.readVarInt()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

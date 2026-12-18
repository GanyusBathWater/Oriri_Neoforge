package net.ganyusbathwater.oririmod.network.packet;

import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sent server -> all clients to synchronize global Visual Debug Menu toggles, White Hole /
 * transition settings, and one-shot FX triggers.
 */
public record SyncVisualDebugPayload(
        boolean lunarSkybox,
        int skyHoleMode,
        boolean fullLensing,
        int colorPresetIndex,
        boolean gapProbe,
        float transitionSpeed,
        boolean scrubOverride,
        float scrubMorph,
        boolean blockDestruction,
        boolean circlesPreview,
        double circlesX,
        double circlesY,
        double circlesZ,
        int triggerType,
        int triggerDurationMs,
        double triggerX,
        double triggerY,
        double triggerZ
) implements CustomPacketPayload {

    public static final int TRIGGER_NONE = 0;
    public static final int TRIGGER_ANIME_IMPACT = 1;
    public static final int TRIGGER_TIMESTOP = 2;
    public static final int TRIGGER_SKY_B2W = 3;
    public static final int TRIGGER_SKY_W2B = 4;

    public static final Type<SyncVisualDebugPayload> TYPE =
            new Type<>(NetworkHandler.SYNC_VISUAL_DEBUG);

    public static final StreamCodec<FriendlyByteBuf, SyncVisualDebugPayload> STREAM_CODEC =
            StreamCodec.of(SyncVisualDebugPayload::encode, SyncVisualDebugPayload::decode);

    private static void encode(FriendlyByteBuf buf, SyncVisualDebugPayload p) {
        buf.writeBoolean(p.lunarSkybox());
        buf.writeVarInt(p.skyHoleMode());
        buf.writeBoolean(p.fullLensing());
        buf.writeVarInt(p.colorPresetIndex());
        buf.writeBoolean(p.gapProbe());
        buf.writeFloat(p.transitionSpeed());
        buf.writeBoolean(p.scrubOverride());
        buf.writeFloat(p.scrubMorph());
        buf.writeBoolean(p.blockDestruction());
        buf.writeBoolean(p.circlesPreview());
        buf.writeDouble(p.circlesX());
        buf.writeDouble(p.circlesY());
        buf.writeDouble(p.circlesZ());
        buf.writeVarInt(p.triggerType());
        buf.writeVarInt(p.triggerDurationMs());
        buf.writeDouble(p.triggerX());
        buf.writeDouble(p.triggerY());
        buf.writeDouble(p.triggerZ());
    }

    private static SyncVisualDebugPayload decode(FriendlyByteBuf buf) {
        return new SyncVisualDebugPayload(
                buf.readBoolean(),
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readFloat(),
                buf.readBoolean(),
                buf.readFloat(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

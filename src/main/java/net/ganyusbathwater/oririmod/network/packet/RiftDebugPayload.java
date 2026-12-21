package net.ganyusbathwater.oririmod.network.packet;

import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sent client -> server from the Visual Debug menu's Rift tab to spawn, gracefully close,
 * or instantly clear {@code RiftEntity} instances (creative/OP only).
 */
public record RiftDebugPayload(
        int action,
        int frameStyleId,
        int interiorStyleId,
        int colorPaletteId,
        float size,
        float rollDeg,
        boolean matchPlayerPitch
) implements CustomPacketPayload {

    public static final int ACTION_SPAWN = 0;
    public static final int ACTION_CLOSE_ALL = 1;
    public static final int ACTION_CLEAR_ALL = 2;

    public static final Type<RiftDebugPayload> TYPE =
            new Type<>(NetworkHandler.RIFT_DEBUG);

    public static final StreamCodec<FriendlyByteBuf, RiftDebugPayload> STREAM_CODEC =
            StreamCodec.of(
                    RiftDebugPayload::encode,
                    RiftDebugPayload::decode
            );

    public static RiftDebugPayload spawn(int frameStyleId, int interiorStyleId, int colorPaletteId,
                                         float size, float rollDeg, boolean matchPlayerPitch) {
        return new RiftDebugPayload(ACTION_SPAWN, frameStyleId, interiorStyleId, colorPaletteId,
                size, rollDeg, matchPlayerPitch);
    }

    public static RiftDebugPayload closeAll() {
        return new RiftDebugPayload(ACTION_CLOSE_ALL, 0, 0, 0, 0.0f, 0.0f, false);
    }

    public static RiftDebugPayload clearAll() {
        return new RiftDebugPayload(ACTION_CLEAR_ALL, 0, 0, 0, 0.0f, 0.0f, false);
    }

    private static void encode(FriendlyByteBuf buf, RiftDebugPayload payload) {
        buf.writeVarInt(payload.action());
        buf.writeVarInt(payload.frameStyleId());
        buf.writeVarInt(payload.interiorStyleId());
        buf.writeVarInt(payload.colorPaletteId());
        buf.writeFloat(payload.size());
        buf.writeFloat(payload.rollDeg());
        buf.writeBoolean(payload.matchPlayerPitch());
    }

    private static RiftDebugPayload decode(FriendlyByteBuf buf) {
        return new RiftDebugPayload(
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readBoolean()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

package net.ganyusbathwater.oririmod.network.packet;

import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sent client -> server from the Visual Debug menu to spawn a Black Hole or White Hole
 * {@code SingularityEntity} in front of the player (creative/OP only).
 */
public record SpawnSingularityPayload(
        boolean fullLensing,
        int ringColor,
        int innerColor,
        int outerColor,
        boolean spawnAsWhiteHole
) implements CustomPacketPayload {

    public static final Type<SpawnSingularityPayload> TYPE =
            new Type<>(NetworkHandler.SPAWN_SINGULARITY);

    public static final StreamCodec<FriendlyByteBuf, SpawnSingularityPayload> STREAM_CODEC =
            StreamCodec.of(
                    SpawnSingularityPayload::encode,
                    SpawnSingularityPayload::decode
            );

    private static void encode(FriendlyByteBuf buf, SpawnSingularityPayload payload) {
        buf.writeBoolean(payload.fullLensing());
        buf.writeInt(payload.ringColor());
        buf.writeInt(payload.innerColor());
        buf.writeInt(payload.outerColor());
        buf.writeBoolean(payload.spawnAsWhiteHole());
    }

    private static SpawnSingularityPayload decode(FriendlyByteBuf buf) {
        return new SpawnSingularityPayload(
                buf.readBoolean(),
                buf.readInt(),
                buf.readInt(),
                buf.readInt(),
                buf.readBoolean()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

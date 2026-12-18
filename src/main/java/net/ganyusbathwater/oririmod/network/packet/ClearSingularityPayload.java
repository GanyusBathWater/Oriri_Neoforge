package net.ganyusbathwater.oririmod.network.packet;

import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sent client -> server from the Visual Debug menu to remove all active {@code SingularityEntity}
 * instances in the player's current level (creative/OP only).
 */
public record ClearSingularityPayload() implements CustomPacketPayload {

    public static final Type<ClearSingularityPayload> TYPE =
            new Type<>(NetworkHandler.CLEAR_SINGULARITY);

    public static final StreamCodec<FriendlyByteBuf, ClearSingularityPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, payload) -> {},
                    buf -> new ClearSingularityPayload()
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

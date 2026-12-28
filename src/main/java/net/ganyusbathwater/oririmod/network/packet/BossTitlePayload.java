package net.ganyusbathwater.oririmod.network.packet;

import net.ganyusbathwater.oririmod.OririMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Generic server-to-client packet that displays a cinematic two-line boss/miniboss intro title
 * overlay on the player's HUD (matching Blizza, Deviartras, and Patientia).
 */
public record BossTitlePayload(String title, String subtitle, int titleColor, int subtitleColor)
        implements CustomPacketPayload {

    public static final Type<BossTitlePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "boss_title"));

    public static final StreamCodec<FriendlyByteBuf, BossTitlePayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeUtf(payload.title(), 128);
                        buf.writeUtf(payload.subtitle(), 128);
                        buf.writeInt(payload.titleColor());
                        buf.writeInt(payload.subtitleColor());
                    },
                    buf -> new BossTitlePayload(
                            buf.readUtf(128),
                            buf.readUtf(128),
                            buf.readInt(),
                            buf.readInt()
                    )
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

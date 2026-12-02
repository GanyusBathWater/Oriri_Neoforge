package net.ganyusbathwater.oririmod.network.packet;

import io.netty.buffer.ByteBuf;
import net.ganyusbathwater.oririmod.OririMod;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Syncs the bitmask of permanent-bonus consumables already claimed by the player
 * so client tooltips accurately reflect whether the one-time permanent effect was granted.
 */
public record SyncConsumedFoodsPayload(int claimedMask) implements CustomPacketPayload {

    public static final Type<SyncConsumedFoodsPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "sync_consumed_foods")
    );

    public static final StreamCodec<ByteBuf, SyncConsumedFoodsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SyncConsumedFoodsPayload::claimedMask,
            SyncConsumedFoodsPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

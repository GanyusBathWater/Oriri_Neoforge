package net.ganyusbathwater.oririmod.network.packet;

import io.netty.buffer.ByteBuf;
import net.ganyusbathwater.oririmod.OririMod;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.UUID;

/**
 * Syncs party teammates who currently have True Vision active (and their detection radius)
 * so only the user and teammates in the same party/dungeon see illuminated entities.
 */
public record SyncPartyTrueVisionPayload(List<Entry> holders) implements CustomPacketPayload {

    public static final Type<SyncPartyTrueVisionPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "sync_party_true_vision")
    );

    public record Entry(UUID playerUuid, int radiusBlocks) {
        public static final StreamCodec<ByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Entry::playerUuid,
                ByteBufCodecs.VAR_INT, Entry::radiusBlocks,
                Entry::new
        );
    }

    public static final StreamCodec<ByteBuf, SyncPartyTrueVisionPayload> STREAM_CODEC = StreamCodec.composite(
            Entry.STREAM_CODEC.apply(ByteBufCodecs.list()), SyncPartyTrueVisionPayload::holders,
            SyncPartyTrueVisionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

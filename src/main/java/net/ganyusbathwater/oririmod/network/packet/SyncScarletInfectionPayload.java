package net.ganyusbathwater.oririmod.network.packet;

import io.netty.buffer.ByteBuf;
import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record SyncScarletInfectionPayload(int entityId, boolean infected, long visualSeed) implements CustomPacketPayload {

    public static final Type<SyncScarletInfectionPayload> TYPE = new Type<>(NetworkHandler.SYNC_SCARLET_INFECTION);

    public static final StreamCodec<ByteBuf, SyncScarletInfectionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SyncScarletInfectionPayload::entityId,
            ByteBufCodecs.BOOL, SyncScarletInfectionPayload::infected,
            ByteBufCodecs.VAR_LONG, SyncScarletInfectionPayload::visualSeed,
            SyncScarletInfectionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

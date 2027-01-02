package net.ganyusbathwater.oririmod.network.packet;

import net.ganyusbathwater.oririmod.OririMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client -&gt; Server sync of the local Arachne player's sticky-surface climbing state and surface normal.
 */
public record SyncArachneClimbToServerPayload(
        boolean climbing,
        float normalX,
        float normalY,
        float normalZ
) implements CustomPacketPayload {

    public static final Type<SyncArachneClimbToServerPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "sync_arachne_climb_c2s"));

    public static final StreamCodec<FriendlyByteBuf, SyncArachneClimbToServerPayload> STREAM_CODEC =
            StreamCodec.ofMember(SyncArachneClimbToServerPayload::write, SyncArachneClimbToServerPayload::new);

    public SyncArachneClimbToServerPayload(FriendlyByteBuf buf) {
        this(buf.readBoolean(), buf.readFloat(), buf.readFloat(), buf.readFloat());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeBoolean(this.climbing);
        buf.writeFloat(this.normalX);
        buf.writeFloat(this.normalY);
        buf.writeFloat(this.normalZ);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

package net.ganyusbathwater.oririmod.network.packet;

import net.ganyusbathwater.oririmod.OririMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server -&gt; Tracking clients broadcast of an Arachne player's climbing state and surface normal
 * so remote players render tilted smoothly onto walls, slopes, and ceilings.
 */
public record SyncArachneClimbToClientPayload(
        int playerId,
        boolean climbing,
        float normalX,
        float normalY,
        float normalZ
) implements CustomPacketPayload {

    public static final Type<SyncArachneClimbToClientPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "sync_arachne_climb_s2c"));

    public static final StreamCodec<FriendlyByteBuf, SyncArachneClimbToClientPayload> STREAM_CODEC =
            StreamCodec.ofMember(SyncArachneClimbToClientPayload::write, SyncArachneClimbToClientPayload::new);

    public SyncArachneClimbToClientPayload(FriendlyByteBuf buf) {
        this(buf.readInt(), buf.readBoolean(), buf.readFloat(), buf.readFloat(), buf.readFloat());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeInt(this.playerId);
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

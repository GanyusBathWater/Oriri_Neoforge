package net.ganyusbathwater.oririmod.network.packet;

import io.netty.buffer.ByteBuf;
import net.ganyusbathwater.oririmod.OririMod;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Server-to-client packet syncing active dungeon pathfinding waypoint symbols for the current stage.
 */
public record SyncDungeonWaypointsPayload(List<WaypointEntry> waypoints) implements CustomPacketPayload {

    public record WaypointEntry(double x, double y, double z, boolean isRiddle, int hideRadius, String label) {}

    public static final Type<SyncDungeonWaypointsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "sync_dungeon_waypoints"));

    public static final StreamCodec<ByteBuf, SyncDungeonWaypointsPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                List<WaypointEntry> list = payload.waypoints();
                buf.writeInt(list.size());
                for (WaypointEntry entry : list) {
                    buf.writeDouble(entry.x());
                    buf.writeDouble(entry.y());
                    buf.writeDouble(entry.z());
                    buf.writeBoolean(entry.isRiddle());
                    buf.writeInt(entry.hideRadius());
                    ByteBufCodecs.STRING_UTF8.encode(buf, entry.label() != null ? entry.label() : "");
                }
            },
            buf -> {
                int count = Math.max(0, Math.min(buf.readInt(), 128));
                List<WaypointEntry> list = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    double x = buf.readDouble();
                    double y = buf.readDouble();
                    double z = buf.readDouble();
                    boolean isRiddle = buf.readBoolean();
                    int hideRadius = buf.readInt();
                    String label = ByteBufCodecs.STRING_UTF8.decode(buf);
                    list.add(new WaypointEntry(x, y, z, isRiddle, hideRadius, label));
                }
                return new SyncDungeonWaypointsPayload(list);
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

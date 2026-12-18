package net.ganyusbathwater.oririmod.network.packet;

import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C payload for the Skybox White Hole Rain boss attack:
 * <ul>
 *     <li>{@code EVENT_START_STREAK (0)}: Spawns a far-sky Bezier glowing comet streak erupting from the White Hole.</li>
 *     <li>{@code EVENT_IMPACT_FLASH (1)}: Spawns a glowing shockwave flash burst at a projectile impact site.</li>
 *     <li>{@code EVENT_BARRAGE_STATE (2)}: Updates whether a White Hole Rain attack is currently active (for UI gating).</li>
 * </ul>
 */
public record WhiteHoleBarragePayload(
        int eventType,
        double p0x, double p0y, double p0z,
        double p1x, double p1y, double p1z,
        double p2x, double p2y, double p2z,
        int durationTicks,
        int ringColor,
        int innerColor,
        int outerColor,
        float scale,
        boolean flag
) implements CustomPacketPayload {

    public static final int EVENT_START_STREAK = 0;
    public static final int EVENT_IMPACT_FLASH = 1;
    public static final int EVENT_BARRAGE_STATE = 2;

    public static final Type<WhiteHoleBarragePayload> TYPE =
            new Type<>(NetworkHandler.WHITE_HOLE_BARRAGE);

    public static final StreamCodec<FriendlyByteBuf, WhiteHoleBarragePayload> STREAM_CODEC =
            StreamCodec.of(WhiteHoleBarragePayload::encode, WhiteHoleBarragePayload::decode);

    public static WhiteHoleBarragePayload streak(
            double p0x, double p0y, double p0z,
            double p1x, double p1y, double p1z,
            double p2x, double p2y, double p2z,
            int durationTicks,
            int ringColor, int innerColor, int outerColor,
            float scale, boolean ambient
    ) {
        return new WhiteHoleBarragePayload(
                EVENT_START_STREAK,
                p0x, p0y, p0z, p1x, p1y, p1z, p2x, p2y, p2z,
                durationTicks, ringColor, innerColor, outerColor, scale, ambient
        );
    }

    public static WhiteHoleBarragePayload impactFlash(
            double x, double y, double z, int ringColor, int innerColor, float scale
    ) {
        return new WhiteHoleBarragePayload(
                EVENT_IMPACT_FLASH,
                x, y, z, 0, 0, 0, 0, 0, 0,
                14, ringColor, innerColor, innerColor, scale, false
        );
    }

    public static WhiteHoleBarragePayload barrageState(boolean active, boolean raining, int ringColor, int innerColor, int outerColor) {
        return new WhiteHoleBarragePayload(
                EVENT_BARRAGE_STATE,
                0, 0, 0, 0, 0, 0, 0, 0, 0,
                raining ? 1 : 0,
                ringColor, innerColor, outerColor, 1.0f, active
        );
    }

    private static void encode(FriendlyByteBuf buf, WhiteHoleBarragePayload p) {
        buf.writeVarInt(p.eventType());
        buf.writeDouble(p.p0x());
        buf.writeDouble(p.p0y());
        buf.writeDouble(p.p0z());
        buf.writeDouble(p.p1x());
        buf.writeDouble(p.p1y());
        buf.writeDouble(p.p1z());
        buf.writeDouble(p.p2x());
        buf.writeDouble(p.p2y());
        buf.writeDouble(p.p2z());
        buf.writeVarInt(p.durationTicks());
        buf.writeInt(p.ringColor());
        buf.writeInt(p.innerColor());
        buf.writeInt(p.outerColor());
        buf.writeFloat(p.scale());
        buf.writeBoolean(p.flag());
    }

    private static WhiteHoleBarragePayload decode(FriendlyByteBuf buf) {
        return new WhiteHoleBarragePayload(
                buf.readVarInt(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readVarInt(),
                buf.readInt(), buf.readInt(), buf.readInt(),
                buf.readFloat(),
                buf.readBoolean()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

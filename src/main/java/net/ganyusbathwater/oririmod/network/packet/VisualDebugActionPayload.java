package net.ganyusbathwater.oririmod.network.packet;

import net.ganyusbathwater.oririmod.network.NetworkHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sent client -> server when an OP/creative player clicks a toggle, trigger, or slider
 * in the Visual Debug Menu so the effect is synchronized globally to all players.
 */
public record VisualDebugActionPayload(int actionId, float param) implements CustomPacketPayload {

    public static final int TOGGLE_LUNAR_SKYBOX = 0;
    public static final int TRIGGER_ANIME_IMPACT = 1;
    public static final int TRIGGER_TIMESTOP = 2;
    public static final int TOGGLE_CIRCLES_PREVIEW = 3;
    public static final int CYCLE_SKY_HOLE_MODE = 4;
    public static final int TOGGLE_LENSING_MODE = 5;
    public static final int CYCLE_COLOR_PRESET = 6;
    public static final int TOGGLE_GAP_PROBE = 7;
    public static final int SKY_TRANSITION_B2W = 8;
    public static final int SKY_TRANSITION_W2B = 9;
    public static final int ENTITY_TRANSITION_B2W = 10;
    public static final int ENTITY_TRANSITION_W2B = 11;
    public static final int CYCLE_TRANSITION_SPEED = 12;
    public static final int TOGGLE_SCRUB_LOCK = 13;
    public static final int SET_SCRUB_MORPH = 14;
    public static final int TOGGLE_BLOCK_DESTRUCTION = 15;
    public static final int TRIGGER_WHITE_HOLE_RAIN = 16;

    public VisualDebugActionPayload(int actionId) {
        this(actionId, 0.0f);
    }

    public static final Type<VisualDebugActionPayload> TYPE =
            new Type<>(NetworkHandler.VISUAL_DEBUG_ACTION);

    public static final StreamCodec<FriendlyByteBuf, VisualDebugActionPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeVarInt(p.actionId());
                        buf.writeFloat(p.param());
                    },
                    buf -> new VisualDebugActionPayload(buf.readVarInt(), buf.readFloat())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

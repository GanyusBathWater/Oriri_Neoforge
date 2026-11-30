package net.ganyusbathwater.oririmod.network.packet;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.util.ElementalMagicCircleType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * S2C payload instructing nearby clients to spawn a shader-compatible, self-building 3D
 * elemental magic circle (ground seal, vertical projectile gate, overhead sky gate, or shockwave).
 */
public record SpawnElementalCirclePayload(
        double x, double y, double z,
        float nx, float ny, float nz,
        ElementalMagicCircleType element,
        ElementalMagicCircleType.Mode mode,
        float radius,
        int durationTicks,
        int buildTicks,
        int delayTicks
) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<SpawnElementalCirclePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, "spawn_elemental_circle"));

    public static final StreamCodec<FriendlyByteBuf, SpawnElementalCirclePayload> STREAM_CODEC = StreamCodec.of(
            SpawnElementalCirclePayload::encode,
            SpawnElementalCirclePayload::decode
    );

    private static void encode(FriendlyByteBuf buf, SpawnElementalCirclePayload p) {
        buf.writeDouble(p.x);
        buf.writeDouble(p.y);
        buf.writeDouble(p.z);
        buf.writeFloat(p.nx);
        buf.writeFloat(p.ny);
        buf.writeFloat(p.nz);
        buf.writeEnum(p.element);
        buf.writeEnum(p.mode);
        buf.writeFloat(p.radius);
        buf.writeVarInt(p.durationTicks);
        buf.writeVarInt(p.buildTicks);
        buf.writeVarInt(p.delayTicks);
    }

    private static SpawnElementalCirclePayload decode(FriendlyByteBuf buf) {
        return new SpawnElementalCirclePayload(
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readEnum(ElementalMagicCircleType.class),
                buf.readEnum(ElementalMagicCircleType.Mode.class),
                buf.readFloat(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt()
        );
    }

    public Vec3 center() { return new Vec3(x, y, z); }
    public Vec3 normal() { return new Vec3(nx, ny, nz); }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

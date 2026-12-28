/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.network;

import com.howlingwerewolf.HowlingWerewolf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Decoupled S2C visual payload driving Enhanced-grade 3D additive world light geometry,
 * camera impact/FOV cues, and screen-edge feedback for Silver-Oath Hunter skills & sword slashes.
 */
public record HunterSkillVisualPacket(
        int casterId,
        Kind kind,
        Vec3 origin,
        Vec3 target,
        float radius,
        int tier,
        int comboStep,
        int durationTicks
) implements CustomPacketPayload {
    public enum Kind {
        HAWKEYE_PULSE,
        SILVER_SNARE_ZONE,
        MOON_JUDGMENT_CAST,
        JUDGMENT_DETONATE,
        SWORD_SLASH,
        ALPHA_TRIAL_IGNITE,
        ALPHA_TRIAL_ARRIVE,
        ALPHA_TRIAL_REVIVE,
        ALPHA_TRIAL_BARRIER_HIT,
        ALPHA_TRIAL_VICTORY,
        CLEAR_SNARES
    }

    public static final Type<HunterSkillVisualPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "hunter_skill_visual"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HunterSkillVisualPacket> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.casterId());
                buf.writeEnum(p.kind());
                buf.writeDouble(p.origin().x);
                buf.writeDouble(p.origin().y);
                buf.writeDouble(p.origin().z);
                buf.writeDouble(p.target().x);
                buf.writeDouble(p.target().y);
                buf.writeDouble(p.target().z);
                buf.writeFloat(p.radius());
                buf.writeVarInt(p.tier());
                buf.writeVarInt(p.comboStep());
                buf.writeVarInt(p.durationTicks());
            },
            buf -> new HunterSkillVisualPacket(
                    buf.readVarInt(),
                    buf.readEnum(Kind.class),
                    new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                    new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                    buf.readFloat(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt()
            )
    );

    @Override
    public Type<HunterSkillVisualPacket> type() {
        return TYPE;
    }

    public static void handle(HunterSkillVisualPacket packet, IPayloadContext context) {
        com.howlingwerewolf.hunter.client.HunterSkillVisuals.receive(packet);
    }
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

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
) {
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

    public static void encode(HunterSkillVisualPacket p, FriendlyByteBuf buf) {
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
    }

    public static HunterSkillVisualPacket decode(FriendlyByteBuf buf) {
        return new HunterSkillVisualPacket(
                buf.readVarInt(),
                buf.readEnum(Kind.class),
                new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                buf.readFloat(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt()
        );
    }

    public static void handle(HunterSkillVisualPacket packet, Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.howlingwerewolf.hunter.client.HunterSkillVisuals.receive(packet));
        context.get().setPacketHandled(true);
    }
}

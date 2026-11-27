/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.network;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.ability.ScentTracking;
import com.howlingwerewolf.client.ClientSkillVisuals;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Transient, server-authored cues. Ongoing gameplay state is synchronized separately. */
public record SkillVisualPacket(int casterId, long gameTick, Effect effect) implements CustomPacketPayload {
    private enum Kind { MOONBLOOD_BURST, MOONBLOOD_RESONANCE, MOONBLOOD_CRASH, BLOODY_BITE, SCENT_WAVE }

    public sealed interface Effect permits MoonbloodBurst, MoonbloodResonance, MoonbloodCrash, BloodyBite, ScentWave {}
    public record MoonbloodBurst(Vec3 feet) implements Effect {}
    public record MoonbloodResonance(Vec3 from, Vec3 to, Vec3 feet) implements Effect {}
    public record MoonbloodCrash(Vec3 feet, float height) implements Effect {}
    public record BloodyBite(int targetId, Vec3 feet, Vec3 strike, float width, float height) implements Effect {}
    public record ScentWave(Vec3 origin, ScentTracking.Mode mode, float range, boolean fullMoon, boolean rain)
            implements Effect {}

    public static final Type<SkillVisualPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "skill_visual"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SkillVisualPacket> STREAM_CODEC =
            StreamCodec.of(SkillVisualPacket::encode, SkillVisualPacket::decode);

    private static void encode(RegistryFriendlyByteBuf buf, SkillVisualPacket packet) {
        buf.writeVarInt(packet.casterId);
        buf.writeVarLong(packet.gameTick);
        switch (packet.effect) {
            case MoonbloodBurst burst -> {
                buf.writeEnum(Kind.MOONBLOOD_BURST);
                buf.writeVec3(burst.feet());
            }
            case MoonbloodResonance link -> {
                buf.writeEnum(Kind.MOONBLOOD_RESONANCE);
                buf.writeVec3(link.from());
                buf.writeVec3(link.to());
                buf.writeVec3(link.feet());
            }
            case MoonbloodCrash crash -> {
                buf.writeEnum(Kind.MOONBLOOD_CRASH);
                buf.writeVec3(crash.feet());
                buf.writeFloat(crash.height());
            }
            case BloodyBite bite -> {
                buf.writeEnum(Kind.BLOODY_BITE);
                buf.writeVarInt(bite.targetId());
                buf.writeVec3(bite.feet());
                buf.writeVec3(bite.strike());
                buf.writeFloat(bite.width());
                buf.writeFloat(bite.height());
            }
            case ScentWave wave -> {
                buf.writeEnum(Kind.SCENT_WAVE);
                buf.writeVec3(wave.origin());
                buf.writeEnum(wave.mode());
                buf.writeFloat(wave.range());
                buf.writeBoolean(wave.fullMoon());
                buf.writeBoolean(wave.rain());
            }
        }
    }

    private static SkillVisualPacket decode(RegistryFriendlyByteBuf buf) {
        int casterId = buf.readVarInt();
        long gameTick = buf.readVarLong();
        Effect effect = switch (buf.readEnum(Kind.class)) {
            case MOONBLOOD_BURST -> new MoonbloodBurst(buf.readVec3());
            case MOONBLOOD_RESONANCE -> new MoonbloodResonance(buf.readVec3(), buf.readVec3(), buf.readVec3());
            case MOONBLOOD_CRASH -> new MoonbloodCrash(buf.readVec3(), buf.readFloat());
            case BLOODY_BITE -> new BloodyBite(buf.readVarInt(), buf.readVec3(), buf.readVec3(),
                    buf.readFloat(), buf.readFloat());
            case SCENT_WAVE -> new ScentWave(buf.readVec3(), buf.readEnum(ScentTracking.Mode.class),
                    buf.readFloat(), buf.readBoolean(), buf.readBoolean());
        };
        return new SkillVisualPacket(casterId, gameTick, effect);
    }

    @Override public Type<SkillVisualPacket> type() { return TYPE; }

    public static void handle(SkillVisualPacket packet, IPayloadContext context) {
        ClientSkillVisuals.receive(packet);
    }
}

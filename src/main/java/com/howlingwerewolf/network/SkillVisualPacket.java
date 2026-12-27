/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.network;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.ability.ScentTracking;
import com.howlingwerewolf.client.ClientSkillVisuals;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/** Transient, server-authored cues. Ongoing gameplay state is synchronized separately. */
public record SkillVisualPacket(int casterId, long gameTick, Effect effect) implements CustomPacketPayload {
    private enum Kind {
        MOONBLOOD_BURST, MOONBLOOD_RESONANCE, MOONBLOOD_CRASH, BLOODY_BITE, SCENT_WAVE,
        TRANSFORM, WOLF_SPIRIT_SUMMON, POUNCE_LAUNCH, POUNCE_IMPACT, TRIAL_CUE, WOUND_MARK, SPIRIT_TRAIL, CLAW_STRIKE,
        ALPHA_PACK_SUMMON, SEISMIC_HOWL
    }

    public sealed interface Effect permits MoonbloodBurst, MoonbloodResonance, MoonbloodCrash, BloodyBite,
            ScentWave, Transform, WolfSpiritSummon, PounceLaunch, PounceImpact, TrialCue, WoundMark, SpiritTrail,
            ClawStrike, AlphaPackSummon, SeismicHowl {}
    public record SeismicHowl(Vec3 feet, WerewolfForm form, float eyeHeight, float radius) implements Effect {}
    public record MoonbloodBurst(Vec3 feet) implements Effect {}
    public record MoonbloodResonance(Vec3 from, Vec3 to, Vec3 feet) implements Effect {}
    public record MoonbloodCrash(Vec3 feet, float height) implements Effect {}
    public record BloodyBite(int targetId, Vec3 feet, Vec3 strike, float width, float height) implements Effect {}
    public record ScentWave(Vec3 origin, ScentTracking.Mode mode, float range, boolean fullMoon, boolean rain)
            implements Effect {}

    public enum TransformCause { VOLUNTARY, FULL_MOON }
    public enum ShiftSound { SILENT, WOLF_IN, WOLF_OUT, QUAD_IN, QUAD_OUT, BEAST_IN, BEAST_OUT }
    public record Transform(Vec3 feet, WerewolfForm from, WerewolfForm to, TransformCause cause,
                            ShiftSound sound) implements Effect {}

    public record WolfSpiritSummon(Vec3 feet, List<Vec3> arrivals) implements Effect {
        public WolfSpiritSummon {
            arrivals = List.copyOf(arrivals);
            if (arrivals.size() > 5) throw new IllegalArgumentException("Too many wolf spirit arrivals");
        }
    }

    public record PounceLaunch(Vec3 feet, Vec3 direction, WerewolfForm form) implements Effect {}
    public record PounceImpact(Vec3 feet, WerewolfForm form, float radius) implements Effect {}
    public enum TrialMoment { ACTIVATION, HUNTERS_ARRIVE, ALPHA_ARRIVES, ALPHA_REVIVES, VICTORY, BARRIER_IMPACT, BROTHER_COMPLETE, REALM_WAVE }
    public record TrialCue(TrialMoment moment, Vec3 center, Vec3 focus, int phase, boolean alphaRevived, byte trialKind,
                           List<Vec3> arrivals) implements Effect {
        public TrialCue {
            arrivals = List.copyOf(arrivals);
            if (arrivals.size() > 8) throw new IllegalArgumentException("Too many realm trial arrivals");
        }

        public TrialCue(TrialMoment moment, Vec3 center, Vec3 focus, int phase, boolean alphaRevived, byte trialKind) {
            this(moment, center, focus, phase, alphaRevived, trialKind, List.of());
        }
    }
    public record WoundMark(int remainingTicks, boolean poisoned) implements Effect {}
    public record SpiritTrail() implements Effect {}
    public record ClawStrike(int targetId, Vec3 center, float heading, WerewolfForm form, int flags) implements Effect {
        public static final int LONG_CLAWS = 1;
        public static final int FIRE_CLAWS = 1 << 1;
        public static final int MOONBLOOD = 1 << 2;
        public static final int CRITICAL = 1 << 3;
        public static final int REVERSE = 1 << 4;

        public boolean has(int flag) { return (flags & flag) != 0; }

        public Vec3 direction() {
            return new Vec3(Math.cos(heading), 0, Math.sin(heading));
        }
    }
    public record AlphaPackSummon(Vec3 origin, List<Vec3> arrivals, boolean revived) implements Effect {
        public AlphaPackSummon {
            arrivals = List.copyOf(arrivals);
            if (arrivals.size() > 8) throw new IllegalArgumentException("Too many alpha pack arrivals");
        }
    }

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
            case Transform change -> {
                buf.writeEnum(Kind.TRANSFORM);
                buf.writeVec3(change.feet());
                buf.writeEnum(change.from());
                buf.writeEnum(change.to());
                buf.writeEnum(change.cause());
                buf.writeEnum(change.sound());
            }
            case SeismicHowl howl -> {
                buf.writeEnum(Kind.SEISMIC_HOWL);
                buf.writeVec3(howl.feet());
                buf.writeEnum(howl.form());
                buf.writeFloat(howl.eyeHeight());
                buf.writeFloat(howl.radius());
            }
            case WolfSpiritSummon summon -> {
                buf.writeEnum(Kind.WOLF_SPIRIT_SUMMON);
                buf.writeVec3(summon.feet());
                buf.writeCollection(summon.arrivals(), (out, point) -> out.writeVec3(point));
            }
            case PounceLaunch launch -> {
                buf.writeEnum(Kind.POUNCE_LAUNCH);
                buf.writeVec3(launch.feet());
                buf.writeVec3(launch.direction());
                buf.writeEnum(launch.form());
            }
            case PounceImpact impact -> {
                buf.writeEnum(Kind.POUNCE_IMPACT);
                buf.writeVec3(impact.feet());
                buf.writeEnum(impact.form());
                buf.writeFloat(impact.radius());
            }
            case TrialCue trial -> {
                buf.writeEnum(Kind.TRIAL_CUE);
                buf.writeEnum(trial.moment());
                buf.writeVec3(trial.center());
                buf.writeVec3(trial.focus());
                buf.writeVarInt(trial.phase());
                buf.writeBoolean(trial.alphaRevived());
                buf.writeByte(trial.trialKind());
                buf.writeCollection(trial.arrivals(), (out, arrival) -> out.writeVec3(arrival));
            }
            case WoundMark wound -> {
                buf.writeEnum(Kind.WOUND_MARK);
                buf.writeVarInt(wound.remainingTicks());
                buf.writeBoolean(wound.poisoned());
            }
            case SpiritTrail ignored -> buf.writeEnum(Kind.SPIRIT_TRAIL);
            case ClawStrike strike -> {
                buf.writeEnum(Kind.CLAW_STRIKE);
                buf.writeVarInt(strike.targetId());
                buf.writeVec3(strike.center());
                buf.writeFloat(strike.heading());
                buf.writeEnum(strike.form());
                buf.writeByte(strike.flags());
            }
            case AlphaPackSummon summon -> {
                buf.writeEnum(Kind.ALPHA_PACK_SUMMON);
                buf.writeVec3(summon.origin());
                buf.writeCollection(summon.arrivals(), (out, point) -> out.writeVec3(point));
                buf.writeBoolean(summon.revived());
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
            case TRANSFORM -> new Transform(buf.readVec3(), buf.readEnum(WerewolfForm.class),
                    buf.readEnum(WerewolfForm.class), buf.readEnum(TransformCause.class), buf.readEnum(ShiftSound.class));
            case SEISMIC_HOWL -> new SeismicHowl(buf.readVec3(), buf.readEnum(WerewolfForm.class),
                    buf.readFloat(), buf.readFloat());
            case WOLF_SPIRIT_SUMMON -> new WolfSpiritSummon(buf.readVec3(),
                    buf.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, 5),
                            input -> input.readVec3()));
            case POUNCE_LAUNCH -> new PounceLaunch(buf.readVec3(), buf.readVec3(), buf.readEnum(WerewolfForm.class));
            case POUNCE_IMPACT -> new PounceImpact(buf.readVec3(), buf.readEnum(WerewolfForm.class), buf.readFloat());
            case TRIAL_CUE -> new TrialCue(buf.readEnum(TrialMoment.class), buf.readVec3(), buf.readVec3(),
                    buf.readVarInt(), buf.readBoolean(), buf.readByte(),
                    buf.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, 8), FriendlyByteBuf::readVec3));
            case WOUND_MARK -> new WoundMark(buf.readVarInt(), buf.readBoolean());
            case SPIRIT_TRAIL -> new SpiritTrail();
            case CLAW_STRIKE -> new ClawStrike(buf.readVarInt(), buf.readVec3(), buf.readFloat(),
                    buf.readEnum(WerewolfForm.class), buf.readUnsignedByte());
            case ALPHA_PACK_SUMMON -> new AlphaPackSummon(buf.readVec3(),
                    buf.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, 8),
                            input -> input.readVec3()),
                    buf.readBoolean());
        };
        return new SkillVisualPacket(casterId, gameTick, effect);
    }

    @Override public Type<SkillVisualPacket> type() { return TYPE; }

    public static void handle(SkillVisualPacket packet, IPayloadContext context) {
        ClientSkillVisuals.receive(packet);
    }
}

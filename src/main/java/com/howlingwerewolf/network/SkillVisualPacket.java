/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.network;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.ability.ScentTracking;
import com.howlingwerewolf.client.ClientSkillVisuals;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Transient, server-authored cues. Ongoing gameplay state is synchronized separately. */
public record SkillVisualPacket(int casterId, long gameTick, Effect effect) {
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

    public static void encode(SkillVisualPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.casterId);
        buf.writeVarLong(packet.gameTick);
        if (packet.effect instanceof MoonbloodBurst burst) {
            buf.writeEnum(Kind.MOONBLOOD_BURST);
            writeVec3(buf, burst.feet());
        } else if (packet.effect instanceof MoonbloodResonance link) {
            buf.writeEnum(Kind.MOONBLOOD_RESONANCE);
            writeVec3(buf, link.from());
            writeVec3(buf, link.to());
            writeVec3(buf, link.feet());
        } else if (packet.effect instanceof MoonbloodCrash crash) {
            buf.writeEnum(Kind.MOONBLOOD_CRASH);
            writeVec3(buf, crash.feet());
            buf.writeFloat(crash.height());
        } else if (packet.effect instanceof BloodyBite bite) {
            buf.writeEnum(Kind.BLOODY_BITE);
            buf.writeVarInt(bite.targetId());
            writeVec3(buf, bite.feet());
            writeVec3(buf, bite.strike());
            buf.writeFloat(bite.width());
            buf.writeFloat(bite.height());
        } else if (packet.effect instanceof ScentWave wave) {
            buf.writeEnum(Kind.SCENT_WAVE);
            writeVec3(buf, wave.origin());
            buf.writeEnum(wave.mode());
            buf.writeFloat(wave.range());
            buf.writeBoolean(wave.fullMoon());
            buf.writeBoolean(wave.rain());
        } else if (packet.effect instanceof Transform change) {
            buf.writeEnum(Kind.TRANSFORM);
            writeVec3(buf, change.feet());
            buf.writeEnum(change.from());
            buf.writeEnum(change.to());
            buf.writeEnum(change.cause());
            buf.writeEnum(change.sound());
        } else if (packet.effect instanceof SeismicHowl howl) {
            buf.writeEnum(Kind.SEISMIC_HOWL);
            writeVec3(buf, howl.feet());
            buf.writeEnum(howl.form());
            buf.writeFloat(howl.eyeHeight());
            buf.writeFloat(howl.radius());
        } else if (packet.effect instanceof WolfSpiritSummon summon) {
            buf.writeEnum(Kind.WOLF_SPIRIT_SUMMON);
            writeVec3(buf, summon.feet());
            buf.writeCollection(summon.arrivals(), (out, point) -> writeVec3(out, point));
        } else if (packet.effect instanceof PounceLaunch launch) {
            buf.writeEnum(Kind.POUNCE_LAUNCH);
            writeVec3(buf, launch.feet());
            writeVec3(buf, launch.direction());
            buf.writeEnum(launch.form());
        } else if (packet.effect instanceof PounceImpact impact) {
            buf.writeEnum(Kind.POUNCE_IMPACT);
            writeVec3(buf, impact.feet());
            buf.writeEnum(impact.form());
            buf.writeFloat(impact.radius());
        } else if (packet.effect instanceof TrialCue trial) {
            buf.writeEnum(Kind.TRIAL_CUE);
            buf.writeEnum(trial.moment());
            writeVec3(buf, trial.center());
            writeVec3(buf, trial.focus());
            buf.writeVarInt(trial.phase());
            buf.writeBoolean(trial.alphaRevived());
            buf.writeByte(trial.trialKind());
            buf.writeCollection(trial.arrivals(), SkillVisualPacket::writeVec3);
        } else if (packet.effect instanceof WoundMark wound) {
            buf.writeEnum(Kind.WOUND_MARK);
            buf.writeVarInt(wound.remainingTicks());
            buf.writeBoolean(wound.poisoned());
        } else if (packet.effect instanceof SpiritTrail) {
            buf.writeEnum(Kind.SPIRIT_TRAIL);
        } else if (packet.effect instanceof ClawStrike strike) {
            buf.writeEnum(Kind.CLAW_STRIKE);
            buf.writeVarInt(strike.targetId());
            writeVec3(buf, strike.center());
            buf.writeFloat(strike.heading());
            buf.writeEnum(strike.form());
            buf.writeByte(strike.flags());
        } else if (packet.effect instanceof AlphaPackSummon summon) {
            buf.writeEnum(Kind.ALPHA_PACK_SUMMON);
            writeVec3(buf, summon.origin());
            buf.writeCollection(summon.arrivals(), (out, point) -> writeVec3(out, point));
            buf.writeBoolean(summon.revived());
        } else {
            throw new IllegalArgumentException("Unknown skill effect: " + packet.effect);
        }
    }

    public static SkillVisualPacket decode(FriendlyByteBuf buf) {
        int casterId = buf.readVarInt();
        long gameTick = buf.readVarLong();
        Effect effect = switch (buf.readEnum(Kind.class)) {
            case MOONBLOOD_BURST -> new MoonbloodBurst(readVec3(buf));
            case MOONBLOOD_RESONANCE -> new MoonbloodResonance(readVec3(buf), readVec3(buf), readVec3(buf));
            case MOONBLOOD_CRASH -> new MoonbloodCrash(readVec3(buf), buf.readFloat());
            case BLOODY_BITE -> new BloodyBite(buf.readVarInt(), readVec3(buf), readVec3(buf),
                    buf.readFloat(), buf.readFloat());
            case SCENT_WAVE -> new ScentWave(readVec3(buf), buf.readEnum(ScentTracking.Mode.class),
                    buf.readFloat(), buf.readBoolean(), buf.readBoolean());
            case TRANSFORM -> new Transform(readVec3(buf), buf.readEnum(WerewolfForm.class),
                    buf.readEnum(WerewolfForm.class), buf.readEnum(TransformCause.class), buf.readEnum(ShiftSound.class));
            case SEISMIC_HOWL -> new SeismicHowl(readVec3(buf), buf.readEnum(WerewolfForm.class),
                    buf.readFloat(), buf.readFloat());
            case WOLF_SPIRIT_SUMMON -> new WolfSpiritSummon(readVec3(buf),
                    buf.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, 5),
                            SkillVisualPacket::readVec3));
            case POUNCE_LAUNCH -> new PounceLaunch(readVec3(buf), readVec3(buf), buf.readEnum(WerewolfForm.class));
            case POUNCE_IMPACT -> new PounceImpact(readVec3(buf), buf.readEnum(WerewolfForm.class), buf.readFloat());
            case TRIAL_CUE -> new TrialCue(buf.readEnum(TrialMoment.class), readVec3(buf), readVec3(buf),
                    buf.readVarInt(), buf.readBoolean(), buf.readByte(),
                    buf.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, 8), SkillVisualPacket::readVec3));
            case WOUND_MARK -> new WoundMark(buf.readVarInt(), buf.readBoolean());
            case SPIRIT_TRAIL -> new SpiritTrail();
            case CLAW_STRIKE -> new ClawStrike(buf.readVarInt(), readVec3(buf), buf.readFloat(),
                    buf.readEnum(WerewolfForm.class), buf.readUnsignedByte());
            case ALPHA_PACK_SUMMON -> new AlphaPackSummon(readVec3(buf),
                    buf.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, 8),
                            SkillVisualPacket::readVec3),
                    buf.readBoolean());
        };
        return new SkillVisualPacket(casterId, gameTick, effect);
    }

    private static void writeVec3(FriendlyByteBuf buf, Vec3 point) {
        buf.writeDouble(point.x);
        buf.writeDouble(point.y);
        buf.writeDouble(point.z);
    }

    private static Vec3 readVec3(FriendlyByteBuf buf) {
        return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    public static void handle(SkillVisualPacket packet, Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientSkillVisuals.receive(packet));
        context.get().setPacketHandled(true);
    }
}

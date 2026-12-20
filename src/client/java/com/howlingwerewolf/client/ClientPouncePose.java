package com.howlingwerewolf.client;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.ability.PounceAbility;
import com.howlingwerewolf.network.PounceMotionPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.WeakHashMap;

public final class ClientPouncePose {
    private record Phase(PounceAbility.Motion motion, long startedAt, float flightTicks) {}
    record Sample(PounceAbility.Motion motion, float ticks, float flightTicks) {}
    private static final Map<LivingEntity, Phase> MOTION = new WeakHashMap<>();

    public static void receive(PounceMotionPacket packet) {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null || !(level.getEntity(packet.entityId()) instanceof Player player)) return;
        switch (packet.motion()) {
            case FLIGHT -> ClientCombatAnimator.start(player, com.howlingwerewolf.client.animation.WerewolfCombatMotion.LAUNCH);
            case LAND -> ClientCombatAnimator.start(player, com.howlingwerewolf.client.animation.WerewolfCombatMotion.LAND);
            case WINDUP -> ClientCombatAnimator.start(player, com.howlingwerewolf.client.animation.WerewolfCombatMotion.COIL);
            case CLEAR -> ClientCombatAnimator.clear(player);
        }
        // Vanilla's entity motion packet clips each component to 3.9 blocks per tick.
        if (packet.motion() == PounceAbility.Motion.FLIGHT && player == minecraft.player) {
            player.setDeltaMovement(packet.velocity());
            player.setOnGround(false);
        } else if (packet.motion() == PounceAbility.Motion.LAND && player == minecraft.player) {
            player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        }
        if (packet.motion() == PounceAbility.Motion.CLEAR) {
            MOTION.remove(player);
        } else {
            var previous = MOTION.get(player);
            long now = level.getGameTime();
            float flightTicks = packet.motion() == PounceAbility.Motion.LAND
                    && previous != null && previous.motion() == PounceAbility.Motion.FLIGHT
                    ? Math.max(0L, now - previous.startedAt()) : 0;
            MOTION.put(player, new Phase(packet.motion(), now, flightTicks));
        }
    }

    static boolean inFlight(Player player) {
        Phase phase = MOTION.get(player);
        return phase != null && phase.motion() == PounceAbility.Motion.FLIGHT
                && player.level().getGameTime() - phase.startedAt() <= PounceAbility.MAX_FLIGHT_TICKS;
    }

    public static boolean flyingLocally() {
        var player = Minecraft.getInstance().player;
        var phase = player == null ? null : sample(player, 0);
        return phase != null
                && (phase.motion() == PounceAbility.Motion.FLIGHT || phase.motion() == PounceAbility.Motion.WINDUP);
    }

    static Sample sample(LivingEntity entity, float partialTick) {
        Phase phase = MOTION.get(entity);
        if (phase == null) return null;
        float ticks = entity.level().getGameTime() - phase.startedAt() + partialTick;
        if (ticks < 0 || ticks > (phase.motion() == PounceAbility.Motion.LAND ? 8 : PounceAbility.MAX_FLIGHT_TICKS)) {
            MOTION.remove(entity);
            return null;
        }
        return new Sample(phase.motion(), ticks, phase.flightTicks());
    }

    static boolean active(HumanoidRenderState state) { return WerewolfRenderData.get(state).pounce() != null; }

    static void apply(HumanoidRenderState state, WerewolfForm form, ModelPart center, ModelPart head,
                      ModelPart right, ModelPart left, ModelPart rightLeg, ModelPart leftLeg) {
        Sample phase = WerewolfRenderData.get(state).pounce();
        if (phase == null) return;
        float ticks = phase.ticks();
        float anticipation = phase.motion() == PounceAbility.Motion.WINDUP ? Mth.clamp((ticks + 1) / 3, 0, 1) : 0;
        float recovery = phase.motion() == PounceAbility.Motion.LAND ? 1 - smooth(ticks / 8) : 0;
        float launch = phase.motion() == PounceAbility.Motion.FLIGHT ? smooth(ticks / 2 + 0.25F) : 0;
        float flightTicks = ticks;
        boolean enhanced = HWClientConfig.enhancedCombatAnimation();
        if (enhanced) {
            switch (phase.motion()) {
                case WINDUP -> anticipation = smooth(ticks / 2.7F);
                case FLIGHT -> {
                    launch = smooth(ticks / 1.85F);
                    anticipation = 1 - launch;
                }
                case LAND -> {
                    float impact = smooth(ticks / 1.35F);
                    flightTicks = phase.flightTicks();
                    launch = (1 - impact) * smooth(flightTicks / 1.85F);
                    recovery *= impact;
                }
                default -> {}
            }
        }
        switch (form) {
            case WEREWOLF -> {
                center.xRot += 0.42F * anticipation + 0.34F * launch + 0.54F * recovery;
                head.xRot -= (0.26F * anticipation + 0.28F * launch + 0.25F * recovery);
                right.xRot = Mth.lerp(launch, right.xRot + 0.72F * anticipation, -1.86F);
                left.xRot = Mth.lerp(launch, left.xRot + 0.62F * anticipation, -1.51F);
                right.xRot -= 0.48F * recovery;
                rightLeg.xRot = Mth.lerp(launch, rightLeg.xRot - 0.50F * recovery, 0.64F);
                leftLeg.xRot = Mth.lerp(launch, leftLeg.xRot + 0.33F * recovery, 0.31F);
            }
            case QUADRUPED -> {
                center.y += 1.35F * anticipation + 1.0F * recovery;
                head.y += 0.80F * anticipation + 0.75F * recovery;
                center.xRot += 0.16F * launch + 0.18F * recovery;
                head.xRot -= 0.15F * anticipation + 0.20F * launch;
                right.xRot = Mth.lerp(launch, right.xRot + 0.38F * anticipation - 0.42F * recovery, -1.24F);
                left.xRot = Mth.lerp(launch, left.xRot + 0.38F * anticipation - 0.36F * recovery, -1.10F);
                rightLeg.xRot = Mth.lerp(launch, rightLeg.xRot - 0.39F * anticipation + 0.38F * recovery, 1.10F);
                leftLeg.xRot = Mth.lerp(launch, leftLeg.xRot - 0.39F * anticipation + 0.38F * recovery, 0.98F);
            }
            case BEAST -> {
                float strike = launch * smooth((flightTicks - 6) / 10);
                center.xRot += 0.19F * anticipation - 0.16F * launch + 0.38F * strike + 0.40F * recovery;
                head.xRot -= 0.13F * anticipation + 0.23F * strike + 0.25F * recovery;
                right.xRot = Mth.lerp(launch, right.xRot + 0.46F * anticipation, Mth.lerp(strike, -2.82F, -0.83F));
                left.xRot = Mth.lerp(launch, left.xRot + 0.46F * anticipation, Mth.lerp(strike, -2.94F, -0.83F));
                right.xRot -= 0.90F * recovery;
                left.xRot -= 0.90F * recovery;
                float gait = enhanced ? 1 - Math.max(anticipation, recovery) : 0;
                rightLeg.xRot = Mth.lerp(launch, gait * rightLeg.xRot - 0.36F * recovery, 0.55F);
                leftLeg.xRot = Mth.lerp(launch, gait * leftLeg.xRot - 0.30F * recovery, 0.49F);
            }
            default -> { }
        }
    }

    private static float smooth(float value) {
        float x = Mth.clamp(value, 0, 1);
        return x * x * (3 - 2 * x);
    }

    private ClientPouncePose() {}
}

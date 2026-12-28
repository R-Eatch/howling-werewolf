/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.animation.ClawComboState;
import com.howlingwerewolf.client.animation.WerewolfCombatMotion;
import com.howlingwerewolf.client.animation.WerewolfCombatMotion.Pose;
import com.howlingwerewolf.network.SkillVisualPacket;
import com.howlingwerewolf.network.SkillVisualPacket.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/** Translates confirmed ability cues and unarmed swings into third-person combat poses. */
public final class ClientCombatAnimator {
    public record SampledPose(Pose pose, boolean rightPaw) {}
    public record BodyFrame(@Nullable SampledPose motion, float swing) {
        public static final BodyFrame IDLE = new BodyFrame(null, 0);
    }

    private record Gesture(WerewolfCombatMotion motion, int start, WerewolfForm form, Pose outgoing) {
        Pose sample(float elapsed) {
            Pose incoming = motion.sample(elapsed / motion.ticks);
            // Clips already ease out of rest. Only crossfade when interrupting a previous gesture.
            return outgoing == Pose.REST ? incoming : outgoing.blend(incoming, smooth(elapsed / 1.6F));
        }
    }

    private static final Map<Player, Gesture> ACTIVE = new WeakHashMap<>();
    private static final Map<Player, ClawComboState> COMBOS = new WeakHashMap<>();

    static void start(Player player, WerewolfCombatMotion motion) {
        if (!HWClientConfig.enhancedCombatAnimation() || !(player instanceof AbstractClientPlayer client)) return;
        var form = WerewolfSkinRenderContext.getForm(client);
        if (form == WerewolfForm.HUMAN) return;
        var previous = ACTIVE.get(player);
        Pose outgoing = previous != null && previous.form == form
                ? previous.sample(player.tickCount - previous.start) : Pose.REST;
        ACTIVE.put(player, new Gesture(motion, player.tickCount, form, outgoing));
    }

    static void clear(Player player) {
        ACTIVE.remove(player);
        COMBOS.remove(player);
    }

    static void reset() {
        ACTIVE.clear();
        COMBOS.clear();
    }

    static void tick(ClientLevel level) {
        if (!HWClientConfig.enhancedCombatAnimation()) {
            if (!ACTIVE.isEmpty() || !COMBOS.isEmpty()) reset();
            return;
        }
        for (AbstractClientPlayer player : level.players()) {
            WerewolfForm form = WerewolfSkinRenderContext.getForm(player);
            if (form == WerewolfForm.HUMAN) {
                clear(player);
                continue;
            }
            observeSwing(player, form);
        }
    }

    static SkillVisualPacket receive(SkillVisualPacket packet, Entity caster) {
        if (!(caster instanceof Player player) || !HWClientConfig.enhancedCombatAnimation()) return packet;
        if (packet.effect() instanceof ClawStrike strike) {
            boolean rightPaw;
            if (player instanceof AbstractClientPlayer client) {
                WerewolfForm form = WerewolfSkinRenderContext.getForm(client);
                if (form != WerewolfForm.HUMAN) observeSwing(client, form);
                ClawComboState combo = COMBOS.get(client);
                rightPaw = combo != null
                        ? combo.pawForHit(client.tickCount, strike.form(), client.swinging,
                                client.swingTime, client.getAttackAnim(0))
                        : !strike.has(ClawStrike.REVERSE);
            } else {
                rightPaw = !strike.has(ClawStrike.REVERSE);
            }
            int flags = strike.flags() & ~ClawStrike.REVERSE;
            if (!rightPaw) flags |= ClawStrike.REVERSE;
            return new SkillVisualPacket(packet.casterId(), packet.gameTick(),
                    new ClawStrike(strike.targetId(), strike.center(), strike.heading(), strike.form(), flags));
        }
        WerewolfCombatMotion motion = packet.effect() instanceof SeismicHowl ? WerewolfCombatMotion.HOWL : null;
        if (packet.effect() instanceof BloodyBite) motion = WerewolfCombatMotion.BITE;
        else if (packet.effect() instanceof WolfSpiritSummon) motion = WerewolfCombatMotion.SPIRIT_CALL;
        else if (packet.effect() instanceof ScentWave) motion = WerewolfCombatMotion.SCENT;
        else if (packet.effect() instanceof MoonbloodBurst) motion = WerewolfCombatMotion.SURGE;
        else if (packet.effect() instanceof MoonbloodCrash) motion = WerewolfCombatMotion.EXHALE;
        if (packet.effect() instanceof Transform) clear(player);
        else if (motion != null) start(player, motion);
        return packet;
    }

    static float attackPhase(Entity caster, WerewolfForm form) {
        return caster instanceof Player player ? player.getAttackAnim(1) : 1F;
    }

    static @Nullable SampledPose sample(AbstractClientPlayer player, WerewolfForm form, float partial) {
        if (!HWClientConfig.enhancedCombatAnimation() || form == WerewolfForm.HUMAN || !player.isAlive()
                || player.isSpectator() || player.isSleeping() || player.isUsingItem()
                || player.isAutoSpinAttack() || WerewolfSkinRenderContext.isPreview(player)) return null;

        observeSwing(player, form);
        boolean mainRight = player.getMainArm() == HumanoidArm.RIGHT;
        Gesture gesture = ACTIVE.get(player);
        Pose cast = null;
        if (gesture != null) {
            float elapsed = player.tickCount - gesture.start + partial;
            if (gesture.form == form && elapsed >= 0 && elapsed < gesture.motion.ticks) {
                cast = gesture.sample(elapsed);
                // Bloody Bite broadcasts its own main-hand swing on contact.
                if (gesture.motion == WerewolfCombatMotion.BITE && elapsed < 6) {
                    return new SampledPose(cast, mainRight);
                }
            } else {
                ACTIVE.remove(player);
            }
        }
        if (ClientPouncePose.active(player) && (cast == null || gesture.motion != WerewolfCombatMotion.LAND)) {
            if (cast != null) return new SampledPose(cast, mainRight);
            return ClientPouncePose.inFlight(player) ? new SampledPose(Pose.REST, mainRight) : null;
        }

        if (!player.getMainHandItem().isEmpty() || mining(player)) {
            return cast == null ? null : new SampledPose(cast, mainRight);
        }

        ClawComboState combo = COMBOS.get(player);
        ClawComboState.Sample attack = combo == null ? null : combo.sample(form, player.getAttackAnim(partial));
        if (attack == null) return cast == null ? null : new SampledPose(cast, mainRight);
        Pose merged = cast == null ? attack.pose() : cast.blend(attack.pose(), attack.pose().strike());
        return new SampledPose(merged, attack.rightPaw());
    }

    private static void observeSwing(AbstractClientPlayer player, WerewolfForm form) {
        if (!player.isAlive() || player.isSpectator() || player.isSleeping()
                || player.isAutoSpinAttack() || WerewolfSkinRenderContext.isPreview(player)) return;
        Gesture gesture = ACTIVE.get(player);
        boolean suppressingForBite = gesture != null && gesture.motion == WerewolfCombatMotion.BITE
                && gesture.form == form && player.tickCount - gesture.start < 6;
        boolean eligible = !suppressingForBite && !player.isUsingItem()
                && player.swingingArm != InteractionHand.OFF_HAND
                && player.getMainHandItem().isEmpty() && !mining(player)
                && !ClientPouncePose.active(player);
        COMBOS.computeIfAbsent(player, ignored -> new ClawComboState())
                .update(player.tickCount, form, player.getAttackAnim(0), player.getAttackAnim(1), eligible);
    }

    private static boolean mining(Player player) {
        Minecraft mc = Minecraft.getInstance();
        return player == mc.player && mc.gameMode != null && mc.gameMode.isDestroying();
    }

    private static float smooth(float x) {
        float t = Mth.clamp(x, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static @Nullable SampledPose bodySample(Object renderer, Entity entity, float age) {
        if (!HWClientConfig.enhancedCombatAnimation() || !(entity instanceof AbstractClientPlayer player)
                || FormTransitionRender.isTransitionPass(renderer, entity)) return null;
        return sample(player, WerewolfSkinRenderContext.getForm(player), Mth.clamp(age - player.tickCount, 0, 1));
    }

    public static void pose(AbstractClientPlayer player, EntityModel<?> model, SampledPose sampled, float age) {
        WerewolfCombatRig.apply(player, model, sampled, age);
    }

    private ClientCombatAnimator() {}
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.client.animation;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.content.HunterCrossbowItem;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * AAA Minecraft Dungeons / Elden Ring inspired third-person & first-person combat and ceremony
 * animator for Silver-Oath Hunters:
 * - Fluid 3-hit sword combo (1: Diagonal Forehand Cleave -> 2: Rising Backhand Sweep -> 3: Heavy Two-Handed Overhead Finisher)
 *   with anticipation wind-up, torso torque, shoulder bank, and subtle grounded leg lunge counter-balance
 * - Heroic trailing sprint carry stance & breathing idle guard with Silver Sword
 * - Progressive crossbow draw brace & punchy shoulder kick recoil
 * - Expressive full-body RPG skill casts (Hawkeye visor sweep, Silver Snare whirling sidearm throw,
 *   Moon Judgment Ash-of-War skyward blade raise) & rhythmic blacksmith tempering strikes
 * Yields cleanly to Elytra flight, swimming/crawling, riptide, and active non-crossbow item use.
 */
public final class HunterClientAnimator {
    private record ActiveCue(HunterNetwork.Cue cue, int startTick, int durationTicks) {}

    private static final class SwordCombo {
        int step; // 0 = diagonal cleave, 1 = rising backhand, 2 = heavy overhead finisher
        boolean wasSwinging;
        int lastSwingTick;
    }

    private static final Map<Player, ActiveCue> CUES = new WeakHashMap<>();
    private static final Map<Player, SwordCombo> COMBOS = new WeakHashMap<>();
    private static Boolean externalSwordAnimModLoaded;

    /**
     * Yields melee sword swing / stance animations when major third-party combat-animation mods
     * (Epic Fight, Better Combat, SlashBlade, etc.) are installed so those mods always take priority.
     */
    public static boolean hasExternalSwordAnimationMod() {
        if (externalSwordAnimModLoaded == null) {
            var mods = net.fabricmc.loader.api.FabricLoader.getInstance();
            externalSwordAnimModLoaded = (
                    mods.isModLoaded("epicfight")
                    || mods.isModLoaded("bettercombat")
                    || mods.isModLoaded("slashblade")
                    || mods.isModLoaded("wom")
            );
        }
        return externalSwordAnimModLoaded;
    }

    public static void triggerCue(Player player, HunterNetwork.Cue cue) {
        if (!HWClientConfig.enhancedCombatAnimation() || player == null) return;
        int dur = switch (cue) {
            case AWAKEN -> 28;
            case HAWKEYE -> 14;
            case SILVER_SNARE -> 15;
            case MOON_JUDGMENT -> 22;
            case FORGE_HAMMER, FORGE_REPAIR -> 12;
            case FORGE_REROLL -> 14;
            case FORGE_ASCEND -> 20;
            case CONTRACT_IGNITE, VILLAGE_BELL -> 16;
            case CROSSBOW_RECOIL, CROSSBOW_RECOIL_OFFHAND -> 8;
            case SWORD_SLASH_1, SWORD_SLASH_2, SWORD_SLASH_3 -> 8;
            case SWORD_PARRY -> 10;
            case SKILL_UPGRADE -> 18;
        };
        if (cue == HunterNetwork.Cue.SWORD_SLASH_1 || cue == HunterNetwork.Cue.SWORD_SLASH_2
                || cue == HunterNetwork.Cue.SWORD_SLASH_3) {
            return; // Combo state tracks live swing phase smoothly without interrupting skill cues
        }
        CUES.put(player, new ActiveCue(cue, player.tickCount, dur));
    }

    public static int currentComboStep(Player player) {
        SwordCombo combo = COMBOS.get(player);
        return combo == null ? 0 : combo.step;
    }

    /** Aligns the local/remote combo step with the server's authoritative SWORD_SLASH broadcast. */
    public static void syncComboStep(Player player, int step) {
        if (player == null) return;
        SwordCombo combo = COMBOS.computeIfAbsent(player, ignored -> new SwordCombo());
        combo.step = Math.floorMod(step, 3);
        combo.lastSwingTick = player.tickCount;
    }

    public static void tick(Player player) {
        if (!HWClientConfig.enhancedCombatAnimation()) return;
        if (!isHumanHunter(player)) {
            COMBOS.remove(player);
            CUES.remove(player);
            return;
        }
        SwordCombo combo = COMBOS.computeIfAbsent(player, ignored -> new SwordCombo());
        boolean swingingSword = player.isSwinging()
                && (player.getCurrentSwing() == null || player.getCurrentSwing().hand() == InteractionHand.MAIN_HAND)
                && player.getMainHandItem().is(ModItems.SILVER_SWORD.get());
        if (swingingSword && !combo.wasSwinging) {
            if (player.tickCount - combo.lastSwingTick > 26) {
                combo.step = 0;
            } else {
                combo.step = (combo.step + 1) % 3;
            }
            combo.lastSwingTick = player.tickCount;
        }
        combo.wasSwinging = swingingSword;
    }

    public static boolean isHumanHunter(Player player) {
        if (player == null || !player.isAlive() || player.isSpectator() || player.isSleeping()) return false;
        if (player == net.minecraft.client.Minecraft.getInstance().player) {
            if (!HunterApi.isHunter(player)) return false;
        } else if (!CUES.containsKey(player) && !player.getMainHandItem().is(ModItems.SILVER_SWORD.get())
                && !(player.getMainHandItem().getItem() instanceof HunterCrossbowItem)
                && !(player.getOffhandItem().getItem() instanceof HunterCrossbowItem)) return false;
        return WerewolfApi.get(player).map(d -> d.getForm() == WerewolfForm.HUMAN).orElse(true);
    }

    private static boolean isSpecialLocomotion(AbstractClientPlayer player) {
        return player.isFallFlying() || player.isVisuallySwimming() || player.isSwimming() || player.isAutoSpinAttack();
    }

    /** Applied at the tail of HumanoidModel#setupAnim for human-form Silver-Oath Hunters. */
    public static void applyThirdPersonPose(HumanoidModel<?> model, AbstractClientPlayer player, float partialTick) {
        if (!HWClientConfig.enhancedCombatAnimation() || !isHumanHunter(player) || isSpecialLocomotion(player)) return;
        applyThirdPersonPoseInner(model, player, partialTick);
        // Keep the player's outer head skin layer (hair/hood/visor) locked to the animated head pose.
        model.hat.loadPose(model.head.storePose());
    }

    private static void applyThirdPersonPoseInner(HumanoidModel<?> model, AbstractClientPlayer player, float partialTick) {
        boolean rightMain = player.getMainArm() == HumanoidArm.RIGHT;
        ModelPart mainArm = rightMain ? model.rightArm : model.leftArm;
        ModelPart offArm = rightMain ? model.leftArm : model.rightArm;
        ModelPart leadLeg = rightMain ? model.rightLeg : model.leftLeg;
        ModelPart trailLeg = rightMain ? model.leftLeg : model.rightLeg;
        float side = rightMain ? 1.0F : -1.0F;
        float time = player.tickCount + partialTick;

        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        boolean offChargedCrossbow = off.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(off);

        // 0. Crossbow progressive tension brace while drawing!
        if (player.isUsingItem() && player.getUseItem().getItem() instanceof HunterCrossbowItem) {
            int used = player.getTicksUsingItem();
            float pull = Mth.clamp((used + partialTick) / 20.0F, 0.0F, 1.0F);
            float ease = smooth(pull);
            model.body.xRot += 0.11F * ease;
            model.body.yRot += side * (-0.14F * ease);
            model.head.xRot -= 0.05F * ease;
            mainArm.xRot -= 0.08F * ease;
            offArm.xRot -= 0.12F * ease;
            return;
        }

        // 0b. Tier 4 Silver Sword Right-Click Guard Block stance (crisp cross-body parry guard + impact recoil)
        if (!hasExternalSwordAnimationMod() && player.isUsingItem() && player.getUseItem().is(ModItems.SILVER_SWORD.get())) {
            boolean offhandGuard = player.getUsedItemHand() == InteractionHand.OFF_HAND;
            ModelPart guardArm = offhandGuard ? offArm : mainArm;
            ModelPart supportArm = offhandGuard ? mainArm : offArm;
            float gSide = offhandGuard ? -side : side;
            boolean otherEmpty = (offhandGuard ? main : off).isEmpty();
            int used = player.getTicksUsingItem();
            float raise = smooth(Mth.clamp((used + partialTick) / 4.0F, 0.0F, 1.0F));
            float parryKick = 0.0F;
            ActiveCue parryCue = CUES.get(player);
            if (parryCue != null && parryCue.cue() == HunterNetwork.Cue.SWORD_PARRY) {
                float el = (player.tickCount - parryCue.startTick()) + partialTick;
                if (el >= 0.0F && el < parryCue.durationTicks()) {
                    float pr = 1.0F - (el / parryCue.durationTicks());
                    parryKick = pr * pr;
                }
            }
            model.body.xRot += 0.08F * raise - 0.09F * parryKick;
            model.body.yRot += gSide * (-0.28F * raise + 0.14F * parryKick);
            guardArm.xRot = Mth.lerp(raise, guardArm.xRot, -1.28F - 0.18F * parryKick);
            guardArm.yRot = gSide * Mth.lerp(raise, 0.0F, -0.74F + 0.16F * parryKick);
            guardArm.zRot = gSide * (0.42F * raise + 0.14F * parryKick);
            if (otherEmpty) {
                supportArm.xRot = Mth.lerp(raise, supportArm.xRot, -0.82F - 0.10F * parryKick);
                supportArm.yRot = -gSide * Mth.lerp(raise, 0.0F, 0.45F);
                supportArm.zRot = -gSide * (0.18F * raise);
            }
            leadLeg.xRot -= 0.14F * raise;
            trailLeg.xRot += 0.12F * raise;
            return;
        }

        // 1. Silver Sword 3-hit Dungeons / Elden-Ring Combat Choreography + Heroic Sprint Carry & Ready Guard
        // Yield sword swings & stances completely when Epic Fight / Better Combat / etc. are installed.
        if (!hasExternalSwordAnimationMod() && main.is(ModItems.SILVER_SWORD.get())
                && !player.isUsingItem() && !offChargedCrossbow) {
            float swing = player.getSwingAnimation(partialTick);
            if (swing > 0.001F && (player.getCurrentSwing() == null || player.getCurrentSwing().hand() == InteractionHand.MAIN_HAND)) {
                SwordCombo combo = COMBOS.get(player);
                int step = combo == null ? 0 : combo.step;
                applySwordComboPose(model, mainArm, offArm, leadLeg, trailLeg, side, swing, step, off.isEmpty());
            } else if (player.isSprinting()) {
                // Heroic Minecraft Dungeons / Elden Ring trailing blade sprint carry!
                float stride = Mth.sin(time * 0.55F) * 0.06F;
                model.body.xRot += 0.14F;
                model.body.yRot += side * (-0.16F);
                mainArm.xRot = Mth.lerp(0.85F, mainArm.xRot, 0.46F + stride);
                mainArm.yRot = side * 0.24F;
                mainArm.zRot = side * 0.34F;
                if (off.isEmpty()) {
                    offArm.xRot = Mth.lerp(0.65F, offArm.xRot, -0.52F - stride * 1.4F);
                    offArm.yRot = -side * 0.22F;
                    offArm.zRot = -side * 0.14F;
                }
            } else {
                // Poised Hunter breathing blade-guard idle stance
                float breath = Mth.sin(time * 0.11F) * 0.035F;
                mainArm.xRot = Mth.lerp(0.58F, mainArm.xRot, -0.38F + breath);
                mainArm.yRot = Mth.lerp(0.45F, mainArm.yRot, -side * 0.14F);
                mainArm.zRot += side * (0.12F + breath * 0.5F);
                if (off.isEmpty()) {
                    offArm.xRot = Mth.lerp(0.42F, offArm.xRot, -0.26F - breath * 0.8F);
                    offArm.zRot -= side * 0.08F;
                }
            }
        }

        // 2. Full-body RPG skill casts, crossbow recoil & blacksmith ceremonies
        if (player.isUsingItem()) return;
        ActiveCue active = CUES.get(player);
        if (active == null) return;
        float elapsed = (player.tickCount - active.startTick()) + partialTick;
        if (elapsed < 0 || elapsed >= active.durationTicks()) {
            if (elapsed >= active.durationTicks()) CUES.remove(player);
            return;
        }
        float p = Mth.clamp(elapsed / active.durationTicks(), 0.0F, 1.0F);
        float env = Mth.sin(p * Mth.PI);

        switch (active.cue()) {
            case HAWKEYE -> {
                // Brisk tactical visor focus sweep + coiled hunter crouch
                float snap = p < 0.28F ? smooth(p / 0.28F) : smooth(1.0F - (p - 0.28F) / 0.72F);
                model.body.xRot += 0.10F * snap;
                model.body.yRot += side * (-0.18F * snap);
                model.head.xRot -= 0.09F * snap;
                model.head.yRot += side * (0.14F * Mth.sin(p * Mth.PI));
                if (off.isEmpty()) {
                    offArm.xRot = Mth.lerp(snap, offArm.xRot, -2.08F);
                    offArm.yRot = -side * Mth.lerp(snap, 0.0F, 0.86F);
                    offArm.zRot = -side * (0.20F * snap);
                }
                mainArm.xRot = Mth.lerp(snap * 0.7F, mainArm.xRot, -0.62F);
            }
            case SILVER_SNARE -> {
                // Athletic whirling sidearm chain-throw: coil -> whip-release -> follow-through
                ModelPart castArm = off.isEmpty() ? offArm : mainArm;
                float armSign = off.isEmpty() ? -side : side;
                if (p < 0.30F) {
                    float w = smooth(p / 0.30F);
                    model.body.yRot += armSign * (-0.42F * w);
                    model.body.xRot += 0.08F * w;
                    castArm.xRot = Mth.lerp(w, castArm.xRot, -0.65F);
                    castArm.yRot = armSign * Mth.lerp(w, 0.0F, 0.92F);
                    castArm.zRot = armSign * (0.55F * w);
                } else {
                    float f = smooth((p - 0.30F) / 0.70F);
                    float release = Mth.sin(f * Mth.PI);
                    model.body.yRot += armSign * Mth.lerp(f, -0.42F, 0.46F) * (1.0F - f * 0.4F);
                    model.body.xRot += 0.16F * release;
                    castArm.xRot = Mth.lerp(release, castArm.xRot, -1.68F);
                    castArm.yRot = armSign * Mth.lerp(f, 0.85F, -0.68F) * release;
                    castArm.zRot = armSign * (0.28F * release);
                    leadLeg.xRot -= 0.24F * release;
                }
            }
            case MOON_JUDGMENT -> {
                // Iconic Elden Ring Ash-of-War skyward blade oath raise!
                if (p < 0.24F) {
                    // Gather crouch
                    float c = smooth(p / 0.24F);
                    model.body.xRot += 0.22F * c;
                    model.head.xRot += 0.14F * c;
                    mainArm.xRot = Mth.lerp(c, mainArm.xRot, -0.85F);
                    if (off.isEmpty()) offArm.xRot = Mth.lerp(c, offArm.xRot, -0.80F);
                } else if (p < 0.76F) {
                    // Radiant skyward thrust & heroic hold
                    float u = smooth(Math.min(1.0F, (p - 0.24F) / 0.20F));
                    float tremor = Mth.sin(p * 34.0F) * 0.03F;
                    model.body.xRot += Mth.lerp(u, 0.22F, -0.14F);
                    model.body.yRot += side * (-0.16F * u);
                    model.head.xRot += Mth.lerp(u, 0.14F, -0.34F);
                    mainArm.xRot = Mth.lerp(u, -0.85F, -2.76F) + tremor;
                    mainArm.yRot = side * Mth.lerp(u, 0.0F, -0.36F);
                    mainArm.zRot = side * (0.14F * u);
                    if (off.isEmpty()) {
                        offArm.xRot = Mth.lerp(u, -0.80F, -2.35F);
                        offArm.yRot = -side * Mth.lerp(u, 0.0F, 0.56F);
                    }
                    leadLeg.xRot -= 0.18F * u;
                    trailLeg.xRot += 0.16F * u;
                } else {
                    // Dignified drop back into ready stance
                    float r = smooth((p - 0.76F) / 0.24F);
                    float inv = 1.0F - r;
                    model.body.xRot -= 0.14F * inv;
                    model.head.xRot -= 0.34F * inv;
                    mainArm.xRot = Mth.lerp(inv, mainArm.xRot, -2.76F);
                    mainArm.yRot = Mth.lerp(inv, mainArm.yRot, -side * 0.36F);
                    if (off.isEmpty()) {
                        offArm.xRot = Mth.lerp(inv, offArm.xRot, -2.35F);
                        offArm.yRot = Mth.lerp(inv, offArm.yRot, -side * 0.56F);
                    }
                }
            }
            case CROSSBOW_RECOIL, CROSSBOW_RECOIL_OFFHAND -> {
                float kick = (1.0F - p) * (1.0F - p);
                float bounce = Mth.sin(p * Mth.PI) * 0.10F;
                model.body.xRot -= 0.11F * kick;
                model.body.yRot += side * (-0.12F * kick);
                mainArm.xRot -= 0.44F * kick - bounce;
                offArm.xRot -= 0.32F * kick - bounce * 0.7F;
                model.head.xRot -= 0.12F * kick;
            }
            case AWAKEN -> {
                if (p < 0.52F) {
                    float t = Mth.sin((p / 0.52F) * Mth.PI);
                    model.body.xRot += 0.32F * t;
                    model.head.xRot += 0.26F * t;
                    mainArm.xRot = Mth.lerp(t, mainArm.xRot, -1.05F);
                    offArm.xRot = Mth.lerp(t, offArm.xRot, -1.05F);
                } else {
                    float t = Mth.sin(((p - 0.52F) / 0.48F) * Mth.PI);
                    model.body.xRot -= 0.14F * t;
                    mainArm.xRot = Mth.lerp(t, mainArm.xRot, -1.95F);
                    offArm.xRot = Mth.lerp(t, offArm.xRot, -1.95F);
                    mainArm.zRot += side * 0.58F * t;
                    offArm.zRot -= side * 0.58F * t;
                    model.head.xRot -= 0.24F * t;
                }
            }
            case FORGE_HAMMER, FORGE_REPAIR -> {
                // Heavy rhythmic anvil strike: high wind-up -> rapid impact -> subtle metallic rebound!
                float target;
                if (p < 0.34F) {
                    target = Mth.lerp(smooth(p / 0.34F), mainArm.xRot, -2.35F);
                    model.body.xRot -= 0.10F * smooth(p / 0.34F);
                } else if (p < 0.62F) {
                    float strike = smooth((p - 0.34F) / 0.28F);
                    target = Mth.lerp(strike, -2.35F, -0.32F);
                    model.body.xRot += 0.16F * strike;
                } else {
                    float rebound = Mth.sin(((p - 0.62F) / 0.38F) * Mth.PI);
                    target = -0.32F - 0.26F * rebound;
                }
                mainArm.xRot = Mth.lerp(env, mainArm.xRot, target);
                mainArm.zRot += side * 0.16F * env;
            }
            case FORGE_REROLL, FORGE_ASCEND -> {
                // Dual-arm mystic tempering flourish
                float lift = Mth.sin(p * Mth.PI);
                model.body.xRot -= 0.12F * lift;
                model.head.xRot -= 0.18F * lift;
                mainArm.xRot = Mth.lerp(lift, mainArm.xRot, -2.15F);
                offArm.xRot = Mth.lerp(lift, offArm.xRot, -2.05F);
                mainArm.zRot += side * 0.36F * lift;
                offArm.zRot -= side * 0.36F * lift;
            }
            case CONTRACT_IGNITE, VILLAGE_BELL -> {
                mainArm.xRot = Mth.lerp(env, mainArm.xRot, -2.25F);
                mainArm.zRot += side * 0.22F * env;
                model.head.xRot -= 0.12F * env;
            }
            case SKILL_UPGRADE -> {
                float lift = Mth.sin(p * Mth.PI);
                model.body.xRot -= 0.10F * lift;
                model.head.xRot -= 0.16F * lift;
                mainArm.xRot = Mth.lerp(lift, mainArm.xRot, -2.10F);
                offArm.xRot = Mth.lerp(lift, offArm.xRot, -1.95F);
                mainArm.zRot += side * 0.30F * lift;
                offArm.zRot -= side * 0.30F * lift;
            }
            default -> {}
        }
    }

    /**
     * Fluid 3-hit Dungeons / Elden-Ring blade choreography with crisp anticipation,
     * explosive mid-arc snap, shoulder bank, torso torque, and grounded leg lunge balance.
     */
    private static void applySwordComboPose(HumanoidModel<?> model, ModelPart mainArm, ModelPart offArm,
                                            ModelPart leadLeg, ModelPart trailLeg, float side,
                                            float swing, int step, boolean freeOffhand) {
        float arc = Mth.sin(swing * Mth.PI);
        if (step == 0) {
            // HIT 1: Heavy Diagonal Forehand Cleave (High-Right -> Low-Left)
            if (swing < 0.22F) {
                float w = smooth(swing / 0.22F);
                model.body.yRot += side * (-0.34F * w);
                model.body.xRot -= 0.08F * w;
                mainArm.xRot = Mth.lerp(w, -0.38F, -2.15F);
                mainArm.yRot = side * Mth.lerp(w, 0.0F, 0.56F);
                mainArm.zRot = side * (0.42F * w);
                if (freeOffhand) {
                    offArm.xRot = Mth.lerp(w, -0.26F, -0.68F);
                    offArm.yRot = -side * (0.35F * w);
                }
            } else {
                float s = smooth((swing - 0.22F) / 0.78F);
                float snap = snapCurve(s);
                model.body.yRot += side * Mth.lerp(snap, -0.34F, 0.44F) * (1.0F - s * 0.35F);
                model.body.xRot += 0.18F * arc;
                mainArm.xRot = Mth.lerp(snap, -2.15F, -0.18F);
                mainArm.yRot = side * Mth.lerp(snap, 0.56F, -0.92F);
                mainArm.zRot = side * Mth.lerp(snap, 0.42F, -0.24F);
                if (freeOffhand) {
                    offArm.xRot = Mth.lerp(snap, -0.68F, 0.36F);
                    offArm.zRot = -side * (0.28F * arc);
                }
                leadLeg.xRot -= 0.22F * arc;
                trailLeg.xRot += 0.16F * arc;
            }
        } else if (step == 1) {
            // HIT 2: Fluid Rising Backhand Reverse Sweep (Low-Left -> High-Right)
            if (swing < 0.20F) {
                float w = smooth(swing / 0.20F);
                model.body.yRot += side * (0.36F * w);
                model.body.xRot += 0.12F * w;
                mainArm.xRot = Mth.lerp(w, -0.35F, -0.42F);
                mainArm.yRot = side * Mth.lerp(w, 0.0F, -0.96F);
                mainArm.zRot = -side * (0.35F * w);
            } else {
                float s = smooth((swing - 0.20F) / 0.80F);
                float snap = snapCurve(s);
                model.body.yRot += side * Mth.lerp(snap, 0.36F, -0.48F) * (1.0F - s * 0.32F);
                model.body.xRot += Mth.lerp(snap, 0.12F, -0.10F) * arc;
                mainArm.xRot = Mth.lerp(snap, -0.42F, -1.96F);
                mainArm.yRot = side * Mth.lerp(snap, -0.96F, 0.62F);
                mainArm.zRot = side * Mth.lerp(snap, -0.35F, 0.48F);
                if (freeOffhand) {
                    offArm.xRot = Mth.lerp(snap, 0.28F, -0.78F);
                    offArm.zRot = -side * (0.34F * arc);
                }
                leadLeg.xRot += 0.15F * arc;
                trailLeg.xRot -= 0.20F * arc;
            }
        } else {
            // HIT 3: Heavy Two-Handed Overhead / Cross-Lunge Finisher!
            if (swing < 0.28F) {
                float w = smooth(swing / 0.28F);
                model.body.xRot -= 0.18F * w;
                model.head.xRot -= 0.14F * w;
                mainArm.xRot = Mth.lerp(w, -0.40F, -2.72F);
                mainArm.yRot = side * Mth.lerp(w, 0.0F, -0.26F);
                mainArm.zRot = side * (0.14F * w);
                if (freeOffhand) {
                    offArm.xRot = Mth.lerp(w, -0.26F, -2.52F);
                    offArm.yRot = -side * Mth.lerp(w, 0.0F, 0.56F);
                }
            } else {
                float s = smooth((swing - 0.28F) / 0.72F);
                float snap = snapCurve(s);
                model.body.xRot += Mth.lerp(snap, -0.18F, 0.34F) * (1.0F - s * 0.38F);
                model.body.yRot += side * (0.28F * arc);
                model.head.xRot += 0.12F * arc;
                mainArm.xRot = Mth.lerp(snap, -2.72F, -0.08F);
                mainArm.yRot = side * Mth.lerp(snap, -0.26F, -0.52F);
                mainArm.zRot = side * Mth.lerp(snap, 0.14F, -0.18F);
                if (freeOffhand) {
                    offArm.xRot = Mth.lerp(snap, -2.52F, -0.28F);
                    offArm.yRot = -side * Mth.lerp(snap, 0.56F, 0.25F);
                }
                leadLeg.xRot -= 0.32F * arc;
                trailLeg.xRot += 0.26F * arc;
            }
        }
    }

    /** Tactile first-person pose choreography matching our 3-hit sword combo, Ash-of-War raise & crossbow recoil. */
    public static void applyFirstPersonPose(AbstractClientPlayer player, InteractionHand hand,
                                            ItemStack stack, PoseStack pose, float partialTick) {
        if (!HWClientConfig.enhancedCombatAnimation() || !isHumanHunter(player)) return;
        float mainSide = player.getMainArm() == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        float handSide = hand == InteractionHand.MAIN_HAND ? mainSide : -mainSide;

        if (!hasExternalSwordAnimationMod() && stack.is(ModItems.SILVER_SWORD.get())) {
            if (player.isUsingItem() && player.getUsedItemHand() == hand) {
                float raise = smooth(Mth.clamp((player.getTicksUsingItem() + partialTick) / 4.0F, 0.0F, 1.0F));
                float parryKick = 0.0F;
                ActiveCue parryCue = CUES.get(player);
                if (parryCue != null && parryCue.cue() == HunterNetwork.Cue.SWORD_PARRY) {
                    float el = (player.tickCount - parryCue.startTick()) + partialTick;
                    if (el >= 0.0F && el < parryCue.durationTicks()) {
                        float pr = 1.0F - (el / parryCue.durationTicks());
                        parryKick = pr * pr;
                    }
                }
                pose.translate(-handSide * (0.20F * raise), 0.05F * raise + 0.035F * parryKick, -0.06F * raise + 0.075F * parryKick);
                pose.rotate(Axis.YP.rotationDegrees(handSide * (52.0F * raise - 10.0F * parryKick)));
                pose.rotate(Axis.ZP.rotationDegrees(handSide * (46.0F * raise + 12.0F * parryKick)));
                pose.rotate(Axis.XP.rotationDegrees(-24.0F * raise + 14.0F * parryKick));
                return;
            }
            if (hand == InteractionHand.MAIN_HAND) {
                float swing = player.getSwingAnimation(partialTick);
                SwordCombo combo = COMBOS.get(player);
                if (swing > 0.001F && combo != null) {
                    float arc = Mth.sin(swing * Mth.PI);
                    if (combo.step == 1) {
                        // Rising backhand sweep
                        pose.translate(-handSide * 0.11F * arc, 0.05F * arc, -0.04F * arc);
                        pose.rotate(Axis.ZP.rotationDegrees(handSide * 32.0F * arc));
                        pose.rotate(Axis.XP.rotationDegrees(10.0F * arc));
                    } else if (combo.step == 2) {
                        // Heavy overhead finisher cleave
                        float raise = swing < 0.30F ? smooth(swing / 0.30F) : 1.0F - smooth((swing - 0.30F) / 0.70F);
                        pose.translate(-handSide * 0.14F * arc, 0.16F * raise - 0.08F * arc, -0.10F * arc);
                        pose.rotate(Axis.XP.rotationDegrees(-28.0F * arc));
                        pose.rotate(Axis.ZP.rotationDegrees(handSide * 18.0F * raise));
                    }
                }
            }
        }

        ActiveCue active = CUES.get(player);
        if (active == null) return;
        float elapsed = (player.tickCount - active.startTick()) + partialTick;
        if (elapsed < 0 || elapsed >= active.durationTicks()) return;
        float p = Mth.clamp(elapsed / active.durationTicks(), 0.0F, 1.0F);

        if (active.cue() == HunterNetwork.Cue.MOON_JUDGMENT && hand == InteractionHand.MAIN_HAND) {
            float env = Mth.sin(p * Mth.PI);
            pose.translate(-handSide * 0.14F * env, 0.14F * env, -0.09F * env);
            pose.rotate(Axis.ZP.rotationDegrees(handSide * 18.0F * env));
            pose.rotate(Axis.XP.rotationDegrees(-22.0F * env));
        } else if ((active.cue() == HunterNetwork.Cue.CROSSBOW_RECOIL && hand == InteractionHand.MAIN_HAND)
                || (active.cue() == HunterNetwork.Cue.CROSSBOW_RECOIL_OFFHAND && hand == InteractionHand.OFF_HAND)) {
            float kick = (1.0F - p) * (1.0F - p);
            pose.translate(0.0F, 0.058F * kick, 0.115F * kick);
            pose.rotate(Axis.XP.rotationDegrees(13.5F * kick));
        }
    }

    /** Fast-out punchy easing curve that accelerates through blade contact and glides into follow-through. */
    private static float snapCurve(float t) {
        float c = Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - (1.0F - c) * (1.0F - c) * (1.0F - c);
    }

    private static float smooth(float t) {
        float c = Mth.clamp(t, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }

    private HunterClientAnimator() {}
}

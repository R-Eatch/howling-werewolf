/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.animation;

import com.howlingwerewolf.WerewolfForm;

/**
 * Tracks alternating right-then-left claw strikes synchronized to vanilla's live swing progress
 * so third-person attacks match first-person swing speed and reset to the right paw after an idle pause.
 */
public final class ClawComboState {
    public static final int COMBO_RESET_TICKS = 36;

    private boolean inSwing;
    private float lastOAttackAnim;
    private WerewolfForm activeForm;
    private boolean rightPaw = true;
    private boolean nextRightPaw = true;
    private int lastEndTick = Integer.MIN_VALUE / 4;

    public record Sample(WerewolfCombatMotion.Pose pose, boolean rightPaw, float phase) {}

    public void update(int tickCount, WerewolfForm form, float oAttackAnim, float attackAnim, boolean eligible) {
        if (form == WerewolfForm.HUMAN) {
            clear();
            return;
        }
        if (activeForm != null && activeForm != form) {
            inSwing = false;
            lastOAttackAnim = 0F;
            nextRightPaw = true;
            activeForm = form;
        }
        boolean activeVanilla = oAttackAnim > 0F || attackAnim > 0F;
        if (!activeVanilla || !eligible) {
            if (inSwing) {
                inSwing = false;
                lastEndTick = tickCount;
            }
            lastOAttackAnim = activeVanilla ? oAttackAnim : 0F;
            return;
        }
        if (!inSwing) {
            if (oAttackAnim < 0.5F) {
                boolean chaining = activeForm == form && tickCount - lastEndTick <= COMBO_RESET_TICKS;
                rightPaw = chaining ? nextRightPaw : true;
                nextRightPaw = !rightPaw;
                inSwing = true;
                activeForm = form;
            }
        } else if (oAttackAnim < lastOAttackAnim && attackAnim > 0F) {
            // Vanilla wrapped from an interrupted swing into the start of the next swing.
            rightPaw = nextRightPaw;
            nextRightPaw = !rightPaw;
            lastEndTick = tickCount;
        }
        lastOAttackAnim = oAttackAnim;
    }

    public Sample sample(WerewolfForm form, float swing) {
        if (!inSwing || activeForm != form || swing <= 0F || swing >= 1F) return null;
        return new Sample(WerewolfCombatMotion.attack(form).sample(swing), rightPaw, swing);
    }

    public boolean pawForHit(int tickCount, WerewolfForm form, boolean swinging, int swingTime, float oAttackAnim) {
        if (inSwing && activeForm == form) {
            if (swinging && swingTime <= 0 && oAttackAnim > 0F) return nextRightPaw;
            return rightPaw;
        }
        boolean chaining = activeForm == form && tickCount - lastEndTick <= COMBO_RESET_TICKS;
        return chaining ? nextRightPaw : true;
    }

    public void clear() {
        inSwing = false;
        lastOAttackAnim = 0F;
        activeForm = null;
        rightPaw = true;
        nextRightPaw = true;
        lastEndTick = Integer.MIN_VALUE / 4;
    }
}

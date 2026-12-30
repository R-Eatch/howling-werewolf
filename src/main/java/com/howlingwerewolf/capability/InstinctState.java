/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.capability;

import net.minecraft.nbt.CompoundTag;

/** Timers use world game time, so neither changing dimensions nor relogging restarts them. */
public final class InstinctState {
    public enum Stage {
        COMPOSED, RESTLESS, BLOODLUST, FERAL, PRIMAL_FURY;

        public boolean timed() { return this == FERAL || this == PRIMAL_FURY; }
        public boolean blocksSkills(boolean alpha) { return this == FERAL && !alpha; }

        public boolean blocksForm(boolean toHuman, boolean alpha) {
            return this == FERAL || (this == BLOODLUST && toHuman && !alpha);
        }

        public double damageBonus() { return timed() || this == BLOODLUST ? 0.10 : 0; }
        public double speedBonus() { return timed() ? 0.40 : this == BLOODLUST ? 0.10 : 0; }
    }

    public static final int DURATION_TICKS = 15 * 20;
    private static final int PROTECTION_TICKS = 15 * 20;
    private static final double RECOVERY_VALUE = 30;

    public static double gainMultiplier(int level, int max, boolean alpha, double base, boolean fullMoon) {
        double p = max <= 1 ? 0 : Math.clamp((level - 1.0) / (max - 1.0), 0.0, 1.0);
        return base * (1 - 0.6 * p) * (alpha ? 0.8 : 1.0) * (fullMoon ? 1.5 : 1.0);
    }

    private double value;
    private long end, protectedUntil, nextHit, combatUntil;
    private boolean fury;
    // Server-local entity IDs must never be saved or carried over to another player instance.
    private int quarryId = -1;

    public int quarryId() { return quarryId; }
    public void setQuarryId(int id) { quarryId = id; }
    public double value() { return value; }
    public long end() { return end; }
    public long protectedUntil() { return protectedUntil; }
    // Only persistence and state transitions care about a timer that still awaits cleanup.
    private boolean hasTimer() { return end > 0; }
    public boolean activeAt(long now) { return hasTimer() && now < end; }
    public boolean feralAt(long now) { return stageAt(now) == Stage.FERAL; }

    /** Read the same effective state before server cleanup and while a client awaits the end packet. */
    public double valueAt(long now) {
        return hasTimer() && !activeAt(now) ? RECOVERY_VALUE : value;
    }

    public long protectionEndAt(long now) {
        return hasTimer() && !activeAt(now) ? end + PROTECTION_TICKS : protectedUntil;
    }

    public Stage stageAt(long now) {
        if (activeAt(now)) return fury ? Stage.PRIMAL_FURY : Stage.FERAL;
        double current = valueAt(now);
        if (current >= 70) return Stage.BLOODLUST;
        return current >= 40 ? Stage.RESTLESS : Stage.COMPOSED;
    }

    public void combat(long now) { combatUntil = now + 100; }

    public boolean hurt(long now, double multiplier, boolean beast) {
        combat(now);
        if (hasTimer() || now < nextHit || now < protectedUntil) return false;
        nextHit = now + 40;
        return adjust(now, 4 * multiplier, beast);
    }

    /** Scale gains and relief separately: moonlight must never accelerate recovery. */
    public boolean second(long now, double multiplier, boolean transformed, boolean beast, int food, boolean wounded) {
        if (hasTimer()) return false;
        double gain = food <= 3 ? 3 : food <= 6 ? 1.5 : food <= 10 ? 0.5 : 0;
        if (wounded) gain += 0.5;
        if (!transformed || now < protectedUntil) gain = 0;
        double relief = !transformed ? 5 : now < combatUntil ? 0 : food >= 15 ? 3 : food >= 11 ? 1 : 0;
        return adjust(now, gain * multiplier - relief, beast);
    }

    public boolean eat() {
        if (hasTimer() || value <= 0) return false;
        value = Math.max(0, value - 20);
        return true;
    }

    private boolean adjust(long now, double change, boolean beast) {
        double previous = value;
        value = Math.clamp(value + change, 0.0, 100.0);
        if (value >= 100 - 1.0E-9) {
            value = 100;
            end = now + DURATION_TICKS;
            fury = beast;
        }
        return previous != value;
    }

    public boolean finishIfNeeded(long now, boolean transformed) {
        if (!hasTimer()) return false;
        // A timer saved by an older build may still have more than 15 seconds left.
        if (transformed && activeAt(now)) {
            if (end <= now + DURATION_TICKS) return false;
            end = now + DURATION_TICKS;
            return true;
        }
        // Offline time counts towards natural recovery. A forced early exit starts it now.
        protectedUntil = Math.min(now, end) + PROTECTION_TICKS;
        value = RECOVERY_VALUE;
        end = 0;
        quarryId = -1;
        fury = false;
        return true;
    }

    public boolean empty() {
        return value == 0 && end == 0 && protectedUntil == 0 && nextHit == 0 && combatUntil == 0;
    }

    /** Start a fresh test, including during an active duration or the recovery grace period. */
    public void setForTesting(double amount, long now, boolean beast) {
        if (!Double.isFinite(amount) || amount < 0 || amount > 100) throw new IllegalArgumentException("Instinct out of range");
        clear();
        long until = amount == 100 ? now + DURATION_TICKS : 0;
        applySnapshot(amount, until, 0, beast);
    }

    public void clear() {
        quarryId = -1;
        value = 0;
        end = protectedUntil = nextHit = combatUntil = 0;
        fury = false;
    }

    public void copyFrom(InstinctState other) {
        quarryId = -1;
        value = other.value;
        end = other.end;
        protectedUntil = other.protectedUntil;
        nextHit = other.nextHit;
        combatUntil = other.combatUntil;
        fury = other.fury;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("Value", value);
        tag.putLong("End", end);
        tag.putBoolean("PrimalFury", fury);
        tag.putLong("ProtectionEnd", protectedUntil);
        tag.putLong("NextHit", nextHit);
        tag.putLong("CombatEnd", combatUntil);
        return tag;
    }

    public void applySnapshot(double stored, long until, long protection, boolean primal) {
        quarryId = -1;
        value = Double.isFinite(stored) ? Math.clamp(stored, 0.0, 100.0) : 0;
        end = value == 100 ? Math.max(0, until) : 0;
        if (value == 100 && end == 0) value = RECOVERY_VALUE;
        fury = hasTimer() && primal;
        protectedUntil = Math.max(0, protection);
    }

    /** Observer-only visual state: exposes active Feral/Primal Fury timers without private meter or grace data. */
    public void applyPublicSnapshot(long until, boolean primal) {
        quarryId = -1;
        end = Math.max(0L, until);
        value = end > 0L ? 100.0D : 0.0D;
        fury = end > 0L && primal;
        protectedUntil = 0L;
    }

    public void load(CompoundTag tag) {
        applySnapshot(tag.getDoubleOr("Value", 0), tag.getLongOr("End", 0L), tag.getLongOr("ProtectionEnd", 0L), tag.getBooleanOr("PrimalFury", false));
        nextHit = Math.max(0, tag.getLongOr("NextHit", 0L));
        combatUntil = Math.max(0, tag.getLongOr("CombatEnd", 0L));
    }
}

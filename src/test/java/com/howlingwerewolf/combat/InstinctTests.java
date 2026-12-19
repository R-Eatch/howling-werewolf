/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.combat;

import com.howlingwerewolf.capability.InstinctState;
import com.howlingwerewolf.capability.InstinctState.Stage;
import com.howlingwerewolf.capability.WerewolfData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;

public final class InstinctTests {
    private static void check(boolean result, String label) {
        if (!result) throw new AssertionError(label);
    }

    private static void near(double expected, double actual) {
        if (!Double.isFinite(actual) || Math.abs(expected - actual) > 1.0E-7)
            throw new AssertionError("Expected " + expected + ", got " + actual);
    }

    private static InstinctState at(double value) {
        var state = new InstinctState();
        state.applySnapshot(value, 0, 0, false);
        return state;
    }

    public static void rates() {
        for (int food = 0; food <= 20; food++) {
            InstinctState state = at(50);
            state.second(20, 1, true, false, food, false);
            near(food >= 15 ? 47 : food >= 11 ? 49 : food >= 7 ? 50.5 : food >= 4 ? 51.5 : 53, state.value());
        }
        var state = at(20);
        state.second(20, 1.5, true, false, 3, true);
        near(25.25, state.value());
        state.second(40, 1.5, true, false, 20, false);
        near(22.25, state.value());
        state.second(60, 1.5, false, false, 0, true);
        near(17.25, state.value());
        state.hurt(80, 1.5, false);
        near(23.25, state.value());
        check(!state.hurt(119, 1, false), "Hit cooldown at tick 39");
        check(state.hurt(120, 1, false), "Hit ready at tick 40");
        state.second(200, 1, true, false, 20, false);
        near(27.25, state.value());
        state.second(220, 1, true, false, 20, false);
        near(24.25, state.value());
        state.eat();
        near(4.25, state.value());
        state.eat();
        near(0, state.value());
    }

    public static void control() {
        near(1, InstinctState.gainMultiplier(1, 1, false, 1, false));
        near(0.4, InstinctState.gainMultiplier(20, 20, false, 1, false));
        near(0.32, InstinctState.gainMultiplier(20, 20, true, 1, false));
        near(0.96, InstinctState.gainMultiplier(20, 20, true, 2, true));
        for (double rate : new double[]{0, 0.32, 1, 1.5, 100}) {
            var calm = at(50);
            calm.second(20, rate, true, false, 20, false);
            near(47, calm.value());
            calm.second(40, rate, false, false, 0, true);
            near(42, calm.value());
            if (rate == 0) {
                check(!calm.hurt(60, rate, false), "Zero disables gains");
                continue;
            }
            for (boolean primal : new boolean[]{true, false}) {
                var surge = at(99);
                surge.hurt(60, rate, primal);
                check(surge.end() == 360 && !surge.hurt(140, rate, primal), "Hits cannot restart the timer");
                check(!surge.finishIfNeeded(359, true) && surge.finishIfNeeded(360, true), "Exactly 300 ticks");
            }
        }
        check(at(39.99).stageAt(0) == Stage.COMPOSED && at(40).stageAt(0) == Stage.RESTLESS, "Restless threshold");
        var bloodlust = at(70);
        check(at(69.99).stageAt(0) == Stage.RESTLESS && bloodlust.stageAt(0) == Stage.BLOODLUST
                && at(99.99).stageAt(0) == Stage.BLOODLUST, "Bloodlust covers [70, 100)");
        check(!bloodlust.activeAt(0) && !bloodlust.feralAt(0) && !bloodlust.stageAt(20).blocksSkills(false)
                && !bloodlust.finishIfNeeded(9999, true), "Bloodlust has no timer, forced movement or skill lock");
        check(bloodlust.stageAt(20).blocksForm(true, false) && !bloodlust.stageAt(20).blocksForm(true, true)
                && !bloodlust.stageAt(20).blocksForm(false, false), "Alpha can leave Bloodlust");
        check(bloodlust.eat() && bloodlust.stageAt(0) == Stage.RESTLESS, "Bloodlust ends below 70");
        var dawn = at(92);
        dawn.second(20, 1, false, false, 0, true);
        near(87, dawn.value());
        check(dawn.stageAt(0) == Stage.BLOODLUST && !dawn.stageAt(20).blocksForm(false, false),
                "Lingering Bloodlust after forced reversion must allow transformation");
        check(dawn.eat() && dawn.stageAt(0) == Stage.RESTLESS, "Flat meat relief during human recovery");
        var feral = at(97);
        feral.second(20, 1, true, false, 0, false);
        check(feral.stageAt(20) == Stage.FERAL && feral.end() == 320, "Hunger alone triggers a 15s frenzy");
        check(feral.feralAt(319) && !feral.feralAt(320), "Feral benefits expire before end-of-tick cleanup");
        check(feral.stageAt(20).blocksForm(true, true) && feral.stageAt(20).blocksForm(false, false), "Feral locks all form switches");
        check(feral.stageAt(20).blocksSkills(false) && !feral.stageAt(20).blocksSkills(true), "Alpha retains skills");
        check(!feral.eat() && !feral.finishIfNeeded(319, true), "Feral timer survives food");
        check(feral.finishIfNeeded(320, true), "Feral ends on time");
        near(30, feral.value());
        check(!feral.hurt(600, 1.5, false), "Post-Feral hit protection");
        feral.second(619, 1.5, true, false, 0, true);
        near(30, feral.value());
        feral.second(620, 1, true, false, 0, true);
        near(33.5, feral.value());
        var beast = at(99);
        beast.hurt(100, InstinctState.gainMultiplier(20, 20, true, 1, false), true);
        check(beast.stageAt(100) == Stage.PRIMAL_FURY && beast.end() == 400, "Beast fury is a fixed 15s");
        check(!beast.feralAt(101), "Primal Fury never gets Feral movement or kill rewards");
        check(!beast.stageAt(101).blocksForm(true, false) && !beast.stageAt(101).blocksSkills(false), "Primal Fury retains control");
        check(beast.finishIfNeeded(110, false) && beast.protectedUntil() == 410, "Human form ends the surge");
    }

    public static void expiry() {
        for (boolean beast : new boolean[]{false, true}) {
            var state = at(0);
            state.setForTesting(100, 100, beast);
            var before = state.stageAt(399);
            check(before == (beast ? Stage.PRIMAL_FURY : Stage.FERAL) && before.timed(), "Last active tick");
            near(0.10, before.damageBonus());
            near(0.40, before.speedBonus());
            check(before.blocksSkills(false) == !beast && before.blocksForm(true, true) == !beast, "Last tick locks");
            var raw = state.save();
            for (long now : new long[]{400, 401, 705}) {
                var after = state.stageAt(now);
                check(after == Stage.COMPOSED && !after.timed() && !state.feralAt(now), "No stale frenzy or Bloodlust");
                check(!after.blocksSkills(false) && !after.blocksForm(true, false), "Exact deadline unlocks control");
                near(0, after.damageBonus());
                near(0, after.speedBonus());
                near(30, state.valueAt(now));
            }
            check(state.protectionEndAt(400) == 700 && raw.equals(state.save()), "Reading expiry must not mutate NBT");
            for (long login : new long[]{401, 705}) {
                var restored = at(0);
                restored.load(raw);
                check(restored.finishIfNeeded(login, true) && restored.protectedUntil() == 700,
                        "Late login must not restart protection");
                check(restored.hurt(login, 1, beast) == (login >= 700), "Only remaining protection applies");
            }
            check(state.finishIfNeeded(400, true) && !state.finishIfNeeded(401, true), "Cleanup happens once");
            check(state.protectionEndAt(401) == 700 && state.stageAt(401) == Stage.COMPOSED, "Cleanup preserves projection");
            near(30, state.valueAt(401));
        }
        near(0.10, Stage.BLOODLUST.damageBonus());
        near(0.10, Stage.BLOODLUST.speedBonus());
        near(0, Stage.RESTLESS.damageBonus());
        near(0, Stage.RESTLESS.speedBonus());
    }

    public static void debugControl() {
        var state = at(97);
        state.hurt(10, 1, false);
        state.setForTesting(40, 11, false);
        check(state.stageAt(11) == Stage.RESTLESS && !state.activeAt(11), "Setting a lower value ends Feral");
        check(state.hurt(12, 1, false), "Testing clears hit cooldown");
        state.setForTesting(70.5, 13, false);
        near(70.5, state.value());
        check(state.stageAt(14) == Stage.BLOODLUST, "Fractional Bloodlust test");
        state.setForTesting(100, 20, false);
        check(state.stageAt(20) == Stage.FERAL && state.end() == 320, "Test uses fixed Feral duration");
        check(state.finishIfNeeded(320, true) && state.protectedUntil() == 620, "Normal end grants protection");
        state.setForTesting(100, 321, true);
        check(state.stageAt(321) == Stage.PRIMAL_FURY && state.end() == 621 && state.protectedUntil() == 0,
                "Beast test ignores prior protection and retains control");
        for (double bad : new double[]{Double.NaN, Double.NEGATIVE_INFINITY, -1, 101}) {
            try {
                state.setForTesting(bad, 322, false);
                throw new AssertionError("Out-of-range test amount accepted");
            } catch (IllegalArgumentException expected) {
                check(state.stageAt(321) == Stage.PRIMAL_FURY, "Reject invalid test before clearing any timers");
            }
        }
        state.setForTesting(0, 322, true);
        check(state.empty(), "Zero clears every timer");
    }

    public static void persistence() {
        var old = at(0);
        old.applySnapshot(100, 700, 0, false);
        check(old.finishIfNeeded(100, true) && old.end() == 400, "Clamp long legacy timers on load");
        check(!old.finishIfNeeded(101, true) && old.end() == 400, "Reload never extends time");
        CompoundTag legacy = new CompoundTag();
        legacy.putInt("NetworkMaxLevel", 20);
        legacy.putInt("Level", 12);
        legacy.putBoolean("Werewolf", true);
        legacy.putBoolean("Transformed", true);
        WerewolfData data = new WerewolfData();
        data.deserializeNBT(legacy);
        check(data.instinct().empty() && data.isTransformed(), "Legacy attachment without Instinct");
        data.instinct().applySnapshot(99, 0, 0, false);
        data.instinct().hurt(100, 1, false);
        var tag = data.serializeNBT();
        tag.putInt("NetworkMaxLevel", 20);
        var restored = new WerewolfData();
        restored.deserializeNBT(tag);
        check(data.instinct().save().equals(restored.instinct().save()), "NBT round trip with timers");
        var copy = new WerewolfData();
        copy.copyFrom(restored);
        restored.prepareAfterDeath();
        check(copy.instinct().stageAt(100) == Stage.FERAL && restored.instinct().empty(), "Death clears only replacement");
        check(copy.resetProgressionWithLevelCost() && copy.instinct().empty(), "Progression reset");
        var coat = data.getSkinId();
        data.reset();
        check(data.instinct().empty() && !data.isWerewolf() && data.getSkinId().equals(coat),
                "Cure clears Instinct without changing the saved coat");
        data.instinct().applySnapshot(Double.NaN, Long.MAX_VALUE, -1, true);
        check(data.instinct().empty(), "Invalid values are harmless");
    }

    public static void reach() {
        near(24, FeralTargeting.CHASE_RANGE);
        var player = new AABB(-0.3, 0, -0.3, 0.3, 2, 0.3);
        check(FeralTargeting.closeEnough(player, new AABB(1.5, 0, -1, 3, 2, 1)), "Strike at the limit");
        check(!FeralTargeting.closeEnough(player, new AABB(1.501, 0, -1, 3, 2, 1)), "No premature attacks");
        check(!FeralTargeting.closeEnough(player, new AABB(1.2, 0, 1.2, 2, 2, 2)), "Diagonal distance");
        check(!FeralTargeting.closeEnough(player, new AABB(0, 3, 0, 1, 4, 1)), "Vertical distance");
        check(FeralTargeting.closeEnough(player, new AABB(1, 0, 0, 1.3, 0.4, 0.3)), "Small prey");
    }

    public static void hotbar() {
        var empty = FeralAttack.select(9, index -> index == 7 || index == 8);
        check(empty.slot() == 7 && !empty.dropStack(), "Use the first available slot");
        var full = FeralAttack.select(9, index -> false);
        check(full.slot() == 1 && full.dropStack(), "Only a full bar drops the whole second slot");
        check(FeralAttack.select(9, index -> index == 0).slot() == 0, "Slot zero is valid");
    }

    private InstinctTests() {}
}

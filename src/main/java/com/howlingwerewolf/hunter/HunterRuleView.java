/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.HWConfig;

/** Optional client overrides. Never copied into saves or written to the local config. */
final class HunterRuleView {
    private Boolean syncedHunterEnabled;
    private Boolean syncedSiegeEnabled;
    private Boolean syncedSkillsEnabled;
    private Boolean syncedForgingEnabled;
    private Boolean syncedTrialsEnabled;
    private Boolean syncedTier4Enabled;
    private Boolean syncedTier4VoidEnabled;
    private Boolean syncedTier4BlockEnabled;
    private Integer syncedMaxTier;

    void setSyncedRules(boolean hunterEnabled, boolean siegeEnabled) {
        this.syncedHunterEnabled = hunterEnabled;
        this.syncedSiegeEnabled = siegeEnabled;
    }

    void setSyncedRules(boolean hunterEnabled, boolean siegeEnabled, boolean skillsEnabled,
                               boolean forgingEnabled, boolean trialsEnabled, boolean tier4Enabled,
                               boolean tier4VoidEnabled, boolean tier4BlockEnabled,
                               int maxTier) {
        this.syncedHunterEnabled = hunterEnabled;
        this.syncedSiegeEnabled = siegeEnabled;
        this.syncedSkillsEnabled = skillsEnabled;
        this.syncedForgingEnabled = forgingEnabled;
        this.syncedTrialsEnabled = trialsEnabled;
        this.syncedTier4Enabled = tier4Enabled;
        this.syncedTier4VoidEnabled = tier4VoidEnabled;
        this.syncedTier4BlockEnabled = tier4BlockEnabled;
        this.syncedMaxTier = net.minecraft.util.Mth.clamp(maxTier, 0, HunterTier.MAX_TIER);
    }

    boolean hunterPathEnabled() {
        return syncedHunterEnabled != null
                ? syncedHunterEnabled
                : HWConfig.isHunterPathEnabled();
    }

    boolean villageSiegeEnabled() {
        if (!hunterPathEnabled()) return false;
        return syncedSiegeEnabled != null
                ? syncedSiegeEnabled
                : HWConfig.isVillageWolfSiegeEnabled();
    }

    boolean skillsEnabled() {
        if (!hunterPathEnabled()) return false;
        return syncedSkillsEnabled != null
                ? syncedSkillsEnabled
                : HWConfig.isHunterSkillsEnabled();
    }

    boolean forgingEnabled() {
        if (!hunterPathEnabled()) return false;
        return syncedForgingEnabled != null
                ? syncedForgingEnabled
                : HWConfig.isHunterGearForgingEnabled();
    }

    boolean trialsEnabled() {
        if (!hunterPathEnabled()) return false;
        return syncedTrialsEnabled != null
                ? syncedTrialsEnabled
                : HWConfig.isHunterTrialsEnabled();
    }

    boolean tier4WeaponsEnabled() {
        if (!hunterPathEnabled()) return false;
        return syncedTier4Enabled != null
                ? syncedTier4Enabled
                : HWConfig.isTier4WeaponsEnabled();
    }

    boolean tier4SwordVoidEnabled() {
        if (!tier4WeaponsEnabled()) return false;
        return syncedTier4VoidEnabled != null
                ? syncedTier4VoidEnabled
                : HWConfig.isTier4SwordVoidDamageEnabled();
    }

    boolean tier4SwordBlockEnabled() {
        if (!tier4WeaponsEnabled()) return false;
        return syncedTier4BlockEnabled != null
                ? syncedTier4BlockEnabled
                : HWConfig.isTier4SwordBlockEnabled();
    }

    int maxHunterTier() {
        return syncedMaxTier != null
                ? syncedMaxTier
                : HWConfig.maxHunterTier();
    }
}

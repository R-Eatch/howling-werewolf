/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.hunter.ability.HunterSkillRules;

/** Active tactical abilities unlocked as a Silver-Oath Hunter ascends through tiers 1-3 (upgradeable Lv.1-Lv.3). */
public enum HunterSkill {
    HAWKEYE("hawkeye", 1),
    SILVER_SNARE("silver_snare", 2),
    MOON_JUDGMENT("moon_judgment", 3);

    private final String id;
    private final int requiredTier;

    HunterSkill(String id, int requiredTier) {
        this.id = id;
        this.requiredTier = requiredTier;
    }

    public String id() { return id; }
    public int requiredTier() { return requiredTier; }
    public int cooldownTicks() { return cooldownTicks(HunterSkillRules.MIN_LEVEL); }
    public int durationTicks() { return durationTicks(HunterSkillRules.MIN_LEVEL); }
    public int cooldownTicks(int level) { return HunterSkillRules.cooldownTicks(this, level); }
    public int durationTicks(int level) { return HunterSkillRules.durationTicks(this, level); }
    public String translationKey() { return "hunter.howlingwerewolf.skill." + id; }

    public static HunterSkill byId(String id) {
        for (HunterSkill skill : values()) {
            if (skill.id.equals(id)) return skill;
        }
        return null;
    }
}

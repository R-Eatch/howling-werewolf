/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

/** Active tactical abilities unlocked as a Silver-Oath Hunter ascends through tiers 1-3. */
public enum HunterSkill {
    HAWKEYE("hawkeye", 1, 35 * 20, 12 * 20),
    SILVER_SNARE("silver_snare", 2, 40 * 20, 8 * 20),
    MOON_JUDGMENT("moon_judgment", 3, 90 * 20, 20 * 20);

    private final String id;
    private final int requiredTier;
    private final int cooldownTicks;
    private final int durationTicks;

    HunterSkill(String id, int requiredTier, int cooldownTicks, int durationTicks) {
        this.id = id;
        this.requiredTier = requiredTier;
        this.cooldownTicks = cooldownTicks;
        this.durationTicks = durationTicks;
    }

    public String id() { return id; }
    public int requiredTier() { return requiredTier; }
    public int cooldownTicks() { return cooldownTicks; }
    public int durationTicks() { return durationTicks; }
    public String translationKey() { return "hunter.howlingwerewolf.skill." + id; }

    public static HunterSkill byId(String id) {
        for (HunterSkill skill : values()) {
            if (skill.id.equals(id)) return skill;
        }
        return null;
    }
}

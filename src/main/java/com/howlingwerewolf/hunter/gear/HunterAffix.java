/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.gear;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

import java.util.ArrayList;
import java.util.List;

/**
 * Selectable stat affixes for Hunter gear enhancements (1-5 per tier, pick 1 of 3 random options).
 * Per-item stack caps keep fully ascended Tier 3 +5 builds balanced against maxed Lv.20 Werewolves.
 */
public enum HunterAffix implements StringRepresentable {
    // --- Armor affixes (6; sum of maxRanks = 29 >= 20 total tempering rolls across T0-T2) ---
    ARMOR("armor", HunterGearKind.ARMOR, 0.35D, 5, false),
    TOUGHNESS("toughness", HunterGearKind.ARMOR, 0.40D, 5, false),
    WEREWOLF_DR("werewolf_dr", HunterGearKind.ARMOR, 0.015D, 5, true),
    MAX_HEALTH("max_health", HunterGearKind.ARMOR, 1.0D, 4, false),
    MOVE_SPEED("move_speed", HunterGearKind.ARMOR, 0.02D, 5, true),
    KNOCKBACK_RESIST("knockback_resist", HunterGearKind.ARMOR, 0.04D, 5, true),

    // --- Silver Sword affixes (6) ---
    ATTACK_DAMAGE("attack_damage", HunterGearKind.SWORD, 0.8D, 8, false),
    ATTACK_SPEED("attack_speed", HunterGearKind.SWORD, 0.08D, 6, false),
    SWORD_LIFESTEAL("sword_lifesteal", HunterGearKind.SWORD, 0.025D, 8, true),
    SWORD_HELD_SPEED("sword_held_speed", HunterGearKind.SWORD, 0.03D, 8, true),
    SWORD_CRIT("sword_crit", HunterGearKind.SWORD, 0.06D, 8, true),
    SWORD_WEREWOLF_DMG("sword_werewolf_dmg", HunterGearKind.SWORD, 0.06D, 8, true),

    // --- Silver-Oath Crossbow affixes (6) ---
    BOLT_DAMAGE("bolt_damage", HunterGearKind.CROSSBOW, 0.07D, 8, true),
    RELOAD_SPEED("reload_speed", HunterGearKind.CROSSBOW, 1.0D, 8, false),
    CROSSBOW_LIFESTEAL("crossbow_lifesteal", HunterGearKind.CROSSBOW, 0.025D, 8, true),
    CROSSBOW_HELD_SPEED("crossbow_held_speed", HunterGearKind.CROSSBOW, 0.035D, 8, true),
    CROSSBOW_CRIT("crossbow_crit", HunterGearKind.CROSSBOW, 0.06D, 8, true),
    CROSSBOW_WEREWOLF_DMG("crossbow_werewolf_dmg", HunterGearKind.CROSSBOW, 0.08D, 8, true);

    public static final Codec<HunterAffix> CODEC = StringRepresentable.fromEnum(HunterAffix::values);

    private final String id;
    private final HunterGearKind kind;
    private final double perRank;
    private final int maxRanks;
    private final boolean percent;

    HunterAffix(String id, HunterGearKind kind, double perRank, int maxRanks, boolean percent) {
        this.id = id;
        this.kind = kind;
        this.perRank = perRank;
        this.maxRanks = maxRanks;
        this.percent = percent;
    }

    @Override
    public String getSerializedName() { return id; }
    public String id() { return id; }
    public HunterGearKind kind() { return kind; }
    public double perRank() { return perRank; }
    public int maxRanks() { return maxRanks; }
    public boolean isPercent() { return percent; }

    public String translationKey() {
        return "hunter.howlingwerewolf.affix." + id;
    }

    public Component displayName() {
        return Component.translatable(translationKey());
    }

    public String formatValue(int ranks) {
        double total = perRank * ranks;
        if (this == RELOAD_SPEED) {
            return "-" + Math.round(total) + "t";
        }
        if (percent) {
            double pct = total * 100.0D;
            if (Math.abs(pct - Math.rint(pct)) < 0.01D) {
                return "+" + Math.round(pct) + "%";
            }
            return String.format(java.util.Locale.ROOT, "+%.1f%%", pct);
        }
        if (Math.abs(total - Math.rint(total)) < 0.01D) {
            return "+" + Math.round(total);
        }
        return String.format(java.util.Locale.ROOT, "+%.2f", total).replaceAll("0$", "");
    }

    public static List<HunterAffix> poolFor(HunterGearKind kind) {
        List<HunterAffix> result = new ArrayList<>(6);
        for (HunterAffix affix : values()) {
            if (affix.kind == kind) result.add(affix);
        }
        return result;
    }

    public static HunterAffix byId(String id) {
        for (HunterAffix affix : values()) {
            if (affix.id.equals(id)) return affix;
        }
        return null;
    }
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.wheel;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Immutable per-frame visual & executable descriptor for one radial Skill Wheel sector. */
public record SkillWheelEntry(
        String id,
        Component title,
        Component subtitle,
        Component statusBadge,
        ItemStack icon,
        int accentColor,
        boolean unlocked,
        boolean usable,
        boolean active,
        int cooldownSeconds,
        float cooldownProgress,
        int activeSeconds,
        float activeProgress,
        int skillLevel,
        int maxSkillLevel,
        Runnable action
) {
    public boolean onCooldown() {
        return cooldownSeconds > 0 && cooldownProgress > 0.001F;
    }
}

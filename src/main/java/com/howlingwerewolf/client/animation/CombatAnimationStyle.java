/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.animation;

public enum CombatAnimationStyle {
    ENHANCED("enhanced"),
    CLASSIC("classic");

    private final String id;

    CombatAnimationStyle(String id) { this.id = id; }

    public String id() { return id; }

    public static boolean isValid(String name) {
        return ENHANCED.id.equals(name) || CLASSIC.id.equals(name);
    }

    public static CombatAnimationStyle byId(String name) {
        return CLASSIC.id.equals(name) ? CLASSIC : ENHANCED;
    }
}

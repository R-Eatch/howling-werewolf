/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.HWClientConfig;

/** Selects the presentation used for the same server-authored skill cues. */
public enum ClientEffectStyle {
    ENHANCED("enhanced"),
    CLASSIC("classic");

    private final String id;

    ClientEffectStyle(String id) { this.id = id; }

    public String id() { return id; }

    public static boolean isValid(String id) {
        return ENHANCED.id.equals(id) || CLASSIC.id.equals(id);
    }

    public static ClientEffectStyle byId(String id) {
        return CLASSIC.id.equals(id) ? CLASSIC : ENHANCED;
    }

    public static ClientEffectStyle current() { return HWClientConfig.visualStyle(); }

    public boolean usesWorldGeometry() { return this == ENHANCED; }

    public boolean usesScreenEffects() { return usesWorldGeometry() && HWClientConfig.skillScreenEffects(); }
}

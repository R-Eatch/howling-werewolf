/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.animation;

public enum TransformAnimationStyle {
    DYNAMIC("dynamic"), CLASSIC("classic"), CINEMATIC("cinematic");

    private final String id;

    TransformAnimationStyle(String id) { this.id = id; }

    public String id() { return id; }

    public static boolean isValid(String name) {
        return DYNAMIC.id.equals(name) || CLASSIC.id.equals(name) || CINEMATIC.id.equals(name);
    }

    public static TransformAnimationStyle byId(String name) {
        if (CLASSIC.id.equals(name)) return CLASSIC;
        return DYNAMIC.id.equals(name) ? DYNAMIC : CINEMATIC;
    }
}

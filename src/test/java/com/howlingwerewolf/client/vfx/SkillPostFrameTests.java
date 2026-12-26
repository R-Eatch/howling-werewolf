/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.vfx;

import org.joml.Matrix3f;
import org.joml.Matrix4f;

public final class SkillPostFrameTests {
    public static void run() {
        Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(75.0), 16.0F / 9.0F, 0.05F, 512.0F);
        Matrix4f view = new Matrix4f()
                .rotateX((float) Math.toRadians(18.0))
                .rotateY((float) Math.toRadians(-64.0));
        Matrix3f inverseViewRotation = new Matrix3f(view).invert();
        Matrix4f expected = new Matrix4f(projection).mul(view);

        Matrix4f cached = new Matrix4f(expected);
        Matrix4f fromCache = SkillPostFrame.resolveAfterLevelViewProj(projection, cached, inverseViewRotation);
        assertMatrixClose(expected, fromCache, "SkillPostFrame AFTER_LEVEL uses cached viewProj");
        fromCache.invert();
        assertMatrixClose(expected, cached, "mutating returned viewProj must not corrupt cached copy");

        Matrix4f fallback = SkillPostFrame.resolveAfterLevelViewProj(projection, null, inverseViewRotation);
        assertMatrixClose(expected, fallback, "SkillPostFrame AFTER_LEVEL fallback reconstructs projection * view");
    }

    private static void assertMatrixClose(Matrix4f expected, Matrix4f actual, String message) {
        float[] e = new float[16];
        float[] a = new float[16];
        expected.get(e);
        actual.get(a);
        for (int i = 0; i < 16; i++) {
            if (Math.abs(e[i] - a[i]) > 1e-4F) {
                throw new AssertionError(message + " (entry " + i + ": expected " + e[i] + ", got " + a[i] + ")");
            }
        }
    }

    private SkillPostFrameTests() {}
}

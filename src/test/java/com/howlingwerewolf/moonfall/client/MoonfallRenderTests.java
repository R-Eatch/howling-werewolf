/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.moonfall.client;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

public final class MoonfallRenderTests {
    public static void run() throws IOException {
        try (var stream = MoonfallRenderTests.class.getResourceAsStream(
                "/com/howlingwerewolf/moonfall/client/ClientMoonfall.class")) {
            check(stream != null, "ClientMoonfall bytecode resource must exist");
            String constantPool = new String(stream.readAllBytes(), StandardCharsets.ISO_8859_1);
            check(constantPool.contains("AFTER_SKY"), "ClientMoonfall draws sky dome at AFTER_SKY");
            check(constantPool.contains("AFTER_PARTICLES"), "ClientMoonfall draws world geometry at AFTER_PARTICLES");
            check(!constantPool.contains("AFTER_WEATHER"),
                    "ClientMoonfall must not draw world geometry at AFTER_WEATHER after Forge folds view pose into ModelViewStack");
            check(constantPool.contains("AFTER_LEVEL"), "ClientMoonfall draws relighting pass at AFTER_LEVEL");
        }

        Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(70.0), 16.0F / 9.0F, 0.05F, 512.0F);
        Matrix4f view = new Matrix4f()
                .rotateZ((float) Math.toRadians(5.0))
                .rotateX((float) Math.toRadians(-22.0))
                .rotateY((float) Math.toRadians(137.0));
        Matrix3f inverseViewRotation = new Matrix3f(view).invert();
        Matrix4f expected = new Matrix4f(projection).mul(view);

        Matrix4f worldPass = MoonfallScene.viewProjection(projection, view, false, null, inverseViewRotation);
        assertMatrixClose(expected, worldPass, "world pass viewProjection matches projection * view");

        // Simulate Forge 1.20.1 passing the projection PoseStack as stagePose at AFTER_LEVEL.
        Matrix4f cached = new Matrix4f(expected);
        Matrix4f afterLevelCached = MoonfallScene.viewProjection(projection, projection, true, cached, inverseViewRotation);
        assertMatrixClose(expected, afterLevelCached, "AFTER_LEVEL uses cached projection * view");
        afterLevelCached.invert();
        assertMatrixClose(expected, cached, "inverting AFTER_LEVEL view must not mutate cached frameView");

        Matrix4f afterLevelFallback = MoonfallScene.viewProjection(projection, projection, true, null, inverseViewRotation);
        assertMatrixClose(expected, afterLevelFallback, "AFTER_LEVEL fallback reconstructs projection * view");

        Vector4f sample = new Vector4f(3.0F, 4.5F, -8.0F, 1.0F);
        Vector4f projectedExpected = expected.transform(new Vector4f(sample));
        Vector4f projectedBuggy = new Matrix4f(projection).mul(projection).transform(new Vector4f(sample));
        check(projectedExpected.distance(projectedBuggy) > 1.0F,
                "test camera rotation must distinguish projection * view from buggy projection * projection");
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

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private MoonfallRenderTests() {}
}

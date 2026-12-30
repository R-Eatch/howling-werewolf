/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.client.vfx.SkillPostFrame;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static com.howlingwerewolf.client.ClientSkillGeometry.*;
import static com.howlingwerewolf.client.SkillParticles.*;

/** A breath drawn inward, an impact in the local terrain and a backlit spray of loose guard hairs. */
final class CinematicEffects {
    static void tick(ClientLevel level, Entity body, CinematicTransform movie, int t) {
        boolean beast = movie.heavy();
        Vec3 feet = body.position();
        Vec3 forward = Vec3.directionFromRotation(0, body.getYRot());
        Vec3 side = new Vec3(forward.z, 0, -forward.x);
        int color = beast ? 0xAC5947 : movie.low() ? 0x71AD9E : 0x92ADC7;
        if (body.onGround() && !movie.rising()
                && (t == Math.round(movie.impact * 0.54F) || t == Math.round(movie.impact * 0.84F))) {
            int sign = (t < movie.impact * 0.7 ? -1 : 1) * (movie.shedding() ? -1 : 1);
            debris(level, feet.add(side.scale(0.22 * sign)), beast ? 6 : 3, 0.16, 0.09);
        }
        if (t == movie.impact && body.onGround()) {
            for (int hand : new int[]{-1, 1}) {
                Vec3 contact = feet.add(forward.scale(0.8)).add(side.scale(hand * 0.38));
                debris(level, contact, beast ? 13 : 7, 0.35, beast ? 0.21 : 0.14);
            }
        }
        if (t == movie.release && body.onGround()) debris(level, feet, beast ? 18 : 9, 1.05, 0.16);
        if (t > 3 && t < movie.impact && t % 2 == 0) {
            double angle = t * 2.4;
            Vec3 offset = radial(Vec3.ZERO, 1.13, angle, 0);
            mist(level, feet.add(offset).add(0, 0.12, 0), offset.scale(-0.095).add(0, 0.028, 0),
                    color, 0.54F, 0.28F, 13);
        }
        if (t >= movie.impact && t < movie.impact + 4) {
            for (int i = 0; i < 5; i++) {
                Vec3 dir = radial(Vec3.ZERO, 1, i * TAU / 5 + t * 0.73, 0);
                mist(level, feet.add(dir.scale(0.45)).add(0, 0.13, 0), dir.scale(0.14),
                        0x827C74, 0.72F, 0.34F, 12);
            }
        }
        if (t >= movie.release && t < movie.release + 6) {
            Vec3 jaw = feet.add(0, beast ? 2.33 : movie.low() ? 0.6 : movie.shedding() ? 1.49 : 1.84, 0).add(forward.scale(0.43));
            mist(level, jaw, forward.scale(0.092).add(0, 0.095, 0), color, 0.41F, 0.34F, 10);
        }
    }

    static void draw(Layers layers, Vec3 feet, Vec3 forward, CinematicTransform movie, float t, boolean gpu) {
        boolean beast = movie.heavy();
        int rim = beast ? 0xF68A50 : movie.low() ? 0x9AE6CA : 0xB6DEFF;
        float strike = CinematicTransform.peak(t, movie.impact - 2, movie.impact, movie.impact + 10);
        float rise = CinematicTransform.peak(t, movie.release - 10, movie.release, movie.release + 14);
        if (gpu && ClientEffectStyle.current().usesScreenEffects()) {
            Vec3 back = feet.subtract(forward.scale(0.68)).add(0, 0.55 + rise * (beast ? 1.48 : 1.03), 0);
            SkillPostFrame.addLight(back, beast ? 3.8 : 3.1, rim, 0.23 * strike + 0.49 * rise);
        }
        if (strike > 0) {
            double radius = 0.45 + (beast ? 2.15 : 1.45) * CinematicTransform.ramp(t, movie.impact - 2, movie.impact + 10);
            for (int i = 0; i < 7; i++) {
                crescent(layers.aura(), feet.add(0, 0.08, 0), EAST, SOUTH, radius, 0.13,
                        i * TAU / 7, 0.65, rim, 0.35 * strike, 8);
            }
        }
        // Each wisp has its own launch time and parabolic fall. No random re-seeding between frames.
        if (t < movie.release - 8 || t > movie.release + 23) return;
        int count = beast ? 39 : movie.low() ? 18 : 27;
        for (int i = 0; i < count; i++) {
            double age = (t - movie.release + 8 - i % 9) / 23;
            if (age <= 0 || age >= 1) continue;
            double angle = i * 2.39996;
            double speed = (beast ? 2.15 : 1.45) + (i % 7) * 0.12;
            double y = 0.68 + (beast ? 6 : 4.7) * age - 5.6 * age * age + (i % 5) * 0.12;
            if (movie.low()) y *= 0.46;
            if (movie.shedding()) y = 1.67 - 1.9 * age * age + 0.1 * (i % 4);
            if (y < 0.04) continue;
            Vec3 tip = radial(feet, 0.24 + speed * age, angle, y);
            Vec3 root = tip.subtract(radial(Vec3.ZERO, 0.074, angle, 0.16 - 0.32 * age));
            double fade = Math.sin(Math.PI * age);
            beam(layers.aura(), root, tip, 0.023, beast ? 0x381D24 : 0x293547, 0.82 * fade, 0);
            beam(layers.glow(), root, root.lerp(tip, 0.46), 0.009, rim, 0.44 * fade, 0);
        }
    }

    private CinematicEffects() {}
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.animation;

import com.howlingwerewolf.WerewolfForm;

/** Local-space third-person choreography in degrees for unarmed claw attacks and active abilities. */
public enum WerewolfCombatMotion {
    // Phase | spine pitch, turn | gaze pitch, jaw | shoulder pitch, yaw, roll, elbow, guard
    //       | shoulder bank, forward travel (model pixels), nose yaw, tail follow-through.
    // Turn leads the paw, which lingers a little past contact. The tail changes direction last.
    RAKE(1, true, 0.20F,
            key(.10, -3,-12,  2, 3, -29,-13, 18,-19,-12,   5,-.3F,  3,  2),
            key(.19, -6,-18,  3, 6, -72,-31, 29,-23,-20,  11,-.6F,  1, -6),
            key(.30,  4,  5, -4,13, -94,-14, 17,-14, -7,   6,  1,   0,-12),
            key(.43, 13, 27, -6,12, -75, 22,-11, -4, 13,  -8,  2,  -3,  5),
            key(.55, 11, 31, -4, 7, -49, 34,-19,-10, 11, -10,1.4F, -1, 19),
            key(.74,  4, 12,  0, 2, -18, 20, -5,-17, -4,  -3, .4F,  1, 13),
            key(.88, -1, -2,  1, 0,  -5,  3,  3, -5, -2,   1,  0,   0, -2)),
    REACH(1, true, 0.20F,
            key(.13,  4, -5,  5, 3, -17, -5,  7,-24,  0,   5,-.4F,  2, -1),
            key(.24,  0, -2,  1, 8, -54, -7,  8,-29,  0,   8, .3F,  1, -6),
            key(.37,  6,  7, -4,12, -88,  1,  0, -6,  0,   5,1.8F,  0,  2),
            key(.45,  8,  9, -5, 9, -86,  4, -3, -2,  0,   3,  2,  -1,  7),
            key(.61,  6,  8, -2, 4, -60,  7, -3,-18,  0,   2,1.2F, -1, 13),
            key(.79,  2,  1,  3, 1, -19,  2,  2,-16,  0,   1, .2F,  0,  6),
            key(.90, -1, -1,  0, 0,   2,  0,  0, -2,  0,   0,  0,   0, -1)),
    HARROW(1, true, 0.28F,
            key(.12,  4,-17, -2, 5, -21,-18, 22,-22,-17,   7, -.6F, 4, -2),
            key(.23,-10,-31,  6,13, -56,-41, 39,-35,-31,  16,-1.2F, 2,-12),
            key(.33, -5,-10,  1,21, -84,-36, 34,-29,-21,  13,  .3F, 0,-21),
            key(.43, 10, 24, -8,26, -99,  1,  7, -9,  4,  -2,  2,  -3, -9),
            key(.49, 17, 38, -9,22, -85, 18, -9, -4, 18, -11,2.6F, -4,  8),
            key(.64, 16, 44, -6,14, -54, 34,-24,-10, 15, -15,1.6F, -1, 28),
            key(.77,  9, 26, -1, 6, -22, 27,-15,-25, -1,  -7, .5F,  2, 21),
            key(.91, -1, -3,  2, 1,  -4, -2,  2, -8, -3,   2,-.2F,  0, -4)),

    // Open, snap shut, wrench sideways with the neck, then release.
    BITE(11, false, 0F,
            key(.13, -9, -7,-14, 34, -23,-11, 12,-20,-18,  3,-.6F,  4, -3),
            key(.23, 11, -2, -9, 40, -47, -6, 15,-16,-39,  2,1.6F,  1, -6),
            key(.31, 24,  7,  9,  2, -49, 11, -6, -5,-39, -6,  3,   0,  3),
            key(.40, 21,  6,  7,  1, -42, 12, -5, -7,-34, -6,2.6F,  0,  9),
            key(.55, 10,-16,  3,  3, -24, 16, -7,-19,-18,  9, .3F, 17,  6),
            key(.72,  4, -7, -6, 13, -14,  5,  3,-12, -9,  4,-.4F,  6,-13),
            key(.87,  2,  2,  1,  3,  -4,  1,  1, -3, -2,  0,  0,  -1, -4)),
    SCENT(25, false, 0F,
            key(.16, 12, -4, 16, 2,  -8, -4, 4,-11, -1,  3, .8F, 14, -3),
            key(.25, 10, -6, 10, 5,  -7, -3, 3, -9, -2,  4,1.2F, 17, -8),
            key(.33, 13, -3, 16, 2,  -8, -3, 3,-10, -2,  2,  1,   8, -5),
            key(.49,  7,  8,  2, 4,  -6,  2, 2, -8, -5, -4, .6F,-19,  6),
            key(.60,  6,  6,  6, 2,  -5,  1, 2, -6, -4, -2, .9F,-15, 10),
            key(.74, -3,  1,-18, 4,  -3,  0, 1, -4, -2,  1, .2F,  1,  3),
            key(.86, -2,  0,-12, 1,  -1,  0, 0, -2, -1,  0,  0,   0, -3)),
    SPIRIT_CALL(28, false, 0F,
            key(.15, 12, -8, 14,  4, -30, 12,  4,-34,-24,  4,  1,   7, -5),
            key(.26,  4, -3, -6, 19, -57,  3, 16,-27,-44,  3, .3F,  4, -8),
            key(.39,-12,  5,-36, 36, -64,-20, 35,-15,-54, -4,-.7F, -5,  3),
            key(.51, -9,  7,-31, 25, -56,-19, 29,-19,-47, -4,-.4F, -8, 12),
            key(.62,-11,  9,-35, 33, -49,-19, 28,-17,-40, -3,-.6F,-11,  7),
            key(.76, -6,  4,-22, 18, -30, -9, 17,-14,-25, -1,-.3F, -6,  2),
            key(.91,  2, -1,  3,  2,  -6,  0,  2, -4, -6,  0,  0,   1, -3)),
    // Matched to moonblood_howl.ogg (5.5s total; active howl ~5.2s = 104 ticks, climax peak at 3.75s / t=0.72).
    SURGE(104, false, 0F,
            key(.04, 14, -9, 12,  4, -30, 18,-12,-30,-30,  5, .5F,  5, -4),
            key(.09, 20,-12, 18,  8, -46, 27,-20,-40,-44,  8,  1,   6,-12),
            key(.16,-15,  6,-31, 34, -34,-34, 52,-12,-31, -5,-.6F, -2, -4),
            key(.25,-12,  8,-28, 30, -30,-30, 46,-16,-28, -4,-.4F, -4, 12),
            key(.36,-17, -6,-34, 38, -36,-36, 55,-11,-34,  4,-.7F, -5, -6),
            key(.50,-15,  9,-32, 36, -34,-34, 52,-13,-32, -5,-.6F,  6, 14),
            key(.63,-11,  3,-27, 31, -29,-28, 45,-17,-27, -2,-.3F,  2,  5),
            key(.72,-21,  8,-39, 42, -40,-42, 62, -9,-38, -7,-.9F, -3, 18),
            key(.83, -8,  5,-19, 20, -22,-22, 34,-20,-20, -3,-.2F, -2,  9),
            key(.92,  4, -2,  4,  6,  -7, -3, 10, -9, -7,  2, .3F,  2, -5)),
    EXHALE(19, false, 0F,
            key(.15, 10,  2, 14, 19,   4,  2, -2, -7,  4, -2, .7F,  2,  2),
            key(.31, 22,  6, 21, 13,  11,  6, -4,-13,  9, -6,1.4F,  5,  7),
            key(.50, 14,  2,  9,  7,   3,  1, -1, -6,  3, -3, .6F,  1,  3),
            key(.65, 16, -2, 14, 11,   5,  0,  0, -4,  5,  0, .8F, -2, -3)),
    FOCUS(10, false, 0F,
            key(.22,  3, -3,  6, 0, -5, -1, 2, -5, -1,  2, .3F,  8, -1),
            key(.43, -3,  4,-10, 0, -7, -2, 3, -7, -2, -3, .6F, -6,  3),
            key(.67,  1,  1, -2, 0, -3,  0, 1, -3, -1, -1, .2F,  0,  1)),
    COIL(8, false, 0F,
            key(.24,  6, -4, -6,  5,  7,-4,  8,-13,  6,  3,-.6F,  2, -4),
            key(.39,  9, -6,-10, 12, 12,-6, 13,-24, 10,  5, -1,   3, -8),
            key(.68,  9, -6,-10, 12, 12,-6, 13,-24, 10,  5, -1,   3, -9)),
    LAUNCH(10, false, 0F,
            key(.18, -6, -5, -6, 19,-15,-7, 10, -8,-12,  5,1.4F,  2, -8),
            key(.40, -3, -2, -8, 12, -8,-5,  5, -3, -6,  2, .8F,  0,  6),
            key(.73,  5,  3, -5,  7, -4, 2,  1, -6, -4, -2, .2F, -1,  4)),
    LAND(8, false, 0F,
            key(.18, 13,  8,  8, 12,-13, 6, -5,-22,-12, -6,1.4F, -4,  3),
            key(.36,  9,  6, -3,  5, -8, 4, -2,-14, -7, -4, .8F, -3, 11),
            key(.60, -3, -3, -6,  3,  3,-1,  2, -4,  2,  2,-.3F,  2, -4),
            key(.80,  2,  0,  2,  0, -2, 0,  0, -2, -1,  0, .1F,  0, -2)),
    // Short brace, throat opens on the first wave, two smaller accents, then release.
    HOWL(44, false, 0F,
            key(.04,  7, -2,  3,  7, -16, 12, -7,-26,-16,  2, .6F,  0, -8),
            key(.14,-18,  0,-38, 42, -18,-35, 48,-15,-18,  0,-.8F,  0, 14),
            key(.25,-13,  2,-31, 31, -14,-29, 39,-12,-14, -1,-.4F,  3,  9),
            key(.35,-16, -3,-36, 38, -15,-32, 44,-12,-15,  2,-.6F, -3, 13),
            key(.47,-11, -1,-30, 29, -12,-26, 34,-13,-12,  1,-.2F, -1,  7),
            key(.59,-14,  2,-33, 35, -13,-30, 38,-11,-13, -1,-.4F,  2, 11),
            key(.74, -9,  1,-23, 23, -10,-16, 22, -8,-10,  0,-.2F,  0,  5),
            key(.91,  4,  0,  5,  3,  -3,  2,  0, -5, -3,  0, .3F,  0, -4));

    public record Pose(float pitch, float twist, float look, float jaw, float reach, float cross,
                       float roll, float elbow, float guard, float bank, float drive,
                       float scan, float tail, float strike) {
        public static final Pose REST = new Pose(0,0,0,0,0,0,0,0,0,0,0,0,0,0);

        public Pose blend(Pose other, float weight) {
            if (weight <= 0) return this;
            if (weight >= 1) return other;
            return new Pose(mix(pitch, other.pitch, weight), mix(twist, other.twist, weight),
                    mix(look, other.look, weight), mix(jaw, other.jaw, weight),
                    mix(reach, other.reach, weight), mix(cross, other.cross, weight),
                    mix(roll, other.roll, weight), mix(elbow, other.elbow, weight), mix(guard, other.guard, weight),
                    mix(bank, other.bank, weight), mix(drive, other.drive, weight), mix(scan, other.scan, weight),
                    mix(tail, other.tail, weight), mix(strike, other.strike, weight));
        }

        private static float mix(float a, float b, float weight) {
            return a + (b - a) * weight;
        }
    }

    private record Key(float time, Pose pose) {}
    public final int ticks;
    public final boolean attack;
    public final float contactPhase;
    private final Key[] keys;

    WerewolfCombatMotion(int ticks, boolean attack, float contactPhase, Key... action) {
        this.ticks = ticks;
        this.attack = attack;
        this.contactPhase = contactPhase;
        keys = new Key[action.length + 2];
        keys[0] = new Key(0, Pose.REST);
        System.arraycopy(action, 0, keys, 1, action.length);
        keys[keys.length - 1] = new Key(1, Pose.REST);
    }

    private static Key key(double time, float pitch, float twist, float look, float jaw, float reach,
                           float cross, float roll, float elbow, float guard, float bank, float drive, float scan, float tail) {
        return new Key((float) time, new Pose(pitch, twist, look, jaw, reach, cross, roll, elbow, guard, bank, drive, scan, tail, 0));
    }

    public static WerewolfCombatMotion attack(WerewolfForm form) {
        return switch (form) {
            case BEAST -> HARROW;
            case QUADRUPED -> REACH;
            default -> RAKE;
        };
    }

    public Pose sample(float t) {
        if (!(t > 0 && t < 1)) return Pose.REST;
        int i = 1;
        while (keys[i].time < t) i++;
        var a = keys[i-1];
        var b = keys[i];
        var p = keys[Math.max(0, i-2)];
        var n = keys[Math.min(keys.length-1, i+1)];
        float span = b.time - a.time;
        var curve = new Curve((t - a.time) / span, i == 1 ? 0 : span / (a.time - p.time),
                i == keys.length - 1 ? 0 : span / (n.time - b.time));
        return new Pose(curve.at(p.pose.pitch,a.pose.pitch,b.pose.pitch,n.pose.pitch),
                curve.at(p.pose.twist,a.pose.twist,b.pose.twist,n.pose.twist),
                curve.at(p.pose.look,a.pose.look,b.pose.look,n.pose.look),
                curve.at(p.pose.jaw,a.pose.jaw,b.pose.jaw,n.pose.jaw),
                curve.at(p.pose.reach,a.pose.reach,b.pose.reach,n.pose.reach),
                curve.at(p.pose.cross,a.pose.cross,b.pose.cross,n.pose.cross),
                curve.at(p.pose.roll,a.pose.roll,b.pose.roll,n.pose.roll),
                curve.at(p.pose.elbow,a.pose.elbow,b.pose.elbow,n.pose.elbow),
                curve.at(p.pose.guard,a.pose.guard,b.pose.guard,n.pose.guard),
                curve.at(p.pose.bank,a.pose.bank,b.pose.bank,n.pose.bank),
                curve.at(p.pose.drive,a.pose.drive,b.pose.drive,n.pose.drive),
                curve.at(p.pose.scan,a.pose.scan,b.pose.scan,n.pose.scan),
                curve.at(p.pose.tail,a.pose.tail,b.pose.tail,n.pose.tail),
                attack ? envelope(t) : 0);
    }

    private static float envelope(float t) {
        float w = Math.min(1, Math.min(t / .18F, (1 - t) / .32F));
        return w * w * (3 - 2 * w);
    }

    /** Time-weighted Hermite tangents carry velocity through a joint and ease to rest at reversals. */
    private record Curve(float u, float before, float after) {
        float at(float p, float a, float b, float n) {
            float delta = b - a;
            float start = tangent(delta, (a - p) * before);
            float end = tangent(delta, (n - b) * after);
            return a + u * (start + u * (3 * delta - 2 * start - end + u * (start + end - 2 * delta)));
        }

        private static float tangent(float delta, float adjacent) {
            if (delta * adjacent <= 0) return 0;
            return Math.copySign(Math.min(Math.abs(delta), Math.abs(adjacent)), delta);
        }
    }
}

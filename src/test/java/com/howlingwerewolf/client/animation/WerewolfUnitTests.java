/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.animation;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.FormTransitionPoseTests;
import com.howlingwerewolf.trial.WerewolfTitle;
import com.howlingwerewolf.trial.stage.StageTrialType;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.StreamSupport;

import static com.howlingwerewolf.WerewolfForm.*;

final class WerewolfUnitTests {
    private static final String ASSETS = "/assets/howlingwerewolf/";
    private static final Pattern FORMAT = Pattern.compile("%(?:\\d+\\$)?[a-zA-Z%]");
    private static final Pattern REVIEW_ROW = Pattern.compile("^\\| `([^`]+)` \\| (.*?) \\| (.*?) \\|$");
    private static final Pattern REMOVED_KEY = Pattern.compile("^- `([^`]+)`$");

    public static void main(String[] args) throws Exception {
        offeringsAndRewards();
        combatScaling();
        titles();
        clipParsingAndSampling();
        bundledSymmetry();
        quadrupedClip();
        firstPersonCurves();
        thirdPersonHandoff();
        directedTransitions();
        FormTransitionPoseTests.run();
        localizationParity(args.length == 0 ? null : Path.of(args[0]));
        System.out.println("11 werewolf unit checks passed");
    }

    private static void offeringsAndRewards() {
        stage(StageTrialType.OVERWORLD, 1, 5, 1, 1, "bone", "diamond", "iron_ingot", "dirt");
        stage(StageTrialType.NETHER, 2, 10, 2, 1, "netherrack", "blaze_rod", "glowstone_dust", "quartz");
        stage(StageTrialType.END, 3, 15, 3, 2, "ender_pearl", "end_rod", "chorus_fruit", "end_stone");
        equal(List.of(200, 600, 1200), IntStream.rangeClosed(1, StageTrialType.WAVES)
                .map(StageTrialType::waveTick).boxed().toList(), "Wave schedule from ignition");
    }

    private static void combatScaling() {
        close(0.85, StageTrialType.OVERWORLD.bossDamageMultiplier(), "Overworld boss damage taken");
        close(0.70, StageTrialType.NETHER.bossDamageMultiplier(), "Nether boss damage taken");
        close(0.75, StageTrialType.END.bossDamageMultiplier(), "End boss damage taken");
        close(7.0, StageTrialType.netherBossAttack(10), "Nether boss Easy attack");
        close(8.4, StageTrialType.netherBossAttack(12), "Nether boss Normal attack");
        close(10.5, StageTrialType.netherBossAttack(15), "Nether boss Hard attack");
        close(1.0, StageTrialType.OVERWORLD.waveHealthMultiplier(), "Overworld wave health");
        close(1.25, StageTrialType.NETHER.waveHealthMultiplier(), "Nether wave health");
        close(1.5, StageTrialType.END.waveHealthMultiplier(), "End wave health");
        close(45, 30 * StageTrialType.END.waveHealthMultiplier(), "End Hunter health");
    }

    private static void stage(StageTrialType stage, int number, int level, int skillPoints, int treePoints,
                              String ... ingredients) {
        equal(number, stage.stageNumber(), "Stage number");
        equal(number - 1, stage.requiredPreviousStage(), "Previous stage");
        equal(level, stage.requiredLevel(), "Required level");
        equal(skillPoints, stage.skillReward(), "Skill reward");
        equal(treePoints, stage.treeReward(), "Tree reward");
        equal(List.of(ingredients).stream().map(ResourceLocation::withDefaultNamespace).toList(),
                stage.outerOfferings(), "Outer offerings");
        equal(stage, StageTrialType.forRitual(stage.ritual()), "Ritual mapping");
    }

    private static void titles() {
        equal(WerewolfTitle.OMEGA, WerewolfTitle.resolve(0, false), "Omega");
        equal(WerewolfTitle.GAMMA, WerewolfTitle.resolve(1, false), "Gamma");
        equal(WerewolfTitle.BETA, WerewolfTitle.resolve(2, false), "Beta");
        equal(WerewolfTitle.PRIME, WerewolfTitle.resolve(3, false), "Prime");
        equal(WerewolfTitle.PRIME, WerewolfTitle.resolve(42, false), "Prime above stage cap");
        for (int stage = 0; stage <= 3; stage++) {
            equal(WerewolfTitle.ALPHA, WerewolfTitle.resolve(stage, true), "Alpha at stage " + stage);
        }
    }

    private static void clipParsingAndSampling() {
        var clip = DynamicAnimationClip.parse(JsonParser.parseString("""
                {"format_version":1,"length":2,"bones":{"test":{
                  "rotation":[{"time":1.5,"value":[90,40,-60]},{"time":0.5,"value":[0,10,0]}],
                  "position":[{"time":0,"value":[2,4,-3]}],
                  "scale":[{"time":0,"value":[0,0.5,1]}]
                }}}
                """).getAsJsonObject());
        equal(2.0F, clip.lengthSeconds(), "Clip length");
        var rotation = clip.bones().get("test").rotation();
        equal(new DynamicAnimationClip.Value(0, 10, 0), DynamicAnimationClip.sample(rotation, 0), "Before first frame");
        equal(new DynamicAnimationClip.Value(45, 25, -30), DynamicAnimationClip.sample(rotation, 1), "Linear midpoint");
        equal(new DynamicAnimationClip.Value(90, 40, -60), DynamicAnimationClip.sample(rotation, 1.8F), "After last frame");
        ModelPart part = new ModelPart(List.of(), Map.of());
        part.y = 1;
        part.yScale = 2;
        clip.apply(Map.of("test", part), 1);
        close(Math.PI / 4, part.xRot, "Degrees to radians");
        equal(-3.0F, part.y, "Blockbench Y inversion");
        equal(2.0F, part.x, "Position X");
        equal(-3.0F, part.z, "Position Z");
        equal(0.0F, part.xScale, "Zero-scale keyframe");
        equal(1.0F, part.yScale, "Scale multiplies the base");

        var invalid = JsonParser.parseString("""
                {"format_version":1,"length":2,"bones":{"test":{
                    "rotation":[{"time":1,"value":[0,0,0]},{"time":1,"value":[2,3,4]}]
                }}}
                """).getAsJsonObject();
        try {
            DynamicAnimationClip.parse(invalid);
            throw new AssertionError("Duplicate frame times were accepted");
        } catch (JsonParseException expected) {
            // A malformed clip triggers classic fallback at reload.
        }
    }

    private static void bundledSymmetry() throws Exception {
        var overlay = bundledClip("werewolf_player");
        var wolf = bundledClip("werewolf");
        var beast = bundledClip("beast");
        equal(1.25F, overlay.lengthSeconds(), "Overlay length");
        equal(1.75F, wolf.lengthSeconds(), "Werewolf length");
        equal(1.75F, beast.lengthSeconds(), "Beast length");
        equal(overlay.bones().get("right_ear"), overlay.bones().get("left_ear"), "Overlay ear symmetry");
        equal(new DynamicAnimationClip.Value(45, 0, 0),
                DynamicAnimationClip.sample(overlay.bones().get("left_ear").rotation(), 0.7917F), "Overlay left ear peak");
        equal(-35.0F, DynamicAnimationClip.sample(wolf.bones().get("leftArmRotation").rotation(), 1).y(), "Mirrored left arm");
        checkMirroredEars(wolf);
        checkMirroredEars(beast);
        equal(45.0F, DynamicAnimationClip.sample(beast.bones().get("jaw").rotation(), 1.1667F).x(), "Beast jaw");
        equal(-20.0F, DynamicAnimationClip.sample(beast.bones().get("teeth_upper").rotation(), 1.1667F).x(), "Beast teeth");
    }

    private static void checkMirroredEars(DynamicAnimationClip clip) {
        var left = clip.bones().get("left_ear").rotation();
        var right = clip.bones().get("right_ear").rotation();
        equal(right.size(), left.size(), "Ear frame count");
        for (int i = 0; i < right.size(); i++) {
            var r = right.get(i);
            var l = left.get(i);
            equal(r.time(), l.time(), "Ear timestamp");
            close(r.value().x(), l.value().x(), "Ear X");
            close(-r.value().y(), l.value().y(), "Ear Y");
            close(-r.value().z(), l.value().z(), "Ear Z");
        }
    }

    private static void quadrupedClip() throws Exception {
        var clip = DynamicAnimationClip.parse(json(DynamicAnimationResources.Clip.QUADRUPED.path().getPath()));
        equal(1.75F, clip.lengthSeconds(), "Quadruped duration");
        equal(Set.of("ribs", "head", "right_ear", "left_ear", "jaw", "body_lower_bone", "tail", "tail_12",
                "rightLeg", "leftLeg", "front_RightLeg", "front_LeftLeg", "right_foot_lower2", "left_foot_lower2"),
                clip.bones().keySet(), "Authored quadruped bones");
        var groups = json("models/entity/modern/quadruped.bbmodel").getAsJsonArray("groups");
        Set<String> names = StreamSupport.stream(groups.spliterator(), false)
                .map(group -> group.getAsJsonObject().get("name").getAsString()).collect(Collectors.toSet());
        equal(true, names.containsAll(clip.bones().keySet()), "Clip bones exist in quadruped.bbmodel");
        close(0.5, DynamicAnimationClip.sample(clip.bones().get("head").scale(), 0.75F).x(), "Head growth midpoint");
        close(-26.25, DynamicAnimationClip.sample(clip.bones().get("front_RightLeg").rotation(), 1.375F).x(),
                "Front leg rotation midpoint");
        close(0, DynamicAnimationClip.sample(clip.bones().get("tail_12").rotation(), 1.75F).y(), "Tail rest");
        equal(clip.bones().get("right_foot_lower2"), clip.bones().get("left_foot_lower2"), "Front feet");
    }

    private static void firstPersonCurves() {
        close(40.5, FirstPersonTransformAnimator.duration(HUMAN, WEREWOLF), "Forward duration");
        close(47.25, FirstPersonTransformAnimator.duration(HUMAN, BEAST), "Human to beast duration");
        close(25.5, FirstPersonTransformAnimator.duration(BEAST, HUMAN), "Reverse duration");
        close(12.375, FirstPersonTransformAnimator.duration(HUMAN, QUADRUPED), "Quadruped duration");
        close(12.375, FirstPersonTransformAnimator.duration(BEAST, QUADRUPED), "Beast to quadruped duration");
        close(33.25, FirstPersonTransformAnimator.duration(WEREWOLF, BEAST), "Form switch duration");
        var start = frame(HUMAN, WEREWOLF, 0);
        close(1, start.humanScale(false), "Initial human arm");
        close(0, start.bodyArmScale(false), "Hidden wolf arm");
        var middle = frame(HUMAN, WEREWOLF, 0.39F);
        equal(true, middle.band(0) > middle.band(1) && middle.band(1) > middle.band(2), "Creeping fur order");
        close(1, frame(HUMAN, WEREWOLF, 0.42F).bandBounce(0), "First fur band overshoot");
        close(1.25, frame(HUMAN, WEREWOLF, 0.72F).clawLength(), "Claw overshoot");
        close(1, frame(HUMAN, WEREWOLF, 0.92F).clawLength(), "Claw settle");
        close(1.22, frame(HUMAN, BEAST, 0.78F).bodyArmScale(false), "Beast arm overshoot");
        close(1.10, frame(HUMAN, WEREWOLF, 0.76F).bodyArmScale(true), "Overlay arm overshoot");
        close(1, frame(HUMAN, WEREWOLF, 0.76F).humanScale(true), "Overlay retains human arm");
        var end = frame(HUMAN, WEREWOLF, 1);
        close(0, end.humanScale(false), "Human arm tucked");
        close(1, end.bodyArmScale(false), "Stable resting scale");
        close(0, end.wristSettle(), "Stable resting angle");
        close(0, end.clawLength(), "Auxiliary claw handoff");
        close(0, end.furHandoff(), "Auxiliary fur handoff");
        close(1, frame(BEAST, HUMAN, 0).bodyArmScale(false), "Reverse starts with the Beast arm");
        close(1, frame(BEAST, HUMAN, 1).humanScale(false), "Reverse reveals the human arm");
        close(1, frame(WEREWOLF, QUADRUPED, 1).drop(), "Quadruped arm lowers out of view");
        close(0, frame(BEAST, WEREWOLF, 1).oldArmScale(), "Previous form disappears");
        for (float value : new float[] {0, 0.000099F, -1, Float.NaN, Float.POSITIVE_INFINITY}) {
            equal(false, FirstPersonTransformAnimator.validScale(value), "Unsafe scale " + value);
        }
        equal(true, FirstPersonTransformAnimator.validScale(1e-4F), "Minimum safe scale");
        var part = new ModelPart(List.of(), Map.of());
        equal(true, FirstPersonTransformAnimator.validScale(part), "Unit part scale");
        part.yScale = 0;
        equal(false, FirstPersonTransformAnimator.validScale(part), "Collapsed part is not drawn");
    }

    private static void thirdPersonHandoff() throws Exception {
        var body = FormTransitionTiming.Part.BODY;
        var head = FormTransitionTiming.Part.HEAD;
        var foreleg = FormTransitionTiming.Part.RIGHT_ARM;
        var hindleg = FormTransitionTiming.Part.RIGHT_LEG;
        close(52.5, FormTransitionTiming.duration(35, WEREWOLF), "Full wolf ticks");
        close(37.5, FormTransitionTiming.duration(25, WEREWOLF), "Player Overlay ticks");
        close(61.25, FormTransitionTiming.duration(35, BEAST), "Beast ticks");
        close(39.375, FormTransitionTiming.duration(35, QUADRUPED), "Quadruped ticks");
        close(24, FormTransitionTiming.duration(FormTransitionTiming.ELASTIC_TICKS, HUMAN), "Elastic return ticks");
        close(0.5, FormTransitionTiming.authoredSeconds(17.5F, BEAST), "Beast authored keyframe time");

        float duration = 39.375F;
        var route = FormTransitionRoute.HUMAN_TO_QUADRUPED;
        float plant = route.clipStart(duration);
        float torso = plant + (duration - plant) * 0.325F / 1.75F;
        float paws = plant + (duration - plant) * 1.075F / 1.75F;
        var wolf = new FormTransitionTiming.Handoff(duration, route, bundledClip("quadruped"), false);
        close(1, wolf.outgoing(body, 0), "Outgoing body opens fully visible");
        close(1, wolf.outgoing(body, plant), "The source is fully visible through the plant");
        close(0.5, wolf.outgoing(body, torso + 2.5F), "Five tick torso fade");
        close(0, wolf.outgoing(body, torso + 5.1F), "Torso hands off before the head");
        close(1, wolf.outgoing(head, torso + 5.1F), "Old head remains until the new head grows");
        close(1, wolf.outgoing(foreleg, paws - 0.25F), "Old arms remain while front legs grow");
        close(1, wolf.outgoing(hindleg, paws - 0.25F), "Old legs remain while hind legs grow");
        close(0, wolf.outgoing(foreleg, paws + 5.1F), "Foreleg handoff completes");
        close(0, wolf.outgoing(hindleg, paws + 5.1F), "Hindleg handoff completes");

        var fallback = new FormTransitionTiming.Handoff(24, FormTransitionRoute.BEAST_TO_HUMAN, null, false);
        close(1, fallback.outgoing(head, 0), "Fallback opens with the source body");
        close(0, fallback.outgoing(hindleg, 24), "Fallback completes at its endpoint");
    }

    private static void directedTransitions() {
        var routes = EnumSet.noneOf(FormTransitionRoute.class);
        for (WerewolfForm from : WerewolfForm.values()) {
            for (WerewolfForm to : WerewolfForm.values()) {
                FormTransitionRoute route = FormTransitionRoute.between(from, to);
                if (from == to) {
                    equal(null, route, "No transition for the same form");
                    continue;
                }
                Objects.requireNonNull(route, from + " to " + to);
                equal(true, routes.add(route), "Each directed pair has its own route");
                equal(from, route.from(), "Source form");
                equal(to, route.to(), "Target form");
                equal(from == HUMAN, route.usesAuthoredClip(), "Authored entrance selection");
                if (to == QUADRUPED) equal(FormTransitionRoute.Pose.PLANT, route.sourcePose(), "Hands plant before a four-legged handoff");
                if (from == QUADRUPED) equal(FormTransitionRoute.Pose.REAR, route.sourcePose(), "Wolf rises on the rear legs");
                float duration = FormTransitionTiming.duration(FormTransitionTiming.ELASTIC_TICKS, to);
                float handoff = route.handoffTick(duration);
                close(0, route.prepare(0, duration), "First frame starts in the live pose");
                close(1, route.prepare(handoff, duration), "Source pose finishes before handoff");
                close(1, route.recover(handoff, duration), "Target pose matches through the handoff");
                close(0, route.recover(duration, duration), "Returns to the live pose");
                var blend = new FormTransitionTiming.Handoff(duration, route, null, false);
                for (var part : FormTransitionTiming.Part.values()) {
                    close(1, blend.outgoing(part, handoff), "Opaque source during preparation");
                    close(0.5, blend.outgoing(part, handoff + 2.5F), "Both models at midpoint");
                    close(0, blend.outgoing(part, handoff + 5.1F), "Opaque target after handoff");
                }
            }
        }
        equal(12, routes.size(), "All twelve directed routes");
        equal(true, FormTransitionRoute.WEREWOLF_TO_BEAST.matchesStandingHeight(), "Grow the outgoing werewolf");
        equal(true, FormTransitionRoute.BEAST_TO_WEREWOLF.matchesStandingHeight(), "Shrink the outgoing Beast");
        equal(false, FormTransitionRoute.BEAST_TO_QUADRUPED.matchesStandingHeight(), "Plant before turning quadruped");
    }

    private static FirstPersonTransformAnimator.Frame frame(WerewolfForm from, WerewolfForm to, float progress) {
        return new FirstPersonTransformAnimator.Frame(from, to, progress, 0);
    }

    private static void localizationParity(Path review) throws Exception {
        var en = json("lang/en_us.json");
        var zh = json("lang/zh_cn.json");
        equal(en.keySet(), zh.keySet(), "Bilingual key parity");
        for (String key : en.keySet()) {
            equal(placeholders(en.get(key).getAsString()), placeholders(zh.get(key).getAsString()), key);
        }
        for (String key : List.of("screen.howlingwerewolf.trials_progress", "screen.howlingwerewolf.trials_progress_alpha",
                "entity.howlingwerewolf.trial_nether_hound", "entity.howlingwerewolf.trial_end_shadow",
                "entity.howlingwerewolf.trial_end_boss", "screen.howlingwerewolf.guide.trial.stages",
                "screen.howlingwerewolf.guide.trial.step.overworld_sub", "screen.howlingwerewolf.guide.trial.step.nether_sub",
                "screen.howlingwerewolf.guide.trial.step.end_sub", "screen.howlingwerewolf.guide.trial.step.alpha_sub")) {
            equal(false, en.has(key), "Removed key " + key);
        }
        if (review != null) verifyReviewedText(review, zh, en);
        System.out.println(en.size() + " bilingual keys and format specifiers matched");
    }

    private static void verifyReviewedText(Path review, JsonObject zh, JsonObject en) throws Exception {
        boolean removedSection = false;
        int reviewed = 0;
        int removed = 0;
        for (String line : Files.readAllLines(review, StandardCharsets.UTF_8)) {
            if (line.startsWith("## 二、")) removedSection = true;
            var row = REVIEW_ROW.matcher(line);
            var obsolete = REMOVED_KEY.matcher(line);
            if (!removedSection && row.matches()) {
                String key = row.group(1);
                equal(row.group(2), zh.get(key).getAsString(), "Reviewed zh_cn " + key);
                equal(row.group(3), en.get(key).getAsString(), "Reviewed en_us " + key);
                reviewed++;
            } else if (removedSection && obsolete.matches()) {
                equal(false, en.has(obsolete.group(1)), "Review removes " + obsolete.group(1));
                removed++;
            }
        }
        equal(63, reviewed, "Reviewed keys");
        equal(12, removed, "Removed review keys");
        System.out.println(reviewed + " reviewed strings per language matched verbatim, " + removed + " obsolete keys absent");
    }

    private static List<String> placeholders(String text) {
        return FORMAT.matcher(text).results().map(result -> result.group()).sorted().toList();
    }

    private static DynamicAnimationClip bundledClip(String name) throws Exception {
        return DynamicAnimationClip.parse(json("animations/dynamic/" + name + ".json"));
    }

    private static JsonObject json(String path) throws Exception {
        try (var stream = Objects.requireNonNull(WerewolfUnitTests.class.getResourceAsStream(ASSETS + path), path);
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static void close(double expected, double actual, String name) {
        if (Math.abs(expected - actual) > 1e-6 || !Double.isFinite(actual)) {
            throw new AssertionError(name + " expected " + expected + ", got " + actual);
        }
    }

    private static void equal(Object expected, Object actual, String name) {
        if (!Objects.equals(expected, actual)) throw new AssertionError(name + " expected " + expected + ", got " + actual);
    }
}

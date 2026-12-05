/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.animation;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.client.ClientFormPresentation;
import com.howlingwerewolf.client.ClientFormPresentation.ClipMode;
import com.howlingwerewolf.client.ClientFormPresentation.TransitionPlan;
import com.howlingwerewolf.client.FormTransitionPoseTests;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.network.SkillVisualPacket;
import com.howlingwerewolf.network.SkillVisualPacket.TrialCue;
import com.howlingwerewolf.network.SkillVisualPacket.TrialMoment;
import com.howlingwerewolf.network.SyncWerewolfDataPacket;
import com.howlingwerewolf.trial.WerewolfTitle;
import com.howlingwerewolf.trial.stage.StageTrialType;
import io.netty.buffer.Unpooled;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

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
        progressionPersistence();
        trialPackets();
        clipParsingAndSampling();
        animationResourcePaths();
        bundledSymmetry();
        quadrupedClip();
        motionClip();
        firstPersonCurves();
        thirdPersonHandoff();
        directedTransitions();
        presentationTiming();
        FormTransitionPoseTests.run();
        System.out.println("Transformation geometry checks passed (grounding, shoulders, Classic equipment, overlay claws)");
        localizationParity(args.length == 0 ? null : Path.of(args[0]));
        System.out.println("16 werewolf unit checks passed");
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

    private static void progressionPersistence() {
        var data = new WerewolfData();
        data.setWerewolf(true);
        data.setLevel(15);
        data.setAlphaDefeated(true);
        var legacy = data.serializeNBT();
        equal(false, legacy.contains("TrialStage"), "Uncleared stages are optional in NBT");

        var loaded = new WerewolfData();
        loaded.setTrialStage(3);
        loaded.deserializeNBT(legacy);
        equal(0, loaded.getTrialStage(), "Old save has zero realm clears");
        equal(WerewolfTitle.ALPHA, loaded.getTitle(), "Old save retains the Alpha title");

        data.setTrialStage(3);
        data.addBonusSkillPoints(6);
        data.addBonusTreePoints(4);
        loaded.deserializeNBT(data.serializeNBT());
        equal(3, loaded.getTrialStage(), "Realm clears survive saving and loading");
        var respawn = new WerewolfData();
        respawn.copyFrom(loaded);
        equal(3, respawn.getTrialStage(), "Realm clears survive player copying");
        equal(true, respawn.resetProgressionWithLevelCost(), "Progression reset succeeds");
        equal(0, respawn.getTrialStage(), "Progression reset clears realm progress");
        equal(WerewolfTitle.ALPHA, respawn.getTitle(), "Progression reset retains the permanent Alpha unlock");
        equal(respawn.getEarnedSkillPoints(), respawn.getAvailableSkillPoints(), "Progression reset clears bonus SP");
        equal(respawn.getEarnedTreePoints(), respawn.getAvailableTreePoints(), "Progression reset clears bonus TP");
    }

    private static void trialPackets() {
        equal("32", ModNetwork.PROTOCOL, "Fabric network protocol");
        var data = new WerewolfData();
        data.setTrialStage(2);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            SyncWerewolfDataPacket.STREAM_CODEC.encode(buffer, ModNetwork.createSyncPacket(42, data));
            var snapshot = SyncWerewolfDataPacket.STREAM_CODEC.decode(buffer);
            var other = new WerewolfData();
            other.deserializeNBT(snapshot.data());
            equal(42, snapshot.entityId(), "Sync packet keeps the player ID");
            equal(WerewolfTitle.BETA, other.getTitle(), "Sync packet keeps the realm rank");
            equal(0, buffer.readableBytes(), "Sync packet consumes all fields");

            buffer.clear();
            var cue = new TrialCue(TrialMoment.REALM_WAVE, Vec3.ZERO, new Vec3(0, 8, 0), 2, false, (byte) 3,
                    List.of(new Vec3(4.5, 1, 5.5), new Vec3(7.5, 1, 2.5)));
            var packet = new SkillVisualPacket(-1, 1200, cue);
            SkillVisualPacket.STREAM_CODEC.encode(buffer, packet);
            equal(packet, SkillVisualPacket.STREAM_CODEC.decode(buffer), "Realm wave cue round trip");
            equal(0, buffer.readableBytes(), "Visual cue consumes all fields");
        } finally {
            buffer.release();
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

    private static void animationResourcePaths() {
        for (var clip : DynamicAnimationResources.Clip.values()) {
            String path = clip.path().getPath();
            equal(true, path.startsWith("werewolf_animations/dynamic/"), "Clip uses the private animation directory");
            Objects.requireNonNull(WerewolfUnitTests.class.getResource(ASSETS + path), path);
            String oldPath = ASSETS + "animations/dynamic/" + path.substring(path.lastIndexOf('/') + 1);
            equal(null, WerewolfUnitTests.class.getResource(oldPath), "Legacy clip would be scanned by GeckoLib");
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

    private static void motionClip() throws Exception {
        var beast = bundledClip("beast");
        var quadruped = bundledClip("quadruped");
        equal(0.5F, beast.motionStartSeconds(), "Beast motion starts after the opening growth");
        equal(0.625F, quadruped.motionStartSeconds(), "Quadruped motion starts at the first head departure");
        var immediate = DynamicAnimationClip.parse(JsonParser.parseString("""
                {"format_version":1,"length":1,"bones":{
                  "head":{"rotation":[{"time":0,"value":[0,0,12]}]},
                  "tail":{"rotation":[{"time":0.25,"value":[0,0,0]},{"time":0.5,"value":[0,0,0]}]},
                  "body":{"position":[{"time":0.5,"value":[2,4,-3]}]}
                }}
                """).getAsJsonObject());
        equal(0.0F, immediate.motionStartSeconds(), "Time-zero motion and inactive channels");

        var head = new ModelPart(List.of(), Map.of());
        var ribs = new ModelPart(List.of(), Map.of());
        var model = Map.of("head", head, "ribs", ribs);
        head.setPos(1, 2, 3);
        ribs.setPos(-1, -2, -3);
        for (var part : model.values()) {
            part.xScale = 0.8F;
            part.yScale = 1.2F;
            part.zScale = 1.4F;
        }
        head.setRotation(0.1F, 0.2F, 0.3F);
        beast.applyMotion(model, 0.9167F, 0);
        equal(List.of(0.1F, 0.2F, 0.3F), List.of(head.xRot, head.yRot, head.zRot), "Zero motion weight is a no-op");
        beast.applyMotion(model, 0.25F, 1);
        beast.applyMotion(model, 0.9167F, 0.5F);
        close(0.1F + Math.toRadians(-8.75), head.xRot, "Half-weight Beast head pitch adds to live pitch");
        close(0.3F + Math.toRadians(-17.5), head.zRot, "Half-weight Beast head roll adds to live roll");
        beast.applyMotion(model, 1.375F, 1);
        close(0.2F + Math.toRadians(30), head.yRot, "Beast head yaw adds to live yaw");
        beast.applyMotion(model, 1.0833F, 1);
        close(Math.toRadians(7.5), ribs.zRot, "Beast ribs still rotate");
        equal(List.of(1.0F, 2.0F, 3.0F), List.of(head.x, head.y, head.z), "Motion preserves Beast head position");
        equal(List.of(-1.0F, -2.0F, -3.0F), List.of(ribs.x, ribs.y, ribs.z), "Motion preserves Beast ribs position");
        for (var entry : model.entrySet()) {
            var part = entry.getValue();
            equal(List.of(0.8F, 1.2F, 1.4F), List.of(part.xScale, part.yScale, part.zScale),
                    "Motion preserves Beast " + entry.getKey() + " scale");
        }

        var leg = new ModelPart(List.of(), Map.of());
        var legModel = Map.of("front_RightLeg", leg);
        float[] times = {0.625F, 0.95F, 1.0625F, 1.125F, 1.25F, 1.50F};
        double[] angles = {0, 0, -52.5 * 0.15625, -26.25, -52.5, 0};
        for (int i = 0; i < times.length; i++) {
            leg.xRot = 0;
            quadruped.applyMotion(legModel, times[i], 1);
            close(Math.toRadians(angles[i]), leg.xRot, "Quadruped right foreleg at " + times[i]);
        }
        var foot = new ModelPart(List.of(), Map.of());
        quadruped.applyMotion(Map.of("right_foot_lower2", foot), 1.1667F, 1);
        close(Math.toRadians(20), foot.xRot, "Quadruped forefoot ramps into its own first keyframe");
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
        equal(true, frame(BEAST, WEREWOLF, 0.5F).switching(), "Beast to werewolf swaps biped arms");
        close(0, frame(BEAST, WEREWOLF, 1).oldArmScale(), "Previous form disappears");
        equal(true, start.drawsFurMesh(), "The human entrance draws the growing fur");
        for (WerewolfForm target : List.of(WEREWOLF, BEAST)) {
            var rising = frame(QUADRUPED, target, 0);
            equal(false, rising.switching(), "No old arm on the quadruped");
            equal(false, rising.drawsFurMesh(), "No floating fur on the quadruped");
            close(0, rising.humanScale(false), "Full model hides the human arm");
            close(1, rising.humanScale(true), "Overlay keeps the human arm");
            close(1, rising.drop(), "Incoming arm starts lowered");
            close(0.65, rising.bodyArmScale(false), "Incoming arm starts at visible scale");
            close(0.65, rising.bodyArmScale(true), "Overlay claws start growing immediately");
            var earlyRise = frame(QUADRUPED, target, 0.25F);
            equal(true, earlyRise.bodyArmScale(false) > 0.65F, "The arm grows before the halfway point");
            equal(true, earlyRise.drop() < 1, "The arm rises during growth");
            close(1.06, frame(QUADRUPED, target, 0.55F).bodyArmScale(false), "Small rise overshoot");
            close(1, frame(QUADRUPED, target, 1).bodyArmScale(false), "The arm settles at full size");
            close(0, frame(QUADRUPED, target, 1).drop(), "The arm finishes raised");
        }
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
        var limbs = List.of(FormTransitionTiming.Part.RIGHT_ARM, FormTransitionTiming.Part.LEFT_ARM,
                FormTransitionTiming.Part.RIGHT_LEG, FormTransitionTiming.Part.LEFT_LEG);
        close(0.5, FormTransitionTiming.authoredSeconds(17.5F, BEAST), "Beast authored keyframe time");

        DynamicAnimationClip quadruped = bundledClip("quadruped");
        var plan = ClientFormPresentation.plan(FormTransitionRoute.HUMAN_TO_QUADRUPED, WerewolfModelSet.MODERN,
                false, TransformAnimationStyle.DYNAMIC, (form, overlay) -> quadruped);
        float plant = plan.clipStart();
        float torso = plant + 0.325F * 20;
        float paws = plant + 0.825F * 20;
        var quadrupedHandoff = plan.createHandoff();
        for (var part : FormTransitionTiming.Part.values()) {
            close(1, quadrupedHandoff.outgoing(part, 0), "Outgoing body opens fully visible");
            close(1, quadrupedHandoff.outgoing(part, plant), "Every part stays opaque through the plant");
        }
        close(0.5, plan.prepare(4), "Plant preparation is smooth");
        close(1, plan.prepare(plant), "Plant is complete when the clip starts");
        close(0.325, plan.clipTime(torso), "Torso plays at natural speed");
        close(0.825, plan.clipTime(paws), "Paws play at natural speed");
        close(0.5, quadrupedHandoff.outgoing(body, torso + 2.5F), "Five tick torso fade");
        close(0, quadrupedHandoff.outgoing(body, torso + 5.1F), "Torso hands off before the head");
        close(1, quadrupedHandoff.outgoing(head, torso + 5.1F), "Old head remains until the new head grows");
        for (var part : limbs) {
            close(1, quadrupedHandoff.outgoing(part, paws), "Quadruped " + part + " fade starts at 24.5 ticks");
            close(0.5, quadrupedHandoff.outgoing(part, paws + 2.5F), "Quadruped " + part + " fade midpoint");
            close(0, quadrupedHandoff.outgoing(part, paws + 5.1F), "Quadruped " + part + " handoff completes");
        }

        DynamicAnimationClip werewolf = bundledClip("werewolf");
        var wolfPlan = ClientFormPresentation.plan(FormTransitionRoute.HUMAN_TO_WEREWOLF, WerewolfModelSet.MODERN,
                false, TransformAnimationStyle.DYNAMIC, (form, overlay) -> werewolf);
        close(52.5, wolfPlan.duration(), "Full werewolf transition duration");
        var wolfHandoff = wolfPlan.createHandoff();
        close(1, wolfHandoff.outgoing(body, 9.75F), "Werewolf torso fade starts at 9.75 ticks");
        close(0.5, wolfHandoff.outgoing(body, 12.25F), "Werewolf torso fade midpoint");
        close(0, wolfHandoff.outgoing(body, 14.75F), "Werewolf torso fade ends at 14.75 ticks");
        for (var part : limbs) {
            close(1, wolfHandoff.outgoing(part, 19.5F), "Werewolf " + part + " fade starts at 19.5 ticks");
            close(0.5, wolfHandoff.outgoing(part, 22.0F), "Werewolf " + part + " fade midpoint");
            close(0, wolfHandoff.outgoing(part, 24.6F), "Werewolf " + part + " finishes by 24.6 ticks");
        }
        float headStart = 22.56285F;
        close(1, wolfHandoff.outgoing(head, headStart), "Werewolf head waits for the authored scale");
        close(0.5, wolfHandoff.outgoing(head, headStart + 2.5F), "Werewolf head fade midpoint");
        close(0, wolfHandoff.outgoing(head, headStart + 5.0F), "Werewolf head fade ends after five ticks");

        DynamicAnimationClip player = bundledClip("werewolf_player");
        var overlayHandoff = ClientFormPresentation.plan(FormTransitionRoute.HUMAN_TO_WEREWOLF, WerewolfModelSet.MODERN,
                true, TransformAnimationStyle.DYNAMIC, (form, overlay) -> player).createHandoff();
        close(0.5, overlayHandoff.outgoing(FormTransitionTiming.Part.RIGHT_ARM, 17.125F),
                "Player overlay arm fade still starts at 65 percent scale");

        var fallback = ClientFormPresentation.plan(FormTransitionRoute.BEAST_TO_HUMAN, WerewolfModelSet.MODERN,
                false, TransformAnimationStyle.CLASSIC, (form, overlay) -> null).createHandoff();
        close(1, fallback.outgoing(head, 0), "Fallback opens with the source body");
        close(0, fallback.outgoing(FormTransitionTiming.Part.RIGHT_LEG, 36), "Fallback completes at its endpoint");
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
                if (to == QUADRUPED) equal(FormTransitionRoute.Pose.PLANT, route.sourcePose(), "Hands plant before a four-legged handoff");
                if (from == QUADRUPED) equal(FormTransitionRoute.Pose.REAR, route.sourcePose(), "Wolf rises on the rear legs");
                float duration = FormTransitionTiming.duration(FormTransitionTiming.ELASTIC_TICKS, to);
                float handoff = route.handoffTick(duration);
                close(0, route.prepare(0, duration, false), "First frame starts in the live pose");
                close(1, route.prepare(handoff, duration, false), "Source pose finishes before handoff");
                close(1, route.recover(handoff, duration), "Target pose matches through the handoff");
                close(0, route.recover(duration, duration), "Returns to the live pose");
                var blend = new FormTransitionTiming.Handoff(duration, to, null, 0, handoff, false);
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
        equal(true, FormTransitionRoute.WEREWOLF_TO_HUMAN.matchesStandingHeight(), "Shrink the outgoing werewolf");
        equal(true, FormTransitionRoute.BEAST_TO_HUMAN.matchesStandingHeight(), "Shrink the Beast to human height");
        equal(false, FormTransitionRoute.BEAST_TO_QUADRUPED.matchesStandingHeight(), "Plant before turning quadruped");
    }

    private static void presentationTiming() throws Exception {
        var wolf = bundledClip("werewolf");
        var player = bundledClip("werewolf_player");
        var beast = bundledClip("beast");
        var quad = bundledClip("quadruped");
        for (var route : FormTransitionRoute.values()) {
            float procedural = switch (route.to()) {
                case QUADRUPED -> 27;
                case BEAST -> 42;
                default -> 36;
            };
            int eye = switch (route.to()) {
                case BEAST -> 28;
                case QUADRUPED -> 20;
                default -> 22;
            };
            int world = switch (route) {
                case HUMAN_TO_BEAST, WEREWOLF_TO_BEAST, QUADRUPED_TO_BEAST -> 52;
                case HUMAN_TO_WEREWOLF -> 46;
                case HUMAN_TO_QUADRUPED, WEREWOLF_TO_QUADRUPED, BEAST_TO_QUADRUPED -> 38;
                default -> 34;
            };
            equal(eye, FormTransitionTiming.eyeHeightTicks(route.from(), route.to()), route + " eye height");
            equal(world, FormTransitionTiming.worldEffectTicks(route.from(), route.to()), route + " world effect");
            for (var modelSet : WerewolfModelSet.values()) {
                for (boolean overlay : List.of(false, true)) {
                    for (var style : TransformAnimationStyle.values()) {
                        String label = route + " " + modelSet + " " + overlay + " " + style;
                        boolean dynamic = modelSet == WerewolfModelSet.MODERN && style == TransformAnimationStyle.DYNAMIC;
                        var expectedClip = !dynamic ? null : switch (route) {
                            case HUMAN_TO_WEREWOLF -> overlay ? player : wolf;
                            case WEREWOLF_TO_HUMAN -> overlay ? player : null;
                            case HUMAN_TO_BEAST, WEREWOLF_TO_BEAST, QUADRUPED_TO_BEAST -> beast;
                            case HUMAN_TO_QUADRUPED, WEREWOLF_TO_QUADRUPED, BEAST_TO_QUADRUPED -> quad;
                            default -> null;
                        };
                        var mode = !dynamic ? ClipMode.NONE : switch (route) {
                            case HUMAN_TO_WEREWOLF, HUMAN_TO_BEAST, HUMAN_TO_QUADRUPED -> ClipMode.FULL;
                            case WEREWOLF_TO_HUMAN -> overlay ? ClipMode.REVERSE : ClipMode.NONE;
                            case WEREWOLF_TO_BEAST, QUADRUPED_TO_BEAST, WEREWOLF_TO_QUADRUPED, BEAST_TO_QUADRUPED -> ClipMode.MOTION;
                            default -> ClipMode.NONE;
                        };
                        var plan = ClientFormPresentation.plan(route, modelSet, overlay, style,
                                (form, playerOverlay) -> switch (form) {
                                    case HUMAN -> null;
                                    case WEREWOLF -> playerOverlay ? player : wolf;
                                    case BEAST -> beast;
                                    case QUADRUPED -> quad;
                                });
                        float expectedDuration = switch (mode) {
                            case NONE -> procedural;
                            case REVERSE -> 37.5F;
                            case FULL -> switch (route.to()) {
                                case WEREWOLF -> overlay ? 37.5F : 52.5F;
                                case BEAST -> 61.25F;
                                case QUADRUPED -> 43.0F;
                                default -> throw new AssertionError(label);
                            };
                            case MOTION -> switch (route) {
                                case WEREWOLF_TO_BEAST -> 57.75F;
                                case QUADRUPED_TO_BEAST -> 55.75F;
                                case WEREWOLF_TO_QUADRUPED, BEAST_TO_QUADRUPED -> 35.3125F;
                                default -> throw new AssertionError(label);
                            };
                        };
                        float start = switch (mode) {
                            case FULL -> route.to() == QUADRUPED ? 8 : 0;
                            case MOTION -> switch (route) {
                                case WEREWOLF_TO_BEAST -> 14;
                                case QUADRUPED_TO_BEAST -> 12;
                                case WEREWOLF_TO_QUADRUPED, BEAST_TO_QUADRUPED -> 10;
                                default -> throw new AssertionError(label);
                            };
                            default -> 0;
                        };
                        equal(true, plan.clip() == expectedClip, label + " loaded clip");
                        equal(modelSet == WerewolfModelSet.MODERN && overlay, plan.playerOverlay(), label + " player overlay");
                        equal(mode, plan.mode(), label + " clip mode");
                        close(start, plan.clipStart(), label + " start tick");
                        close(expectedDuration, plan.duration(), label + " duration");
                        if (expectedClip != null) {
                            float first = switch (mode) {
                                case REVERSE -> expectedClip.lengthSeconds();
                                case MOTION -> route.to() == BEAST ? 0.5F : 0.625F;
                                default -> 0;
                            };
                            float last = mode == ClipMode.REVERSE ? 0 : expectedClip.lengthSeconds();
                            close(first, plan.clipTime(start), label + " first keyframe");
                            close((first + last) / 2, plan.clipTime((start + expectedDuration) / 2), label + " midpoint");
                            close(last, plan.clipTime(expectedDuration), label + " last keyframe");
                        }
                        if (mode == ClipMode.MOTION) motionHandoff(plan, start, label);
                        var missing = ClientFormPresentation.plan(route, modelSet, overlay, style, (form, playerOverlay) -> null);
                        equal(null, missing.clip(), label + " missing clip");
                        equal(ClipMode.NONE, missing.mode(), label + " missing clip falls back to procedural");
                        close(0, missing.clipStart(), label + " fallback starts immediately");
                        close(procedural, missing.duration(), label + " fallback duration");
                    }
                }
            }
        }

        var replacement = new DynamicAnimationClip(2.5F, quad.bones());
        var custom = ClientFormPresentation.plan(FormTransitionRoute.WEREWOLF_TO_QUADRUPED, WerewolfModelSet.MODERN,
                true, TransformAnimationStyle.DYNAMIC, (form, overlay) -> form == QUADRUPED && !overlay ? replacement : null);
        equal(ClipMode.MOTION, custom.mode(), "Motion requests a full target rig even when the source prefers overlay");
        close(52.1875, custom.duration(), "Replacement clip duration uses its own motion window");
        close(1.375, custom.clipTime(26.875F), "Replacement motion uses the target's playback multiplier");
    }

    private static void motionHandoff(TransitionPlan plan, float start, String label) {
        close(start, plan.handoffTick(), label + " handoff tick");
        close(0, plan.prepare(0), label + " starts in the live pose");
        close(0.5, plan.prepare(start / 2), label + " preparation midpoint");
        close(1, plan.prepare(start), label + " preparation complete at handoff");
        close(0, plan.motionWeight(start - 0.25F), label + " motion waits for handoff");
        close(0, plan.motionWeight(start), label + " starts with zero clip weight");
        close(0.15625, plan.motionWeight(start + 1.25F), label + " motion weight eases in");
        close(0.5, plan.motionWeight(start + 2.5F), label + " motion weight midpoint");
        close(1, plan.motionWeight(start + 5), label + " clip at full weight after fade");
        close(1, plan.motionWeight(plan.duration()), label + " clip stays at full weight");
        close(1, plan.recover(start + 5), label + " recovery waits for the fade");
        close(0.5, plan.recover(start + 14), label + " recovery midpoint");
        close(0, plan.recover(start + 23), label + " recovery completes within 18 ticks");

        var handoff = plan.createHandoff();
        for (var part : FormTransitionTiming.Part.values()) {
            String region = label + " " + part;
            close(1, handoff.outgoing(part, start - 0.25F), region + " fully opaque before handoff");
            close(1, handoff.outgoing(part, start), region + " starts fully opaque");
            close(0.84375, handoff.outgoing(part, start + 1.25F), region + " eases out together");
            close(0.5, handoff.outgoing(part, start + 2.5F), region + " fade midpoint");
            close(0, handoff.outgoing(part, start + 5), region + " hidden at fade end");
            close(0, handoff.outgoing(part, plan.duration() - 0.25F), region + " stays hidden");
        }
    }

    private static FirstPersonTransformAnimator.Frame frame(WerewolfForm from, WerewolfForm to, float progress) {
        return new FirstPersonTransformAnimator.Frame(from, to, progress, 0);
    }

    private static void localizationParity(Path review) throws Exception {
        var en = json("lang/en_us.json");
        var zh = json("lang/zh_cn.json");
        equal(en.keySet(), zh.keySet(), "Bilingual key parity");
        equal(813, en.size(), "Bilingual key count");
        String levelScaling = "screen.howlingwerewolf.info.level_scaling";
        equal("Each level increases both your claw damage and natural damage reduction.",
                en.get(levelScaling).getAsString(), "English level scaling guide");
        equal("每提升一级都会提高爪击伤害与自然减伤。",
                zh.get(levelScaling).getAsString(), "Chinese level scaling guide");
        for (String key : en.keySet()) {
            equal(placeholders(en.get(key).getAsString()), placeholders(zh.get(key).getAsString()), key);
        }
        for (String key : List.of("screen.howlingwerewolf.trials_progress", "screen.howlingwerewolf.trials_progress_alpha",
                "entity.howlingwerewolf.trial_nether_hound", "entity.howlingwerewolf.trial_end_shadow",
                "entity.howlingwerewolf.trial_end_boss", "screen.howlingwerewolf.guide.trial.stages",
                "screen.howlingwerewolf.guide.trial.step.overworld_sub", "screen.howlingwerewolf.guide.trial.step.nether_sub",
                "screen.howlingwerewolf.guide.trial.step.end_sub", "screen.howlingwerewolf.guide.trial.step.alpha_sub",
                "screen.howlingwerewolf.guide.growth.first_skill", "screen.howlingwerewolf.guide.growth.moonblood",
                "message.howlingwerewolf.trial.stage_already_cleared", "screen.howlingwerewolf.guide.growth.pounce",
                "screen.howlingwerewolf.guide.growth.scent", "screen.howlingwerewolf.guide.growth.bloody_bite",
                "screen.howlingwerewolf.guide.growth.spirits", "screen.howlingwerewolf.guide.growth.skill_effects")) {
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
                // The v1.6.3 text review includes a guide string removed in v1.6.5.
                if (key.equals("screen.howlingwerewolf.guide.growth.moonblood")) continue;
                equal(row.group(2), zh.get(key).getAsString(), "Reviewed zh_cn " + key);
                equal(row.group(3), en.get(key).getAsString(), "Reviewed en_us " + key);
                reviewed++;
            } else if (removedSection && obsolete.matches()) {
                equal(false, en.has(obsolete.group(1)), "Review removes " + obsolete.group(1));
                removed++;
            }
        }
        equal(62, reviewed, "Reviewed keys");
        equal(12, removed, "Removed review keys");
        System.out.println(reviewed + " reviewed strings per language matched verbatim, " + removed + " obsolete keys absent");
    }

    private static List<String> placeholders(String text) {
        return FORMAT.matcher(text).results().map(result -> result.group()).sorted().toList();
    }

    private static DynamicAnimationClip bundledClip(String name) throws Exception {
        return DynamicAnimationClip.parse(json("werewolf_animations/dynamic/" + name + ".json"));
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

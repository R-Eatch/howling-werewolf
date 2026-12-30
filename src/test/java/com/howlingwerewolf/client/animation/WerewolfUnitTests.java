/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.animation;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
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
import com.howlingwerewolf.client.FeralWanderTests;
import com.howlingwerewolf.combat.InstinctTests;
import com.howlingwerewolf.form.FullMoonTests;
import com.howlingwerewolf.client.music.TrialMusicFade;
import com.howlingwerewolf.music.TrialMusicTrack;
import com.howlingwerewolf.trial.WerewolfTitle;
import com.howlingwerewolf.trial.stage.StageTrialType;
import io.netty.buffer.Unpooled;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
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
import static com.howlingwerewolf.trial.RitualAltarBlockEntity.PHASE_ACTIVATION;
import static com.howlingwerewolf.trial.RitualAltarBlockEntity.PHASE_ALPHA;
import static com.howlingwerewolf.trial.RitualAltarBlockEntity.PHASE_HUNTERS;
import static com.howlingwerewolf.trial.RitualAltarBlockEntity.PHASE_IDLE;

final class WerewolfUnitTests {
    private static final String ASSETS = "/assets/howlingwerewolf/";
    private static final Pattern FORMAT = Pattern.compile("%(?:\\d+\\$)?[a-zA-Z%]");
    private static final Pattern REVIEW_ROW = Pattern.compile("^\\| `([^`]+)` \\| (.*?) \\| (.*?) \\|$");
    private static final Pattern REMOVED_KEY = Pattern.compile("^- `([^`]+)`$");

    public static void main(String[] args) throws Exception {
        offeringsAndRewards();
        chiefHouseOfferings();
        combatScaling();
        titles();
        progressionPersistence();
        trialPackets();
        clipParsingAndSampling();
        bundledSymmetry();
        quadrupedClip();
        motionClip();
        firstPersonCurves();
        thirdPersonHandoff();
        directedTransitions();
        presentationTiming();
        FormTransitionPoseTests.run();
        FormTransitionPoseTests.cinematicTimeline();
        com.howlingwerewolf.client.SolidMorphTests.run();
        com.howlingwerewolf.entity.CoatTests.assets();
        localizationParity(args.length == 0 ? null : Path.of(args[0]));
        trialMusicSelection();
        trialMusicFades();
        trialMusicAssets();
        InstinctTests.rates();
        InstinctTests.control();
        InstinctTests.expiry();
        InstinctTests.debugControl();
        InstinctTests.persistence();
        InstinctTests.reach();
        InstinctTests.hotbar();
        FeralWanderTests.run();
        FullMoonTests.run();
        com.howlingwerewolf.moonfall.MoonfallTests.run();
        combatAnimationChoreography();
        noCooldownDebugMode();
        seismicHowl();
        com.howlingwerewolf.PresentationConfigTests.cues();
        animationResourcePaths();
        com.howlingwerewolf.hunter.HunterUnitTests.run();
        com.howlingwerewolf.PresentationConfigTests.run();
        com.howlingwerewolf.RefactorArchitectureTests.run();
        com.howlingwerewolf.PresentationConfigTests.fittingRoom();
        com.howlingwerewolf.PresentationConfigTests.badgeExperience();
        com.howlingwerewolf.PresentationConfigTests.cues();
        System.out.println("40 werewolf + hunter unit checks passed");
    }

    private static void combatAnimationChoreography() {
        if (!CombatAnimationStyle.isValid("enhanced") || !CombatAnimationStyle.isValid("classic")
                || CombatAnimationStyle.isValid("dynamic") || CombatAnimationStyle.isValid("moonfang"))
            throw new AssertionError("CombatAnimationStyle values");
        equal(CombatAnimationStyle.ENHANCED, CombatAnimationStyle.byId("enhanced"), "Default enhanced combat style");
        equal(CombatAnimationStyle.CLASSIC, CombatAnimationStyle.byId("classic"), "Classic combat style");

        for (var motion : WerewolfCombatMotion.values()) {
            equal(WerewolfCombatMotion.Pose.REST, motion.sample(0), "Action starts at rest");
            equal(WerewolfCombatMotion.Pose.REST, motion.sample(1), "Action ends at rest");
            for (int frame = 1; frame < 100; frame++) {
                var pose = motion.sample(frame / 100F);
                if (!Float.isFinite(pose.reach()) || !Float.isFinite(pose.twist()) || pose.jaw() < 0)
                    throw new AssertionError("Invalid joint sample in " + motion);
            }
        }
        if (WerewolfCombatMotion.RAKE.ticks != 1 || WerewolfCombatMotion.REACH.ticks != 1
                || WerewolfCombatMotion.HARROW.ticks != 1)
            throw new AssertionError("Attack clips must normalize to vanilla first-person swing progress");
        equal(com.howlingwerewolf.client.vfx.VfxTuning.MOONBLOOD_BURST_DURATION, WerewolfCombatMotion.SURGE.ticks,
                "Moonblood Surge animation must match Enhanced burst duration");
        equal(com.howlingwerewolf.client.vfx.VfxTuning.HOWL_DURATION, WerewolfCombatMotion.HOWL.ticks,
                "Seismic Howl cast length");
        var howlPeak = WerewolfCombatMotion.HOWL.sample(.14F);
        if (howlPeak.look() >= -30 || howlPeak.jaw() < 35 || howlPeak.pitch() >= 0)
            throw new AssertionError("Howl must lift the head and open the jaw");
        var surgePeak = WerewolfCombatMotion.SURGE.sample(0.72F);
        if (surgePeak.look() >= -25F || surgePeak.jaw() < 35F)
            throw new AssertionError("Moonblood Surge must hold an elevated howl pose through the climax");

        var rake = WerewolfCombatMotion.attack(WEREWOLF).sample(.43F);
        var reach = WerewolfCombatMotion.attack(QUADRUPED).sample(.42F);
        var sweep = WerewolfCombatMotion.attack(BEAST).sample(.49F);
        if (reach.reach() >= rake.reach() || Math.abs(reach.cross()) >= Math.abs(rake.cross())
                || sweep.twist() <= rake.twist()) throw new AssertionError("Form-specific contact silhouettes");

        // Verify right-first, left-second alternation locked to vanilla swing progress and idle reset.
        var combo = new ClawComboState();
        combo.update(10, WEREWOLF, 0F, 1F / 6F, true);
        var first = combo.sample(WEREWOLF, 0.12F);
        if (first == null || !first.rightPaw()) throw new AssertionError("First claw attack must use right paw");
        combo.update(13, WEREWOLF, 3F / 6F, 4F / 6F, true);
        combo.update(14, WEREWOLF, 4F / 6F, 0F, true); // rapid re-swing wrap tick finishes right paw
        var wrap = combo.sample(WEREWOLF, 0.85F);
        if (wrap == null || !wrap.rightPaw()) throw new AssertionError("Wrap tick must finish right paw");
        combo.update(15, WEREWOLF, 0F, 1F / 6F, true); // next swing begins on left paw
        var second = combo.sample(WEREWOLF, 0.12F);
        if (second == null || second.rightPaw()) throw new AssertionError("Second claw attack must alternate to left paw");
        combo.update(20, WEREWOLF, 5F / 6F, 0F, true);
        combo.update(21, WEREWOLF, 0F, 0F, true); // swing ended
        combo.update(25, WEREWOLF, 0F, 1F / 6F, true); // within combo window -> right paw
        var third = combo.sample(WEREWOLF, 0.12F);
        if (third == null || !third.rightPaw()) throw new AssertionError("Third claw attack must alternate back to right paw");
        combo.update(31, WEREWOLF, 0F, 0F, true);
        // After remaining idle past COMBO_RESET_TICKS, restart with right paw.
        combo.update(100, WEREWOLF, 0F, 1F / 6F, true);
        var afterIdle = combo.sample(WEREWOLF, 0.12F);
        if (afterIdle == null || !afterIdle.rightPaw()) throw new AssertionError("Combo must reset to right paw after idle");

        for (var form : List.of(WEREWOLF, QUADRUPED, BEAST)) {
            var origin = net.minecraft.world.phys.Vec3.ZERO;
            var hit = new com.howlingwerewolf.network.SkillVisualPacket.ClawStrike(1, origin, 0, form, 0);
            var left = new com.howlingwerewolf.network.SkillVisualPacket.ClawStrike(1, origin, 0, form,
                    com.howlingwerewolf.network.SkillVisualPacket.ClawStrike.REVERSE);
            var a = ClawSlashTrail.contact(hit, origin, 1);
            var b = ClawSlashTrail.contact(left, origin, 1);
            if (form == QUADRUPED) {
                if (a.tangent().dot(hit.direction()) < .95 || !a.tangent().equals(b.tangent())
                        || a.center().equals(b.center())) throw new AssertionError("Forepaw thrust alignment");
            } else if (a.tangent().z * b.tangent().z >= 0 || a.tangent().y >= 0 || b.tangent().y >= 0)
                throw new AssertionError("Mirrored downward contact strokes");
        }
    }

    private static void seismicHowl() {
        var data = new com.howlingwerewolf.capability.WerewolfData();
        var skill = com.howlingwerewolf.WerewolfAbility.SEISMIC_HOWL;
        data.setWerewolf(true);
        // Supply the synced cap in the standalone harness, where FML has not loaded the server config.
        var snapshot = data.serializeNBT();
        snapshot.putInt("NetworkMaxLevel", com.howlingwerewolf.capability.WerewolfData.DEFAULT_MAX_LEVEL);
        data.deserializeNBT(snapshot);
        data.setAvailableSkillPoints(2);
        equal(false, data.unlockAbility(skill), "Howl requires three points");
        data.setAvailableSkillPoints(3);
        equal(true, data.unlockAbility(skill), "Howl unlock");
        equal(0, data.getAvailableSkillPoints(), "Howl cost");
        equal(false, data.unlockAbility(skill), "Howl cannot be learned twice");
        data.setSeismicHowlCooldownEnd(600);
        var tag = data.serializeNBT();
        tag.putInt("NetworkMaxLevel", com.howlingwerewolf.capability.WerewolfData.DEFAULT_MAX_LEVEL);
        var saved = new com.howlingwerewolf.capability.WerewolfData();
        saved.deserializeNBT(tag);
        equal(true, saved.hasAbility(skill), "Howl persists");
        data.reset();
        data.copyFrom(saved);
        equal(600L, data.getSeismicHowlCooldownEnd(), "Howl cooldown persists across copies");
        data.clearAbilityCooldowns();
        equal(0L, data.getSeismicHowlCooldownEnd(), "Debug reset");
        tag.remove("SeismicHowlCooldownEnd");
        saved.deserializeNBT(tag);
        equal(0L, saved.getSeismicHowlCooldownEnd(), "Older saves default to ready");
        equal(400, com.howlingwerewolf.ability.SeismicHowlAbility.COOLDOWN, "Base howl cooldown");
        double[] radii = {5.0, 6.0, 8.0};
        double[] strengths = {0.85, 1.15, 1.55};
        int index = 0;
        for (var form : List.of(WerewolfForm.QUADRUPED, WerewolfForm.WEREWOLF, WerewolfForm.BEAST)) {
            var pulse = com.howlingwerewolf.ability.SeismicHowlAbility.pulse(form);
            equal(radii[index], pulse.radius(), "Howl radius " + form);
            equal(strengths[index], pulse.strength(), "Howl strength " + form);
            index++;
        }
        for (int i = 0; i < 9; i++) {
            float angle = com.howlingwerewolf.client.wheel.SkillWheelMath.sectorCenterAngle(i, 9);
            equal(i, com.howlingwerewolf.client.wheel.SkillWheelMath.pickSector(
                    (float) Math.cos(angle) * 80, (float) Math.sin(angle) * 80, 12, 9), "Wheel sector");
        }
    }

    private static void noCooldownDebugMode() {
        var data = new com.howlingwerewolf.capability.WerewolfData();
        if (data.isNoCooldown() || !data.isDefaultState())
            throw new AssertionError("noCooldown must default to false");
        data.setBloodyBiteCooldownEnd(500L);
        data.setPounceCooldownEnd(600L);
        data.setScentTrackingCooldownEnd(700L);
        data.setWolfSpiritCooldownEnd(800L);
        data.setMoonbloodSurgeCooldownEnd(900L);
        data.setNoCooldown(true);
        data.clearAbilityCooldowns();
        if (!data.isNoCooldown() || data.isDefaultState()
                || data.getBloodyBiteCooldownEnd() != 0L || data.getPounceCooldownEnd() != 0L
                || data.getScentTrackingCooldownEnd() != 0L || data.getWolfSpiritCooldownEnd() != 0L
                || data.getMoonbloodSurgeCooldownEnd() != 0L)
            throw new AssertionError("Enabling noCooldown must clear all ability cooldowns");
        equal(0, com.howlingwerewolf.form.FullMoonService.cooldown(null, data, 1200),
                "FullMoonService.cooldown must return 0 when noCooldown is enabled");
        var serialized = data.serializeNBT();
        serialized.putInt("NetworkMaxLevel", com.howlingwerewolf.capability.WerewolfData.DEFAULT_MAX_LEVEL);
        var loaded = new com.howlingwerewolf.capability.WerewolfData();
        loaded.deserializeNBT(serialized);
        if (!loaded.isNoCooldown()) throw new AssertionError("noCooldown must survive NBT round-trip");
        var copied = new com.howlingwerewolf.capability.WerewolfData();
        copied.copyFrom(loaded);
        if (!copied.isNoCooldown()) throw new AssertionError("noCooldown must survive copyFrom");
        copied.reset();
        if (copied.isNoCooldown()) throw new AssertionError("reset must clear noCooldown");
    }

    private static void trialMusicSelection() {
        equal(TrialMusicTrack.ALPHA_ACTIVATION, TrialMusicTrack.resolve(true, 0, PHASE_ACTIVATION, false), "Alpha activation");
        equal(TrialMusicTrack.ALPHA_HUNTERS, TrialMusicTrack.resolve(true, 0, PHASE_HUNTERS, false), "Alpha hunter wave");
        equal(TrialMusicTrack.ALPHA_PHASE1, TrialMusicTrack.resolve(true, 0, PHASE_ALPHA, false), "Alpha first phase");
        equal(TrialMusicTrack.ALPHA_PHASE2, TrialMusicTrack.resolve(true, 0, PHASE_ALPHA, true), "Revived Alpha phase");
        equal(null, TrialMusicTrack.resolve(false, 0, PHASE_IDLE, false), "Idle altar");
        equal(null, TrialMusicTrack.resolve(false, 0, PHASE_ACTIVATION, false), "Companion ritual without an active trial");
        equal(null, TrialMusicTrack.resolve(false, 1, PHASE_HUNTERS, false), "Inactive Realm Trial");
        equal(null, TrialMusicTrack.resolve(true, 4, PHASE_ACTIVATION, false), "Unknown trial kind");
        equal(null, TrialMusicTrack.resolve(true, 0, PHASE_IDLE, false), "Unknown active trial phase");

        Map<StageTrialType, TrialMusicTrack> realmTracks = Map.of(
                StageTrialType.OVERWORLD, TrialMusicTrack.STAGE_OVERWORLD,
                StageTrialType.NETHER, TrialMusicTrack.STAGE_NETHER,
                StageTrialType.END, TrialMusicTrack.STAGE_END);
        for (var realm : realmTracks.entrySet()) {
            int kind = realm.getKey().stageNumber();
            equal(realm.getValue(), TrialMusicTrack.resolve(true, kind, PHASE_ACTIVATION, false), realm.getKey() + " ignition");
            for (int wave = 1; wave <= StageTrialType.WAVES; wave++) {
                int phase = wave == StageTrialType.WAVES ? PHASE_ALPHA : PHASE_HUNTERS;
                equal(realm.getValue(), TrialMusicTrack.resolve(true, kind, phase, false), realm.getKey() + " wave " + wave);
            }
        }
        for (TrialMusicTrack track : TrialMusicTrack.values()) {
            equal(track != TrialMusicTrack.ALPHA_ACTIVATION, track.looping(), track + " looping");
        }
    }

    private static void trialMusicFades() {
        equal(20, TrialMusicFade.FADE_IN_TICKS, "Trial music fade-in length");
        equal(30, TrialMusicFade.CROSSFADE_TICKS, "Trial music crossfade length");
        equal(35, TrialMusicFade.FADE_OUT_TICKS, "Trial music end fade length");

        TrialMusicFade outgoing = new TrialMusicFade();
        float startingVolume = outgoing.volume();
        close(0.0001, startingVolume, "Trial music starts near silence");
        for (int tick = 1; tick <= 20; tick++) {
            close(startingVolume + (1.0 - startingVolume) * tick / 20, outgoing.tick(), "Linear fade-in at tick " + tick);
        }

        TrialMusicFade incoming = new TrialMusicFade();
        outgoing.fadeOut(TrialMusicFade.CROSSFADE_TICKS);
        for (int tick = 1; tick <= 30; tick++) {
            close(1.0 - tick / 30.0, outgoing.tick(), "Crossfade outgoing volume at tick " + tick);
            close(startingVolume + (1.0 - startingVolume) * Math.min(tick, 20) / 20,
                    incoming.tick(), "Crossfade incoming volume at tick " + tick);
            equal(tick == 30, outgoing.isSilent(), "Crossfade stop at tick " + tick);
        }

        incoming.fadeOut(TrialMusicFade.FADE_OUT_TICKS);
        for (int tick = 1; tick <= 14; tick++) incoming.tick();
        close(0.6, incoming.volume(), "Volume during end fade");
        incoming.fadeIn();
        close(0.6, incoming.volume(), "Reversing a fade keeps the current volume");
        close(0.62, incoming.tick(), "Fade back in from current volume");
        incoming.fadeOut(TrialMusicFade.FADE_OUT_TICKS);
        for (int tick = 1; tick <= 35; tick++) {
            close(0.62 * (1.0 - tick / 35.0), incoming.tick(), "End fade at tick " + tick);
            equal(tick == 35, incoming.isSilent(), "End fade stop at tick " + tick);
        }
    }

    private static void trialMusicAssets() throws Exception {
        JsonObject bundled = json("sounds.json");
        equal(Set.of("moonblood_howl", "feral_howl", "moonfall", "moonrise", "moonfall_dawn", "moonfall_dusk",
                "howl_quadruped", "howl_werewolf", "howl_beast", "wolf_in", "wolf_out",
                "quad_in", "quad_out", "beast_in", "beast_out"),
                bundled.keySet(), "Built-in sounds");
        for (String id : bundled.keySet()) {
            var event = bundled.getAsJsonObject(id);
            equal("subtitles.howlingwerewolf." + id, event.get("subtitle").getAsString(), id + " subtitle");
            equal("howlingwerewolf:" + id, event.getAsJsonArray("sounds").get(0).getAsJsonObject()
                    .get("name").getAsString(), id + " sound");
            Objects.requireNonNull(WerewolfUnitTests.class.getResource(ASSETS + "sounds/" + id + ".ogg"), id);
        }
        Path pack = Path.of(System.getProperty("trialMusicPack"));
        equal(false, TrialMusicTrack.optional(ResourceLocation.parse("howlingwerewolf:moonblood_howl")), "Howl is required");
        equal(false, TrialMusicTrack.optional(ResourceLocation.parse("other:music.trial.stage_end")), "Other mods unaffected");
        for (TrialMusicTrack track : TrialMusicTrack.values()) {
            String assetPath = ASSETS + "sounds/" + track.soundFilePath() + ".ogg";
            equal(true, TrialMusicTrack.optional(ResourceLocation.parse("howlingwerewolf:" + track.soundEventPath())), "Optional trial event");
            equal(null, WerewolfUnitTests.class.getResource(assetPath), "No bundled " + assetPath);
        }
        // A public checkout has no optional music pack. Still reject a partial local pack.
        if (Files.notExists(pack)) return;
        JsonObject metadata = JsonParser.parseString(Files.readString(pack.resolve("pack.mcmeta"))).getAsJsonObject();
        var formats = metadata.getAsJsonObject("pack");
        equal(15, formats.get("pack_format").getAsInt(), "Legacy 1.20.1 format");
        equal("[15,97]", formats.get("supported_formats").toString(), "1.21.1 format range");
        equal("[15,0]", formats.get("min_format").toString(), "Minimum pack version");
        equal("[97,1]", formats.get("max_format").toString(), "Maximum pack version");
        JsonObject catalog = JsonParser.parseString(Files.readString(pack.resolve("assets/howlingwerewolf/sounds.json"))).getAsJsonObject();
        equal(TrialMusicTrack.values().length, catalog.size(), "Pack only contains trial events");
        for (TrialMusicTrack track : TrialMusicTrack.values()) {
            String eventId = track.soundEventPath();
            JsonObject event = Objects.requireNonNull(catalog.getAsJsonObject(eventId), eventId);
            equal(false, event.has("replace"), eventId + " merges with other packs");
            equal(false, event.has("subtitle"), eventId + " has no subtitle");
            var sounds = event.getAsJsonArray("sounds");
            equal(1, sounds.size(), eventId + " track count");
            var sound = sounds.get(0).getAsJsonObject();
            equal("howlingwerewolf:" + track.soundFilePath(), sound.get("name").getAsString(), eventId + " sound path");
            equal(new JsonPrimitive(true), sound.get("stream"), eventId + " streams audio");

            String assetPath = ASSETS + "sounds/" + track.soundFilePath() + ".ogg";
            try (var stream = Files.newInputStream(pack.resolve(assetPath.substring(1)))) {
                equal("OggS", new String(stream.readNBytes(4), StandardCharsets.US_ASCII), assetPath + " Ogg header");
            }
        }
    }

    private static void chiefHouseOfferings() throws Exception {
        String root = "/data/howlingwerewolf/";
        String table = "chests/tribe_house/longhouse_upper_barrel";
        var loot = resourceJson(root + "loot_table/" + table + ".json");
        var pools = loot.getAsJsonArray("pools");
        equal(2, pools.size(), "Chief's stash has two independent rolls");
        var names = new java.util.HashSet<String>();
        for (var element : pools) {
            var pool = element.getAsJsonObject();
            equal(Set.of("entries", "rolls"), pool.keySet(), "Guaranteed pool");
            equal(1, pool.get("rolls").getAsInt(), "Roll once");
            var entries = pool.getAsJsonArray("entries");
            equal(1, entries.size(), "No competing entries");
            var item = entries.get(0).getAsJsonObject();
            equal(Set.of("name", "type"), item.keySet(), "Single item with default count");
            equal("minecraft:item", item.get("type").getAsString(), "Single item");
            names.add(item.get("name").getAsString());
        }
        equal(Set.of("minecraft:end_stone", "minecraft:chorus_fruit"), names, "End Trial materials");
        for (String biome : List.of("birch", "forest", "plains", "savanna", "taiga")) {
            String path = root + "structure/tribe/" + biome + "/longhouse.nbt";
            try (var stream = Objects.requireNonNull(WerewolfUnitTests.class.getResourceAsStream(path), path)) {
                var house = NbtIo.readCompressed(stream, NbtAccounter.unlimitedHeap());
                var palette = house.getList("palette", Tag.TAG_COMPOUND);
                int barrels = 0, stashes = 0;
                for (var entry : house.getList("blocks", Tag.TAG_COMPOUND)) {
                    var block = (CompoundTag) entry;
                    var pos = block.getList("pos", Tag.TAG_INT);
                    String name = palette.getCompound(block.getInt("state")).getString("Name");
                    if (pos.getInt(1) < 10 || !name.equals("minecraft:barrel")) continue;
                    barrels++;
                    var nbt = block.getCompound("nbt");
                    equal(false, nbt.contains("Items"), biome + " upper barrel inventory");
                    if (!nbt.contains("LootTable")) continue;
                    stashes++;
                    equal(List.of(6, 10, 3), List.of(pos.getInt(0), pos.getInt(1), pos.getInt(2)), biome + " stash");
                    equal("howlingwerewolf:" + table, nbt.getString("LootTable"), biome + " loot table");
                }
                equal(8, barrels, biome + " upper barrels");
                equal(1, stashes, biome + " single stash");
            }
        }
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
        equal("48", ModNetwork.PROTOCOL, "Fabric network protocol");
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
        for (int i = 0; i <= 100; i++) {
            var sample = frame(HUMAN, WEREWOLF, i / 100F);
            if (Math.max(sample.humanScale(false), sample.bodyArmScale(false)) < 0.80F)
                throw new AssertionError("Both wrists shrank during the handoff at " + i);
        }
        close(0, start.bodyArmScale(false), "Hidden wolf arm");
        for (boolean returning : new boolean[]{false, true}) {
            var wrist = new FirstPersonTransformAnimator.Frame(returning ? WEREWOLF : HUMAN,
                    returning ? HUMAN : WEREWOLF, .5F, 0, .5F);
            close(1, wrist.band(2), "Cinematic wrist stays covered");
            close(.5, wrist.band(1), "Cinematic leading edge");
            close(0, wrist.band(0), "Cinematic shoulder stays bare");
        }
        close(0, frame(WEREWOLF, QUADRUPED, .45F).humanScale(false), "Wolf to quadruped never exposes a human arm");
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
                        var mode = style == TransformAnimationStyle.CINEMATIC ? ClipMode.CINEMATIC
                                : !dynamic ? ClipMode.NONE : switch (route) {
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
                            case CINEMATIC -> switch (route) {
                                case HUMAN_TO_WEREWOLF -> 180;
                                case HUMAN_TO_BEAST -> 194;
                                case HUMAN_TO_QUADRUPED -> 128;
                                case WEREWOLF_TO_HUMAN -> 116;
                                case WEREWOLF_TO_BEAST -> 144;
                                case WEREWOLF_TO_QUADRUPED -> 84;
                                case BEAST_TO_HUMAN -> 134;
                                case BEAST_TO_WEREWOLF -> 108;
                                case BEAST_TO_QUADRUPED -> 104;
                                case QUADRUPED_TO_HUMAN -> 108;
                                case QUADRUPED_TO_WEREWOLF -> 100;
                                case QUADRUPED_TO_BEAST -> 126;
                            };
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
                        if (mode == ClipMode.CINEMATIC) {
                            equal(plan, missing, label + " independent of the Dynamic resource pack");
                            continue;
                        }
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
        equal(1392, en.size(), "Bilingual key count");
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
        return resourceJson(ASSETS + path);
    }

    private static JsonObject resourceJson(String path) throws Exception {
        try (var stream = Objects.requireNonNull(WerewolfUnitTests.class.getResourceAsStream(path), path);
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

    private static void animationResourcePaths() {
        for (var clip : DynamicAnimationResources.Clip.values()) {
            String path = clip.path().getPath();
            equal(true, path.startsWith("werewolf_animations/dynamic/"), "Clip uses the private animation directory");
            Objects.requireNonNull(WerewolfUnitTests.class.getResource(ASSETS + path), path);
            String oldPath = ASSETS + "animations/dynamic/" + path.substring(path.lastIndexOf('/') + 1);
            equal(null, WerewolfUnitTests.class.getResource(oldPath), "Legacy clip would be scanned by GeckoLib");
        }
    }
}

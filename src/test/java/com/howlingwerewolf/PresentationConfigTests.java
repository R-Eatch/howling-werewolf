/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf;

import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.content.AlphaWerewolfBadgeItem;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.network.SkillVisualPacket;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Files;
import java.util.List;

public final class PresentationConfigTests {
    public static void run() throws java.io.IOException {
        var path = Files.createTempFile("howlingwerewolf-fear-", ".json");
        var clientPath = Files.createTempFile("howlingwerewolf-client-", ".json");
        try {
            Files.writeString(path, "{\"gameplay.alphaFearImmuneEntities\":[\"minecraft:zombie\",\"example:night_stalker\"]}");
            HWConfig.SPEC.load(path);
            com.howlingwerewolf.entity.CoatTests.pairs();
            var id = Identifier.parse("minecraft:zombie");
            if (!HWConfig.isAlphaFearImmune(id) || !HWConfig.isAlphaFearImmune(Identifier.parse("example:night_stalker"))
                    || HWConfig.validFearImmuneId("minecraft:*")) throw new AssertionError("Fear exemptions");
            Files.writeString(path, "{}");
            HWConfig.SPEC.load(path);
            if (HWConfig.isAlphaFearImmune(id)) throw new AssertionError("Stale exemption");

            Files.writeString(clientPath, "{}");
            HWClientConfig.loadFrom(clientPath);
            if (HWClientConfig.classicTransformSounds())
                throw new AssertionError("Moonlit should be the built-in default");
            var defaults = HWClientConfig.Presentation.current();
            if (!defaults.camera() || !defaults.animation().id().equals("cinematic"))
                throw new AssertionError("Default cinematic camera");
            for (String style : List.of("classic", "dynamic", "cinematic")) {
                Files.writeString(clientPath, "{\"effects.transformAnimationStyle\":\"" + style
                        + "\",\"effects.cinematicTransformations\":false}");
                HWClientConfig.loadFrom(clientPath);
                if (HWClientConfig.cinematicTransformations() || !HWClientConfig.transformAnimationStyle().id().equals(style))
                    throw new AssertionError("Preserve independent camera and series " + style);
            }
            Files.writeString(clientPath, "{\"audio.transformSoundStyle\":\"classic\"}");
            HWClientConfig.loadFrom(clientPath);
            if (!HWClientConfig.classicTransformSounds() || !HWClientConfig.visualStyle().usesWorldGeometry()
                    || !HWClientConfig.enhancedCombatAnimation()) throw new AssertionError("Independent classic audio");
        } finally {
            HWClientConfig.resetForTest();
            HWConfig.SPEC.reset();
            HWConfig.refreshFearImmunity();
            Files.deleteIfExists(path);
            Files.deleteIfExists(clientPath);
        }
    }

    public static void fittingRoom() throws java.io.IOException {
        var clientPath = Files.createTempFile("howlingwerewolf-fitting-", ".json");
        try {
            Files.writeString(clientPath, "{}");
            HWClientConfig.loadFrom(clientPath);
            var defaults = HWClientConfig.Presentation.current();
            for (var animation : com.howlingwerewolf.client.animation.TransformAnimationStyle.values()) {
                for (var visual : com.howlingwerewolf.client.ClientEffectStyle.values()) {
                    for (boolean camera : new boolean[]{true, false}) {
                        var draft = new HWClientConfig.Presentation(animation, camera, visual, !camera,
                                com.howlingwerewolf.client.animation.CombatAnimationStyle.CLASSIC, true);
                        if (!draft.save()) throw new AssertionError("Save failed for " + draft);
                        HWClientConfig.loadFrom(clientPath);
                        if (!HWClientConfig.Presentation.current().equals(draft)) throw new AssertionError(draft);
                    }
                }
            }
            defaults.save();
            HWClientConfig.loadFrom(clientPath);
            if (!defaults.equals(HWClientConfig.Presentation.current())) throw new AssertionError("Restore presentation");
        } finally {
            HWClientConfig.resetForTest();
            Files.deleteIfExists(clientPath);
        }
    }

    public static void badgeExperience() throws java.io.IOException {
        var path = Files.createTempFile("howlingwerewolf-badge-", ".json");
        try {
            Files.writeString(path, "{\"configVersion\":3,\"gameplay.werewolfExperienceGainMultiplier\":1.0}");
            HWConfig.SPEC.load(path);
            WerewolfData wolf = new WerewolfData();
            if (HWConfig.ALPHA_BADGE_EXPERIENCE_PER_MINUTE.get() != 5 || wolf.advanceBadgeTimer(true))
                throw new AssertionError("Existing config must receive the default. Humans cannot start a timer.");
            wolf.setWerewolf(true);
            for (int i = 1; i < 1200; i++) {
                if (wolf.advanceBadgeTimer(true)) throw new AssertionError("Early award at tick " + i);
            }
            var restored = new WerewolfData();
            restored.deserializeNBT(wolf.serializeNBT());
            if (!restored.advanceBadgeTimer(true) || restored.getTotemExperienceTicks() != 0
                    || !restored.awardBadgeExperience().receivedXp() || restored.getExperience() != 5)
                throw new AssertionError("Human-form werewolf receives exactly five XP at tick 1200, including reload");
            wolf.advanceBadgeTimer(false);
            if (wolf.getTotemExperienceTicks() != 0) throw new AssertionError("Unequipping resets the timer");

            wolf.addScaledExperience(10);
            if (wolf.getExperience() != 7) throw new AssertionError("Preserve 0.7 hunting scale");
            wolf.addScaledExperience(10, 1.5);
            if (wolf.getExperience() != 17 || wolf.getExperienceGainRemainder() != 0.5)
                throw new AssertionError("Preserve hunting blessing and shared fractional XP");

            Files.writeString(path, "{\"configVersion\":3,\"gameplay.alphaBadgeExperiencePerMinute\":3,\"gameplay.werewolfExperienceGainMultiplier\":0.1}");
            HWConfig.SPEC.load(path);
            var partial = wolf.awardBadgeExperience();
            if (partial.receivedXp() || wolf.getExperience() != 17 || wolf.getExperienceGainRemainder() != 0.8)
                throw new AssertionError("Fraction-only award must be silent");
            var copy = new WerewolfData();
            copy.deserializeNBT(wolf.serializeNBT());
            for (int i = 0; i < 4; i++) copy.awardBadgeExperience();
            if (copy.getExperience() != 19 || copy.getExperienceGainRemainder() != 0)
                throw new AssertionError("0.8 plus four 0.3 awards must pay two full points");
            var tag = ModNetwork.createSyncPacket(7, copy).data();
            String rate = tag.getStringOr("NetworkBadgeXpRate", "");
            AlphaWerewolfBadgeItem.Tooltip.setClientXpRate(rate);
            var line = (TranslatableContents) AlphaWerewolfBadgeItem.Tooltip.experienceTooltip().getContents();
            if (!"0.3".equals(rate) || !rate.equals(line.getArgs()[0]) || copy.serializeNBT().contains("NetworkBadgeXpRate"))
                throw new AssertionError("Show only the effective server rate, without saving it to player NBT");

            Files.writeString(path, "{\"configVersion\":3,\"gameplay.alphaBadgeExperiencePerMinute\":0,\"gameplay.werewolfExperienceGainMultiplier\":0.1}");
            HWConfig.SPEC.load(path);
            AlphaWerewolfBadgeItem.Tooltip.setClientXpRate(ModNetwork.createSyncPacket(7, copy).data().getStringOr("NetworkBadgeXpRate", ""));
            line = (TranslatableContents) AlphaWerewolfBadgeItem.Tooltip.experienceTooltip().getContents();
            if (!line.getKey().endsWith(".disabled") || copy.awardBadgeExperience().receivedXp()
                    || copy.getExperience() != 19 || copy.advanceBadgeTimer(true) || copy.getTotemExperienceTicks() != 0)
                throw new AssertionError("Badge disabled");
            copy.addScaledExperience(10);
            if (copy.getExperienceGainRemainder() != 0.7) throw new AssertionError("Badge switch affected hunting");

            Files.writeString(path, "{\"configVersion\":3,\"gameplay.alphaBadgeExperiencePerMinute\":5,\"gameplay.werewolfExperienceGainMultiplier\":0.0}");
            HWConfig.SPEC.load(path);
            if (copy.awardBadgeExperience().receivedXp() || copy.getExperienceGainRemainder() != 0.7)
                throw new AssertionError("Disabled XP must be silent and preserve earned fractions");

            Files.writeString(path, "{\"configVersion\":3,\"gameplay.alphaBadgeExperiencePerMinute\":5,\"gameplay.werewolfExperienceGainMultiplier\":1.5}");
            HWConfig.SPEC.load(path);
            copy.setLevel(1);
            copy.addExperience(68);
            var levelUp = copy.awardBadgeExperience();
            if (!levelUp.receivedXp() || levelUp.levelsGained() != 1 || copy.getExperience() != 0
                    || copy.getExperienceGainRemainder() != 0.5) throw new AssertionError("Level-up sound or carry");
            copy.setLevel(WerewolfData.getMaxLevel());
            if (copy.advanceBadgeTimer(true) || copy.awardBadgeExperience().receivedXp())
                throw new AssertionError("No award at the level cap");
        } finally {
            AlphaWerewolfBadgeItem.Tooltip.setClientXpRate("");
            HWConfig.SPEC.reset();
            HWConfig.refreshFearImmunity();
            Files.deleteIfExists(path);
        }
    }

    public static void cues() {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            for (var sound : SkillVisualPacket.ShiftSound.values()) {
                check(buf, new SkillVisualPacket.Transform(Vec3.ZERO, WerewolfForm.HUMAN, WerewolfForm.WEREWOLF,
                        SkillVisualPacket.TransformCause.FULL_MOON, sound));
            }
            check(buf, new SkillVisualPacket.SeismicHowl(new Vec3(-3, 72, 5), WerewolfForm.BEAST, 2.7F, 8));
        } finally {
            buf.release();
        }
    }

    private static void check(RegistryFriendlyByteBuf buf, SkillVisualPacket.Effect effect) {
        var packet = new SkillVisualPacket(321, 200000, effect);
        SkillVisualPacket.STREAM_CODEC.encode(buf, packet);
        if (!packet.equals(SkillVisualPacket.STREAM_CODEC.decode(buf)) || buf.isReadable())
            throw new AssertionError("Skill cue round trip failed for " + effect);
    }

    private PresentationConfigTests() {}
}

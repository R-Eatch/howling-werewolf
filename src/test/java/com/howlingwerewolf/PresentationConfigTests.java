/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.combat.AlphaIntimidationService;
import com.howlingwerewolf.network.SkillVisualPacket;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.content.AlphaWerewolfBadgeItem;
import net.minecraft.network.chat.contents.TranslatableContents;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.config.IConfigSpec;

import java.util.List;

public final class PresentationConfigTests {
    // FML seals ILoadedConfig. Use its in-memory holder without starting a game or opening a config file.
    private static IConfigSpec.ILoadedConfig loaded(CommentedConfig config) throws ReflectiveOperationException {
        var ctor = Class.forName("net.neoforged.fml.config.LoadedConfig").getDeclaredConstructor(
                CommentedConfig.class, java.nio.file.Path.class, net.neoforged.fml.config.ModConfig.class);
        ctor.setAccessible(true);
        return (IConfigSpec.ILoadedConfig) ctor.newInstance(config, null, null);
    }

    public static void run() throws ReflectiveOperationException {
        var common = CommentedConfig.inMemory();
        var client = CommentedConfig.inMemory();
        var zombie = Identifier.parse("minecraft:zombie");
        var custom = Identifier.parse("example:night_stalker");
        var alpha = new WerewolfData();
        alpha.setWerewolf(true);
        alpha.setAlphaDefeated(true);
        alpha.setForm(WerewolfForm.WEREWOLF);
        try {
            common.set("gameplay.enableAlphaIntimidation", false);
            common.set("gameplay.alphaIntimidationRadius", 13.0);
            HWConfig.SPEC.correct(common);
            HWConfig.SPEC.acceptConfig(loaded(common));
            HWConfig.refreshFearImmunity();
            // Skin round trips use the level cap from the loaded common spec.
            com.howlingwerewolf.entity.CoatTests.pairs();
            if (!HWConfig.ALPHA_FEAR_IMMUNE_ENTITIES.get().isEmpty() || AlphaIntimidationService.radiusFor(alpha) != 0)
                throw new AssertionError("Keep the existing disabled aura with no extra exemptions");
            common.set("gameplay.enableAlphaIntimidation", true);
            common.set("gameplay.alphaFearImmuneEntities", List.of("minecraft:zombie", "example:night_stalker"));
            HWConfig.SPEC.acceptConfig(loaded(common));
            HWConfig.refreshFearImmunity();
            if (AlphaIntimidationService.radiusFor(alpha) != 13 || !HWConfig.isAlphaFearImmune(zombie)
                    || !HWConfig.isAlphaFearImmune(custom) || HWConfig.isAlphaFearImmune(Identifier.parse("minecraft:husk")))
                throw new AssertionError("Reload exact vanilla and mod IDs without affecting other types");
            common.set("gameplay.alphaFearImmuneEntities", List.of());
            HWConfig.SPEC.acceptConfig(loaded(common));
            HWConfig.refreshFearImmunity();
            if (HWConfig.isAlphaFearImmune(zombie) || HWConfig.validFearImmuneId("minecraft:")
                    || HWConfig.validFearImmuneId("Zombie") || HWConfig.validFearImmuneId("minecraft:*"))
                throw new AssertionError("Clear exemptions and reject malformed IDs");

            HWClientConfig.SPEC.correct(client);
            HWClientConfig.SPEC.acceptConfig(loaded(client));
            if (!"moonlit".equals(client.get("audio.transformSoundStyle")) || HWClientConfig.classicTransformSounds())
                throw new AssertionError("Moonlit should be the built-in default");
            var defaults = HWClientConfig.Presentation.current();
            if (!defaults.camera() || !defaults.animation().id().equals("cinematic"))
                throw new AssertionError("Default cinematic camera");
            for (String style : List.of("classic", "dynamic", "cinematic")) {
                client.set("effects.transformAnimationStyle", style);
                client.set("effects.cinematicTransformations", false);
                HWClientConfig.SPEC.correct(client);
                HWClientConfig.SPEC.acceptConfig(loaded(client));
                if (HWClientConfig.cinematicTransformations() || !HWClientConfig.transformAnimationStyle().id().equals(style))
                    throw new AssertionError("Preserve independent camera and series " + style);
            }
            client.set("audio.transformSoundStyle", "classic");
            HWClientConfig.SPEC.acceptConfig(loaded(client));
            if (!HWClientConfig.classicTransformSounds() || !HWClientConfig.visualStyle().usesWorldGeometry()
                    || !HWClientConfig.enhancedCombatAnimation()) throw new AssertionError("Independent classic audio");
        } finally {
            HWConfig.SPEC.acceptConfig(null);
            HWClientConfig.SPEC.acceptConfig(null);
        }
    }

    public static void fittingRoom() throws ReflectiveOperationException {
        var config = CommentedConfig.inMemory();
        HWClientConfig.SPEC.correct(config);
        try {
            HWClientConfig.SPEC.acceptConfig(loaded(config));
            var defaults = HWClientConfig.Presentation.current();
            for (var animation : com.howlingwerewolf.client.animation.TransformAnimationStyle.values()) {
                for (var visual : com.howlingwerewolf.client.ClientEffectStyle.values()) {
                    for (boolean camera : new boolean[]{true, false}) {
                        var draft = new HWClientConfig.Presentation(animation, camera, visual, !camera,
                                com.howlingwerewolf.client.animation.CombatAnimationStyle.CLASSIC, true);
                        draft.apply();
                        HWClientConfig.SPEC.correct(config);
                        HWClientConfig.SPEC.acceptConfig(loaded(config));
                        if (!HWClientConfig.Presentation.current().equals(draft)) throw new AssertionError(draft);
                    }
                }
            }
            defaults.apply();
            if (!defaults.equals(HWClientConfig.Presentation.current())) throw new AssertionError("Restore presentation");
        } finally {
            HWClientConfig.SPEC.acceptConfig(null);
        }
    }

    public static void badgeExperience() throws ReflectiveOperationException {
        var config = CommentedConfig.inMemory();
        config.set("configVersion", 3);
        config.set("gameplay.werewolfExperienceGainMultiplier", 1.0);
        HWConfig.SPEC.correct(config);
        try {
            HWConfig.SPEC.acceptConfig(loaded(config));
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
            config.set("gameplay.alphaBadgeExperiencePerMinute", 3);
            config.set("gameplay.werewolfExperienceGainMultiplier", 0.1);
            HWConfig.SPEC.acceptConfig(loaded(config));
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

            config.set("gameplay.alphaBadgeExperiencePerMinute", 0);
            HWConfig.SPEC.acceptConfig(loaded(config));
            AlphaWerewolfBadgeItem.Tooltip.setClientXpRate(ModNetwork.createSyncPacket(7, copy).data().getStringOr("NetworkBadgeXpRate", ""));
            line = (TranslatableContents) AlphaWerewolfBadgeItem.Tooltip.experienceTooltip().getContents();
            if (!line.getKey().endsWith(".disabled") || copy.awardBadgeExperience().receivedXp()
                    || copy.getExperience() != 19 || copy.advanceBadgeTimer(true) || copy.getTotemExperienceTicks() != 0)
                throw new AssertionError("Badge disabled");
            copy.addScaledExperience(10);
            if (copy.getExperienceGainRemainder() != 0.7) throw new AssertionError("Badge switch affected hunting");
            config.set("gameplay.alphaBadgeExperiencePerMinute", 5);
            config.set("gameplay.werewolfExperienceGainMultiplier", 0.0);
            HWConfig.SPEC.acceptConfig(loaded(config));
            if (copy.awardBadgeExperience().receivedXp() || copy.getExperienceGainRemainder() != 0.7)
                throw new AssertionError("Disabled XP must be silent and preserve earned fractions");
            config.set("gameplay.werewolfExperienceGainMultiplier", 1.5);
            HWConfig.SPEC.acceptConfig(loaded(config));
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
            HWConfig.SPEC.acceptConfig(null);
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

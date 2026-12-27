/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.combat.AlphaIntimidationService;
import com.howlingwerewolf.network.SkillVisualPacket;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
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
        var zombie = ResourceLocation.parse("minecraft:zombie");
        var custom = ResourceLocation.parse("example:night_stalker");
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
            if (!HWConfig.ALPHA_FEAR_IMMUNE_ENTITIES.get().isEmpty() || AlphaIntimidationService.radiusFor(alpha) != 0)
                throw new AssertionError("Keep the existing disabled aura with no extra exemptions");
            common.set("gameplay.enableAlphaIntimidation", true);
            common.set("gameplay.alphaFearImmuneEntities", List.of("minecraft:zombie", "example:night_stalker"));
            HWConfig.SPEC.acceptConfig(loaded(common));
            HWConfig.refreshFearImmunity();
            if (AlphaIntimidationService.radiusFor(alpha) != 13 || !HWConfig.isAlphaFearImmune(zombie)
                    || !HWConfig.isAlphaFearImmune(custom) || HWConfig.isAlphaFearImmune(ResourceLocation.parse("minecraft:husk")))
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
            client.set("audio.transformSoundStyle", "classic");
            HWClientConfig.SPEC.acceptConfig(loaded(client));
            if (!HWClientConfig.classicTransformSounds() || !HWClientConfig.visualStyle().usesWorldGeometry()
                    || !HWClientConfig.enhancedCombatAnimation()) throw new AssertionError("Independent classic audio");
        } finally {
            HWConfig.SPEC.acceptConfig(null);
            HWClientConfig.SPEC.acceptConfig(null);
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

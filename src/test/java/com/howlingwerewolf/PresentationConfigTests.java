/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.combat.AlphaIntimidationService;
import com.howlingwerewolf.network.SkillVisualPacket;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;


import java.util.List;

public final class PresentationConfigTests {
    public static void run() throws ReflectiveOperationException {
        var common = CommentedConfig.inMemory();
        var client = CommentedConfig.inMemory();
        var zombie = new ResourceLocation("minecraft:zombie");
        var custom = new ResourceLocation("example:night_stalker");
        var alpha = new WerewolfData();
        alpha.setWerewolf(true);
        alpha.setAlphaDefeated(true);
        alpha.setForm(WerewolfForm.WEREWOLF);
        try {
            common.set("gameplay.enableAlphaIntimidation", false);
            common.set("gameplay.alphaIntimidationRadius", 13.0);
            HWConfig.SPEC.correct(common);
            HWConfig.SPEC.acceptConfig(common);
            HWConfig.refreshFearImmunity();
            if (!HWConfig.ALPHA_FEAR_IMMUNE_ENTITIES.get().isEmpty() || AlphaIntimidationService.radiusFor(alpha) != 0)
                throw new AssertionError("Keep the existing disabled aura with no extra exemptions");
            common.set("gameplay.enableAlphaIntimidation", true);
            common.set("gameplay.alphaFearImmuneEntities", List.of("minecraft:zombie", "example:night_stalker"));
            HWConfig.SPEC.acceptConfig(common);
            HWConfig.refreshFearImmunity();
            if (AlphaIntimidationService.radiusFor(alpha) != 13 || !HWConfig.isAlphaFearImmune(zombie)
                    || !HWConfig.isAlphaFearImmune(custom) || HWConfig.isAlphaFearImmune(new ResourceLocation("minecraft:husk")))
                throw new AssertionError("Reload exact vanilla and mod IDs without affecting other types");
            common.set("gameplay.alphaFearImmuneEntities", List.of());
            HWConfig.SPEC.acceptConfig(common);
            HWConfig.refreshFearImmunity();
            if (HWConfig.isAlphaFearImmune(zombie) || HWConfig.validFearImmuneId("minecraft:")
                    || HWConfig.validFearImmuneId("Zombie") || HWConfig.validFearImmuneId("minecraft:*"))
                throw new AssertionError("Clear exemptions and reject malformed IDs");

            HWClientConfig.SPEC.correct(client);
            HWClientConfig.SPEC.acceptConfig(client);
            if (!"moonlit".equals(client.get("audio.transformSoundStyle")) || HWClientConfig.classicTransformSounds())
                throw new AssertionError("Moonlit should be the built-in default");
            client.set("audio.transformSoundStyle", "classic");
            HWClientConfig.SPEC.acceptConfig(client);
            if (!HWClientConfig.classicTransformSounds() || !HWClientConfig.visualStyle().usesWorldGeometry()
                    || !HWClientConfig.enhancedCombatAnimation()) throw new AssertionError("Independent classic audio");
        } finally {
            HWConfig.SPEC.acceptConfig(null);
            HWClientConfig.SPEC.acceptConfig(null);
        }
    }

    public static void cues() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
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

    private static void check(FriendlyByteBuf buf, SkillVisualPacket.Effect effect) {
        var packet = new SkillVisualPacket(321, 200000, effect);
        SkillVisualPacket.encode(packet, buf);
        if (!packet.equals(SkillVisualPacket.decode(buf)) || buf.isReadable())
            throw new AssertionError("Skill cue round trip failed for " + effect);
    }

    private PresentationConfigTests() {}
}

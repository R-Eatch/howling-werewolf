/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf;

import com.howlingwerewolf.network.SkillVisualPacket;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;


public final class PresentationConfigTests {
    public static void run() throws java.io.IOException {
        var path = java.nio.file.Files.createTempFile("howlingwerewolf-fear-", ".json");
        try {
            java.nio.file.Files.writeString(path, "{\"gameplay.alphaFearImmuneEntities\":[\"minecraft:zombie\",\"example:night_stalker\"]}");
            HWConfig.SPEC.load(path);
            var id = ResourceLocation.parse("minecraft:zombie");
            if (!HWConfig.isAlphaFearImmune(id) || !HWConfig.isAlphaFearImmune(ResourceLocation.parse("example:night_stalker"))
                    || HWConfig.validFearImmuneId("minecraft:*")) throw new AssertionError("Fear exemptions");
            java.nio.file.Files.writeString(path, "{}");
            HWConfig.SPEC.load(path);
            if (HWConfig.isAlphaFearImmune(id)) throw new AssertionError("Stale exemption");
        } finally {
            HWConfig.SPEC.reset();
            HWConfig.refreshFearImmunity();
            java.nio.file.Files.deleteIfExists(path);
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

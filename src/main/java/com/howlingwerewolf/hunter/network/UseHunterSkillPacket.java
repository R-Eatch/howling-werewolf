/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.network;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.ability.HunterAbilityService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.Nullable;

public record UseHunterSkillPacket(HunterSkill skill, @Nullable Vec3 targetPos) implements CustomPacketPayload {
    public UseHunterSkillPacket(HunterSkill skill) {
        this(skill, null);
    }

    public static final Type<UseHunterSkillPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "use_hunter_skill"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UseHunterSkillPacket> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeEnum(packet.skill());
                boolean hasTarget = packet.targetPos() != null;
                buf.writeBoolean(hasTarget);
                if (hasTarget) {
                    buf.writeDouble(packet.targetPos().x);
                    buf.writeDouble(packet.targetPos().y);
                    buf.writeDouble(packet.targetPos().z);
                }
            },
            buf -> {
                HunterSkill skill = buf.readEnum(HunterSkill.class);
                Vec3 pos = buf.readBoolean() ? new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()) : null;
                return new UseHunterSkillPacket(skill, pos);
            });

    @Override
    public Type<UseHunterSkillPacket> type() {
        return TYPE;
    }

    public static void handle(UseHunterSkillPacket packet, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer sender) {
            HunterAbilityService.cast(sender, packet.skill(), packet.targetPos());
        }
    }
}

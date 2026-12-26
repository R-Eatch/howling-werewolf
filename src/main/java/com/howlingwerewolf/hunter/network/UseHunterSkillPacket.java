/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.network;

import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.ability.HunterAbilityService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public record UseHunterSkillPacket(HunterSkill skill, @Nullable Vec3 targetPos) {
    public UseHunterSkillPacket(HunterSkill skill) {
        this(skill, null);
    }

    public static void encode(UseHunterSkillPacket packet, FriendlyByteBuf buf) {
        buf.writeEnum(packet.skill());
        boolean hasTarget = packet.targetPos() != null;
        buf.writeBoolean(hasTarget);
        if (hasTarget) {
            buf.writeDouble(packet.targetPos().x);
            buf.writeDouble(packet.targetPos().y);
            buf.writeDouble(packet.targetPos().z);
        }
    }

    public static UseHunterSkillPacket decode(FriendlyByteBuf buf) {
        HunterSkill skill = buf.readEnum(HunterSkill.class);
        Vec3 pos = buf.readBoolean() ? new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()) : null;
        return new UseHunterSkillPacket(skill, pos);
    }

    public static void handle(UseHunterSkillPacket packet, Supplier<NetworkEvent.Context> context) {
        ServerPlayer sender = context.get().getSender();
        if (sender != null) {
            HunterAbilityService.cast(sender, packet.skill(), packet.targetPos());
        }
        context.get().setPacketHandled(true);
    }
}

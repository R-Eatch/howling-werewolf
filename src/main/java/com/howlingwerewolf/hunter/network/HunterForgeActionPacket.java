/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.network;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.hunter.forge.SilverForgeMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client-to-server action inside the Silver-Oath Tempering Anvil (choose affix 0..2, ascend, reroll, or repair). */
public record HunterForgeActionPacket(int containerId, int offerRevision, Action action, int choiceIndex) implements CustomPacketPayload {
    public enum Action { ENHANCE, ASCEND, REROLL, REPAIR }

    public static final Type<HunterForgeActionPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "hunter_forge_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HunterForgeActionPacket> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeVarInt(packet.containerId());
                buf.writeVarInt(packet.offerRevision());
                buf.writeEnum(packet.action());
                buf.writeVarInt(packet.choiceIndex());
            },
            buf -> new HunterForgeActionPacket(buf.readVarInt(), buf.readVarInt(), buf.readEnum(Action.class), buf.readVarInt()));

    @Override
    public Type<HunterForgeActionPacket> type() {
        return TYPE;
    }

    public static void handle(HunterForgeActionPacket packet, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer sender)) return;
        if (!sender.isAlive() || sender.isSpectator() || !(sender.containerMenu instanceof SilverForgeMenu menu)
                || menu.containerId != packet.containerId() || packet.offerRevision() <= 0
                || menu.offerRevision() != packet.offerRevision() || !menu.stillValid(sender)) return;
        if (packet.action() == Action.ENHANCE) {
            menu.performEnhance(sender, packet.choiceIndex());
        } else if (packet.action() == Action.ASCEND) {
            menu.performAscend(sender);
        } else if (packet.action() == Action.REROLL) {
            menu.performReroll(sender);
        } else if (packet.action() == Action.REPAIR) {
            menu.performRepair(sender);
        }
    }
}

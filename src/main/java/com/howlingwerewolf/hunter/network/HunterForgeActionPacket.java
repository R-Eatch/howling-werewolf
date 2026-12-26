/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.network;

import com.howlingwerewolf.hunter.forge.SilverForgeMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client-to-server action inside the Silver-Oath Tempering Anvil (choose affix 0..2, ascend, reroll, or repair). */
public record HunterForgeActionPacket(int containerId, int offerRevision, Action action, int choiceIndex) {
    public enum Action { ENHANCE, ASCEND, REROLL, REPAIR }

    public static void encode(HunterForgeActionPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.containerId());
        buf.writeVarInt(packet.offerRevision());
        buf.writeEnum(packet.action());
        buf.writeVarInt(packet.choiceIndex());
    }

    public static HunterForgeActionPacket decode(FriendlyByteBuf buf) {
        return new HunterForgeActionPacket(buf.readVarInt(), buf.readVarInt(), buf.readEnum(Action.class), buf.readVarInt());
    }

    public static void handle(HunterForgeActionPacket packet, Supplier<NetworkEvent.Context> context) {
        ServerPlayer sender = context.get().getSender();
        if (sender != null && sender.containerMenu instanceof SilverForgeMenu menu
                && menu.containerId == packet.containerId() && packet.offerRevision() > 0
                && menu.offerRevision() == packet.offerRevision()) {
            if (!sender.isAlive() || sender.isSpectator() || !menu.stillValid(sender)) {
                sender.closeContainer();
            } else {
                boolean applied = switch (packet.action()) {
                    case ENHANCE -> menu.performEnhance(sender, packet.choiceIndex());
                    case ASCEND -> menu.performAscend(sender);
                    case REROLL -> menu.performReroll(sender);
                    case REPAIR -> menu.performRepair(sender);
                };
                if (!applied) menu.refreshRejectedOffer();
            }
        }
        context.get().setPacketHandled(true);
    }
}

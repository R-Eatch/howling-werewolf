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
        if (!(sender.containerMenu instanceof SilverForgeMenu menu)
                || menu.containerId != packet.containerId() || packet.offerRevision() <= 0
                || menu.offerRevision() != packet.offerRevision()) return;
        if (!sender.isAlive() || sender.isSpectator() || !menu.stillValid(sender)) {
            sender.closeContainer();
            return;
        }
        boolean applied = switch (packet.action()) {
            case ENHANCE -> menu.performEnhance(sender, packet.choiceIndex());
            case ASCEND -> menu.performAscend(sender);
            case REROLL -> menu.performReroll(sender);
            case REPAIR -> menu.performRepair(sender);
        };
        if (!applied) menu.refreshRejectedOffer();
    }
}

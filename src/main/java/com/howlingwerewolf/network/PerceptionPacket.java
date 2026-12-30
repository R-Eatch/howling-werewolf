/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.network;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.ability.ScentTracking;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.identity.Identity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import it.unimi.dsi.fastutil.ints.IntArrayList;

/** Short lived, observer-specific results using a relative TTL so client/server clock skew never flickers. */
public record PerceptionPacket(int ttlTicks, int[] wolves, int[] hunters, int[] aggressors) implements CustomPacketPayload {
    public static final int DEFAULT_TTL_TICKS = 15;
    public static final Type<PerceptionPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "perception"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PerceptionPacket> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.ttlTicks);
                buf.writeVarIntArray(p.wolves);
                buf.writeVarIntArray(p.hunters);
                buf.writeVarIntArray(p.aggressors);
            },
            buf -> new PerceptionPacket(buf.readVarInt(), buf.readVarIntArray(), buf.readVarIntArray(), buf.readVarIntArray()));

    @Override public Type<PerceptionPacket> type() { return TYPE; }

    public static void handle(PerceptionPacket packet, IPayloadContext context) {
        com.howlingwerewolf.client.ClientPerception.accept(packet);
    }

    public static void update(ServerPlayer viewer, WerewolfData wolf) {
        if (!HunterApi.canParticipate(viewer)) return;
        long now = viewer.level().getGameTime();
        boolean hawk = HunterApi.get(viewer).orElseThrow().isHawkeyeActive(now);
        boolean scent = ScentTracking.isActive(viewer, wolf);
        if (!hawk && !scent) return;
        var wolves = new IntArrayList();
        var hunters = new IntArrayList();
        var aggressive = new IntArrayList();
        double range = scent ? ScentTracking.effectiveRange(viewer, wolf) : 0;
        for (ServerPlayer subject : viewer.serverLevel().players()) {
            if (subject == viewer || subject.isSpectator() || !subject.isAlive()) continue;
            double distance = viewer.distanceToSqr(subject);
            boolean scan = hawk && distance <= 32 * 32;
            boolean smell = scent && distance <= range * range && ScentTracking.classifyColor(viewer, subject, wolf, range) >= 0;
            if (!scan && !smell) continue;
            var facts = Identity.of(subject);
            if (scan && facts.wolfBlood()) wolves.add(subject.getId());
            if (smell && facts.hunter()) hunters.add(subject.getId());
        }
        if (scent && wolf.getScentMode() == ScentTracking.Mode.ALL_CREATURES) {
            for (Mob mob : viewer.serverLevel().getEntitiesOfClass(Mob.class, viewer.getBoundingBox().inflate(range),
                    mob -> mob.getTarget() == viewer && mob.distanceToSqr(viewer) <= range * range)) {
                aggressive.add(mob.getId());
            }
        }
        PacketDistributor.sendToPlayer(viewer, new PerceptionPacket(DEFAULT_TTL_TICKS, wolves.toIntArray(),
                hunters.toIntArray(), aggressive.toIntArray()));
    }
}

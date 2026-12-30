/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.network;

import com.howlingwerewolf.ability.ScentTracking;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.client.ClientPerception;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.identity.Identity;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/** Short lived, observer-specific results using a relative TTL so client/server clock skew never flickers. */
public record PerceptionPacket(int ttlTicks, int[] wolves, int[] hunters, int[] aggressors) {
    public static final int DEFAULT_TTL_TICKS = 15;

    public static void encode(PerceptionPacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.ttlTicks);
        buf.writeVarIntArray(p.wolves);
        buf.writeVarIntArray(p.hunters);
        buf.writeVarIntArray(p.aggressors);
    }

    public static PerceptionPacket decode(FriendlyByteBuf buf) {
        return new PerceptionPacket(buf.readVarInt(), buf.readVarIntArray(), buf.readVarIntArray(), buf.readVarIntArray());
    }

    public static void handle(PerceptionPacket packet, Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPerception.accept(packet));
        context.get().setPacketHandled(true);
    }

    public static void update(ServerPlayer viewer, WerewolfData wolf) {
        if (!HunterApi.canParticipate(viewer)) return;
        long now = viewer.level().getGameTime();
        var hunterData = HunterApi.get(viewer).orElse(null);
        boolean hawk = hunterData != null && hunterData.isHawkeyeActive(now);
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
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer),
                new PerceptionPacket(DEFAULT_TTL_TICKS, wolves.toIntArray(), hunters.toIntArray(), aggressive.toIntArray()));
    }
}

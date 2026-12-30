/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.ability.ScentTracking;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.network.PerceptionPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;

public final class ClientPerception {
    private static final IntOpenHashSet WOLVES = new IntOpenHashSet();
    private static final IntOpenHashSet HUNTERS = new IntOpenHashSet();
    private static final IntOpenHashSet AGGRESSORS = new IntOpenHashSet();
    private static long expires;

    private ClientPerception() {}

    public static void clear() {
        WOLVES.clear();
        HUNTERS.clear();
        AGGRESSORS.clear();
        expires = 0;
    }

    public static void accept(PerceptionPacket packet) {
        clear();
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        expires = level.getGameTime() + Math.max(0, packet.ttlTicks());
        for (int id : packet.wolves()) WOLVES.add(id);
        for (int id : packet.hunters()) HUNTERS.add(id);
        for (int id : packet.aggressors()) AGGRESSORS.add(id);
    }

    public static boolean wolf(Entity target) {
        var viewer = Minecraft.getInstance().player;
        if (viewer == null || !WOLVES.contains(target.getId()) || target.distanceToSqr(viewer) > 32 * 32) return false;
        long now = viewer.level().getGameTime();
        return now < expires && HunterApi.get(viewer).orElseThrow().isHawkeyeActive(now);
    }

    static int scentColor(Entity target, int color) {
        if (color < 0 || target.level().getGameTime() >= expires) return color;
        if (AGGRESSORS.contains(target.getId())) return ScentTracking.COLOR_HOSTILE;
        if (HUNTERS.contains(target.getId())) return 0x98ADFF;
        return color;
    }

    static @Nullable Component nameTagSuffix(Player target) {
        var viewer = Minecraft.getInstance().player;
        if (target == null || viewer == null || viewer == target
                || viewer.level().getGameTime() >= expires) return null;
        MutableComponent suffix = null;
        if (wolf(target)) {
            suffix = Component.empty().append(Component.translatable(
                    "identity.howlingwerewolf.blood").withStyle(ChatFormatting.RED));
        }
        if (HUNTERS.contains(target.getId())) {
            var data = WerewolfApi.get(viewer).orElseThrow();
            if (ScentTracking.isActive(viewer, data) && ScentTracking.classifyColor(viewer, target, data) >= 0) {
                if (suffix == null) suffix = Component.empty();
                suffix.append(Component.translatable("identity.howlingwerewolf.hunter").withStyle(ChatFormatting.BLUE));
            }
        }
        return suffix;
    }
}

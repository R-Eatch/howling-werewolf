/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.trial;

import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.network.MoonfallPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The offering buys a world event. It survives logout, a restart, and unloading or breaking the altar. */
@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class MoonfallRitual extends SavedData {
    private static final Factory<MoonfallRitual> FACTORY = new Factory<>(MoonfallRitual::new, MoonfallRitual::load);
    private static final String KEY = "message.howlingwerewolf.moonfall.";
    private MoonfallClock clock;
    private MoonfallTimeField field;
    private BlockPos center = BlockPos.ZERO;

    private static MoonfallRitual get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "howlingwerewolf_moonfall");
    }

    static boolean occupies(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server) || level.dimension() != Level.OVERWORLD) return false;
        MoonfallRitual event = get(server);
        return event.clock != null && (event.center.equals(pos)
                || MoonOathRitual.OUTER_OFFSETS.contains(pos.subtract(event.center)));
    }

    static void tryStart(ServerPlayer player, RitualAltarBlockEntity altar) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = altar.getBlockPos();
        if (!HWConfig.ENABLE_MOONFALL.get()) {
            AlphaTrialManager.reject(player, KEY + "disabled");
        } else if (level.dimension() != Level.OVERWORLD) {
            AlphaTrialManager.reject(player, "message.howlingwerewolf.trial.overworld_only");
        } else if (get(level).clock != null) {
            AlphaTrialManager.reject(player, KEY + "busy");
        } else if (!level.canSeeSky(pos.above())) {
            AlphaTrialManager.reject(player, KEY + "sky");
        } else {
            var outer = MoonOathRitual.findOuterAltars(level, pos);
            var ritual = MoonOathRitual.MOONFALL;
            if (altar.getLevel() != level || !altar.isCentral() || altar.isTrialActive()
                    || altar.isCompanionRitualActive() || !ritual.matchesOffering(altar.getOffering(), true)
                    || !ritual.matchesOuterAltars(outer)) {
                AlphaTrialManager.reject(player, KEY + "offerings");
                return;
            }

            MoonfallRitual event = get(level);
            event.center = pos.immutable();
            event.clock = new MoonfallClock(level.getGameTime(), level.getDayTime());
            event.setDirty();
            altar.consumeOffering();
            outer.forEach(RitualAltarBlockEntity::consumeOffering);
            event.sync(level, false);
            for (ServerPlayer witness : level.players()) {
                witness.sendSystemMessage(Component.translatable(KEY + "begin", player.getDisplayName())
                        .withStyle(ChatFormatting.GOLD));
            }
        }
    }

    private void sync(ServerLevel level, boolean ended) {
        PacketDistributor.sendToPlayersInDimension(level, new MoonfallPacket(center, clock, ended));
    }

    @SubscribeEvent
    public static void onSleep(SleepFinishedTimeEvent event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            var clock = get(level).clock;
            if (clock != null && level.getGameTime() - clock.startedAt() < clock.duration()) {
                event.setTimeAddition(level.getDayTime());
            }
        }
    }

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            get(level).tick(level);
        }
    }

    private void tick(ServerLevel level) {
        if (clock == null || !level.tickRateManager().runsNormally()) return;
        long age = level.getGameTime() - clock.startedAt();
        int duration = clock.duration();
        if (age < 0 || age >= duration + MoonfallClock.ECHO
                || (age <= duration && level.getDayTime() > clock.target())) {
            // Never wind time back over an administrator's jump past moonrise.
            sync(level, true);
            clock = null;
            field = null;
            setDirty();
            level.getServer().forceTimeSynchronization();
            return;
        }
        if (age <= duration) {
            long day = clock.dayAt(age);
            if (day > level.getDayTime()) level.setDayTime(day);
            if (age > 0) {
                if (field == null) field = new MoonfallTimeField();
                field.tick(level, center, age, day - clock.dayAt(age - 1));
            }
            if (age == duration) level.getServer().forceTimeSynchronization();
        }
        if (age % 10 == 0 || age == duration) sync(level, false);
    }

    private static MoonfallRitual load(CompoundTag tag, HolderLookup.Provider registries) {
        var event = new MoonfallRitual();
        if (tag.contains("StartedAt", Tag.TAG_LONG) && tag.contains("StartDay", Tag.TAG_LONG)
                && tag.contains("Center", Tag.TAG_LONG)) {
            event.clock = new MoonfallClock(tag.getLong("StartedAt"), tag.getLong("StartDay"));
            event.center = BlockPos.of(tag.getLong("Center"));
        }
        return event;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (clock != null) {
            tag.putLong("StartedAt", clock.startedAt());
            tag.putLong("StartDay", clock.startDay());
            tag.putLong("Center", center.asLong());
        }
        return tag;
    }
}

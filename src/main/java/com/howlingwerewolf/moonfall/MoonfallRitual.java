/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.moonfall;

import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.trial.RitualAltarBlockEntity;
import com.howlingwerewolf.trial.RitualAltarLayout;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.UUID;

/** The offering buys a world event. It survives logout, a restart, and unloading or breaking the altar. */
@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class MoonfallRitual extends SavedData {
    private static final SavedDataType<MoonfallRitual> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "moonfall"), MoonfallRitual::new,
            CompoundTag.CODEC.xmap(MoonfallRitual::load, MoonfallRitual::save), DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    private static final String KEY = "message.howlingwerewolf.moonfall.";
    private MoonfallClock clock;
    private UUID caster = new UUID(0L, 0L);
    private MoonfallTimeField field;
    private BlockPos center = BlockPos.ZERO;

    private static MoonfallRitual get(ServerLevel level) {
        return level.getServer().getDataStorage().computeIfAbsent(TYPE);
    }

    // Kept outside the public oath catalogue. Only the altar layout and inventory are shared.
    public static boolean accepts(ItemStack stack, boolean central) {
        return central ? stack.is(Items.NETHER_STAR) : stack.is(ModItems.MOONBANE_PEARL.get());
    }

    public static boolean reserved(Player player, BlockPos pos) {
        Level level = player.level();
        if (!(level instanceof ServerLevel server) || level.dimension() != Level.OVERWORLD) return false;
        MoonfallRitual event = get(server);
        if (event.clock == null || !(event.center.equals(pos)
                || RitualAltarLayout.OUTER_OFFSETS.contains(pos.subtract(event.center)))) return false;
        reject(player, KEY + "busy");
        return true;
    }

    public static boolean activate(Player player, RitualAltarBlockEntity altar) {
        if (!accepts(altar.getOffering(), true)) return false;
        if (player instanceof ServerPlayer server) tryStart(server, altar);
        return true;
    }

    private static void reject(Player player, String key) {
        player.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.RED));
    }

    private static void tryStart(ServerPlayer player, RitualAltarBlockEntity altar) {
        ServerLevel level = player.level();
        BlockPos pos = altar.getBlockPos();
        if (!HWConfig.ENABLE_MOONFALL.get()) {
            reject(player, KEY + "disabled");
        } else if (!WerewolfApi.get(player).map(WerewolfData::isWerewolf).orElse(false)) {
            reject(player, KEY + "requires_wolf");
        } else if (level.dimension() != Level.OVERWORLD) {
            reject(player, KEY + "sky");
        } else if (level.registryAccess().get(WorldClocks.OVERWORLD).isEmpty()) {
            reject(player, KEY + "disabled");
        } else if (get(level).clock != null) {
            reject(player, KEY + "busy");
        } else if (!level.canSeeSky(pos.above())) {
            reject(player, KEY + "sky");
        } else {
            var outer = RitualAltarLayout.findOuterAltars(level, pos);
            if (altar.getLevel() != level || !altar.isCentral() || altar.isTrialActive()
                    || altar.isCompanionRitualActive() || !accepts(altar.getOffering(), true)
                    || outer.size() != RitualAltarLayout.OUTER_OFFSETS.size()
                    || outer.stream().anyMatch(side -> !accepts(side.getOffering(), false))) {
                reject(player, KEY + "offerings");
                return;
            }

            MoonfallRitual event = get(level);
            event.center = pos.immutable();
            event.caster = player.getUUID();
            event.clock = new MoonfallClock(level.getGameTime(), level.getOverworldClockTime());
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
        PacketDistributor.sendToPlayersInDimension(level, new MoonfallPacket(center, clock, caster, ended));
    }

    @SubscribeEvent
    public static void onSleep(SleepFinishedTimeEvent event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            var clock = get(level).clock;
            if (clock != null && level.getGameTime() - clock.startedAt() < clock.duration()) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            get(level).tick(level);
            MoonfallHints.tickPendingNotices(level);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        MoonfallHints.clearPlayer(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        MoonfallHints.clearAll();
    }

    private void tick(ServerLevel level) {
        if (clock == null || !level.tickRateManager().runsNormally()) return;
        // Advance the same clock that getOverworldClockTime() and the full-moon rules read.
        var overworldClock = level.registryAccess().get(WorldClocks.OVERWORLD).orElse(null);
        long age = level.getGameTime() - clock.startedAt();
        int duration = clock.duration();
        long dayTime = level.getOverworldClockTime();
        if (overworldClock == null || age < 0 || age >= duration + MoonfallClock.ECHO
                || (age <= duration && dayTime > clock.target())) {
            // Never wind time back over an administrator's jump past moonrise.
            sync(level, true);
            clock = null;
            field = null;
            setDirty();
            level.getServer().forceGameTimeSynchronization();
            return;
        }
        if (age <= duration) {
            long day = clock.dayAt(age);
            if (day > dayTime) level.clockManager().setTotalTicks(overworldClock, day);
            if (age > 0) {
                if (field == null) field = new MoonfallTimeField();
                field.tick(level, center, age, day - clock.dayAt(age - 1));
            }
            if (age == duration) level.getServer().forceGameTimeSynchronization();
        }
        if (age % 10 == 0 || age == duration) sync(level, false);
    }

    private static MoonfallRitual load(CompoundTag tag) {
        var event = new MoonfallRitual();
        if (tag.contains("StartedAt") && tag.contains("StartDay") && tag.contains("Center")) {
            event.clock = new MoonfallClock(tag.getLongOr("StartedAt", 0L), tag.getLongOr("StartDay", 0L));
            event.caster = tag.read("Caster", net.minecraft.core.UUIDUtil.CODEC).orElse(event.caster);
            event.center = BlockPos.of(tag.getLongOr("Center", 0L));
        }
        return event;
    }

    private CompoundTag save() {
        var tag = new CompoundTag();
        if (clock != null) {
            tag.putLong("StartedAt", clock.startedAt());
            tag.putLong("StartDay", clock.startDay());
            tag.store("Caster", net.minecraft.core.UUIDUtil.CODEC, caster);
            tag.putLong("Center", center.asLong());
        }
        return tag;
    }
}

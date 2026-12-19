package com.howlingwerewolf.ability;

import com.howlingwerewolf.form.InstinctService;
import com.howlingwerewolf.form.FullMoonService;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.event.WerewolfGuide;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.network.SkillVisualPacket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.DyeColor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class WolfSpiritAbility {
    private static final int SPIRIT_DURATION_TICKS = 20 * 60 * 4;
    private static final int SPIRIT_COOLDOWN_TICKS = 20 * 120;

    public static void cast(ServerPlayer player) {
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isTransformed() || !data.hasAbility(WerewolfAbility.SUMMON_WOLF_SPIRIT)) return;
            if (InstinctService.rejectSkill(player, data)) return;
            MinecraftServer server = player.level().getServer();
            long gameTime = server.overworld().getGameTime();
            if (!data.isNoCooldown() && gameTime < data.getWolfSpiritCooldownEnd()) {
                long seconds = (data.getWolfSpiritCooldownEnd() - gameTime + 19L) / 20L;
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.spirit_cooldown", seconds)
                        .withStyle(ChatFormatting.GRAY));
                return;
            }
            ServerLevel level = player.level();
            List<Wolf> spawned = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                Wolf wolf = EntityTypes.WOLF.create(level, EntitySpawnReason.MOB_SUMMONED);
                if (wolf == null) continue;
                double angle = Math.PI * 2.0D * i / 5.0D;
                wolf.snapTo(player.getX() + Math.cos(angle) * 2.0D, player.getY(),
                        player.getZ() + Math.sin(angle) * 2.0D, player.getYRot(), 0.0F);
                wolf.tame(player);
                wolf.setOwner(player);
                wolf.setComponent(DataComponents.WOLF_COLLAR, DyeColor.LIGHT_BLUE);
                wolf.setGlowingTag(true);
                wolf.setPersistenceRequired();
                wolf.setCustomName(Component.translatable("entity.howlingwerewolf.wolf_spirit"));
                if (!level.addFreshEntity(wolf)) continue;
                spawned.add(wolf);
            }
            if (spawned.isEmpty()) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.spirit_spawn_rejected")
                        .withStyle(ChatFormatting.GRAY));
                return;
            }
            removeSpiritWolves(player, data);
            long expiry = gameTime + SPIRIT_DURATION_TICKS;
            WolfSpiritRegistry spirits = WolfSpiritRegistry.get(server);
            for (Wolf wolf : spawned) {
                spirits.remember(wolf.getUUID(), expiry);
                data.getSpiritWolfIds().add(wolf.getUUID());
                ModNetwork.showSkill(wolf, new SkillVisualPacket.SpiritTrail());
            }
            ModNetwork.showSkill(player, spawned, new SkillVisualPacket.WolfSpiritSummon(
                    player.position(), spawned.stream().map(Entity::position).toList()));
            data.markSpiritRegistryInitialized();
            data.setWolfSpiritExpireTime(expiry);
            data.setWolfSpiritCooldownEnd(gameTime + FullMoonService.cooldown(player, data, SPIRIT_COOLDOWN_TICKS));
            level.playSound(null, player.blockPosition(), SoundEvents.SOUL_ESCAPE.value(),
                    SoundSource.PLAYERS, 1.0F, 0.8F);
            WerewolfGuide.firstActiveSkill(player);
            ModNetwork.sync(player, data);
        });
    }

    public static void removeSpiritWolves(ServerPlayer player, WerewolfData data) {
        if (data.getSpiritWolfIds().isEmpty()) {
            data.setWolfSpiritExpireTime(0L);
            return;
        }
        MinecraftServer server = player.level().getServer();
        WolfSpiritRegistry spirits = WolfSpiritRegistry.get(server);
        migrateSpiritWolves(data, spirits);
        for (UUID id : data.getSpiritWolfIds()) {
            spirits.revoke(id);
            for (ServerLevel level : server.getAllLevels()) {
                if (level.getEntity(id) instanceof Wolf wolf) {
                    wolf.discard();
                    spirits.forget(id);
                    break;
                }
            }
        }
        data.getSpiritWolfIds().clear();
        data.setWolfSpiritExpireTime(0L);
    }

    private static void migrateSpiritWolves(WerewolfData data, WolfSpiritRegistry spirits) {
        if (data.isSpiritRegistryInitialized()) return;
        for (UUID id : data.getSpiritWolfIds()) spirits.remember(id, data.getWolfSpiritExpireTime());
        data.markSpiritRegistryInitialized();
    }

    public static void tick(ServerPlayer player, WerewolfData data) {
        if (player.tickCount % 20 != 0 || data.getSpiritWolfIds().isEmpty()) return;
        MinecraftServer server = player.level().getServer();
        if (!data.isTransformed() || server.overworld().getGameTime() >= data.getWolfSpiritExpireTime()) {
            removeSpiritWolves(player, data);
            ModNetwork.sync(player, data);
        } else if (!data.isSpiritRegistryInitialized()) {
            migrateSpiritWolves(data, WolfSpiritRegistry.get(server));
        }
    }

    private WolfSpiritAbility() {}
}

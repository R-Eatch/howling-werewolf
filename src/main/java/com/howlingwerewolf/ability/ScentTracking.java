package com.howlingwerewolf.ability;

import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.entity.AlphaMinionEntity;
import com.howlingwerewolf.entity.AlphaWerewolfEntity;
import com.howlingwerewolf.entity.HunterEntity;
import com.howlingwerewolf.entity.SettlementLeaderEntity;
import com.howlingwerewolf.entity.TribeWerewolfEntity;
import com.howlingwerewolf.entity.WerewolfCompanionEntity;
import com.howlingwerewolf.entity.WerewolfEntity;
import com.howlingwerewolf.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.piglin.PiglinArmPose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Scent Tracking active ability:
 * - ALL_CREATURES ("Sense All"): highlights nearby living creatures by disposition (hostile=red, neutral=yellow, friendly=green).
 * - TARGET ("Track Target"): records the targeted living entity's EntityType scent (0 cooldown), then tracks all matching entities in cyan.
 */
public final class ScentTracking {
    public static final int DURATION_TICKS = 20 * 15;
    public static final int COOLDOWN_TICKS = 20 * 30;
    public static final double RECORD_RANGE = 24.0D;
    public static final double ALL_RANGE = 48.0D;
    public static final double TARGET_RANGE = 64.0D;

    public static final int COLOR_TARGET = 0x4CE0F5;
    public static final int COLOR_HOSTILE = 0xE84855;
    public static final int COLOR_NEUTRAL = 0xF4D35E;
    public static final int COLOR_FRIENDLY = 0x52D17A;

    public enum Mode {
        ALL_CREATURES("all"),
        TARGET("target");

        private final String id;

        Mode(String id) { this.id = id; }
        public String id() { return id; }
        public String translationKey() { return "ability.howlingwerewolf.scent_tracking.mode." + id; }
        public Mode next() { return this == ALL_CREATURES ? TARGET : ALL_CREATURES; }

        public static Mode byId(@Nullable String raw) {
            if (raw != null && TARGET.id.equalsIgnoreCase(raw.trim())) return TARGET;
            return ALL_CREATURES;
        }
    }

    public static double activeRange(Mode mode) {
        return mode == Mode.TARGET ? TARGET_RANGE : ALL_RANGE;
    }

    public static boolean isActive(Player player, @Nullable WerewolfData data) {
        return data != null && data.isTransformed()
                && data.hasAbility(WerewolfAbility.SCENT_TRACKING)
                && player.level().getGameTime() < data.getScentTrackingExpireTime();
    }

    private static boolean canTrack(Player observer, LivingEntity entity) {
        return entity != observer && entity.isAlive() && !entity.isSpectator() && !(entity instanceof ArmorStand);
    }

    public static @Nullable LivingEntity aimedTarget(Player player) {
        Vec3 eye = player.getEyePosition(1.0F);
        HitResult block = player.pick(RECORD_RANGE, 1.0F, false);
        Vec3 end = block.getType() == HitResult.Type.MISS
                ? eye.add(player.getViewVector(1.0F).scale(RECORD_RANGE)) : block.getLocation();
        double limitSqr = end.distanceToSqr(eye);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end,
                player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0D),
                entity -> entity instanceof LivingEntity living && entity.isPickable() && canTrack(player, living), limitSqr);
        return hit == null ? null : (LivingEntity) hit.getEntity();
    }

    /** Returns an RGB color (0x000000..0xFFFFFF) if {@code entity} should be highlighted for {@code observer}, or -1. */
    public static int classifyColor(Player observer, Entity entity, WerewolfData data) {
        if (!(entity instanceof LivingEntity living) || !canTrack(observer, living)) return -1;
        Mode mode = data.getScentMode();
        double range = activeRange(mode);
        if (observer.distanceToSqr(living) > range * range) return -1;

        if (mode == Mode.TARGET) {
            String tracked = data.getScentTrackedEntityId();
            if (tracked.isEmpty()) return -1;
            Identifier key = BuiltInRegistries.ENTITY_TYPE.getKey(living.getType());
            return key != null && key.toString().equals(tracked) ? COLOR_TARGET : -1;
        }
        return dispositionColor(observer, living);
    }

    public static int dispositionColor(Player observer, LivingEntity living) {
        if (living instanceof WerewolfCompanionEntity || living instanceof TribeWerewolfEntity) {
            return COLOR_FRIENDLY;
        }
        if (living instanceof SettlementLeaderEntity leader) {
            return leader.isWarden() ? COLOR_HOSTILE : COLOR_FRIENDLY;
        }
        if (living instanceof HunterEntity || living instanceof WerewolfEntity
                || living instanceof AlphaWerewolfEntity || living instanceof AlphaMinionEntity) {
            return COLOR_HOSTILE;
        }
        if (living instanceof Mob mob && mob.getTarget() == observer) {
            return COLOR_HOSTILE;
        }
        if (living instanceof Piglin piglin) {
            boolean neutral = piglin.isBaby() || wearsPiglinSafeArmor(observer)
                    || piglin.getArmPose() == PiglinArmPose.ADMIRING_ITEM;
            return !piglin.isAggressive() && neutral ? COLOR_NEUTRAL : COLOR_HOSTILE;
        }
        if (living instanceof NeutralMob neutral) {
            // Vanilla does not track every mob's anger timer on the client.
            boolean aggressive = neutral.isAngry() || living instanceof Mob mob && mob.isAggressive()
                    || living instanceof EnderMan enderman && enderman.isCreepy();
            return aggressive ? COLOR_HOSTILE : COLOR_NEUTRAL;
        }
        if (living instanceof Enemy) {
            return COLOR_HOSTILE;
        }
        if (living instanceof Player) {
            return COLOR_NEUTRAL;
        }
        return COLOR_FRIENDLY;
    }

    private static boolean wearsPiglinSafeArmor(Player player) {
        return player.getItemBySlot(EquipmentSlot.HEAD).is(ItemTags.PIGLIN_SAFE_ARMOR)
                || player.getItemBySlot(EquipmentSlot.CHEST).is(ItemTags.PIGLIN_SAFE_ARMOR)
                || player.getItemBySlot(EquipmentSlot.LEGS).is(ItemTags.PIGLIN_SAFE_ARMOR)
                || player.getItemBySlot(EquipmentSlot.FEET).is(ItemTags.PIGLIN_SAFE_ARMOR);
    }

    public static @Nullable Component trackedEntityName(@Nullable String rawId) {
        if (rawId == null || rawId.isBlank()) return null;
        Identifier id = Identifier.tryParse(rawId.trim().toLowerCase(Locale.ROOT));
        if (id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) return null;
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(id);
        return type.getDescription();
    }

    public static void cycleMode(ServerPlayer player) {
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.hasAbility(WerewolfAbility.SCENT_TRACKING)) return;
            Mode next = data.getScentMode().next();
            data.setScentMode(next);
            data.setScentTrackingExpireTime(0L);
            playForPlayer(player, SoundEvents.WOLF_SOUNDS.get(net.minecraft.world.entity.animal.wolf.WolfSoundVariants.SoundSet.CLASSIC)
                    .adultSounds().ambientSound().value(), 0.35F, 1.35F);
            player.sendOverlayMessage(Component.translatable("message.howlingwerewolf.scent_mode_changed",
                    Component.translatable(next.translationKey())).withStyle(ChatFormatting.AQUA));
            ModNetwork.sync(player, data);
        });
    }

    public static void triggerOrRecord(ServerPlayer player, int targetEntityId) {
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isTransformed() || !data.hasAbility(WerewolfAbility.SCENT_TRACKING)) return;
            long gameTime = player.level().getGameTime();
            Mode mode = data.getScentMode();
            Component trackedName = null;

            if (mode == Mode.TARGET) {
                if (targetEntityId >= 0) {
                    LivingEntity living = aimedTarget(player);
                    if (living == null || living.getId() != targetEntityId) {
                        player.sendOverlayMessage(Component.translatable("message.howlingwerewolf.scent_target_missed")
                                .withStyle(ChatFormatting.GRAY));
                        return;
                    }

                    Identifier key = BuiltInRegistries.ENTITY_TYPE.getKey(living.getType());
                    if (key != null && !key.toString().equals(data.getScentTrackedEntityId())) {
                        data.setScentTrackedEntityId(key.toString());
                        data.setScentTrackingExpireTime(0L);
                        playForPlayer(player, SoundEvents.SNIFFER_SNIFFING, 0.85F, 1.15F);
                        player.sendOverlayMessage(Component.translatable("message.howlingwerewolf.scent_recorded",
                                living.getType().getDescription()).withStyle(ChatFormatting.AQUA));
                        ModNetwork.sync(player, data);
                        return;
                    }
                }
                trackedName = trackedEntityName(data.getScentTrackedEntityId());
                if (trackedName == null) {
                    player.sendOverlayMessage(Component.translatable("message.howlingwerewolf.scent_no_target")
                            .withStyle(ChatFormatting.GRAY));
                    return;
                }
            }

            if (gameTime < data.getScentTrackingCooldownEnd()) {
                long seconds = (data.getScentTrackingCooldownEnd() - gameTime + 19L) / 20L;
                player.sendOverlayMessage(Component.translatable("message.howlingwerewolf.scent_cooldown", seconds)
                        .withStyle(ChatFormatting.GRAY));
                return;
            }

            data.setScentTrackingExpireTime(gameTime + DURATION_TICKS);
            data.setScentTrackingCooldownEnd(gameTime + COOLDOWN_TICKS);
            player.level().playSound(null, player.blockPosition(), SoundEvents.SNIFFER_SEARCHING,
                    SoundSource.PLAYERS, 0.8F, 1.15F);
            if (trackedName != null) {
                player.sendOverlayMessage(Component.translatable("message.howlingwerewolf.scent_active_target",
                        trackedName)
                        .withStyle(ChatFormatting.AQUA));
            } else {
                player.sendOverlayMessage(Component.translatable("message.howlingwerewolf.scent_active_all")
                        .withStyle(ChatFormatting.GOLD));
            }
            ModNetwork.sync(player, data);
        });
    }

    private static void playForPlayer(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
                SoundSource.PLAYERS, player.getX(), player.getY(), player.getZ(), volume, pitch, player.getRandom().nextLong()));
    }

    private ScentTracking() {}
}

package com.howlingwerewolf.form;

import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.HWServerConfig;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfTreeSkill;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.content.AlphaBadgeEquipment;
import com.howlingwerewolf.network.ModNetwork;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class WerewolfSurvivalRules {
    private static final int TOTEM_XP_INTERVAL_TICKS = 20 * 60;

    private static final Map<UUID, FoodSnapshot> FOOD_SNAPSHOTS = new HashMap<>();
    private static final Map<UUID, Float> LAST_EXHAUSTION = new HashMap<>();

    private static final Map<UUID, SafeGround> SAFE_GROUND = new HashMap<>();
    private static final Set<UUID> VOID_RETURNS = new HashSet<>();
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private record SafeGround(ResourceKey<Level> dimension, Vec3 position) {}

    /** Moves a badge-revived player out of the void: last safe ground, then respawn point, then world spawn. */
    private static void returnFromVoid(ServerPlayer player) {
        MinecraftServer server = player.server;
        SafeGround ground = SAFE_GROUND.get(player.getUUID());
        ServerLevel level = ground == null ? null : server.getLevel(ground.dimension());
        Vec3 target = level != null && standable(level, player, ground.position()) ? ground.position() : null;
        if (target == null && player.getRespawnPosition() != null
                && (level = server.getLevel(player.getRespawnDimension())) != null) {
            // keepInventory = true: a respawn anchor is not drained by a badge revival.
            var respawn = player.findRespawnPositionAndUseSpawnBlock(true, net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING);
            if (!respawn.missingRespawnBlock()) {
                level = respawn.newLevel();
                target = respawn.pos();
            }
        }
        if (target == null) {
            level = server.overworld();
            target = Vec3.atBottomCenterOf(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    level.getSharedSpawnPos()));
        }
        player.teleportTo(level, target.x, target.y, target.z, player.getYRot(), player.getXRot());
        player.resetFallDistance();
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = true;
    }

    private static boolean standable(ServerLevel level, ServerPlayer player, Vec3 position) {
        AABB box = player.getDimensions(Pose.STANDING).makeBoundingBox(position);
        return level.noCollision(player, box) && !level.noCollision(player, box.expandTowards(0.0D, -0.25D, 0.0D));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preventDeathWithBadge(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        // A preserved badge ignores damage types; a consumed one keeps the totem-like limits.
        // 不消耗徽章时不看伤害类型；消耗徽章时保持和不死图腾一致的限制。
        boolean preserve = HWConfig.PRESERVE_ALPHA_BADGE_ON_REVIVAL.get();
        if (!preserve && event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isWerewolf() || !data.isTransformed()) return;
            boolean protectedByBadge = preserve ? AlphaBadgeEquipment.hasBadge(player)
                    : AlphaBadgeEquipment.consumeBadge(player);
            if (!protectedByBadge) return;
            event.setCanceled(true);
            // Only a real fall below the world returns the player; void-typed attacks inside it do not.
            if (event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD)
                    && player.getY() < player.level().getMinBuildHeight()) VOID_RETURNS.add(player.getUUID());
            player.setHealth(1.0F);
            player.removeAllEffects();
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 800, 0));
            ServerLevel level = player.serverLevel();
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1.0D, player.getZ(),
                    30, 0.5D, 1.0D, 0.5D, 0.1D);
            level.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
            ModNetwork.showBadgeActivation(player);
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void livingDeathExperience(LivingDeathEvent event) {
        ServerPlayer player = event.getSource().getEntity() instanceof ServerPlayer directPlayer
                ? directPlayer
                : event.getEntity().getKillCredit() instanceof ServerPlayer creditedPlayer ? creditedPlayer : null;
        if (player == null || event.getEntity() instanceof Player
                || event.getEntity() instanceof ArmorStand) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isWerewolf() || !data.isTransformed()) return;
            // Share hunting XP's kill attribution, including claw splash, without triggering a meat-use event.
            if (player.isAlive() && !player.isSpectator() && HWServerConfig.ENABLE_INSTINCT.get()
                    && data.instinct().feralAt(player.level().getGameTime())) {
                player.getFoodData().eat(1, 0.0F);
                player.heal(2.0F);
            }
            LivingEntity target = event.getEntity();
            int mastery = data.getTreeSkillRank(WerewolfTreeSkill.HUNTING_MASTERY);
            float multiplier = mastery >= 2 ? 0.75F : mastery == 1 ? 0.60F : 0.50F;
            int amount = Math.max(1, (int)Math.ceil(target.getMaxHealth() * multiplier));
            int levels = data.addScaledExperience(amount, FullMoonService.huntingXpMultiplier(player, data));
            if (levels > 0) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.level_up",
                        data.getLevel())
                        .withStyle(ChatFormatting.GOLD));
                com.howlingwerewolf.event.WerewolfGuide.checkLastAlpha(player, data);
            }
            ModNetwork.sync(player, data);
        });
    }

    @SubscribeEvent
    public static void restrictFood(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || event.getItem().getFoodProperties(player) == null) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (data.isTransformed() && !data.hasAbility(WerewolfAbility.HARD_LIFE)
                    && !com.howlingwerewolf.content.WerewolfDiet.isAllowedMeat(event.getItem())) {
                event.setCanceled(true);
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.meat_only")
                        .withStyle(ChatFormatting.RED), true);
            }
        });
    }

    @SubscribeEvent
    public static void restrictCake(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !(player.level().getBlockState(event.getPos()).getBlock() instanceof CakeBlock)) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (data.isTransformed() && !data.hasAbility(WerewolfAbility.HARD_LIFE)) {
                event.setUseBlock(TriState.FALSE);
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.meat_only")
                        .withStyle(ChatFormatting.RED), true);
            }
        });
    }

    public static void clearTransientTracking(ServerPlayer player) {
        WerewolfFormService.clearAutomaticNightVision(player);
        UUID id = player.getUUID();
        FOOD_SNAPSHOTS.remove(id);
        LAST_EXHAUSTION.remove(id);
        SAFE_GROUND.remove(id);
        VOID_RETURNS.remove(id);
    }

    static void enforceFormEquipmentRules(ServerPlayer player, WerewolfData data) {
        boolean mayWearEquipment = data.getForm() == WerewolfForm.WEREWOLF
                && data.hasAbility(WerewolfAbility.ARMORED_INSTINCT);
        if (mayWearEquipment) return;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            player.setItemSlot(slot, ItemStack.EMPTY);
            if (!player.getInventory().add(stack)) player.drop(stack, false);
        }
    }

    static void enforceEmptyClawSlot(ServerPlayer player, int reservedSlot) {
        ItemStack stack = player.getInventory().getItem(reservedSlot);
        if (stack.isEmpty()) return;
        if (inventoryCapacityExcludingReserved(player, stack, reservedSlot) < stack.getCount()) return;
        stack.shrink(moveIntoInventoryExcludingReserved(player, stack, reservedSlot, stack.getCount()));
        if (stack.isEmpty()) player.getInventory().setItem(reservedSlot, ItemStack.EMPTY);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void preventReservedSlotPickupWhenInventoryIsFull(ItemEntityPickupEvent.Pre event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || event.canPickup().isFalse()) return;
        var item = event.getItemEntity();
        UUID target = item.getTarget();
        if (!event.canPickup().isTrue() && (item.pickupDelay != 0
                || (target != null && !target.equals(player.getUUID())))) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isTransformed() || !data.hasAbility(WerewolfAbility.EMPTY_CLAW_SLOT)) return;
            ItemStack incoming = item.getItem();
            int capacity = inventoryCapacityExcludingReserved(player, incoming, data.getClawHotbarSlot());
            if (capacity <= 0) {
                event.setCanPickup(TriState.FALSE);
            } else if (capacity < incoming.getCount()) {
                // Vanilla would use the reserved claw slot for the remainder. Pick up only
                // what the other 35 slots can hold and leave the rest in the item entity.
                event.setCanPickup(TriState.FALSE);
                ItemStack original = incoming.copy();
                int moved = moveIntoInventoryExcludingReserved(player, incoming,
                        data.getClawHotbarSlot(), capacity);
                if (moved > 0) {
                    incoming.shrink(moved);
                    EventHooks.fireItemPickupPost(item, player, original);
                    player.take(item, moved);
                    if (incoming.isEmpty()) item.discard();
                    player.awardStat(Stats.ITEM_PICKED_UP.get(original.getItem()), moved);
                    player.onItemPickup(item);
                }
            }
        });
    }

    private static int moveIntoInventoryExcludingReserved(ServerPlayer player, ItemStack incoming,
                                                           int reservedSlot, int requested) {
        int remaining = requested;
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE && remaining > 0; slot++) {
            if (slot == reservedSlot) continue;
            ItemStack existing = player.getInventory().getItem(slot);
            if (existing.isEmpty() || !ItemStack.isSameItemSameComponents(existing, incoming)) continue;
            int moved = Math.min(remaining, Math.min(existing.getMaxStackSize(),
                    player.getInventory().getMaxStackSize()) - existing.getCount());
            if (moved > 0) {
                existing.grow(moved);
                remaining -= moved;
            }
        }
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE && remaining > 0; slot++) {
            if (slot == reservedSlot || !player.getInventory().getItem(slot).isEmpty()) continue;
            int moved = Math.min(remaining, Math.min(incoming.getMaxStackSize(),
                    player.getInventory().getMaxStackSize()));
            ItemStack inserted = incoming.copy();
            inserted.setCount(moved);
            player.getInventory().setItem(slot, inserted);
            remaining -= moved;
        }
        if (remaining != requested) player.getInventory().setChanged();
        return requested - remaining;
    }

    private static int inventoryCapacityExcludingReserved(ServerPlayer player, ItemStack incoming,
                                                           int reservedSlot) {
        int capacity = 0;
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            if (slot == reservedSlot) continue;
            ItemStack existing = player.getInventory().getItem(slot);
            if (existing.isEmpty()) {
                capacity += Math.min(incoming.getMaxStackSize(), player.getInventory().getMaxStackSize());
            } else if (ItemStack.isSameItemSameComponents(existing, incoming)) {
                capacity += Math.max(0, Math.min(existing.getMaxStackSize(),
                        player.getInventory().getMaxStackSize()) - existing.getCount());
            }
            if (capacity >= incoming.getCount()) return capacity;
        }
        return capacity;
    }

    public static void beginHungerTracking(ServerPlayer player) {
        UUID id = player.getUUID();
        WerewolfData data = WerewolfApi.get(player).orElse(null);
        if (data == null || !data.isWerewolf()) {
            FOOD_SNAPSHOTS.remove(id);
            LAST_EXHAUSTION.remove(id);
            return;
        }
        FoodData food = player.getFoodData();
        float multiplier = hungerMultiplier(data);
        Float previous = LAST_EXHAUSTION.get(id);
        if (previous != null && multiplier > 1.0F) {
            float outsideTick = food.getExhaustionLevel() - previous;
            if (outsideTick > 0.0F) food.addExhaustion(outsideTick * (multiplier - 1.0F));
        }
        FOOD_SNAPSHOTS.put(id, new FoodSnapshot(food.getExhaustionLevel(),
                food.getSaturationLevel(), food.getFoodLevel(), multiplier));
    }

    public static void finishHungerTracking(ServerPlayer player) {
        UUID id = player.getUUID();
        FoodSnapshot start = FOOD_SNAPSHOTS.remove(id);
        if (start == null) {
            LAST_EXHAUSTION.remove(id);
            return;
        }
        FoodData food = player.getFoodData();
        if (start.multiplier > 1.0F) {
            float thresholdUse = Math.max(0.0F, start.saturation - food.getSaturationLevel())
                    + Math.max(0, start.food - food.getFoodLevel());
            float added = food.getExhaustionLevel() - start.exhaustion + thresholdUse * 4.0F;
            if (added > 0.0F) food.addExhaustion(added * (start.multiplier - 1.0F));
        }
        LAST_EXHAUSTION.put(id, food.getExhaustionLevel());
    }

    private static float hungerMultiplier(WerewolfData data) {
        if (!data.isTransformed()) return 1.0F;
        int rank = data.getTreeSkillRank(WerewolfTreeSkill.SATIETY);
        return 1.5F - Math.min(3, rank) * (0.5F / 3.0F);
    }

    public static void processTotemExperience(ServerPlayer player, WerewolfData data) {
        if (!data.isWerewolf() || !AlphaBadgeEquipment.hasBadge(player)) {
            data.setTotemExperienceTicks(0);
            return;
        }
        int ticks = data.getTotemExperienceTicks() + 1;
        if (ticks < TOTEM_XP_INTERVAL_TICKS) {
            data.setTotemExperienceTicks(ticks);
            return;
        }
        data.setTotemExperienceTicks(0);
        boolean gainedExperience = data.getLevel() < WerewolfData.getMaxLevel();
        int levels = data.addScaledExperience(10);
        if (gainedExperience) {
            player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.45F, 1.25F);
        }
        if (levels > 0) {
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.level_up",
                    data.getLevel())
                    .withStyle(ChatFormatting.GOLD));
            com.howlingwerewolf.event.WerewolfGuide.checkLastAlpha(player, data);
        }
        ModNetwork.sync(player, data);
    }

    private record FoodSnapshot(float exhaustion, float saturation, int food, float multiplier) {}

    public static void trackSafeGround(ServerPlayer player, WerewolfData data) {
        if (player.tickCount % 5 == 0 && data.isWerewolf() && HWConfig.PRESERVE_ALPHA_BADGE_ON_REVIVAL.get()
                && player.onGround() && !player.isPassenger() && !player.isInLava() && !player.isOnFire()) {
            SAFE_GROUND.put(player.getUUID(), new SafeGround(player.level().dimension(), player.position()));
        }
    }

    public static void processVoidReturn(ServerPlayer player) {
        if (!VOID_RETURNS.isEmpty() && VOID_RETURNS.remove(player.getUUID())) returnFromVoid(player);
    }

    private WerewolfSurvivalRules() {}
}

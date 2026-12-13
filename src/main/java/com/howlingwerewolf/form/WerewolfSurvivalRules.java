package com.howlingwerewolf.form;

import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.HWServerConfig;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfTreeSkill;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.content.AlphaBadgeEquipment;
import com.howlingwerewolf.content.ModSounds;
import com.howlingwerewolf.network.ModNetwork;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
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

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

public final class WerewolfSurvivalRules {
    private static final int TOTEM_XP_INTERVAL_TICKS = 20 * 60;

    private static final Map<UUID, FoodSnapshot> FOOD_SNAPSHOTS = new HashMap<>();
    private static final Map<UUID, Float> LAST_EXHAUSTION = new HashMap<>();

    private static final Map<UUID, SafeGround> SAFE_GROUND = new HashMap<>();
    private static final Set<UUID> VOID_RETURNS = new HashSet<>();
    private static final ThreadLocal<ReservedPickup> RESERVED_PICKUP = new ThreadLocal<>();
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private record SafeGround(ResourceKey<Level> dimension, Vec3 position) {}
    private record ReservedPickup(Inventory inventory, int slot) {}

    /** Moves a badge-revived player out of the void: last safe ground, then respawn point, then world spawn. */
    private static void returnFromVoid(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        SafeGround ground = SAFE_GROUND.get(player.getUUID());
        ServerLevel level = ground == null ? null : server.getLevel(ground.dimension());
        Vec3 target = level != null && standable(level, player, ground.position()) ? ground.position() : null;
        if (target == null && player.getRespawnConfig() != null) {
            // Do not drain a respawn anchor when a badge saves the player.
            var respawn = player.findRespawnPositionAndUseSpawnBlock(false, net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING);
            if (!respawn.missingRespawnBlock()) {
                level = respawn.newLevel();
                target = respawn.position();
            }
        }
        if (target == null) {
            level = server.overworld();
            target = Vec3.atBottomCenterOf(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    level.getRespawnData().pos()));
        }
        player.teleportTo(level, target.x, target.y, target.z, Set.of(), player.getYRot(), player.getXRot(), true);
        player.resetFallDistance();
        player.setDeltaMovement(Vec3.ZERO);
        player.syncVelocity = true;
    }

    private static boolean standable(ServerLevel level, ServerPlayer player, Vec3 position) {
        AABB box = player.getDimensions(Pose.STANDING).makeBoundingBox(position);
        return level.noCollision(player, box) && !level.noCollision(player, box.expandTowards(0.0D, -0.25D, 0.0D));
    }

    public static boolean preventDeathWithBadge(LivingEntity entity, DamageSource source) {
        if (!(entity instanceof ServerPlayer player)) return false;
        boolean preserve = HWConfig.PRESERVE_ALPHA_BADGE_ON_REVIVAL.get();
        if (!preserve && source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        WerewolfData data = WerewolfApi.get(player).orElse(null);
        if (data == null || !data.isWerewolf() || !data.isTransformed()) return false;
        boolean protectedByBadge = preserve ? AlphaBadgeEquipment.hasBadge(player)
                : AlphaBadgeEquipment.consumeBadge(player);
        if (!protectedByBadge) return false;

        // Only an actual fall below the world needs a teleport back to safe ground.
        if (source.is(DamageTypes.FELL_OUT_OF_WORLD)
                && player.getY() < player.level().getMinY()) VOID_RETURNS.add(player.getUUID());
        player.setHealth(1.0F);
        player.removeAllEffects();
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 800, 0));
        ServerLevel level = player.level();
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1.0D, player.getZ(),
                30, 0.5D, 1.0D, 0.5D, 0.1D);
        level.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
        ModNetwork.showBadgeActivation(player);
        return true;
    }

    public static void livingDeathExperience(LivingEntity target, DamageSource source) {
        ServerPlayer player = source.getEntity() instanceof ServerPlayer directPlayer
                ? directPlayer
                : target.getKillCredit() instanceof ServerPlayer creditedPlayer ? creditedPlayer : null;
        if (player == null || target instanceof Player
                || target instanceof ArmorStand) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isWerewolf() || !data.isTransformed()) return;
            // Share hunting XP's kill attribution, including claw splash, without triggering a meat-use event.
            if (player.isAlive() && !player.isSpectator() && HWServerConfig.ENABLE_INSTINCT.get()
                    && data.instinct().feralAt(player.level().getGameTime())) {
                player.getFoodData().eat(1, 0.0F);
                player.heal(2.0F);
            }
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

    public static boolean restrictFood(LivingEntity entity, ItemStack item) {
        return entity instanceof ServerPlayer player && item.has(DataComponents.FOOD)
                && !com.howlingwerewolf.content.WerewolfDiet.isAllowedMeat(item) && restrictDiet(player);
    }

    public static boolean restrictCake(Player user, BlockPos pos) {
        return user instanceof ServerPlayer player
                && player.level().getBlockState(pos).getBlock() instanceof CakeBlock && restrictDiet(player);
    }

    private static boolean restrictDiet(ServerPlayer player) {
        WerewolfData data = WerewolfApi.get(player).orElse(null);
        if (data == null || !data.isTransformed() || data.hasAbility(WerewolfAbility.HARD_LIFE)) return false;
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.meat_only")
                .withStyle(ChatFormatting.RED), true);
        return true;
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
            if (!player.getInventory().add(stack)) player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
    }

    static void enforceEmptyClawSlot(ServerPlayer player, int reservedSlot) {
        ItemStack stack = player.getInventory().getItem(reservedSlot);
        if (stack.isEmpty()) return;
        if (inventoryCapacityExcludingReserved(player, stack, reservedSlot) < stack.getCount()) return;
        stack.shrink(moveIntoInventoryExcludingReserved(player, stack, reservedSlot, stack.getCount()));
        if (stack.isEmpty()) player.getInventory().setItem(reservedSlot, ItemStack.EMPTY);
    }

    public static boolean addPickup(Inventory inventory, ItemStack incoming, Predicate<ItemStack> add) {
        if (!(inventory.player instanceof ServerPlayer player)) return add.test(incoming);
        WerewolfData data = WerewolfApi.get(player).orElse(null);
        if (data == null || !data.isTransformed() || !data.hasAbility(WerewolfAbility.EMPTY_CLAW_SLOT)) {
            return add.test(incoming);
        }
        int slot = data.getClawHotbarSlot();
        int capacity = inventoryCapacityExcludingReserved(player, incoming, slot);
        if (capacity <= 0) return false;

        // Scope the reserved slot to this Inventory.add call. Vanilla and other mods still
        // decide whether the item is picked up. Limit the offered count even in Creative.
        int before = incoming.getCount();
        ItemStack offered = capacity < before ? incoming.copyWithCount(capacity) : incoming;
        ReservedPickup previous = RESERVED_PICKUP.get();
        RESERVED_PICKUP.set(new ReservedPickup(inventory, slot));
        try {
            boolean added = add.test(offered);
            if (offered != incoming) incoming.shrink(capacity - offered.getCount());
            return added;
        } finally {
            if (previous == null) RESERVED_PICKUP.remove();
            else RESERVED_PICKUP.set(previous);
        }
    }

    public static int unreservedFreeSlot(Inventory inventory, int candidate) {
        ReservedPickup pickup = RESERVED_PICKUP.get();
        if (pickup == null || pickup.inventory() != inventory || pickup.slot() != candidate) return candidate;
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            if (slot != candidate && inventory.getItem(slot).isEmpty()) return slot;
        }
        return -1;
    }

    public static int unreservedStackSlot(Inventory inventory, int candidate, ItemStack incoming) {
        ReservedPickup pickup = RESERVED_PICKUP.get();
        if (pickup == null || pickup.inventory() != inventory || pickup.slot() != candidate) return candidate;
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            if (slot == candidate) continue;
            ItemStack existing = inventory.getItem(slot);
            if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, incoming)
                    && existing.getCount() < Math.min(existing.getMaxStackSize(), inventory.getMaxStackSize())) {
                return slot;
            }
        }
        return -1;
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
            float outsideTick = food.exhaustionLevel - previous;
            if (outsideTick > 0.0F) food.addExhaustion(outsideTick * (multiplier - 1.0F));
        }
        FOOD_SNAPSHOTS.put(id, new FoodSnapshot(food.exhaustionLevel,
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
            float added = food.exhaustionLevel - start.exhaustion + thresholdUse * 4.0F;
            if (added > 0.0F) food.addExhaustion(added * (start.multiplier - 1.0F));
        }
        LAST_EXHAUSTION.put(id, food.exhaustionLevel);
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
            ModSounds.notifyPlayer(player, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.45F, 1.25F);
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

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.combat;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.ability.WolfSpiritRegistry;
import com.howlingwerewolf.capability.InstinctState;
import com.howlingwerewolf.entity.AlphaMinionEntity;
import com.howlingwerewolf.entity.SettlementCombat;
import com.howlingwerewolf.entity.SettlementLeaderEntity;
import com.howlingwerewolf.entity.TribeWerewolfEntity;
import com.howlingwerewolf.entity.WerewolfCompanionEntity;
import com.howlingwerewolf.network.FeralPursuitPacket;
import com.howlingwerewolf.network.ModNetwork;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.IntPredicate;

/** The server chooses a visible target and checks melee reach separately from pursuit. */
public final class FeralAttack {
    // Forge 1.20.1 initializes the game registries on first access to Registries.ENTITY_TYPE.
    private static final class Tags {
        static final TagKey<EntityType<?>> PREY = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "feral_prey"));
    }

    private static final ThreadLocal<ServerPlayer> AUTO_ATTACK = new ThreadLocal<>();

    public static void tick(ServerPlayer player, InstinctState state) {
        if (player.isSleeping() || player.isSpectator()) return;
        int previousId = state.quarryId();
        boolean refresh = player.tickCount % FeralTargeting.REFRESH_TICKS == 0;
        LivingEntity target = previousId >= 0 && player.level().getEntity(previousId) instanceof LivingEntity current
                && visibleTarget(player, current) ? current : null;
        if (target == null) {
            // Search immediately on entry or loss. Throttle empty searches, never the chase or a ready swing.
            long remaining = state.end() - player.level().getGameTime();
            if (previousId < 0 && !refresh && remaining < InstinctState.DURATION_TICKS - 1) return;
            target = nearest(player);
        }
        int id = target == null ? -1 : target.getId();
        if (previousId != id || (target != null && refresh)) {
            state.setQuarryId(id);
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new FeralPursuitPacket(id));
        }
        if (target == null || !FeralTargeting.inReach(player, target) || player.getAttackStrengthScale(0.5F) < 1) return;
        // Wait for the client to face a newly acquired target before swinging, even if it is already close.
        Vec3 aim = target.getEyePosition().subtract(player.getEyePosition());
        if (aim.lengthSqr() > 0.01 && player.getLookAngle().dot(aim.normalize()) < 0.85) return;
        attack(player, target);
    }

    private static LivingEntity nearest(ServerPlayer player) {
        var area = player.getBoundingBox().inflate(FeralTargeting.CHASE_RANGE);
        LivingEntity target = null;
        double bestDistance = Double.MAX_VALUE;
        for (LivingEntity candidate : player.level().getEntitiesOfClass(LivingEntity.class, area)) {
            double distance = player.distanceToSqr(candidate);
            if (distance >= bestDistance || !visibleTarget(player, candidate)) continue;
            target = candidate;
            bestDistance = distance;
        }
        return target;
    }

    private static boolean visibleTarget(ServerPlayer player, LivingEntity target) {
        return FeralTargeting.withinRange(player, target)
                && eligible(player, target) && !target.isInvisibleTo(player) && player.hasLineOfSight(target);
    }

    private static void attack(ServerPlayer player, LivingEntity target) {
        if (!player.getMainHandItem().isEmpty()) {
            emptyHand(player);
            // Let vanilla unequip the previous item's attributes and reset attack strength.
            // Recheck range, line of sight and the selected slot before the next swing.
            return;
        }
        ServerPlayer previous = AUTO_ATTACK.get();
        AUTO_ATTACK.set(player);
        try {
            player.attack(target);
            player.swing(InteractionHand.MAIN_HAND, true);
        } finally {
            if (previous == null) AUTO_ATTACK.remove();
            else AUTO_ATTACK.set(previous);
        }
    }

    static boolean allowsSplash(ServerPlayer player, LivingEntity target) {
        return AUTO_ATTACK.get() != player || eligible(player, target) && player.hasLineOfSight(target);
    }

    private static boolean eligible(ServerPlayer player, LivingEntity target) {
        if (target == player || !target.isAlive() || !target.isAttackable() || !player.canAttack(target)
                || player.isAlliedTo(target) || target.isSpectator()) return false;
        if (target instanceof Player || target instanceof WerewolfCompanionEntity) return false;
        if (target instanceof TribeWerewolfEntity || target instanceof SettlementLeaderEntity leader && !leader.isWarden()) {
            return ((Mob) target).getTarget() == player;
        }
        if (SettlementCombat.isHunter(target) || target instanceof AlphaMinionEntity) return true;
        if (target instanceof AbstractVillager) return false;
        if (target instanceof Wolf wolf && WolfSpiritRegistry.get(player.getServer()).contains(wolf)) return false;
        if (target instanceof TamableAnimal pet && pet.isTame() || target instanceof AbstractHorse horse && horse.isTamed()
                || target instanceof OwnableEntity owned && owned.getOwnerUUID() != null)
            return false;
        return target instanceof Enemy || target instanceof Mob mob && mob.getTarget() == player || target.getType().is(Tags.PREY);
    }

    record HandSelection(int slot, boolean dropStack) {}

    static HandSelection select(int size, IntPredicate empty) {
        for (int slot = 0; slot < size; slot++) if (empty.test(slot)) return new HandSelection(slot, false);
        return new HandSelection(1, true);
    }

    private static void emptyHand(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        var choice = select(Inventory.getSelectionSize(), index -> inventory.getItem(index).isEmpty());
        int slot = choice.slot();
        int previous = inventory.selected;
        if (choice.dropStack()) {
            inventory.selected = slot;
            ItemStack dropped = inventory.getSelected().copy();
            int before = countMatching(inventory, dropped);
            // ServerPlayer.drop checks onDroppedByPlayer and fires Forge's cancellable toss event.
            // A canceled toss may already have removed the stack or another listener may have returned it.
            if (!player.drop(true)) {
                int missing = Math.min(dropped.getCount(), before - countMatching(inventory, dropped));
                if (missing > 0 && inventory.getItem(slot).isEmpty()) {
                    inventory.setItem(slot, dropped.copyWithCount(missing));
                }
                inventory.selected = previous;
                player.containerMenu.broadcastChanges();
                return;
            }
            // drop(true) assumes a client-initiated toss and marks the emptied slot as already synced.
            player.connection.send(new ClientboundContainerSetSlotPacket(
                    ClientboundContainerSetSlotPacket.PLAYER_INVENTORY, 0, slot, inventory.getItem(slot)));
        }
        if (player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND) player.stopUsingItem();
        inventory.selected = slot;
        player.connection.send(new ClientboundSetCarriedItemPacket(slot));
        player.containerMenu.broadcastChanges();
    }

    private static int countMatching(Inventory inventory, ItemStack reference) {
        int count = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (ItemStack.isSameItemSameTags(stack, reference)) count += stack.getCount();
        }
        return count;
    }

    private FeralAttack() {}
}

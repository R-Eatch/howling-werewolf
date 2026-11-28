package com.howlingwerewolf.content;

import com.howlingwerewolf.compat.TrinketsAlphaBadge;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;

public final class AlphaBadgeEquipment {
    public static boolean hasBadge(ServerPlayer player) {
        return hotbarSlot(player.getInventory()) >= 0 || TrinketsAlphaBadge.access(player, false);
    }

    public static boolean consumeBadge(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        int slot = hotbarSlot(inventory);
        if (slot >= 0) return !inventory.removeItem(slot, 1).isEmpty();
        return TrinketsAlphaBadge.access(player, true);
    }

    private static int hotbarSlot(Inventory inventory) {
        Item badge = ModItems.ALPHA_WEREWOLF_BADGE.get();
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            if (inventory.getItem(slot).is(badge)) return slot;
        }
        return -1;
    }

    private AlphaBadgeEquipment() {}
}

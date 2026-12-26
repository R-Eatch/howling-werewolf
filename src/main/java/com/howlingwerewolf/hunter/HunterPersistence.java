/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.HowlingWerewolf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

/**
 * Vanilla player-NBT mirror for HunterData so death/dimension clones always preserve Silver-Oath state.
 */
public final class HunterPersistence {
    private static final String DATA_KEY = HowlingWerewolf.MOD_ID + "_hunter_data_v1";

    public static void save(Player player, HunterData data) {
        if (player == null || player.level().isClientSide) return;
        CompoundTag root = player.getPersistentData();
        CompoundTag persisted = root.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)
                ? root.getCompound(Player.PERSISTED_NBT_TAG)
                : new CompoundTag();
        persisted.put(DATA_KEY, data.serializeNBT());
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    public static boolean load(Player player, HunterData data) {
        CompoundTag snapshot = readSnapshot(player);
        if (snapshot == null) return false;
        data.deserializeNBT(snapshot);
        return true;
    }

    public static CompoundTag readSnapshot(Player player) {
        if (player == null) return null;
        CompoundTag root = player.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) return null;
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!persisted.contains(DATA_KEY, Tag.TAG_COMPOUND)) return null;
        return persisted.getCompound(DATA_KEY).copy();
    }

    public static void copyPersistentRoot(Player original, Player replacement) {
        CompoundTag root = original.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) return;
        replacement.getPersistentData().put(Player.PERSISTED_NBT_TAG,
                root.getCompound(Player.PERSISTED_NBT_TAG).copy());
    }

    public static boolean recoverIfFresh(Player player, HunterData data) {
        if (data.hasHunterOath()) {
            save(player, data);
            return false;
        }
        CompoundTag snapshot = readSnapshot(player);
        if (snapshot == null) return false;
        HunterData persisted = new HunterData();
        persisted.deserializeNBT(snapshot);
        if (!persisted.hasHunterOath()) return false;
        data.copyFrom(persisted);
        return true;
    }

    private HunterPersistence() {}
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.forge;

import com.howlingwerewolf.hunter.HunterAdvancements;
import com.howlingwerewolf.hunter.content.HunterBlocks;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import com.howlingwerewolf.hunter.gear.HunterGearData;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Container menu for the Silver-Oath Tempering Anvil.
 * Supports affix enhancement, Lunar Quench Dust rerolling, Tier 1+ Silver Repair Kit mending,
 * and tier ascension with rich multi-layered world VFX & audio.
 */
public final class SilverForgeMenu extends AbstractContainerMenu {
    public static final int GEAR_SLOT_X = 56;
    public static final int GEAR_SLOT_Y = 48;
    public static final int INV_X = 176;
    public static final int INV_Y = 154;
    public static final int HOTBAR_Y = 211;

    private enum ForgeFx { ENHANCE, ASCEND, REROLL, REPAIR }

    private final ContainerLevelAccess access;
    private final Player owner;
    private final DataSlot offerRevision = DataSlot.standalone();
    private final SimpleContainer gearSlot = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            SilverForgeMenu.this.onGearChanged();
        }
    };

    public SilverForgeMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, ContainerLevelAccess.NULL);
    }

    public SilverForgeMenu(int containerId, Inventory playerInventory, ContainerLevelAccess access) {
        super(HunterMenus.SILVER_FORGE.get(), containerId);
        this.access = access;
        this.owner = playerInventory.player;
        addDataSlot(offerRevision);

        addSlot(new Slot(gearSlot, 0, GEAR_SLOT_X, GEAR_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return HunterForgeRules.isForgeable(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, INV_X + col * 18, INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, INV_X + col * 18, HOTBAR_Y));
        }
    }

    public ItemStack gearStack() {
        return gearSlot.getItem(0);
    }

    public int offerRevision() {
        return offerRevision.get();
    }

    private void onGearChanged() {
        if (owner.level().isClientSide()) return;
        advanceOfferRevision();
        ItemStack stack = gearSlot.getItem(0);
        if (HunterForgeRules.isForgeable(stack)) {
            HunterForgeRules.ensurePendingChoices(stack, owner.getRandom());
        }
        broadcastChanges();
    }

    private void advanceOfferRevision() {
        // Data slots travel as signed shorts. Reserve zero for a menu without an offer.
        offerRevision.set(offerRevision.get() % Short.MAX_VALUE + 1);
    }

    /** A rejected request consumes its revision but keeps the same choices and equipment. */
    public void refreshRejectedOffer() {
        advanceOfferRevision();
        broadcastChanges();
    }

    public boolean performEnhance(ServerPlayer player, int choiceIndex) {
        ItemStack stack = gearSlot.getItem(0);
        if (!HunterForgeRules.applyEnhancement(player, stack, choiceIndex, player.getRandom())) return false;
        gearSlot.setItem(0, stack);
        broadcastChanges();
        HunterAdvancements.firstTemper(player);
        HunterGearData gd = HunterForgeRules.getData(stack);
        var kind = com.howlingwerewolf.hunter.gear.HunterGearKind.of(stack);
        if (gd.isFullyMaxed(kind)) HunterAdvancements.tier3Masterwork(player);
        playForgeFeedback(player, ForgeFx.ENHANCE);
        return true;
    }

    public boolean performAscend(ServerPlayer player) {
        ItemStack stack = gearSlot.getItem(0);
        if (!HunterForgeRules.applyAscension(player, stack, player.getRandom())) return false;
        gearSlot.setItem(0, stack);
        broadcastChanges();
        HunterAdvancements.firstAscend(player);
        int newTier = HunterForgeRules.getTier(stack);
        if (newTier >= 3) HunterAdvancements.tier3Masterwork(player);
        if (newTier >= 4) HunterAdvancements.tier4Weapon(player);
        playForgeFeedback(player, ForgeFx.ASCEND);
        return true;
    }

    public boolean performReroll(ServerPlayer player) {
        ItemStack stack = gearSlot.getItem(0);
        if (!HunterForgeRules.applyReroll(player, stack, player.getRandom())) return false;
        gearSlot.setItem(0, stack);
        broadcastChanges();
        playForgeFeedback(player, ForgeFx.REROLL);
        return true;
    }

    public boolean performRepair(ServerPlayer player) {
        ItemStack stack = gearSlot.getItem(0);
        if (!HunterForgeRules.applyRepair(player, stack)) return false;
        gearSlot.setItem(0, stack);
        broadcastChanges();
        playForgeFeedback(player, ForgeFx.REPAIR);
        return true;
    }

    private void playForgeFeedback(ServerPlayer player, ForgeFx fx) {
        HunterNetwork.Cue cue = switch (fx) {
            case ENHANCE -> HunterNetwork.Cue.FORGE_HAMMER;
            case ASCEND -> HunterNetwork.Cue.FORGE_ASCEND;
            case REROLL -> HunterNetwork.Cue.FORGE_REROLL;
            case REPAIR -> HunterNetwork.Cue.FORGE_REPAIR;
        };
        HunterNetwork.sendCue(player, cue);
        access.execute((level, pos) -> {
            if (!(level instanceof ServerLevel server)) return;
            double cx = pos.getX() + 0.5D;
            double cy = pos.getY() + 1.05D;
            double cz = pos.getZ() + 0.5D;
            switch (fx) {
                case ENHANCE -> {
                    server.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.9F, 1.15F);
                    server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.85F, 1.35F);
                    server.sendParticles(ParticleTypes.CRIT, cx, cy, cz, 18, 0.30, 0.25, 0.30, 0.12);
                    server.sendParticles(ParticleTypes.ENCHANT, cx, cy + 0.2, cz, 26, 0.45, 0.35, 0.45, 0.35);
                    for (int i = 0; i < 12; i++) {
                        double a = i * (Mth.TWO_PI / 12.0D);
                        server.sendParticles(ParticleTypes.END_ROD,
                                cx + Math.cos(a) * 0.55D, cy + 0.08D, cz + Math.sin(a) * 0.55D,
                                1, Math.cos(a) * 0.08D, 0.09D, Math.sin(a) * 0.08D, 0.04D);
                    }
                }
                case REROLL -> {
                    server.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 0.95F, 1.35F);
                    server.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 0.70F, 1.45F);
                    server.sendParticles(ParticleTypes.WITCH, cx, cy + 0.15, cz, 20, 0.35, 0.30, 0.35, 0.05);
                    for (int i = 0; i < 18; i++) {
                        double a = i * (Mth.TWO_PI / 18.0D);
                        double r = 0.45D + (i % 3) * 0.15D;
                        server.sendParticles(ParticleTypes.END_ROD,
                                cx + Math.cos(a) * r, cy + i * 0.04D, cz + Math.sin(a) * r,
                                1, 0.0D, 0.05D, 0.0D, 0.02D);
                    }
                }
                case REPAIR -> {
                    server.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.85F, 1.02F);
                    server.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.55F, 1.45F);
                    server.sendParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy, cz, 22, 0.32, 0.22, 0.32, 0.15);
                    server.sendParticles(ParticleTypes.CLOUD, cx, cy + 0.1, cz, 10, 0.25, 0.18, 0.25, 0.04);
                }
                case ASCEND -> {
                    server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.05F, 1.15F);
                    server.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.95F, 1.25F);
                    server.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.95F, 0.88F);
                    server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, cx, cy + 0.3, cz, 28, 0.45, 0.65, 0.45, 0.06);
                    for (int i = 0; i < 28; i++) {
                        double a = i * (Mth.TWO_PI / 14.0D);
                        double yOff = i * 0.08D;
                        server.sendParticles(ParticleTypes.END_ROD,
                                cx + Math.cos(a) * 0.65D, cy + yOff, cz + Math.sin(a) * 0.65D,
                                1, 0.0D, 0.06D, 0.0D, 0.02D);
                    }
                    for (int i = 0; i < 24; i++) {
                        double a = i * (Mth.TWO_PI / 24.0D);
                        server.sendParticles(ParticleTypes.ENCHANT,
                                cx + Math.cos(a) * 1.15D, cy + 0.1D, cz + Math.sin(a) * 1.15D,
                                1, Math.cos(a) * 0.1D, 0.12D, Math.sin(a) * 0.1D, 0.08D);
                    }
                }
            }
        });
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index == 0) {
            if (!moveItemStackTo(stack, 1, 37, true)) return ItemStack.EMPTY;
        } else {
            if (HunterForgeRules.isForgeable(stack)) {
                if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
            } else if (index < 28) {
                if (!moveItemStackTo(stack, 28, 37, false)) return ItemStack.EMPTY;
            } else if (!moveItemStackTo(stack, 1, 28, false)) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        access.execute((level, pos) -> clearContainer(player, gearSlot));
    }

    @Override
    public boolean stillValid(Player player) {
        return player == owner
                && com.howlingwerewolf.hunter.HunterApi.get(player)
                        .map(d -> d.hunterPathEnabled() && d.forgingEnabled()).orElse(false)
                && stillValid(access, player, HunterBlocks.SILVER_FORGE_ANVIL.get())
                && access.evaluate((level, pos) -> level.getBlockEntity(pos) instanceof SilverForgeBlockEntity anvil
                        && !anvil.isTrialActive(), true);
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        onGearChanged();
    }
}

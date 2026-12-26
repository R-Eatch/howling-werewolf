/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.gear;

import com.howlingwerewolf.content.HunterCrossbowItem;
import com.howlingwerewolf.content.ModBlocks;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterTier;
import com.howlingwerewolf.hunter.content.HunterItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

/**
 * Authoritative rules for Hunter gear enhancement (ItemStack NBT storage on Forge 1.20.1).
 */
public final class HunterForgeRules {
    public static final String GEAR_NBT_KEY = "howlingwerewolf_hunter_gear";

    public record MaterialCost(ItemLike item, int count) {
        public Item asItem() { return item.asItem(); }
    }

    public record ForgeCost(List<MaterialCost> materials, int xpLevels) {}

    public static HunterGearData getData(ItemStack stack) {
        if (HunterGearKind.of(stack) == null) return HunterGearData.EMPTY;
        CompoundTag root = stack.getTag();
        if (root == null || !root.contains(GEAR_NBT_KEY, Tag.TAG_COMPOUND)) return HunterGearData.EMPTY;
        return HunterGearData.loadNbt(root.getCompound(GEAR_NBT_KEY));
    }

    public static void setData(ItemStack stack, HunterGearData data) {
        if (stack == null || stack.isEmpty()) return;
        if (data == null || data.isEmpty()) {
            CompoundTag root = stack.getTag();
            if (root != null) {
                root.remove(GEAR_NBT_KEY);
                if (root.isEmpty()) stack.setTag(null);
            }
            return;
        }
        stack.getOrCreateTag().put(GEAR_NBT_KEY, data.saveNbt());
    }

    public static HunterGearData getArrowGearData(@Nullable AbstractArrow arrow) {
        if (arrow == null) return HunterGearData.EMPTY;
        CompoundTag pdata = arrow.getPersistentData();
        if (!pdata.contains(HunterCrossbowItem.ARROW_GEAR_TAG, Tag.TAG_COMPOUND)) return HunterGearData.EMPTY;
        return HunterGearData.loadNbt(pdata.getCompound(HunterCrossbowItem.ARROW_GEAR_TAG));
    }

    public static int getTier(ItemStack stack) {
        return getData(stack).tier();
    }

    public static int getLevel(ItemStack stack) {
        return getData(stack).level();
    }

    public static boolean isForgeable(ItemStack stack) {
        return HunterGearKind.of(stack) != null;
    }

    /** Ensures server-rolled 3-choice offers exist on the stack whenever it is eligible for tempering. */
    public static HunterGearData ensurePendingChoices(ItemStack stack, RandomSource random) {
        HunterGearKind kind = HunterGearKind.of(stack);
        if (kind == null) return HunterGearData.EMPTY;
        HunterGearData data = getData(stack);
        if (data.isMaxLevelInTier()) {
            if (!data.pendingChoices().isEmpty()) {
                data = data.withPending(List.of());
                setData(stack, data);
            }
            return data;
        }
        List<HunterAffix> eligible = eligibleAffixes(kind, data);
        if (eligible.isEmpty()) return data;
        boolean valid = !data.pendingChoices().isEmpty()
                && data.pendingChoices().size() == Math.min(3, eligible.size())
                && data.pendingChoices().stream().allMatch(eligible::contains);
        if (valid) return data;

        List<HunterAffix> rolled = rollChoices(eligible, random);
        data = data.withPending(rolled);
        setData(stack, data);
        return data;
    }

    public static List<HunterAffix> eligibleAffixes(HunterGearKind kind, HunterGearData data) {
        List<HunterAffix> out = new ArrayList<>();
        for (HunterAffix affix : HunterAffix.poolFor(kind)) {
            if (data.rank(affix) < affix.maxRanks()) out.add(affix);
        }
        return out;
    }

    public static List<HunterAffix> rollChoices(List<HunterAffix> eligible, RandomSource random) {
        List<HunterAffix> copy = new ArrayList<>(eligible);
        Random javaRand = new Random(random.nextLong());
        Collections.shuffle(copy, javaRand);
        return copy.subList(0, Math.min(3, copy.size()));
    }

    /** Thematic per-affix catalyst material paired with each tempering option. */
    public static MaterialCost catalystFor(HunterAffix affix, int tier) {
        int scale = tier >= 2 ? 2 : 1;
        return switch (affix) {
            case ARMOR -> new MaterialCost(Items.IRON_INGOT, scale);
            case TOUGHNESS -> new MaterialCost(Items.OBSIDIAN, scale);
            case WEREWOLF_DR -> new MaterialCost(Items.AMETHYST_SHARD, scale);
            case MAX_HEALTH -> new MaterialCost(Items.GLISTERING_MELON_SLICE, scale);
            case MOVE_SPEED -> new MaterialCost(Items.SUGAR, scale * 2);
            case KNOCKBACK_RESIST -> new MaterialCost(Items.CHAIN, scale);
            case ATTACK_DAMAGE -> new MaterialCost(Items.QUARTZ, scale * 2);
            case ATTACK_SPEED -> new MaterialCost(Items.REDSTONE, scale * 2);
            case SWORD_LIFESTEAL -> new MaterialCost(Items.SPIDER_EYE, scale);
            case SWORD_HELD_SPEED -> new MaterialCost(Items.FEATHER, scale * 2);
            case SWORD_CRIT -> new MaterialCost(Items.BLAZE_POWDER, scale);
            case SWORD_WEREWOLF_DMG -> new MaterialCost(Items.GLOWSTONE_DUST, scale * 2);
            case BOLT_DAMAGE -> new MaterialCost(Items.FLINT, scale * 2);
            case RELOAD_SPEED -> new MaterialCost(Items.REDSTONE, scale * 2);
            case CROSSBOW_LIFESTEAL -> new MaterialCost(Items.SPIDER_EYE, scale);
            case CROSSBOW_HELD_SPEED -> new MaterialCost(Items.FEATHER, scale * 2);
            case CROSSBOW_CRIT -> new MaterialCost(Items.BLAZE_POWDER, scale);
            case CROSSBOW_WEREWOLF_DMG -> new MaterialCost(Items.GLOWSTONE_DUST, scale * 2);
        };
    }

    /** Base enhancement cost (without affix catalyst) for compatibility & overview display. */
    public static ForgeCost enhancementCost(int tier, int currentLevel) {
        return enhancementCost(tier, currentLevel, null);
    }

    /** Material + vanilla XP level cost for enhancing a specific affix (T0: 5 steps, T1: 7 steps, T2: 8 steps). */
    public static ForgeCost enhancementCost(int tier, int currentLevel, @Nullable HunterAffix affix) {
        HunterTier ht = HunterTier.byGearTier(tier);
        int maxSteps = ht.maxEnhanceSteps();
        if (maxSteps <= 0) return new ForgeCost(List.of(), 0);
        int step = Mth.clamp(currentLevel + 1, 1, maxSteps);
        List<MaterialCost> mats = new ArrayList<>();
        switch (ht) {
            case INITIATE -> {
                mats.add(new MaterialCost(ModItems.SILVER_INGOT.get(), 1 + step));
                mats.add(new MaterialCost(ModItems.WEREWOLF_PELT.get(), Math.max(1, (step + 1) / 2)));
                mats.add(new MaterialCost(ModBlocks.WOLFSBANE.get(), 1 + step / 2));
            }
            case SILVER_HUNTER -> {
                mats.add(new MaterialCost(ModItems.SILVER_INGOT.get(), 2 + step));
                mats.add(new MaterialCost(ModItems.WEREWOLF_PELT.get(), 1 + step / 2));
                mats.add(new MaterialCost(step >= 4 ? HunterItems.WOLF_FANG.get() : ModBlocks.WOLFSBANE.get(),
                        step >= 4 ? (step >= 6 ? 2 : 1) : 2));
            }
            case MOONSLAYER -> {
                mats.add(new MaterialCost(ModItems.SILVER_INGOT.get(), 3 + step));
                mats.add(new MaterialCost(HunterItems.WOLF_FANG.get(), 1 + step / 3));
                if (step >= 4) mats.add(new MaterialCost(Items.DIAMOND, step >= 7 ? 2 : 1));
                if (step >= 6) mats.add(new MaterialCost(ModItems.MOONBANE_PEARL.get(), 1));
            }
            default -> {}
        }
        if (affix != null) {
            mats.add(catalystFor(affix, tier));
        }
        return new ForgeCost(List.copyOf(mats), ht.enhanceXpLevelCost());
    }

    /** Material + vanilla XP level cost to ascend from {@code currentTier} to {@code currentTier + 1}. */
    public static ForgeCost ascensionCost(int currentTier) {
        int next = Mth.clamp(currentTier + 1, 1, HunterTier.MAX_WEAPON_TIER);
        HunterTier target = HunterTier.byGearTier(next);
        List<MaterialCost> mats = switch (next) {
            case 1 -> List.of(
                    new MaterialCost(ModItems.SILVER_INGOT.get(), 6),
                    new MaterialCost(ModItems.WEREWOLF_PELT.get(), 4),
                    new MaterialCost(ModBlocks.WOLFSBANE.get(), 4));
            case 2 -> List.of(
                    new MaterialCost(ModItems.SILVER_INGOT.get(), 10),
                    new MaterialCost(HunterItems.WOLF_FANG.get(), 4),
                    new MaterialCost(Items.DIAMOND, 2),
                    new MaterialCost(ModItems.MOONBANE_PEARL.get(), 1));
            case 3 -> List.of(
                    new MaterialCost(ModItems.SILVER_INGOT.get(), 16),
                    new MaterialCost(HunterItems.WOLF_FANG.get(), 6),
                    new MaterialCost(Items.DIAMOND, 4),
                    new MaterialCost(ModItems.MOONBANE_PEARL.get(), 2),
                    new MaterialCost(HunterItems.ECLIPSE_SILVER_CORE.get(), 2));
            default -> List.of(
                    new MaterialCost(HunterItems.ECLIPSE_SILVER_CORE.get(), 4),
                    new MaterialCost(Items.NETHER_STAR, 1));
        };
        return new ForgeCost(mats, target.ascendXpLevelCost());
    }

    /** Pure-math count of Lunar Quench Dust needed to reroll affixes for a given temperable tier (1 / 2 / 3 for T0-T2). */
    public static int rerollDustCount(int tier) {
        return 1 + Mth.clamp(tier, 0, 2);
    }

    /** Cost to reroll the 3 pending affixes once using Lunar Quench Dust (1 / 2 / 3 by tier T0-T2). */
    public static ForgeCost rerollCost(int tier) {
        return new ForgeCost(List.of(new MaterialCost(HunterItems.LUNAR_QUENCH_DUST.get(), rerollDustCount(tier))), 0);
    }

    /** Pure-math count of Silver Repair Kits scaled by gear Tier (1-4) and damage ratio (0..1). */
    public static int repairKitCount(int tier, float damageRatio) {
        int clampedTier = Mth.clamp(tier, 1, HunterTier.MAX_WEAPON_TIER);
        float clampedRatio = Mth.clamp(damageRatio, 0.01F, 1.0F);
        return Math.max(1, (int) Math.ceil(clampedRatio * (clampedTier + 1)));
    }

    /** True when the piece is Tier 1+ Hunter gear with missing durability eligible for Anvil Repair Kit mending. */
    public static boolean canRepair(ItemStack stack) {
        return isForgeable(stack) && getTier(stack) >= 1 && stack.isDamaged() && stack.getMaxDamage() > 0;
    }

    /** Scales Silver Repair Kit + material cost dynamically by gear Tier (1-4) and damage percentage. */
    public static ForgeCost repairCost(ItemStack stack) {
        if (!canRepair(stack)) return new ForgeCost(List.of(), 0);
        int tier = Mth.clamp(getTier(stack), 1, HunterTier.MAX_WEAPON_TIER);
        float damageRatio = Mth.clamp((float) stack.getDamageValue() / Math.max(1, stack.getMaxDamage()), 0.01F, 1.0F);
        int kits = repairKitCount(tier, damageRatio);
        int ingots = Math.max(1, (int) Math.ceil(damageRatio * (tier * 2 + 1)));
        List<MaterialCost> mats = new ArrayList<>();
        mats.add(new MaterialCost(HunterItems.SILVER_REPAIR_KIT.get(), kits));
        mats.add(new MaterialCost(ModItems.SILVER_INGOT.get(), ingots));
        if (tier >= 2 && damageRatio > 0.35F) {
            mats.add(new MaterialCost(HunterItems.WOLF_FANG.get(), Math.min(3, tier - 1)));
        }
        if (tier >= 3 && damageRatio > 0.55F) {
            mats.add(new MaterialCost(Items.DIAMOND, tier >= 4 && damageRatio > 0.80F ? 2 : 1));
        }
        return new ForgeCost(List.copyOf(mats), 0);
    }

    public static int countItem(Inventory inventory, Item item) {
        int total = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack s = inventory.getItem(i);
            if (!s.isEmpty() && s.is(item)) total += s.getCount();
        }
        return total;
    }

    public static boolean canAfford(Player player, ForgeCost cost) {
        if (player.getAbilities().instabuild) return true;
        if (player.experienceLevel < cost.xpLevels()) return false;
        Inventory inv = player.getInventory();
        for (MaterialCost mat : cost.materials()) {
            if (countItem(inv, mat.asItem()) < mat.count()) return false;
        }
        return true;
    }

    public static void consumeCost(Player player, ForgeCost cost) {
        if (player.getAbilities().instabuild) return;
        if (cost.xpLevels() > 0) {
            player.giveExperienceLevels(-cost.xpLevels());
        }
        Inventory inv = player.getInventory();
        for (MaterialCost mat : cost.materials()) {
            int remaining = mat.count();
            for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
                ItemStack s = inv.getItem(i);
                if (!s.isEmpty() && s.is(mat.asItem())) {
                    int take = Math.min(remaining, s.getCount());
                    s.shrink(take);
                    remaining -= take;
                }
            }
        }
        inv.setChanged();
        player.inventoryMenu.broadcastChanges();
    }

    /** Applies one of the 3 rolled choices (index 0..2) after strict server-side validation. */
    public static boolean applyEnhancement(Player player, ItemStack stack, int choiceIndex, RandomSource random) {
        HunterGearKind kind = HunterGearKind.of(stack);
        if (kind == null) return false;
        HunterData hunter = HunterApi.get(player).orElse(null);
        if (hunter == null || !hunter.isHunter() || !hunter.forgingEnabled()) return false;
        HunterGearData data = ensurePendingChoices(stack, random);
        if (data.isMaxLevelInTier()) return false;
        if (!hunter.canUseEquipmentTier(data.tier())) return false;
        if (choiceIndex < 0 || choiceIndex >= data.pendingChoices().size()) return false;

        HunterAffix chosen = data.pendingChoices().get(choiceIndex);
        ForgeCost cost = enhancementCost(data.tier(), data.level(), chosen);
        if (!canAfford(player, cost)) return false;

        consumeCost(player, cost);

        HunterGearData interim = data.withEnhancement(chosen, List.of());
        List<HunterAffix> nextChoices = interim.isMaxLevelInTier()
                ? List.of()
                : rollChoices(eligibleAffixes(kind, interim), random);
        HunterGearData updated = interim.withPending(nextChoices);
        setData(stack, updated);
        syncDurabilityForTier(stack, updated.tier(), false);
        return true;
    }

    /** Rerolls the 3 pending affixes once by consuming Lunar Quench Dust scaled by tier (T0-T2). */
    public static boolean applyReroll(Player player, ItemStack stack, RandomSource random) {
        HunterGearKind kind = HunterGearKind.of(stack);
        if (kind == null) return false;
        HunterData hunter = HunterApi.get(player).orElse(null);
        if (hunter == null || !hunter.isHunter() || !hunter.forgingEnabled()) return false;
        HunterGearData data = ensurePendingChoices(stack, random);
        if (data.isMaxLevelInTier() || !hunter.canUseEquipmentTier(data.tier())) return false;
        List<HunterAffix> eligible = eligibleAffixes(kind, data);
        if (eligible.size() <= 3) return false;

        ForgeCost cost = rerollCost(data.tier());
        if (!canAfford(player, cost)) return false;

        List<HunterAffix> previous = data.pendingChoices();
        List<HunterAffix> fresh = rollChoices(eligible, random);
        if (eligible.size() > 3) {
            var prevSet = new HashSet<>(previous);
            for (int tries = 0; tries < 8 && prevSet.equals(new HashSet<>(fresh)); tries++) {
                fresh = rollChoices(eligible, random);
            }
        }
        consumeCost(player, cost);
        setData(stack, data.withPending(fresh));
        return true;
    }

    /** Repairs a damaged Tier 1+ Hunter piece to full durability using Silver Repair Kits & materials. */
    public static boolean applyRepair(Player player, ItemStack stack) {
        if (!canRepair(stack)) return false;
        HunterData hunter = HunterApi.get(player).orElse(null);
        if (hunter == null || !hunter.isHunter() || !hunter.forgingEnabled()) return false;
        int tier = getTier(stack);
        if (!hunter.canUseEquipmentTier(tier)) return false;

        ForgeCost cost = repairCost(stack);
        if (!canAfford(player, cost)) return false;

        consumeCost(player, cost);
        stack.setDamageValue(0);
        return true;
    }

    /**
     * Ascends a maxed piece to the next tier:
     * - Armor: 0->1, 1->2, 2->3
     * - Weapons: 0->1, 1->2, 2->3, and 3->4 (once the Hunter Alpha Trial is defeated)
     */
    public static boolean applyAscension(Player player, ItemStack stack, RandomSource random) {
        HunterGearKind kind = HunterGearKind.of(stack);
        if (kind == null) return false;
        HunterData hunter = HunterApi.get(player).orElse(null);
        if (hunter == null || !hunter.isHunter() || !hunter.forgingEnabled()) return false;
        HunterGearData data = getData(stack);
        if (!data.canAscend(kind)) return false;
        int nextTier = data.tier() + 1;
        if (!hunter.canAscendEquipmentTo(nextTier, kind)) return false;

        ForgeCost cost = ascensionCost(data.tier());
        if (!canAfford(player, cost)) return false;

        consumeCost(player, cost);
        List<HunterAffix> nextChoices = HunterTier.maxEnhanceForTier(nextTier) > 0
                ? rollChoices(eligibleAffixes(kind, data), random)
                : List.of();
        HunterGearData ascended = data.ascended(nextChoices);
        setData(stack, ascended);
        syncDurabilityForTier(stack, nextTier, true);
        return true;
    }

    /** Clamps or repairs item durability after tier changes (max durability itself is dynamic via IForgeItem#getMaxDamage). */
    public static void syncDurabilityForTier(ItemStack stack, int tier, boolean fullRepair) {
        int targetMax = maxDurabilityFor(stack, tier);
        if (targetMax <= 0) return;
        if (fullRepair) {
            stack.setDamageValue(0);
        } else if (stack.getDamageValue() >= targetMax) {
            stack.setDamageValue(Math.max(0, targetMax - 1));
        }
    }

    public static int maxDurabilityFor(ItemStack stack, int tier) {
        HunterGearKind kind = HunterGearKind.of(stack);
        if (kind == null) return 0;
        HunterTier ht = HunterTier.byGearTier(tier);
        return switch (kind) {
            case SWORD -> ht.swordDurability();
            case CROSSBOW -> ht.crossbowDurability();
            case ARMOR -> {
                ArmorItem.Type type = HunterGearKind.armorType(stack);
                yield type == null ? 0 : ht.armorDurabilityForSlot(type);
            }
        };
    }

    /** Computes dynamic crossbow charge duration in ticks, clamped >= 8 ticks before Quick Charge enchantments. */
    public static int crossbowChargeTicks(ItemStack stack) {
        if (!HunterApi.isPathEnabledOnCurrentSide()) {
            return HunterTier.INITIATE.crossbowChargeTicks();
        }
        HunterGearData data = getData(stack);
        int base = data.hunterTier().crossbowChargeTicks();
        int reduced = (int) Math.round(data.stat(HunterAffix.RELOAD_SPEED));
        return Math.max(8, base - reduced);
    }

    private HunterForgeRules() {}
}

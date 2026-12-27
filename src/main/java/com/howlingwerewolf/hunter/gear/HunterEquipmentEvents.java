/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.gear;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterTier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;

/**
 * Authoritative equipment rules for Silver-Oath Hunter gear:
 * - Dynamic armor & sword base/affix attributes via ItemStack#forEachModifier (held speed & weapon speed are enforced
 *   per-player so unqualified users/werewolves can never siphon movement or attack speed from Tier 1-4 weapons)
 * - Zero-tick armor tier enforcement on ServerEntityEvents.EQUIPMENT_CHANGE + periodic safety check
 * - Tier 3 full-set Moon-Hunter's Will buff on Overworld full moons
 * - Rich tier, star, requirement, and affix tooltips
 */
public final class HunterEquipmentEvents {
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final Identifier HELD_SPEED_MOD = id("player_held_speed");
    private static final Identifier HELD_ATK_SPEED_MOD = id("player_held_atk_speed");
    private static final Identifier UNQUALIFIED_ATK_MOD = id("player_unqualified_atk");
    private static final Map<ServerPlayer, Long> LAST_REJECT_NOTICE = new WeakHashMap<>();

    public static void appendGearModifiers(ItemStack stack, EquipmentSlot slot,
                                           BiConsumer<Holder<Attribute>, AttributeModifier> action) {
        appendGearModifiersInternal(stack, slot, null, action);
    }

    public static void appendGearModifiers(ItemStack stack, EquipmentSlotGroup group,
                                           BiConsumer<Holder<Attribute>, AttributeModifier> action) {
        appendGearModifiersInternal(stack, null, group, action);
    }

    private static void appendGearModifiersInternal(ItemStack stack, @Nullable EquipmentSlot slotFilter,
                                                    @Nullable EquipmentSlotGroup groupFilter,
                                                    BiConsumer<Holder<Attribute>, AttributeModifier> action) {
        if (!HunterApi.isPathEnabledOnCurrentSide()) return;
        HunterGearKind kind = HunterGearKind.of(stack);
        if (kind == null) return;
        HunterGearData data = HunterForgeRules.getData(stack);
        if (data.tier() == 0 && data.affixes().isEmpty()) return;

        HunterTier ht = data.hunterTier();
        switch (kind) {
            case SWORD -> {
                if (!matchesGroup(EquipmentSlotGroup.MAINHAND, slotFilter, groupFilter)) return;
                double extraDmg = (ht.swordBaseDamage() - HunterTier.INITIATE.swordBaseDamage()) + data.stat(HunterAffix.ATTACK_DAMAGE);
                if (extraDmg > 0.001D) {
                    action.accept(Attributes.ATTACK_DAMAGE,
                            new AttributeModifier(id("sword_tier_damage"), extraDmg, AttributeModifier.Operation.ADD_VALUE));
                }
                // Tier 0 attack speed is usable by anyone; higher-tier attack speed & held speed are player-validated.
                if (data.tier() == 0) {
                    double extraSpd = data.stat(HunterAffix.ATTACK_SPEED);
                    if (extraSpd > 0.001D) {
                        action.accept(Attributes.ATTACK_SPEED,
                                new AttributeModifier(id("sword_tier_speed"), extraSpd, AttributeModifier.Operation.ADD_VALUE));
                    }
                }
            }
            case CROSSBOW -> {
                // Held movement speed is applied authoritatively per-player after tier verification.
            }
            case ARMOR -> {
                ArmorType type = HunterGearKind.armorType(stack);
                if (type == null) return;
                EquipmentSlotGroup group = EquipmentSlotGroup.bySlot(type.getSlot());
                if (!matchesGroup(group, slotFilter, groupFilter)) return;
                String slotName = type.getName();

                double extraArmor = (ht.armorDefenseForSlot(type) - HunterTier.INITIATE.armorDefenseForSlot(type))
                        + data.stat(HunterAffix.ARMOR);
                if (extraArmor > 0.001D) {
                    action.accept(Attributes.ARMOR,
                            new AttributeModifier(id("armor_bonus_" + slotName), extraArmor, AttributeModifier.Operation.ADD_VALUE));
                }
                double toughness = ht.armorToughnessPerPiece() + data.stat(HunterAffix.TOUGHNESS);
                if (toughness > 0.001D) {
                    action.accept(Attributes.ARMOR_TOUGHNESS,
                            new AttributeModifier(id("toughness_bonus_" + slotName), toughness, AttributeModifier.Operation.ADD_VALUE));
                }
                double health = data.stat(HunterAffix.MAX_HEALTH);
                if (health > 0.001D) {
                    action.accept(Attributes.MAX_HEALTH,
                            new AttributeModifier(id("health_bonus_" + slotName), health, AttributeModifier.Operation.ADD_VALUE));
                }
                double move = data.stat(HunterAffix.MOVE_SPEED);
                if (move > 0.001D) {
                    action.accept(Attributes.MOVEMENT_SPEED,
                            new AttributeModifier(id("speed_bonus_" + slotName), move, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                }
                double kb = data.stat(HunterAffix.KNOCKBACK_RESIST);
                if (kb > 0.001D) {
                    action.accept(Attributes.KNOCKBACK_RESISTANCE,
                            new AttributeModifier(id("kb_bonus_" + slotName), kb, AttributeModifier.Operation.ADD_VALUE));
                }
            }
        }
    }

    private static boolean matchesGroup(EquipmentSlotGroup target, @Nullable EquipmentSlot slotFilter,
                                        @Nullable EquipmentSlotGroup groupFilter) {
        if (slotFilter != null) return target.test(slotFilter);
        return target == groupFilter;
    }

    /** Zero-tick armor rejection and immediate held-weapon modifier sync on any equipment change. */
    public static void onEquipmentChange(LivingEntity entity, EquipmentSlot slot) {
        if (!(entity instanceof ServerPlayer player)) return;
        if (slot.isArmor()) {
            ejectUnqualifiedArmorSlot(player, slot, HunterApi.get(player).orElse(null));
        } else if (slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND) {
            syncHeldWeaponModifiers(player, HunterApi.get(player).orElse(null));
        }
    }

    public static void enforceArmorTierAndSetBonus(ServerPlayer player) {
        HunterData hunter = HunterApi.get(player).orElse(null);
        syncHeldWeaponModifiers(player, hunter);
        if (player.tickCount % 5 != 0) return;

        int tier3Pieces = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (ejectUnqualifiedArmorSlot(player, slot, hunter)) continue;
            ItemStack piece = player.getItemBySlot(slot);
            if (HunterGearKind.of(piece) == HunterGearKind.ARMOR && HunterForgeRules.getTier(piece) >= HunterTier.MAX_TIER) {
                tier3Pieces++;
            }
        }

        // Tier 3 full-set bonus: Moon-Hunter's Will on Overworld full moons + immunity to weakness/poison.
        if (tier3Pieces == 4 && hunter != null && hunter.isHunter() && hunter.getTierLevel() >= HunterTier.MAX_TIER) {
            player.removeEffect(MobEffects.WEAKNESS);
            player.removeEffect(MobEffects.POISON);
            if (isOverworldFullMoonNight(player.level())) {
                player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 60, 0, true, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 0, true, false, true));
            }
        }
    }

    private static boolean ejectUnqualifiedArmorSlot(ServerPlayer player, EquipmentSlot slot, HunterData hunter) {
        ItemStack piece = player.getItemBySlot(slot);
        if (HunterGearKind.of(piece) != HunterGearKind.ARMOR) return false;
        int reqTier = HunterForgeRules.getTier(piece);
        if (reqTier <= 0 || (hunter != null && hunter.canUseEquipmentTier(reqTier))) return false;
        if (!player.getAbilities().instabuild) {
            ItemStack removed = piece.copy();
            player.setItemSlot(slot, ItemStack.EMPTY);
            if (!player.getInventory().add(removed)) {
                player.drop(removed, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
            stripSlotArmorModifiers(player, slot);
            notifyTierBlocked(player, reqTier);
        }
        return true;
    }

    /** Scrubs stale hunter_gear_* attribute modifiers and re-applies live config modifiers on hot-reload. */
    public static void refreshEquippedGearAttributes(ServerPlayer player) {
        if (player == null) return;
        removeModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), id("sword_tier_damage"));
        removeModifier(player.getAttribute(Attributes.ATTACK_SPEED), id("sword_tier_speed"));
        removeModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), UNQUALIFIED_ATK_MOD);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), HELD_SPEED_MOD);
        removeModifier(player.getAttribute(Attributes.ATTACK_SPEED), HELD_ATK_SPEED_MOD);
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            stripSlotArmorModifiers(player, slot);
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty() || HunterGearKind.of(stack) == null) continue;
            stack.forEachModifier(slot, (attr, mod) -> {
                if (mod.id().getNamespace().equals(HowlingWerewolf.MOD_ID)
                        && mod.id().getPath().startsWith("hunter_gear_")) {
                    AttributeInstance inst = player.getAttribute(attr);
                    if (inst != null) {
                        inst.removeModifier(mod.id());
                        inst.addTransientModifier(mod);
                    }
                }
            });
        }
        syncHeldWeaponModifiers(player, HunterApi.get(player).orElse(null));
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    private static void stripSlotArmorModifiers(ServerPlayer player, EquipmentSlot slot) {
        String slotName = switch (slot) {
            case HEAD -> ArmorType.HELMET.getName();
            case CHEST -> ArmorType.CHESTPLATE.getName();
            case LEGS -> ArmorType.LEGGINGS.getName();
            case FEET -> ArmorType.BOOTS.getName();
            default -> null;
        };
        if (slotName == null) return;
        removeModifier(player.getAttribute(Attributes.ARMOR), id("armor_bonus_" + slotName));
        removeModifier(player.getAttribute(Attributes.ARMOR_TOUGHNESS), id("toughness_bonus_" + slotName));
        removeModifier(player.getAttribute(Attributes.MAX_HEALTH), id("health_bonus_" + slotName));
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), id("speed_bonus_" + slotName));
        removeModifier(player.getAttribute(Attributes.KNOCKBACK_RESISTANCE), id("kb_bonus_" + slotName));
    }

    private static void removeModifier(AttributeInstance inst, Identifier key) {
        if (inst != null && inst.getModifier(key) != null) {
            inst.removeModifier(key);
        }
    }

    private static void syncHeldWeaponModifiers(ServerPlayer player, HunterData hunter) {
        ItemStack main = player.getMainHandItem();
        HunterGearKind kind = HunterGearKind.of(main);
        double desiredSpeed = 0.0D;
        double desiredAtkSpeed = 0.0D;
        double unqualifiedAtkPenalty = 0.0D;

        if ((kind == HunterGearKind.SWORD || kind == HunterGearKind.CROSSBOW)
                && com.howlingwerewolf.HWConfig.isHunterPathEnabled()) {
            HunterGearData data = HunterForgeRules.getData(main);
            boolean allowed = data.tier() == 0 || (hunter != null && hunter.canUseEquipmentTier(data.tier()));
            if (allowed) {
                if (kind == HunterGearKind.SWORD) {
                    desiredSpeed = data.hunterTier().weaponInnateHeldSpeed() + data.stat(HunterAffix.SWORD_HELD_SPEED);
                    if (data.tier() > 0) {
                        desiredAtkSpeed = (data.hunterTier().swordAttackSpeed() - HunterTier.INITIATE.swordAttackSpeed())
                                + data.stat(HunterAffix.ATTACK_SPEED);
                    }
                } else {
                    desiredSpeed = data.hunterTier().weaponInnateHeldSpeed() + data.stat(HunterAffix.CROSSBOW_HELD_SPEED);
                }
            } else if (kind == HunterGearKind.SWORD && data.tier() > 0) {
                // Cancel baked sword ATTACK_DAMAGE bonus so unqualified holders / Beast Werewolves cannot siphon it.
                double extraDmg = (data.hunterTier().swordBaseDamage() - HunterTier.INITIATE.swordBaseDamage())
                        + data.stat(HunterAffix.ATTACK_DAMAGE);
                if (extraDmg > 0.001D) {
                    unqualifiedAtkPenalty = -extraDmg;
                }
            }
        }

        updateTransientModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), HELD_SPEED_MOD,
                desiredSpeed, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        updateTransientModifier(player.getAttribute(Attributes.ATTACK_SPEED), HELD_ATK_SPEED_MOD,
                desiredAtkSpeed, AttributeModifier.Operation.ADD_VALUE);
        updateSignedTransientModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), UNQUALIFIED_ATK_MOD,
                unqualifiedAtkPenalty, AttributeModifier.Operation.ADD_VALUE);
    }

    private static void updateSignedTransientModifier(AttributeInstance inst, Identifier key,
                                                      double value, AttributeModifier.Operation op) {
        if (inst == null) return;
        AttributeModifier existing = inst.getModifier(key);
        if (Math.abs(value) <= 0.0001D) {
            if (existing != null) inst.removeModifier(key);
            return;
        }
        if (existing != null && Math.abs(existing.amount() - value) < 1e-5 && existing.operation() == op) return;
        inst.removeModifier(key);
        inst.addTransientModifier(new AttributeModifier(key, value, op));
    }

    private static void updateTransientModifier(AttributeInstance inst, Identifier key,
                                                double value, AttributeModifier.Operation op) {
        if (inst == null) return;
        AttributeModifier existing = inst.getModifier(key);
        if (value <= 0.0001D) {
            if (existing != null) inst.removeModifier(key);
            return;
        }
        if (existing != null && Math.abs(existing.amount() - value) < 1e-5 && existing.operation() == op) return;
        inst.removeModifier(key);
        inst.addTransientModifier(new AttributeModifier(key, value, op));
    }

    public static void notifyTierBlocked(ServerPlayer player, int requiredTier) {
        long now = player.level().getGameTime();
        Long last = LAST_REJECT_NOTICE.get(player);
        if (last != null && now >= last && now - last < 40) return;
        LAST_REJECT_NOTICE.put(player, now);
        if (requiredTier >= HunterTier.MAX_WEAPON_TIER) {
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.gear_tier4_required")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.gear_tier_required",
                requiredTier, Component.translatable(HunterTier.byLevel(requiredTier).translationKey()))
                .withStyle(ChatFormatting.RED));
    }

    public static boolean isOverworldFullMoonNight(Level level) {
        if (level.dimension() != Level.OVERWORLD) return false;
        long timeOfDay = level.getOverworldClockTime() % 24000L;
        return level.environmentAttributes().getDimensionValue(net.minecraft.world.attribute.EnvironmentAttributes.MOON_PHASE) == net.minecraft.world.level.MoonPhase.FULL_MOON && timeOfDay >= 13000L && timeOfDay < 23000L;
    }

    public static boolean wearsFullTier3Set(Player player) {
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack piece = player.getItemBySlot(slot);
            if (HunterGearKind.of(piece) != HunterGearKind.ARMOR || HunterForgeRules.getTier(piece) < HunterTier.MAX_TIER) {
                return false;
            }
        }
        return true;
    }

    public static void appendGearTooltip(ItemStack stack, @Nullable Player viewer, List<Component> tooltip) {
        HunterGearKind kind = HunterGearKind.of(stack);
        if (kind == null) return;
        HunterGearData data = HunterForgeRules.getData(stack);

        int maxInTier = data.maxLevelInTier();
        String progressStr;
        if (maxInTier > 0) {
            StringBuilder stars = new StringBuilder();
            for (int i = 0; i < maxInTier; i++) {
                stars.append(i < data.level() ? "\u2605" : "\u2606");
            }
            progressStr = stars.toString();
        } else if (data.tier() >= HunterTier.MAX_WEAPON_TIER) {
            progressStr = "\u2726 MAX \u2726";
        } else {
            progressStr = "\u2726";
        }
        ChatFormatting tierColor = switch (data.tier()) {
            case 1 -> ChatFormatting.AQUA;
            case 2 -> ChatFormatting.LIGHT_PURPLE;
            case 3 -> ChatFormatting.GOLD;
            case 4 -> ChatFormatting.RED;
            default -> ChatFormatting.GRAY;
        };
        tooltip.add(Component.translatable("tooltip.howlingwerewolf.hunter_gear.header",
                data.tier(), Component.translatable(data.hunterTier().translationKey()), progressStr)
                .withStyle(tierColor));

        if (data.tier() >= HunterTier.MAX_WEAPON_TIER) {
            HunterData viewerData = viewer != null ? HunterApi.get(viewer).orElse(null) : null;
            boolean allowed = viewer != null && HunterApi.canUseEquipmentTier(viewer, data.tier());
            tooltip.add(Component.translatable("tooltip.howlingwerewolf.hunter_gear.requires_alpha")
                    .withStyle(allowed ? ChatFormatting.GREEN : ChatFormatting.RED));
            tooltip.add(Component.translatable("tooltip.howlingwerewolf.hunter_gear.tier4_innate",
                    Math.round(data.hunterTier().weaponInnateHeldSpeed() * 100),
                    Math.round(data.hunterTier().weaponInnateLifesteal() * 100))
                    .withStyle(ChatFormatting.GOLD));
            if (kind == HunterGearKind.SWORD) {
                boolean blockEnabled = viewerData != null ? viewerData.tier4SwordBlockEnabled() : HunterApi.isTier4BlockEnabledOnCurrentSide();
                boolean voidEnabled = viewerData != null ? viewerData.tier4SwordVoidEnabled() : HunterApi.isTier4VoidEnabledOnCurrentSide();
                if (blockEnabled) {
                    tooltip.add(Component.translatable("tooltip.howlingwerewolf.hunter_gear.tier4_sword_guard")
                            .withStyle(ChatFormatting.AQUA));
                }
                if (voidEnabled) {
                    tooltip.add(Component.translatable("tooltip.howlingwerewolf.hunter_gear.tier4_sword_void")
                            .withStyle(ChatFormatting.LIGHT_PURPLE));
                }
            }
        } else if (data.tier() > 0) {
            boolean allowed = viewer != null && HunterApi.canUseEquipmentTier(viewer, data.tier());
            tooltip.add(Component.translatable("tooltip.howlingwerewolf.hunter_gear.requires",
                    data.tier(), Component.translatable(data.hunterTier().translationKey()))
                    .withStyle(allowed ? ChatFormatting.GREEN : ChatFormatting.RED));
        }

        if (!data.affixes().isEmpty()) {
            for (var entry : data.affixes().entrySet()) {
                tooltip.add(Component.literal("  ")
                        .append(entry.getKey().displayName())
                        .append(" ")
                        .append(entry.getKey().formatValue(entry.getValue()))
                        .withStyle(ChatFormatting.DARK_AQUA));
            }
        }
        if (kind == HunterGearKind.ARMOR && data.tier() >= HunterTier.MAX_TIER) {
            tooltip.add(Component.translatable("tooltip.howlingwerewolf.hunter_gear.tier3_set_bonus")
                    .withStyle(ChatFormatting.GOLD));
        }
    }

    public static void onServerStopping() {
        LAST_REJECT_NOTICE.clear();
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "hunter_gear_" + path);
    }

    private HunterEquipmentEvents() {}
}

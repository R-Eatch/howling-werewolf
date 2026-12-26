/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.gear;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterTier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.ItemAttributeModifierEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Authoritative equipment rules for Silver-Oath Hunter gear on Forge 1.20.1.
 */
@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HunterEquipmentEvents {
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final String MOD_PREFIX = "howlingwerewolf:hunter_gear_";
    private static final UUID HELD_SPEED_MOD = modUuid("player_held_speed");
    private static final UUID HELD_ATK_SPEED_MOD = modUuid("player_held_atk_speed");
    private static final UUID UNQUALIFIED_ATK_MOD = modUuid("player_unqualified_atk");
    private static final Map<ServerPlayer, Long> LAST_REJECT_NOTICE = new WeakHashMap<>();

    @SubscribeEvent
    public static void applyGearAttributes(ItemAttributeModifierEvent event) {
        if (!HunterApi.isPathEnabledOnCurrentSide()) return;
        ItemStack stack = event.getItemStack();
        HunterGearKind kind = HunterGearKind.of(stack);
        if (kind == null) return;
        HunterGearData data = HunterForgeRules.getData(stack);
        if (data.tier() == 0 && data.affixes().isEmpty()) return;

        EquipmentSlot slot = event.getSlotType();
        HunterTier ht = data.hunterTier();
        switch (kind) {
            case SWORD -> {
                if (slot != EquipmentSlot.MAINHAND) return;
                double extraDmg = (ht.swordBaseDamage() - HunterTier.INITIATE.swordBaseDamage()) + data.stat(HunterAffix.ATTACK_DAMAGE);
                if (extraDmg > 0.001D) {
                    event.addModifier(Attributes.ATTACK_DAMAGE,
                            new AttributeModifier(modUuid("sword_tier_damage"), MOD_PREFIX + "sword_tier_damage",
                                    extraDmg, AttributeModifier.Operation.ADDITION));
                }
                if (data.tier() == 0) {
                    double extraSpd = data.stat(HunterAffix.ATTACK_SPEED);
                    if (extraSpd > 0.001D) {
                        event.addModifier(Attributes.ATTACK_SPEED,
                                new AttributeModifier(modUuid("sword_tier_speed"), MOD_PREFIX + "sword_tier_speed",
                                        extraSpd, AttributeModifier.Operation.ADDITION));
                    }
                }
            }
            case CROSSBOW -> {
                // Held movement speed is applied authoritatively per-player after tier verification.
            }
            case ARMOR -> {
                ArmorItem.Type type = HunterGearKind.armorType(stack);
                if (type == null || slot != type.getSlot()) return;
                String slotName = type.getName();

                double extraArmor = (ht.armorDefenseForSlot(type) - HunterTier.INITIATE.armorDefenseForSlot(type))
                        + data.stat(HunterAffix.ARMOR);
                if (extraArmor > 0.001D) {
                    event.addModifier(Attributes.ARMOR,
                            new AttributeModifier(modUuid("armor_bonus_" + slotName), MOD_PREFIX + "armor_bonus_" + slotName,
                                    extraArmor, AttributeModifier.Operation.ADDITION));
                }
                double toughness = ht.armorToughnessPerPiece() + data.stat(HunterAffix.TOUGHNESS);
                if (toughness > 0.001D) {
                    event.addModifier(Attributes.ARMOR_TOUGHNESS,
                            new AttributeModifier(modUuid("toughness_bonus_" + slotName), MOD_PREFIX + "toughness_bonus_" + slotName,
                                    toughness, AttributeModifier.Operation.ADDITION));
                }
                double health = data.stat(HunterAffix.MAX_HEALTH);
                if (health > 0.001D) {
                    event.addModifier(Attributes.MAX_HEALTH,
                            new AttributeModifier(modUuid("health_bonus_" + slotName), MOD_PREFIX + "health_bonus_" + slotName,
                                    health, AttributeModifier.Operation.ADDITION));
                }
                double move = data.stat(HunterAffix.MOVE_SPEED);
                if (move > 0.001D) {
                    event.addModifier(Attributes.MOVEMENT_SPEED,
                            new AttributeModifier(modUuid("speed_bonus_" + slotName), MOD_PREFIX + "speed_bonus_" + slotName,
                                    move, AttributeModifier.Operation.MULTIPLY_BASE));
                }
                double kb = data.stat(HunterAffix.KNOCKBACK_RESIST);
                if (kb > 0.001D) {
                    event.addModifier(Attributes.KNOCKBACK_RESISTANCE,
                            new AttributeModifier(modUuid("kb_bonus_" + slotName), MOD_PREFIX + "kb_bonus_" + slotName,
                                    kb, AttributeModifier.Operation.ADDITION));
                }
            }
        }
    }

    /** Zero-tick armor rejection and immediate held-weapon modifier sync on any equipment change. */
    @SubscribeEvent
    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        EquipmentSlot slot = event.getSlot();
        if (slot.getType() == EquipmentSlot.Type.ARMOR) {
            ejectUnqualifiedArmorSlot(player, slot, HunterApi.get(player).orElse(null));
        } else if (slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND) {
            syncHeldWeaponModifiers(player, HunterApi.get(player).orElse(null));
        }
    }

    @SubscribeEvent
    public static void enforceArmorTierAndSetBonus(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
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
                player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 60, 0, true, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 0, true, false, true));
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
                player.drop(removed, false);
            }
            stripSlotArmorModifiers(player, slot);
            notifyTierBlocked(player, reqTier);
        }
        return true;
    }

    /** Scrubs stale hunter_gear_* attribute modifiers and re-applies live config modifiers on hot-reload. */
    public static void refreshEquippedGearAttributes(ServerPlayer player) {
        if (player == null) return;
        removeModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), modUuid("sword_tier_damage"));
        removeModifier(player.getAttribute(Attributes.ATTACK_SPEED), modUuid("sword_tier_speed"));
        removeModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), UNQUALIFIED_ATK_MOD);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), HELD_SPEED_MOD);
        removeModifier(player.getAttribute(Attributes.ATTACK_SPEED), HELD_ATK_SPEED_MOD);
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            stripSlotArmorModifiers(player, slot);
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty() || HunterGearKind.of(stack) == null) continue;
            var mods = stack.getAttributeModifiers(slot);
            for (var entry : mods.entries()) {
                Attribute attr = entry.getKey();
                AttributeModifier mod = entry.getValue();
                if (mod.getName().startsWith(MOD_PREFIX)) {
                    AttributeInstance inst = player.getAttribute(attr);
                    if (inst != null) {
                        inst.removeModifier(mod.getId());
                        inst.addTransientModifier(mod);
                    }
                }
            }
        }
        syncHeldWeaponModifiers(player, HunterApi.get(player).orElse(null));
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    private static void stripSlotArmorModifiers(ServerPlayer player, EquipmentSlot slot) {
        String slotName = switch (slot) {
            case HEAD -> ArmorItem.Type.HELMET.getName();
            case CHEST -> ArmorItem.Type.CHESTPLATE.getName();
            case LEGS -> ArmorItem.Type.LEGGINGS.getName();
            case FEET -> ArmorItem.Type.BOOTS.getName();
            default -> null;
        };
        if (slotName == null) return;
        removeModifier(player.getAttribute(Attributes.ARMOR), modUuid("armor_bonus_" + slotName));
        removeModifier(player.getAttribute(Attributes.ARMOR_TOUGHNESS), modUuid("toughness_bonus_" + slotName));
        removeModifier(player.getAttribute(Attributes.MAX_HEALTH), modUuid("health_bonus_" + slotName));
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), modUuid("speed_bonus_" + slotName));
        removeModifier(player.getAttribute(Attributes.KNOCKBACK_RESISTANCE), modUuid("kb_bonus_" + slotName));
    }

    private static void removeModifier(AttributeInstance inst, UUID key) {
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
                double extraDmg = (data.hunterTier().swordBaseDamage() - HunterTier.INITIATE.swordBaseDamage())
                        + data.stat(HunterAffix.ATTACK_DAMAGE);
                if (extraDmg > 0.001D) {
                    unqualifiedAtkPenalty = -extraDmg;
                }
            }
        }

        updateTransientModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), HELD_SPEED_MOD,
                MOD_PREFIX + "player_held_speed", desiredSpeed, AttributeModifier.Operation.MULTIPLY_BASE);
        updateTransientModifier(player.getAttribute(Attributes.ATTACK_SPEED), HELD_ATK_SPEED_MOD,
                MOD_PREFIX + "player_held_atk_speed", desiredAtkSpeed, AttributeModifier.Operation.ADDITION);
        updateSignedTransientModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), UNQUALIFIED_ATK_MOD,
                MOD_PREFIX + "player_unqualified_atk", unqualifiedAtkPenalty, AttributeModifier.Operation.ADDITION);
    }

    private static void updateSignedTransientModifier(AttributeInstance inst, UUID key, String name,
                                                      double value, AttributeModifier.Operation op) {
        if (inst == null) return;
        AttributeModifier existing = inst.getModifier(key);
        if (Math.abs(value) <= 0.0001D) {
            if (existing != null) inst.removeModifier(key);
            return;
        }
        if (existing != null && Math.abs(existing.getAmount() - value) < 1e-5 && existing.getOperation() == op) return;
        inst.removeModifier(key);
        inst.addTransientModifier(new AttributeModifier(key, name, value, op));
    }

    private static void updateTransientModifier(AttributeInstance inst, UUID key, String name,
                                                double value, AttributeModifier.Operation op) {
        if (inst == null) return;
        AttributeModifier existing = inst.getModifier(key);
        if (value <= 0.0001D) {
            if (existing != null) inst.removeModifier(key);
            return;
        }
        if (existing != null && Math.abs(existing.getAmount() - value) < 1e-5 && existing.getOperation() == op) return;
        inst.removeModifier(key);
        inst.addTransientModifier(new AttributeModifier(key, name, value, op));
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
        long timeOfDay = level.getDayTime() % 24000L;
        return level.getMoonPhase() == 0 && timeOfDay >= 13000L && timeOfDay < 23000L;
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

    @SubscribeEvent
    public static void appendGearTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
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
        event.getToolTip().add(Component.translatable("tooltip.howlingwerewolf.hunter_gear.header",
                data.tier(), Component.translatable(data.hunterTier().translationKey()), progressStr)
                .withStyle(tierColor));

        if (data.tier() >= HunterTier.MAX_WEAPON_TIER) {
            Player viewer = event.getEntity();
            HunterData viewerData = viewer != null ? HunterApi.get(viewer).orElse(null) : null;
            boolean allowed = viewer != null && HunterApi.canUseEquipmentTier(viewer, data.tier());
            event.getToolTip().add(Component.translatable("tooltip.howlingwerewolf.hunter_gear.requires_alpha")
                    .withStyle(allowed ? ChatFormatting.GREEN : ChatFormatting.RED));
            event.getToolTip().add(Component.translatable("tooltip.howlingwerewolf.hunter_gear.tier4_innate",
                    Math.round(data.hunterTier().weaponInnateHeldSpeed() * 100),
                    Math.round(data.hunterTier().weaponInnateLifesteal() * 100))
                    .withStyle(ChatFormatting.GOLD));
            if (kind == HunterGearKind.SWORD) {
                boolean blockEnabled = viewerData != null ? viewerData.tier4SwordBlockEnabled() : HunterApi.isTier4BlockEnabledOnCurrentSide();
                boolean voidEnabled = viewerData != null ? viewerData.tier4SwordVoidEnabled() : HunterApi.isTier4VoidEnabledOnCurrentSide();
                if (blockEnabled) {
                    event.getToolTip().add(Component.translatable("tooltip.howlingwerewolf.hunter_gear.tier4_sword_guard")
                            .withStyle(ChatFormatting.AQUA));
                }
                if (voidEnabled) {
                    event.getToolTip().add(Component.translatable("tooltip.howlingwerewolf.hunter_gear.tier4_sword_void")
                            .withStyle(ChatFormatting.LIGHT_PURPLE));
                }
            }
        } else if (data.tier() > 0) {
            Player viewer = event.getEntity();
            boolean allowed = viewer != null && HunterApi.canUseEquipmentTier(viewer, data.tier());
            event.getToolTip().add(Component.translatable("tooltip.howlingwerewolf.hunter_gear.requires",
                    data.tier(), Component.translatable(data.hunterTier().translationKey()))
                    .withStyle(allowed ? ChatFormatting.GREEN : ChatFormatting.RED));
        }

        if (!data.affixes().isEmpty()) {
            for (var entry : data.affixes().entrySet()) {
                event.getToolTip().add(Component.literal("  ")
                        .append(entry.getKey().displayName())
                        .append(" ")
                        .append(entry.getKey().formatValue(entry.getValue()))
                        .withStyle(ChatFormatting.DARK_AQUA));
            }
        }
        if (kind == HunterGearKind.ARMOR && data.tier() >= HunterTier.MAX_TIER) {
            event.getToolTip().add(Component.translatable("tooltip.howlingwerewolf.hunter_gear.tier3_set_bonus")
                    .withStyle(ChatFormatting.GOLD));
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        LAST_REJECT_NOTICE.clear();
    }

    private static UUID modUuid(String path) {
        return UUID.nameUUIDFromBytes((MOD_PREFIX + path).getBytes(StandardCharsets.UTF_8));
    }

    private HunterEquipmentEvents() {}
}

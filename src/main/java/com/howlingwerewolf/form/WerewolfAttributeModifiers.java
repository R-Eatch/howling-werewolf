package com.howlingwerewolf.form;

import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.capability.InstinctState;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfTreeSkill;
import com.howlingwerewolf.capability.WerewolfData;

import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

public final class WerewolfAttributeModifiers {
    private static final ResourceLocation MOON_DAMAGE = modifierId("full_moon_damage");
    private static final ResourceLocation MOON_SPEED = modifierId("full_moon_speed");
    private static final ResourceLocation INSTINCT_DAMAGE = modifierId("instinct_damage");
    private static final ResourceLocation INSTINCT_SPEED = modifierId("instinct_speed");
    private static final ResourceLocation CLAW_DAMAGE_ID = modifierId("claw_damage");
    private static final ResourceLocation WEREWOLF_SPEED_ID = modifierId("werewolf_speed");
    private static final ResourceLocation AUTO_STEP_ID = modifierId("auto_step");
    private static final ResourceLocation KNOCKBACK_RESISTANCE_ID = modifierId("knockback_resistance");
    private static final ResourceLocation BEAST_SPEED_ID = modifierId("beast_speed");
    private static final ResourceLocation QUADRUPED_SPEED_ID = modifierId("quadruped_speed");
    private static final ResourceLocation BEAST_MAX_HEALTH_ID = modifierId("beast_max_health");
    private static final ResourceLocation CLAW_BLOCK_REACH_ID = modifierId("claw_block_reach");
    private static final ResourceLocation CLAW_ENTITY_REACH_ID = modifierId("claw_entity_reach");

    private static final double QUADRUPED_SPEED_MULTIPLIER = 1.75D;
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    public static void refresh(ServerPlayer player, WerewolfData data) {
        if (!data.isTransformed()) {
            removeAll(player);
            return;
        }
        refreshBonuses(player, data);
        double mobilityFactor = armorMobilityFactor(player, data);
        refreshAutoStep(player, data);
        setTransientModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), WEREWOLF_SPEED_ID,
                data.getTreeSkillRank(WerewolfTreeSkill.SPEED) * 0.02D * mobilityFactor);
        setTransientModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), BEAST_SPEED_ID,
                data.isBeastMode() ? 0.50D : 0.0D,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        setTransientModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), QUADRUPED_SPEED_ID,
                data.isQuadrupedMode() ? QUADRUPED_SPEED_MULTIPLIER - 1.0D : 0.0D,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        setTransientModifier(player.getAttribute(Attributes.KNOCKBACK_RESISTANCE), KNOCKBACK_RESISTANCE_ID,
                data.getTreeSkillRank(WerewolfTreeSkill.KNOCKBACK_RESISTANCE) * 0.50D);
        setTransientModifier(player.getAttribute(Attributes.MAX_HEALTH), BEAST_MAX_HEALTH_ID,
                data.isBeastMode() ? 20.0D : 0.0D);
        clampHealthToMaximum(player);
        double reach = player.getMainHandItem().isEmpty()
                ? data.getTreeSkillRank(WerewolfTreeSkill.CLAW_EFFICIENCY) * 0.8D : 0.0D;
        setTransientModifier(player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE), CLAW_BLOCK_REACH_ID, reach);
        setTransientModifier(player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE), CLAW_ENTITY_REACH_ID, reach);
        refreshClawDamage(player, data);
    }

    public static void refreshBonuses(ServerPlayer player, WerewolfData data) {
        var moon = FullMoonService.combatBonuses(player, data);
        var stage = data.isTransformed() ? InstinctRules.stage(player, data) : InstinctState.Stage.COMPOSED;
        var multiply = AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
        var damage = player.getAttribute(Attributes.ATTACK_DAMAGE);
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        setTransientModifier(damage, MOON_DAMAGE, moon.damage(), multiply);
        setTransientModifier(speed, MOON_SPEED, moon.speed(), multiply);
        setTransientModifier(damage, INSTINCT_DAMAGE, stage.damageBonus(), multiply);
        setTransientModifier(speed, INSTINCT_SPEED, stage.speedBonus(), multiply);
    }

    public static void refreshClawDamage(ServerPlayer player, WerewolfData data) {
        if (!data.isTransformed() || !player.getMainHandItem().isEmpty()) {
            removeModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), CLAW_DAMAGE_ID);
            return;
        }
        double damage = Math.max(0.0D, (4 + data.getLevel() / 5) * data.clawDamageMultiplier()
                * HWConfig.WEREWOLF_CLAW_DAMAGE_MULTIPLIER.get());
        setTransientModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), CLAW_DAMAGE_ID, damage - 1.0D);
    }

    private static void removeAll(ServerPlayer player) {
        removeModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), MOON_DAMAGE);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), MOON_SPEED);
        removeModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), INSTINCT_DAMAGE);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), INSTINCT_SPEED);
        removeModifier(player.getAttribute(Attributes.STEP_HEIGHT), AUTO_STEP_ID);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), WEREWOLF_SPEED_ID);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), BEAST_SPEED_ID);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), QUADRUPED_SPEED_ID);
        removeModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), CLAW_DAMAGE_ID);
        removeModifier(player.getAttribute(Attributes.KNOCKBACK_RESISTANCE), KNOCKBACK_RESISTANCE_ID);
        removeModifier(player.getAttribute(Attributes.MAX_HEALTH), BEAST_MAX_HEALTH_ID);
        removeModifier(player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE), CLAW_BLOCK_REACH_ID);
        removeModifier(player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE), CLAW_ENTITY_REACH_ID);
        clampHealthToMaximum(player);
    }

    public static double armorMobilityFactor(Player player, WerewolfData data) {
        if (data.getForm() != WerewolfForm.WEREWOLF
                || !data.hasAbility(WerewolfAbility.ARMORED_INSTINCT)) return 1.0D;
        return Math.max(0.0D, 1.0D - countArmorBearingPieces(player) * 0.175D);
    }

    private static void refreshAutoStep(ServerPlayer player, WerewolfData data) {
        AttributeInstance stepHeight = player.getAttribute(Attributes.STEP_HEIGHT);
        if (!HWConfig.ENABLE_WEREWOLF_AUTO_STEP.get() || stepHeight == null) {
            removeModifier(stepHeight, AUTO_STEP_ID);
            return;
        }
        double height = data.isBeastMode() ? 2.0D : data.isQuadrupedMode() ? 1.0D : 1.5D;
        setTransientModifier(stepHeight, AUTO_STEP_ID, Math.max(0.0D, height - stepHeight.getBaseValue()));
    }

    private static void setTransientModifier(AttributeInstance instance, ResourceLocation id, double amount) {
        setTransientModifier(instance, id, amount, AttributeModifier.Operation.ADD_VALUE);
    }

    private static void setTransientModifier(AttributeInstance instance, ResourceLocation id, double amount,
                                             AttributeModifier.Operation operation) {
        if (instance == null) return;
        AttributeModifier existing = instance.getModifier(id);
        if (existing != null && Math.abs(existing.amount() - amount) < 1.0E-6D
                && existing.operation() == operation) return;
        if (existing != null) instance.removeModifier(id);
        if (amount != 0.0D) instance.addTransientModifier(
                new AttributeModifier(id, amount, operation));
    }

    private static void removeModifier(AttributeInstance instance, ResourceLocation id) {
        if (instance != null) instance.removeModifier(id);
    }

    private static ResourceLocation modifierId(String path) {
        return ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, path);
    }

    private static void clampHealthToMaximum(ServerPlayer player) {
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    public static int countArmorBearingPieces(Player player) {
        int count = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            boolean hasArmorModifier = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS,
                    ItemAttributeModifiers.EMPTY).modifiers().stream()
                    .anyMatch(entry -> entry.slot().test(slot)
                            && entry.attribute().equals(Attributes.ARMOR)
                            && entry.modifier().amount() > 0.0D);
            if (hasArmorModifier) count++;
        }
        return count;
    }

    private WerewolfAttributeModifiers() {}
}

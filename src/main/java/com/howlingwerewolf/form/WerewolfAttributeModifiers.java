package com.howlingwerewolf.form;

import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.capability.InstinctState;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfTreeSkill;
import com.howlingwerewolf.capability.WerewolfData;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeMod;

import java.util.UUID;

public final class WerewolfAttributeModifiers {
    private static final UUID MOON_DAMAGE = UUID.fromString("9cbe3dda-8b24-57c4-9874-8d1a3cdf6d4c");
    private static final UUID MOON_SPEED = UUID.fromString("af9885af-f178-5082-bfef-b82654b372cd");
    private static final UUID INSTINCT_DAMAGE = UUID.fromString("92ede9f2-aafb-5a7c-a538-d956f7448500");
    private static final UUID INSTINCT_SPEED = UUID.fromString("cfaf36f8-2715-54a6-b3c3-ae4b24d05228");
    private static final UUID CLAW_DAMAGE_ID = UUID.fromString("5cba32d2-272f-4a24-b1fb-c388932d0db8");
    private static final UUID WEREWOLF_SPEED_ID = UUID.fromString("d0b906a2-e31e-44db-9665-e1d431452d70");
    private static final UUID KNOCKBACK_RESISTANCE_ID = UUID.fromString("8ce946b7-a8cb-4bba-80e1-fca9ba82cf42");
    private static final UUID BEAST_SPEED_ID = UUID.fromString("e7419e84-8f10-4b61-8e86-62285d0ae9ab");
    private static final UUID QUADRUPED_SPEED_ID = UUID.fromString("23df2c02-d769-40d6-b3d4-2e041c528e2e");
    private static final UUID BEAST_MAX_HEALTH_ID = UUID.fromString("de30fb17-6f01-4db0-8f8c-df1ecab4283d");
    private static final UUID CLAW_BLOCK_REACH_ID = UUID.fromString("217fc7ae-27cf-4f43-b1d2-d48574740755");
    private static final UUID CLAW_ENTITY_REACH_ID = UUID.fromString("acc23f02-b013-45fe-9453-ef0a7e3d20b1");
    private static final UUID AUTO_STEP_HEIGHT_ID = UUID.fromString("2c930f25-b9d7-48d6-8aa4-84c1196385fb");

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
        if (HWConfig.ENABLE_WEREWOLF_AUTO_STEP.get()) {
            double stepHeight = data.isBeastMode() ? 2.0D : data.isQuadrupedMode() ? 1.0D : 1.5D;
            // ServerPlayer starts at 1.0, but client movement starts at 0.6; base the shared bonus on the client.
            setTransientModifier(player.getAttribute(ForgeMod.STEP_HEIGHT_ADDITION.get()), AUTO_STEP_HEIGHT_ID,
                    "howlingwerewolf auto step", Math.max(0.0D, stepHeight - 0.6F));
        } else {
            removeModifier(player.getAttribute(ForgeMod.STEP_HEIGHT_ADDITION.get()), AUTO_STEP_HEIGHT_ID);
        }
        setTransientModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), WEREWOLF_SPEED_ID,
                "howlingwerewolf speed", data.getTreeSkillRank(WerewolfTreeSkill.SPEED) * 0.02D
                        * mobilityFactor);
        setTransientModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), BEAST_SPEED_ID,
                "howlingwerewolf beast speed", data.isBeastMode() ? 0.50D : 0.0D,
                AttributeModifier.Operation.MULTIPLY_TOTAL);
        setTransientModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), QUADRUPED_SPEED_ID,
                "howlingwerewolf quadruped speed",
                data.isQuadrupedMode() ? QUADRUPED_SPEED_MULTIPLIER - 1.0D : 0.0D,
                AttributeModifier.Operation.MULTIPLY_TOTAL);
        setTransientModifier(player.getAttribute(Attributes.KNOCKBACK_RESISTANCE), KNOCKBACK_RESISTANCE_ID,
                "howlingwerewolf knockback resistance",
                data.getTreeSkillRank(WerewolfTreeSkill.KNOCKBACK_RESISTANCE) * 0.50D);
        setTransientModifier(player.getAttribute(Attributes.MAX_HEALTH), BEAST_MAX_HEALTH_ID,
                "howlingwerewolf beast max health", data.isBeastMode() ? 20.0D : 0.0D);
        clampHealthToMaximum(player);
        double reach = player.getMainHandItem().isEmpty()
                ? data.getTreeSkillRank(WerewolfTreeSkill.CLAW_EFFICIENCY) * 0.8D : 0.0D;
        setTransientModifier(player.getAttribute(ForgeMod.BLOCK_REACH.get()), CLAW_BLOCK_REACH_ID,
                "howlingwerewolf claw block reach", reach);
        setTransientModifier(player.getAttribute(ForgeMod.ENTITY_REACH.get()), CLAW_ENTITY_REACH_ID,
                "howlingwerewolf claw entity reach", reach);
        refreshClawDamage(player, data);
    }

    public static void refreshBonuses(ServerPlayer player, WerewolfData data) {
        var moon = FullMoonService.combatBonuses(player, data);
        var stage = data.isTransformed() ? InstinctRules.stage(player, data) : InstinctState.Stage.COMPOSED;
        var multiply = AttributeModifier.Operation.MULTIPLY_TOTAL;
        var damage = player.getAttribute(Attributes.ATTACK_DAMAGE);
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        setTransientModifier(damage, MOON_DAMAGE, "howlingwerewolf full moon damage", moon.damage(), multiply);
        setTransientModifier(speed, MOON_SPEED, "howlingwerewolf full moon speed", moon.speed(), multiply);
        setTransientModifier(damage, INSTINCT_DAMAGE, "howlingwerewolf instinct damage", stage.damageBonus(), multiply);
        setTransientModifier(speed, INSTINCT_SPEED, "howlingwerewolf instinct speed", stage.speedBonus(), multiply);
    }

    public static void refreshClawDamage(ServerPlayer player, WerewolfData data) {
        if (!data.isTransformed() || !player.getMainHandItem().isEmpty()) {
            removeModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), CLAW_DAMAGE_ID);
            return;
        }
        double damage = (4 + data.getLevel() / 5) * data.clawDamageMultiplier()
                * HWConfig.WEREWOLF_CLAW_DAMAGE_MULTIPLIER.get();
        setTransientModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), CLAW_DAMAGE_ID,
                "howlingwerewolf claw damage", damage - 1.0D);
    }

    private static void removeAll(ServerPlayer player) {
        removeModifier(player.getAttribute(ForgeMod.STEP_HEIGHT_ADDITION.get()), AUTO_STEP_HEIGHT_ID);
        removeModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), MOON_DAMAGE);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), MOON_SPEED);
        removeModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), INSTINCT_DAMAGE);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), INSTINCT_SPEED);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), WEREWOLF_SPEED_ID);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), BEAST_SPEED_ID);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), QUADRUPED_SPEED_ID);
        removeModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), CLAW_DAMAGE_ID);
        removeModifier(player.getAttribute(Attributes.KNOCKBACK_RESISTANCE), KNOCKBACK_RESISTANCE_ID);
        removeModifier(player.getAttribute(Attributes.MAX_HEALTH), BEAST_MAX_HEALTH_ID);
        removeModifier(player.getAttribute(ForgeMod.BLOCK_REACH.get()), CLAW_BLOCK_REACH_ID);
        removeModifier(player.getAttribute(ForgeMod.ENTITY_REACH.get()), CLAW_ENTITY_REACH_ID);
        clampHealthToMaximum(player);
    }

    public static double armorMobilityFactor(Player player, WerewolfData data) {
        if (data.getForm() != WerewolfForm.WEREWOLF
                || !data.hasAbility(WerewolfAbility.ARMORED_INSTINCT)) return 1.0D;
        return Math.max(0.0D, 1.0D - countArmorBearingPieces(player) * 0.175D);
    }

    private static void setTransientModifier(AttributeInstance instance, UUID id, String name, double amount) {
        setTransientModifier(instance, id, name, amount, AttributeModifier.Operation.ADDITION);
    }

    private static void setTransientModifier(AttributeInstance instance, UUID id, String name, double amount,
                                             AttributeModifier.Operation operation) {
        if (instance == null) return;
        AttributeModifier existing = instance.getModifier(id);
        if (existing != null && Math.abs(existing.getAmount() - amount) < 1.0E-6D
                && existing.getOperation() == operation) return;
        if (existing != null) instance.removeModifier(id);
        if (amount != 0.0D) instance.addTransientModifier(
                new AttributeModifier(id, name, amount, operation));
    }

    private static void removeModifier(AttributeInstance instance, UUID id) {
        if (instance != null) instance.removeModifier(id);
    }

    private static void clampHealthToMaximum(ServerPlayer player) {
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    public static int countArmorBearingPieces(Player player) {
        int count = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            if (stack.getAttributeModifiers(slot).get(Attributes.ARMOR).stream()
                    .anyMatch(modifier -> modifier.getAmount() > 0.0D)) count++;
        }
        return count;
    }

    private WerewolfAttributeModifiers() {}
}

package com.howlingwerewolf.content;

import com.howlingwerewolf.identity.Identity;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import com.howlingwerewolf.entity.SettlementCombat;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;


public final class PeltArmor {
    private static final Identifier SET = Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "silverhide");
    private static final float SPECIAL_REDUCTION_PER_PIECE = 0.015F;

    private static final ArmorMaterial MATERIAL = new ArmorMaterial(
            ArmorMaterials.IRON.durability(), ArmorMaterials.IRON.defense(), 12,
            SoundEvents.ARMOR_EQUIP_LEATHER, 0, 0, TagKey.create(Registries.ITEM, SET.withSuffix("_repair")),
            ResourceKey.create(EquipmentAssets.ROOT_ID, SET));

    public static Item piece(Item.Properties properties, ArmorType type) {
        return new Item(properties.humanoidArmor(MATERIAL, type).attributes(MATERIAL.createAttributes(type)
                .withModifierAdded(Attributes.MOVEMENT_SPEED,
                        new AttributeModifier(SET.withSuffix("_speed_" + type.getName()), 0.005, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.bySlot(type.getSlot())))) {
        };
    }

    public static float reduce(LivingEntity bearer, DamageSource source, float damage) {
        if (damage <= 0 || source.is(DamageTypes.GENERIC_KILL)) return damage;
        int pieces = countPieces(bearer);
        if (pieces == 4) damage *= source.is(DamageTypes.FELL_OUT_OF_WORLD) ? 0.98F : 0.96F;
        if (pieces <= 0) return damage;
        if (Identity.exposedWolf(source.getEntity())) {
            // Preserve the Silver-Oath Moonwarden NPC's v1.7.0 10%/piece anti-werewolf DR so Warden vs Tribe Chief 1v1
            // stays balanced at 4.10 vs 4.10 dmg/hit on Normal (and 6.25 on Hard) after the v1.8.0 player armor rebalance.
            if (bearer instanceof com.howlingwerewolf.entity.SettlementLeaderEntity leader && leader.isWarden()) {
                damage *= 1.0F - pieces * 0.10F;
            } else if (bearer instanceof net.minecraft.world.entity.player.Player player) {
                // Single unified cap for player Silverhide base + tier + affix anti-werewolf DR (P2-02).
                float totalWolfDr = com.howlingwerewolf.hunter.gear.HunterCombatEvents.playerArmorWerewolfReduction(player);
                damage *= Math.max(0.0F, 1.0F - totalWolfDr);
            } else {
                damage *= 1.0F - pieces * SPECIAL_REDUCTION_PER_PIECE;
            }
        } else if (source.is(DamageTypeTags.IS_FREEZING)) {
            float perPiece = (bearer instanceof com.howlingwerewolf.entity.SettlementLeaderEntity leader && leader.isWarden())
                    ? 0.10F : SPECIAL_REDUCTION_PER_PIECE;
            damage *= 1.0F - pieces * perPiece;
        }
        return damage;
    }

    public static boolean wearingSet(LivingEntity bearer) { return countPieces(bearer) == 4; }

    private static int countPieces(LivingEntity bearer) {
        return (countsPiece(bearer, bearer.getItemBySlot(EquipmentSlot.HEAD), ModItems.SILVERHIDE_HELMET.get()) ? 1 : 0)
                + (countsPiece(bearer, bearer.getItemBySlot(EquipmentSlot.CHEST), ModItems.SILVERHIDE_CHESTPLATE.get()) ? 1 : 0)
                + (countsPiece(bearer, bearer.getItemBySlot(EquipmentSlot.LEGS), ModItems.SILVERHIDE_LEGGINGS.get()) ? 1 : 0)
                + (countsPiece(bearer, bearer.getItemBySlot(EquipmentSlot.FEET), ModItems.SILVERHIDE_BOOTS.get()) ? 1 : 0);
    }

    private static boolean countsPiece(LivingEntity bearer, ItemStack stack, Item expected) {
        if (!stack.is(expected)) return false;
        int tier = HunterForgeRules.getTier(stack);
        if (tier <= 0) return true;
        return !(bearer instanceof net.minecraft.world.entity.player.Player player)
                || com.howlingwerewolf.hunter.HunterApi.canUseEquipmentTier(player, tier);
    }

    private PeltArmor() {}
}

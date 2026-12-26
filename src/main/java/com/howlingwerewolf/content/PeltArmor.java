/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.content;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.entity.SettlementCombat;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class PeltArmor {
    private static final float SPECIAL_REDUCTION_PER_PIECE = 0.015F;

    public static ArmorMaterial material() {
        return new ArmorMaterial() {
            @Override public int getDurabilityForType(ArmorItem.Type type) { return ArmorMaterials.IRON.getDurabilityForType(type); }
            @Override public int getDefenseForType(ArmorItem.Type type) { return ArmorMaterials.IRON.getDefenseForType(type); }
            @Override public int getEnchantmentValue() { return 12; }
            @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_LEATHER; }
            @Override public Ingredient getRepairIngredient() { return Ingredient.of(ModItems.SILVERHIDE.get()); }
            @Override public String getName() { return HowlingWerewolf.MOD_ID + ":silverhide"; }
            @Override public float getToughness() { return 0; }
            @Override public float getKnockbackResistance() { return 0; }
        };
    }

    public static ArmorItem piece(ArmorMaterial material, ArmorItem.Type type) {
        EquipmentSlot slot = type.getSlot();
        UUID id = UUID.nameUUIDFromBytes(("howlingwerewolf:silverhide_speed_" + slot.getName())
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var speed = new AttributeModifier(id, "Silverhide speed", 0.005, AttributeModifier.Operation.ADDITION);
        return new ArmorItem(material, type, new Item.Properties()) {
            @Override
            public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot query) {
                var defaults = super.getDefaultAttributeModifiers(query);
                if (query != slot) return defaults;
                return ImmutableMultimap.<Attribute, AttributeModifier>builder()
                        .putAll(defaults).put(Attributes.MOVEMENT_SPEED, speed).build();
            }

            @Override
            public int getMaxDamage(ItemStack stack) {
                int tier = HunterForgeRules.getTier(stack);
                return tier > 0 ? HunterForgeRules.maxDurabilityFor(stack, tier) : super.getMaxDamage(stack);
            }

            @Override
            public @Nullable String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot equipSlot, String overlayType) {
                int tier = Math.min(HunterForgeRules.getTier(stack), 3);
                if (tier <= 0) return super.getArmorTexture(stack, entity, equipSlot, overlayType);
                int layer = equipSlot == EquipmentSlot.LEGS ? 2 : 1;
                return HowlingWerewolf.MOD_ID + ":textures/models/armor/silverhide_t" + tier + "_layer_" + layer + ".png";
            }
        };
    }

    public static int countPieces(LivingEntity bearer) {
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

    public static boolean wearingSet(LivingEntity bearer) { return countPieces(bearer) == 4; }

    public static float reduce(LivingEntity bearer, DamageSource source, float damage) {
        if (damage <= 0 || source.is(DamageTypes.GENERIC_KILL)) return damage;
        int pieces = countPieces(bearer);
        if (pieces == 4) damage *= source.is(DamageTypes.FELL_OUT_OF_WORLD) ? 0.98F : 0.96F;
        if (pieces <= 0) return damage;
        if (SettlementCombat.isWerewolf(source.getEntity())) {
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

    private PeltArmor() {}
}

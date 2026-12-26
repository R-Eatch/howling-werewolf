package com.howlingwerewolf.content;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.entity.SettlementCombat;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class PeltArmor {
    private static final ResourceLocation SET = ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "silverhide");
    private static final float SPECIAL_REDUCTION_PER_PIECE = 0.015F;
    private static final java.util.Map<ArmorItem.Type, Integer> BASE_DEFENSE = java.util.Map.of(
            ArmorItem.Type.BOOTS, 2,
            ArmorItem.Type.LEGGINGS, 5,
            ArmorItem.Type.CHESTPLATE, 6,
            ArmorItem.Type.HELMET, 2,
            ArmorItem.Type.BODY, 6
    );

    public static ArmorMaterial material() {
        return new ArmorMaterial(BASE_DEFENSE, 12,
                SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(ModItems.SILVERHIDE.get()),
                List.of(new ArmorMaterial.Layer(SET)), 0, 0);
    }

    public static ArmorItem piece(Holder<ArmorMaterial> material, ArmorItem.Type type) {
        return new ArmorItem(material, type, new Item.Properties().durability(type.getDurability(15))) {
            @Override
            public ItemAttributeModifiers getDefaultAttributeModifiers() {
                return super.getDefaultAttributeModifiers().withModifierAdded(Attributes.MOVEMENT_SPEED,
                        new AttributeModifier(SET.withSuffix("_speed_" + type.getName()), 0.005, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.bySlot(type.getSlot()));
            }

            @Override
            public @Nullable ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot,
                                                              ArmorMaterial.Layer layer, boolean innerModel) {
                int tier = Math.min(HunterForgeRules.getTier(stack), 3);
                if (tier <= 0) return super.getArmorTexture(stack, entity, slot, layer, innerModel);
                return ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID,
                        "textures/models/armor/silverhide_t" + tier + "_layer_" + (innerModel ? 2 : 1) + ".png");
            }
        };
    }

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

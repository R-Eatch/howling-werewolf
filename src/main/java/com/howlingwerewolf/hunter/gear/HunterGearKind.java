/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.gear;

import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.hunter.HunterTier;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import com.howlingwerewolf.content.HunterCrossbowItem;
import org.jetbrains.annotations.Nullable;

/** Classifies the supported Hunter gear items (sword, crossbow, and the four-piece Silverhide armor set). */
public enum HunterGearKind {
    SWORD,
    CROSSBOW,
    ARMOR;

    public boolean isWeapon() {
        return this == SWORD || this == CROSSBOW;
    }

    /** Armor ascends up to Tier 3; Weapons ascend up to Tier 4 after defeating the Hunter Alpha Trial. */
    public int maxTier() {
        return isWeapon() ? HunterTier.MAX_WEAPON_TIER : HunterTier.MAX_TIER;
    }

    public static @Nullable HunterGearKind of(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        if (stack.is(ModItems.SILVER_SWORD.get())) return SWORD;
        if (stack.is(ModItems.HUNTER_CROSSBOW.get())) return CROSSBOW;
        if (stack.is(ModItems.SILVERHIDE_HELMET.get())
                || stack.is(ModItems.SILVERHIDE_CHESTPLATE.get())
                || stack.is(ModItems.SILVERHIDE_LEGGINGS.get())
                || stack.is(ModItems.SILVERHIDE_BOOTS.get())) {
            return ARMOR;
        }
        return null;
    }

    /** Use the firing crossbow captured on the arrow, even if the shooter has switched items. */
    public static ItemStack attackWeapon(ServerPlayer attacker, DamageSource source, boolean eclipseVoid) {
        if (HunterCrossbowItem.firedArrow(source) && source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow arrow) {
            ItemStack weapon = arrow.getWeaponItem();
            return of(weapon) == CROSSBOW ? weapon : ItemStack.EMPTY;
        }
        var held = attacker.getMainHandItem();
        return (eclipseVoid || source.is(DamageTypes.PLAYER_ATTACK)) && of(held) == SWORD ? held : ItemStack.EMPTY;
    }

    public static @Nullable ArmorType armorType(ItemStack stack) {
        if (stack == null) return null;
        if (stack.is(ModItems.SILVERHIDE_HELMET.get())) return ArmorType.HELMET;
        if (stack.is(ModItems.SILVERHIDE_CHESTPLATE.get())) return ArmorType.CHESTPLATE;
        if (stack.is(ModItems.SILVERHIDE_LEGGINGS.get())) return ArmorType.LEGGINGS;
        if (stack.is(ModItems.SILVERHIDE_BOOTS.get())) return ArmorType.BOOTS;
        return null;
    }
}

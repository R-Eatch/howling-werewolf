/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.forge;

import com.howlingwerewolf.HowlingWerewolf;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Decoupled menu registry for the Silver-Oath Tempering Anvil. */
public final class HunterMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, HowlingWerewolf.MOD_ID);

    public static final RegistryObject<MenuType<SilverForgeMenu>> SILVER_FORGE =
            MENUS.register("silver_forge", () -> new MenuType<>(SilverForgeMenu::new, FeatureFlags.VANILLA_SET));

    private HunterMenus() {}
}

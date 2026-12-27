/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.forge;

import com.howlingwerewolf.HowlingWerewolf;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Decoupled menu registry for the Silver-Oath Tempering Anvil. */
public final class HunterMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, HowlingWerewolf.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<SilverForgeMenu>> SILVER_FORGE =
            MENUS.register("silver_forge", () -> new MenuType<>(SilverForgeMenu::new, FeatureFlags.VANILLA_SET));

    private HunterMenus() {}
}

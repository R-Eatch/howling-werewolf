/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.forge;

import com.howlingwerewolf.content.ModRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

/** Decoupled menu registry for the Silver-Oath Tempering Anvil. */
public final class HunterMenus {
    public static final ModRegistry<MenuType<?>> MENUS =
            new ModRegistry<>(BuiltInRegistries.MENU);

    public static final Supplier<MenuType<SilverForgeMenu>> SILVER_FORGE =
            MENUS.register("silver_forge", () -> new MenuType<>(SilverForgeMenu::new, FeatureFlags.VANILLA_SET));

    public static void initialize() {}

    private HunterMenus() {}
}

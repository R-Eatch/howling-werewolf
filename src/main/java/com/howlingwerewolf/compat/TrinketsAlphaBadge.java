/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.compat;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.content.ModItems;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;

/** Optional Trinkets access without linking to Trinkets on either side. */
public final class TrinketsAlphaBadge {
    public static boolean access(ServerPlayer player, boolean consume) {
        if (Access.API == null) return false;
        try {
            Optional<?> component = (Optional<?>) Access.API.component().invoke(null, player);
            if (component.isEmpty()) return false;
            if (!(Access.API.inventory().invoke(component.get()) instanceof Map<?, ?> groups)
                    || !(groups.get("chest") instanceof Map<?, ?> slots)
                    || !(slots.get("necklace") instanceof Container inventory)) return false;
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (!stack.is(ModItems.ALPHA_WEREWOLF_BADGE.get())) continue;
                if (consume) inventory.setItem(slot, stack.copyWithCount(stack.getCount() - 1));
                return true;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            // A broken optional integration must not prevent hotbar badges from working.
            if (!Access.warned) {
                Access.warned = true;
                HowlingWerewolf.LOGGER.warn("Unable to access equipped Trinkets badges", error);
            }
        }
        return false;
    }

    private record Api(Method component, Method inventory) {}

    private static final class Access {
        private static final Api API = findApi();
        private static boolean warned;

        private static Api findApi() {
            if (!FabricLoader.getInstance().isModLoaded("trinkets")) return null;
            try {
                Class<?> api = Class.forName("dev.emi.trinkets.api.TrinketsApi");
                Class<?> component = Class.forName("dev.emi.trinkets.api.TrinketComponent");
                return new Api(api.getMethod("getTrinketComponent", LivingEntity.class),
                        component.getMethod("getInventory"));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                HowlingWerewolf.LOGGER.warn("Unable to initialize optional Trinkets badge support", error);
                return null;
            }
        }
    }

    private TrinketsAlphaBadge() {}
}

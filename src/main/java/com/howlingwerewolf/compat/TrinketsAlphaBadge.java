/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.compat;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.content.ModItems;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Tuple;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/** Optional Trinkets access without linking to Trinkets on either side. */
public final class TrinketsAlphaBadge {
    public static boolean access(ServerPlayer player, boolean consume) {
        if (Access.API == null) return false;
        try {
            Optional<?> component = (Optional<?>) Access.API.component().invoke(null, player);
            if (component.isEmpty()) return false;
            Predicate<ItemStack> isBadge = stack -> stack.is(ModItems.ALPHA_WEREWOLF_BADGE.get());
            List<?> equipped = (List<?>) Access.API.equipped().invoke(component.get(), isBadge);
            for (Object entry : equipped) {
                if (!(entry instanceof Tuple<?, ?> pair) || !(pair.getB() instanceof ItemStack stack)
                        || stack.isEmpty() || !isBadge.test(stack)) continue;
                if (!consume) return true;
                Object slot = pair.getA();
                if (Access.API.inventory().invoke(slot) instanceof Container inventory) {
                    int index = (int) Access.API.index().invoke(slot);
                    ItemStack current = inventory.getItem(index);
                    if (!isBadge.test(current)) continue;
                    inventory.setItem(index, current.copyWithCount(current.getCount() - 1));
                    return true;
                }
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

    private record Api(Method component, Method equipped, Method inventory, Method index) {}

    private static final class Access {
        private static final Api API = findApi();
        private static boolean warned;

        private static Api findApi() {
            if (!FabricLoader.getInstance().isModLoaded("trinkets")) return null;
            try {
                Class<?> api = Class.forName("dev.emi.trinkets.api.TrinketsApi");
                Class<?> component = Class.forName("dev.emi.trinkets.api.TrinketComponent");
                Class<?> slot = Class.forName("dev.emi.trinkets.api.SlotReference");
                return new Api(api.getMethod("getTrinketComponent", LivingEntity.class),
                        component.getMethod("getEquipped", Predicate.class),
                        slot.getMethod("inventory"), slot.getMethod("index"));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                HowlingWerewolf.LOGGER.warn("Unable to initialize optional Trinkets badge support", error);
                return null;
            }
        }
    }

    private TrinketsAlphaBadge() {}
}

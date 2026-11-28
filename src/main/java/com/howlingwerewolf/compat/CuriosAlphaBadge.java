package com.howlingwerewolf.compat;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.content.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.function.Predicate;

public final class CuriosAlphaBadge {
    private static final String PACKAGE = "top.theillusivec4.curios.api.";
    private static final Predicate<ItemStack> IS_BADGE = stack -> stack.is(ModItems.ALPHA_WEREWOLF_BADGE.get());
    @Nullable private static Api api = load();

    private record Api(Method getInventory, Method findFirst, Method setEquipped, Method getStack,
                       Method getContext, Method getIdentifier, Method getIndex) {}

    /** Curios finds functional, active slots. Use its setter when a revival consumes the badge. */
    public static boolean access(ServerPlayer player, boolean consume) {
        Api methods = api;
        if (methods == null) return false;
        try {
            Optional<?> inventory = (Optional<?>) methods.getInventory().invoke(null, player);
            if (inventory.isEmpty()) return false;
            Object handler = inventory.get();
            // An empty cache key asks Curios for the current stack even after another action in the same tick.
            Optional<?> result = (Optional<?>) methods.findFirst().invoke(handler, IS_BADGE, "");
            if (result.isEmpty()) return false;
            if (consume) {
                Object slot = result.get();
                ItemStack stack = (ItemStack) methods.getStack().invoke(slot);
                if (!IS_BADGE.test(stack)) return false;
                Object context = methods.getContext().invoke(slot);
                methods.setEquipped().invoke(handler, methods.getIdentifier().invoke(context),
                        methods.getIndex().invoke(context), stack.copyWithCount(stack.getCount() - 1));
            }
            return true;
        } catch (ReflectiveOperationException | ClassCastException | LinkageError e) {
            api = null;
            HowlingWerewolf.LOGGER.warn("Could not access the Curios inventory for the Alpha Werewolf Badge", e);
            return false;
        }
    }

    @Nullable
    private static Api load() {
        if (!ModList.get().isLoaded("curios")) return null;
        try {
            Class<?> entry = Class.forName(PACKAGE + "CuriosApi");
            Class<?> handler = Class.forName(PACKAGE + "type.capability.ICuriosItemHandler");
            Class<?> result = Class.forName(PACKAGE + "SlotResult");
            Class<?> context = Class.forName(PACKAGE + "SlotContext");
            return new Api(entry.getMethod("getCuriosInventory", LivingEntity.class),
                    handler.getMethod("findFirstCurio", Predicate.class, String.class),
                    handler.getMethod("setEquippedCurio", String.class, int.class, ItemStack.class),
                    result.getMethod("stack"), result.getMethod("slotContext"),
                    context.getMethod("identifier"), context.getMethod("index"));
        } catch (ReflectiveOperationException | ClassCastException | LinkageError e) {
            HowlingWerewolf.LOGGER.warn("Curios API unavailable for the Alpha Werewolf Badge", e);
            return null;
        }
    }

    private CuriosAlphaBadge() {}
}

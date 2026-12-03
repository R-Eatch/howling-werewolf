/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.mixin.client.ItemInHandRendererAccessor;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModList;

import java.lang.invoke.MethodHandleProxies;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

final class PunchyCompat {
    static void register() {
        if (!ModList.get().isLoaded("punchy")) return;

        try {
            Class<?> api = Class.forName("punchy.api.PunchyApi");
            Class<?> handCondition = Class.forName("punchy.api.PunchyApi$HandCondition");
            var condition = MethodHandles.lookup().findStatic(PunchyCompat.class, "leaveHandToMinecraft",
                    MethodType.methodType(boolean.class, Object.class, boolean.class));
            api.getMethod("leaveHandsToMinecraft", String.class, handCondition)
                    .invoke(null, HowlingWerewolf.MOD_ID, MethodHandleProxies.asInterfaceInstance(handCondition, condition));
        } catch (ClassNotFoundException | NoSuchMethodException ignored) {
            // Older Punchy versions lack the hand ownership API.
        } catch (ReflectiveOperationException | LinkageError e) {
            HowlingWerewolf.LOGGER.warn("Could not register Punchy hand compatibility", e);
        }
    }

    private static boolean leaveHandToMinecraft(Object player, boolean mainHand) {
        Minecraft minecraft = Minecraft.getInstance();
        var localPlayer = minecraft.player;
        if (!mainHand || localPlayer == null || player != localPlayer) return false;
        // Use the same stack and frame time as RenderHandEvent, including equip transitions.
        var renderer = (ItemInHandRendererAccessor) minecraft.gameRenderer.itemInHandRenderer;
        return ClientForgeEvents.emptyMainHandPresentation(localPlayer, renderer.howlingwerewolf$getRenderedMainHandItem(),
                minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true)) != null;
    }

    private PunchyCompat() {}
}

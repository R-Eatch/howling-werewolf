/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.animation;

import com.howlingwerewolf.HowlingWerewolf;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;

public final class DynamicAnimationResources extends SimplePreparableReloadListener<Map<DynamicAnimationResources.Clip, DynamicAnimationClip>>
        implements IdentifiableResourceReloadListener {
    enum Clip {
        PLAYER_OVERLAY("werewolf_player"), WEREWOLF("werewolf"), QUADRUPED("quadruped"), BEAST("beast");

        private final ResourceLocation path;

        Clip(String file) {
            path = ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "animations/dynamic/" + file + ".json");
        }

        ResourceLocation path() { return path; }
    }

    private static Map<Clip, DynamicAnimationClip> clips = Map.of();

    static DynamicAnimationClip get(Clip clip) { return clips.get(clip); }

    @Override
    public ResourceLocation getFabricId() {
        return ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "dynamic_animations");
    }

    @Override
    protected Map<Clip, DynamicAnimationClip> prepare(ResourceManager manager, ProfilerFiller profiler) {
        Map<Clip, DynamicAnimationClip> prepared = new EnumMap<>(Clip.class);
        for (Clip clip : Clip.values()) {
            try (var input = manager.openAsReader(clip.path())) {
                prepared.put(clip, DynamicAnimationClip.parse(GsonHelper.parse(input)));
            } catch (IOException | RuntimeException error) {
                HowlingWerewolf.LOGGER.warn("Using classic transformation because animation {} could not be loaded", clip.path(), error);
            }
        }
        return Map.copyOf(prepared);
    }

    @Override
    protected void apply(Map<Clip, DynamicAnimationClip> prepared, ResourceManager manager, ProfilerFiller profiler) {
        clips = prepared;
    }
}

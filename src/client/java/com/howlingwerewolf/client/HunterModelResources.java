package com.howlingwerewolf.client;

import com.howlingwerewolf.HowlingWerewolf;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

final class HunterModelResources extends SimplePreparableReloadListener<HunterModelResources.Models>
        implements IdentifiableResourceReloadListener {
    private static final int MAX_MODEL_BYTES = 8 * 1024 * 1024;
    private static final ResourceLocation HUNTER = id("hunter");
    private static final ResourceLocation WATCHER = id("hunter_watcher");
    private static final ResourceLocation CAPTAIN = id("hunter_captain");

    private static Models models;
    private static int revision;

    record Models(BlockbenchModel hunter, BlockbenchModel watcher, BlockbenchModel captain) {}

    static int revision() { return revision; }

    @Override
    public ResourceLocation getFabricId() {
        return ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "hunter_models");
    }

    static ModelPart bakeHunter(boolean watcher) {
        return bake(models == null ? null : watcher ? models.watcher() : models.hunter());
    }

    static ModelPart bakeCaptain() {
        return bake(models == null ? null : models.captain());
    }

    private static ModelPart bake(BlockbenchModel model) {
        return model == null ? HunterModel.fallbackLayer().bakeRoot() : model.bakeHumanoid();
    }

    @Override
    protected Models prepare(ResourceManager manager, ProfilerFiller profiler) {
        BlockbenchModel hunter = loadAvailable(manager, HUNTER);
        if (hunter == null) hunter = loadBundled();
        BlockbenchModel watcher = loadAvailable(manager, WATCHER);
        BlockbenchModel captain = loadAvailable(manager, CAPTAIN);
        return new Models(hunter, watcher == null ? hunter : watcher, captain == null ? hunter : captain);
    }

    @Override
    protected void apply(Models prepared, ResourceManager manager, ProfilerFiller profiler) {
        models = prepared;
        revision++;
    }

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "models/entity/" + name + ".bbmodel");
    }

    private static BlockbenchModel loadAvailable(ResourceManager manager, ResourceLocation id) {
        for (Resource resource : manager.getResourceStack(id).reversed()) {
            try (var input = resource.open()) {
                return load(input);
            } catch (IOException | RuntimeException error) {
                HowlingWerewolf.LOGGER.warn("Skipping Hunter model {} from {}", id, resource.sourcePackId(), error);
            }
        }
        return null;
    }

    private static BlockbenchModel loadBundled() {
        String path = "/assets/" + HUNTER.getNamespace() + "/" + HUNTER.getPath();
        try (var input = HunterModelResources.class.getResourceAsStream(path)) {
            if (input == null) throw new IOException("Bundled resource not found");
            return load(input);
        } catch (IOException | RuntimeException error) {
            HowlingWerewolf.LOGGER.error("Unable to load bundled Hunter model {}", HUNTER, error);
            return null;
        }
    }

    private static BlockbenchModel load(InputStream input) throws IOException {
        byte[] bytes = input.readNBytes(MAX_MODEL_BYTES + 1);
        if (bytes.length > MAX_MODEL_BYTES) throw new IOException("Model exceeds 8 MiB");
        BlockbenchModel model = new BlockbenchModel(GsonHelper.parse(new String(bytes, StandardCharsets.UTF_8)));
        model.bakeHumanoid();
        return model;
    }
}

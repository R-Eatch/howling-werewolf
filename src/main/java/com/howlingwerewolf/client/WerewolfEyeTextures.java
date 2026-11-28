package com.howlingwerewolf.client;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Resolves emissive eye textures for Classic, Modern, and custom werewolf skins.
 *
 * Resolution priority:
 * 1. Explicit "eyes" texture declared in a custom skin JSON.
 * 2. Companion sibling resource `<skin>_eye.png` in any enabled resource pack (works for built-in and custom skins).
 * 3. Dynamically extracted eye-only transparent DynamicTexture sliced from the skin's own eye pixels.
 */
public final class WerewolfEyeTextures {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long EYE_TEXTURE_BUDGET = 64L * 1024 * 1024;
    private static final Map<CacheKey, CachedEye> CACHE = new LinkedHashMap<>(16, 0.75F, true);
    private static final ArrayDeque<ResourceLocation> FREE_TEXTURE_IDS = new ArrayDeque<>();
    private static long cachedBytes;
    private static int nextTextureId;

    private record CacheKey(ResourceLocation baseTexture, @Nullable ResourceLocation explicitEye,
                            WerewolfModelSet modelSet, WerewolfForm form) {}

    private record CachedEye(@Nullable ResourceLocation texture, long bytes) {}

    private record EyeSpec(int refW, int refH, int[][] rects) {}

    // Pixel-exact iris rectangles measured directly against all 12 Classic & 27 Modern built-in textures.
    private static final EyeSpec CLASSIC_WEREWOLF = new EyeSpec(128, 128, new int[][]{
            {8, 9, 10, 10}, {12, 9, 14, 10}
    });
    private static final EyeSpec CLASSIC_QUADRUPED = new EyeSpec(64, 32, new int[][]{
            {5, 6, 6, 7}, {8, 6, 9, 7}
    });
    private static final EyeSpec CLASSIC_BEAST = new EyeSpec(128, 128, new int[][]{
            {10, 11, 13, 12}, {15, 11, 18, 12}
    });
    private static final EyeSpec MODERN_WEREWOLF = new EyeSpec(512, 512, new int[][]{
            {172, 288, 175, 291}, {193, 288, 196, 291}
    });
    private static final EyeSpec MODERN_QUADRUPED = new EyeSpec(512, 512, new int[][]{
            {172, 134, 175, 137}, {193, 134, 196, 137}
    });
    private static final EyeSpec MODERN_BEAST = new EyeSpec(1024, 1024, new int[][]{
            {365, 336, 369, 340}, {395, 336, 398, 340}
    });

    private static EyeSpec spec(WerewolfModelSet modelSet, WerewolfForm form) {
        WerewolfForm resolved = form == WerewolfForm.HUMAN ? WerewolfForm.WEREWOLF : form;
        if (modelSet == WerewolfModelSet.MODERN) {
            return switch (resolved) {
                case QUADRUPED -> MODERN_QUADRUPED;
                case BEAST -> MODERN_BEAST;
                default -> MODERN_WEREWOLF;
            };
        }
        return switch (resolved) {
            case QUADRUPED -> CLASSIC_QUADRUPED;
            case BEAST -> CLASSIC_BEAST;
            default -> CLASSIC_WEREWOLF;
        };
    }

    /** Returns the companion `<stem>_eye.png` ResourceLocation for a skin PNG, or null if not a `.png`. */
    public static @Nullable ResourceLocation companionEyeLocation(@Nullable ResourceLocation baseTexture) {
        if (baseTexture == null) return null;
        String path = baseTexture.getPath();
        if (!path.endsWith(".png")) return null;
        String eyePath = path.substring(0, path.length() - 4) + "_eye.png";
        return ResourceLocation.tryBuild(baseTexture.getNamespace(), eyePath);
    }

    public static @Nullable ResourceLocation resolve(String skinId, WerewolfModelSet modelSet, WerewolfForm form) {
        WerewolfForm effectiveForm = form == WerewolfForm.HUMAN ? WerewolfForm.WEREWOLF : form;
        ResourceLocation baseTexture = WerewolfSkinCatalog.texture(skinId, modelSet, effectiveForm);
        ResourceLocation explicitEye = WerewolfSkinCatalog.eyeTexture(skinId, modelSet, effectiveForm);
        return resolve(baseTexture, explicitEye, modelSet, effectiveForm);
    }

    public static @Nullable ResourceLocation resolve(@Nullable ResourceLocation baseTexture,
                                                     @Nullable ResourceLocation explicitEye,
                                                     WerewolfModelSet modelSet, WerewolfForm form) {
        if (baseTexture == null) return null;
        WerewolfForm effectiveForm = form == WerewolfForm.HUMAN ? WerewolfForm.WEREWOLF : form;
        CacheKey key = new CacheKey(baseTexture, explicitEye, modelSet, effectiveForm);
        CachedEye cached = CACHE.get(key);
        if (cached != null) return cached.texture();

        Minecraft minecraft = Minecraft.getInstance();
        ResourceManager manager = minecraft.getResourceManager();

        ResourceLocation overlay = explicitEye;
        if (!validOverlay(manager, key, overlay)) {
            overlay = companionEyeLocation(baseTexture);
            if (java.util.Objects.equals(overlay, explicitEye) || !validOverlay(manager, key, overlay)) overlay = null;
        }
        cached = overlay != null ? new CachedEye(overlay, 0) : buildDynamicEyeTexture(minecraft, manager, key);
        if (cached == null) cached = new CachedEye(null, 0);
        CACHE.put(key, cached);
        cachedBytes += cached.bytes();
        return cached.texture();
    }

    private static boolean validOverlay(ResourceManager manager, CacheKey key, @Nullable ResourceLocation texture) {
        if (texture == null) return false;
        Optional<Resource> resource = manager.getResource(texture);
        if (resource.isEmpty()) return false;
        try {
            WerewolfSkinCatalog.validateTexture(resource.get(), key.form(), key.modelSet());
            return true;
        } catch (IOException | RuntimeException error) {
            LOGGER.warn("Ignoring invalid glowing eye texture {}: {}", texture, error.getMessage());
            return false;
        }
    }

    /** Run between rendered frames so no queued draw still references an evicted texture. */
    public static void trimCache() {
        if (cachedBytes <= EYE_TEXTURE_BUDGET) return;
        var entries = CACHE.values().iterator();
        while (cachedBytes > EYE_TEXTURE_BUDGET && entries.hasNext()) {
            CachedEye eye = entries.next();
            if (eye.bytes() == 0) continue;
            release(eye);
            entries.remove();
        }
    }

    public static void clearCache() {
        for (CachedEye eye : CACHE.values()) {
            if (eye.bytes() != 0) release(eye);
        }
        CACHE.clear();
    }

    private static void release(CachedEye eye) {
        Minecraft.getInstance().getTextureManager().release(eye.texture());
        FREE_TEXTURE_IDS.addLast(eye.texture());
        cachedBytes -= eye.bytes();
    }

    private static @Nullable CachedEye buildDynamicEyeTexture(Minecraft minecraft, ResourceManager manager, CacheKey key) {
        NativeImage source = null;
        NativeImage eyeImage = null;
        boolean closeSource = false;
        try {
            Optional<Resource> resource = manager.getResource(key.baseTexture());
            if (resource.isPresent()) {
                try (InputStream in = resource.get().open()) {
                    source = NativeImage.read(in);
                    closeSource = true;
                }
            } else {
                AbstractTexture loaded = minecraft.getTextureManager().getTexture(key.baseTexture());
                if (loaded instanceof DynamicTexture dyn) {
                    source = dyn.getPixels();
                }
            }
            if (source == null) return null;

            int sourceWidth = source.getWidth();
            int sourceHeight = source.getHeight();
            int scale = Math.max(1, (Math.max(sourceWidth, sourceHeight) + 255) / 256);
            int width = Math.max(1, sourceWidth / scale);
            int height = Math.max(1, sourceHeight / scale);
            long bytes = 8L * width * height; // RGBA on the CPU and GPU.
            eyeImage = new NativeImage(NativeImage.Format.RGBA, width, height, true);
            EyeSpec mask = spec(key.modelSet(), key.form());
            for (int[] rect : mask.rects()) {
                int x0 = rect[0] * sourceWidth / mask.refW();
                int y0 = rect[1] * sourceHeight / mask.refH();
                int x1 = (rect[2] * sourceWidth + mask.refW() - 1) / mask.refW();
                int y1 = (rect[3] * sourceHeight + mask.refH() - 1) / mask.refH();
                for (int y = y0; y < y1; y++) {
                    for (int x = x0; x < x1; x++) {
                        int color = source.getPixelRGBA(x, y);
                        int targetX = x * width / sourceWidth;
                        int targetY = y * height / sourceHeight;
                        // Keep the strongest source pixel when several map to the same UV texel.
                        if ((color >>> 24) > (eyeImage.getPixelRGBA(targetX, targetY) >>> 24)) {
                            eyeImage.setPixelRGBA(targetX, targetY, color);
                        }
                    }
                }
            }
            ResourceLocation dynamicId = FREE_TEXTURE_IDS.pollFirst();
            if (dynamicId == null) {
                dynamicId = ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "dynamic/eyes/" + nextTextureId++);
            }
            minecraft.getTextureManager().register(dynamicId, new DynamicTexture(eyeImage));
            eyeImage = null; // The registered DynamicTexture owns the image.
            return new CachedEye(dynamicId, bytes);
        } catch (Exception error) {
            LOGGER.warn("Unable to extract glowing eye texture for {}: {}", key.baseTexture(), error.getMessage());
            return null;
        } finally {
            if (eyeImage != null) eyeImage.close();
            if (closeSource && source != null) source.close();
        }
    }

    /** Generates a standalone transparent `*_eye.png` template from a base skin PNG for player editing. */
    public static byte[] extractEyePng(byte[] basePng, WerewolfModelSet modelSet, WerewolfForm form) throws IOException {
        BufferedImage source = ImageIO.read(new ByteArrayInputStream(basePng));
        if (source == null) throw new IOException("Unable to decode base skin PNG for eye template");
        int width = source.getWidth();
        int height = source.getHeight();
        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        EyeSpec mask = spec(modelSet, form);
        for (int[] rect : mask.rects()) {
            int x0 = clamp((int) Math.floor(rect[0] * (double) width / mask.refW()), 0, width);
            int y0 = clamp((int) Math.floor(rect[1] * (double) height / mask.refH()), 0, height);
            int x1 = clamp(Math.max(x0 + 1, (int) Math.ceil(rect[2] * (double) width / mask.refW())), 0, width);
            int y1 = clamp(Math.max(y0 + 1, (int) Math.ceil(rect[3] * (double) height / mask.refH())), 0, height);
            for (int y = y0; y < y1; y++) {
                for (int x = x0; x < x1; x++) {
                    out.setRGB(x, y, source.getRGB(x, y));
                }
            }
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(out, "PNG", bytes);
        return bytes.toByteArray();
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private WerewolfEyeTextures() {}
}

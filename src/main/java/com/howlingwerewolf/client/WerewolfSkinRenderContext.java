package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfSkin;
import com.howlingwerewolf.WerewolfSkinIds;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.capability.WerewolfApi;
import net.minecraft.client.player.AbstractClientPlayer;

import java.util.Objects;

/** A render-only override, scoped to one preview entity and restored even if rendering fails. */
public final class WerewolfSkinRenderContext {
    private static final ThreadLocal<Preview> PREVIEW = new ThreadLocal<>();

    static ClientFormPresentation.Frame previewFrame(AbstractClientPlayer player) {
        return isPreview(player) ? PREVIEW.get().frame() : null;
    }

    public static void withPreview(AbstractClientPlayer player, WerewolfForm form,
                                   WerewolfSkin skin, Runnable render) {
        withPreview(player, form, "howlingwerewolf:" + skin.getId(), render);
    }

    public static void withPreview(AbstractClientPlayer player, WerewolfForm form,
                                   String skinId, Runnable render) {
        withPreview(player, form, WerewolfModelSet.CLASSIC, skinId, render);
    }

    public static void withPreview(AbstractClientPlayer player, WerewolfForm form,
                                   WerewolfModelSet modelSet, String skinId, Runnable render) {
        withPreview(player, form, modelSet, skinId, false, render);
    }

    public static void withPreview(AbstractClientPlayer player, WerewolfForm form, WerewolfModelSet modelSet,
                                   String skinId, boolean modernPlayerModel, Runnable render) {
        withPreview(player, form, modelSet, skinId, modernPlayerModel, true, render);
    }

    public static void withPreview(AbstractClientPlayer player, WerewolfForm form, WerewolfModelSet modelSet,
                                   String skinId, boolean modernPlayerModel, boolean glowingEyes, Runnable render) {
        withPreview(player, form, modelSet, skinId, modernPlayerModel, glowingEyes, null, render);
    }

    static void withPreview(AbstractClientPlayer player, WerewolfForm form, WerewolfModelSet modelSet,
                            String skinId, boolean modernPlayerModel, boolean glowingEyes,
                            ClientFormPresentation.Frame frame, Runnable render) {
        Preview previous = PREVIEW.get();
        PREVIEW.set(new Preview(Objects.requireNonNull(player), Objects.requireNonNull(form),
                Objects.requireNonNull(modelSet), Objects.requireNonNull(skinId), modernPlayerModel, glowingEyes, frame));
        try {
            render.run();
        } finally {
            if (previous == null) PREVIEW.remove();
            else PREVIEW.set(previous);
        }
    }

    public static boolean isPreview(AbstractClientPlayer player) {
        Preview preview = PREVIEW.get();
        return preview != null && preview.player() == player;
    }

    public static WerewolfForm getForm(AbstractClientPlayer player) {
        if (isPreview(player)) return PREVIEW.get().form();
        return WerewolfApi.get(player).map(data -> data.getForm()).orElse(WerewolfForm.HUMAN);
    }

    public static WerewolfSkin getSkin(AbstractClientPlayer player) {
        return WerewolfSkin.classicFor(getSkinId(player));
    }

    public static String getSkinId(AbstractClientPlayer player) {
        if (isPreview(player)) return PREVIEW.get().skinId();
        return WerewolfApi.get(player).map(data -> data.getSkinId()).orElse(WerewolfSkinIds.DEFAULT_ID);
    }

    public static WerewolfModelSet getModelSet(AbstractClientPlayer player) {
        if (isPreview(player)) return PREVIEW.get().modelSet();
        return WerewolfApi.get(player).map(data -> data.getModelSet()).orElse(WerewolfModelSet.CLASSIC);
    }

    static boolean usesModernPlayerModel(AbstractClientPlayer player) {
        Preview preview = PREVIEW.get();
        if (preview != null && preview.player() == player) {
            return preview.form() == WerewolfForm.WEREWOLF && preview.modelSet() == WerewolfModelSet.MODERN
                    && preview.modernPlayerModel();
        }
        return WerewolfApi.get(player).map(data -> data.getForm() == WerewolfForm.WEREWOLF
                && data.getModelSet() == WerewolfModelSet.MODERN && data.prefersModernPlayerModel()).orElse(false);
    }

    static boolean glowsEyes(AbstractClientPlayer player) {
        Preview preview = PREVIEW.get();
        if (preview != null && preview.player() == player) {
            return preview.glowingEyes();
        }
        return WerewolfApi.get(player).map(data -> data.glowsEyes()).orElse(true);
    }

    private record Preview(AbstractClientPlayer player, WerewolfForm form, WerewolfModelSet modelSet,
                           String skinId, boolean modernPlayerModel, boolean glowingEyes, ClientFormPresentation.Frame frame) {}

    private WerewolfSkinRenderContext() {}
}

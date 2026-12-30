package com.howlingwerewolf;

import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Stable Classic IDs. Each coat has exactly one Modern counterpart across all three forms. */
public enum WerewolfSkin {
    ADRIAN("adrian", ModernSkin.RUSTY, 0xFF967055),
    ASHEN("ashen", ModernSkin.ASHEN, 0xFF9A9EA1),
    ONYX("onyx", ModernSkin.BLACK, 0xFF4B4C51),
    IVORY("ivory", ModernSkin.SNOWY, 0xFFEEEFE5),
    CHESTNUT("chestnut", ModernSkin.CHESTNUT, 0xFFB18B79),
    PALE("pale", ModernSkin.PALE, 0xFFC1B7AF),
    SPOTTED("spotted", ModernSkin.SPOTTED, 0xFFC47B36),
    STRIPPED("stripped", ModernSkin.STRIPPED, 0xFFD4BA85),
    WOODS("woods", ModernSkin.WOODS, 0xFF60452D);

    private final String id;
    private final ModernSkin modern;
    private final int swatch;

    WerewolfSkin(String id, ModernSkin modern, int swatch) {
        this.id = id;
        this.modern = modern;
        this.swatch = swatch;
    }

    // Match the Modern catalog without changing the order of existing enum constants.
    public static final List<WerewolfSkin> CATALOG = Arrays.stream(values())
            .sorted(Comparator.comparing(WerewolfSkin::modern)).toList();

    public String getId() { return id; }
    public String skinId() { return HowlingWerewolf.MOD_ID + ":" + id; }
    public String textureFolder() { return "textures/entity/" + (this == ADRIAN ? "" : "skins/" + id + "/"); }
    public ModernSkin modern() { return modern; }
    public int swatch() { return swatch; }

    public static WerewolfSkin fromModern(ModernSkin modern) {
        return CATALOG.get(modern.ordinal());
    }

    /** Resolve either built-in family to its Classic counterpart, with the legacy default for unknown IDs. */
    public static WerewolfSkin classicFor(String skinId) {
        ModernSkin modern = ModernSkin.bySkinId(skinId);
        return modern == null ? byId(skinId) : fromModern(modern);
    }

    /** Only map built-ins. A resource-pack ID must never be mistaken for a Classic name. */
    public static @Nullable String counterpart(String id) {
        ModernSkin modern = ModernSkin.bySkinId(id);
        if (modern != null) return fromModern(modern).skinId();
        for (WerewolfSkin skin : CATALOG) {
            if (skin.id.equals(id) || skin.skinId().equals(id)) return skin.modern.skinId();
        }
        return null;
    }

    /** Older saves and unknown IDs retain the original Adrian appearance. */
    public static WerewolfSkin byId(String id) {
        for (WerewolfSkin skin : CATALOG) {
            if (skin.id.equals(id) || skin.skinId().equals(id)) return skin;
        }
        return ADRIAN;
    }
}

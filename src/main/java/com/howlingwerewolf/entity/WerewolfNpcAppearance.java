package com.howlingwerewolf.entity;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.ModernSkin;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.WerewolfSkin;

/** NPC appearance comes from tracked server entity data, independently of player preferences. */
public interface WerewolfNpcAppearance {
    WerewolfModelSet getNpcModelSet();
    ModernSkin getNpcCoat();
    WerewolfForm getNpcForm();
    default WerewolfSkin getNpcClassicCoat() { return WerewolfSkin.ADRIAN; }

    default String getNpcSkinId() {
        return getNpcModelSet() == WerewolfModelSet.MODERN ? getNpcCoat().skinId()
                : HowlingWerewolf.MOD_ID + ":" + getNpcClassicCoat().getId();
    }
}

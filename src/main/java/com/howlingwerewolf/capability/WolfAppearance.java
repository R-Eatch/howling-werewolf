/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.capability;

import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.WerewolfSkinIds;
import net.minecraft.nbt.CompoundTag;

final class WolfAppearance {
    String skinId = WerewolfModelSet.MODERN.defaultSkinId();
    WerewolfModelSet modelSet = WerewolfModelSet.MODERN;
    boolean modernPlayerModel;
    boolean glowingEyes = true;
    boolean equipmentShown = true;

    void save(CompoundTag tag) {
        tag.putString("Skin", skinId);
        tag.putString("ModelSet", modelSet.id());
        tag.putBoolean("ModernPlayerModel", modernPlayerModel);
        tag.putBoolean("GlowingEyes", glowingEyes);
        tag.putBoolean("ShowEquipment", equipmentShown);
    }

    void load(CompoundTag tag, boolean fresh) {
        set(WerewolfModelSet.byId(tag.contains("ModelSet") ? tag.getStringOr("ModelSet", "") : fresh ? "modern" : "classic"), tag.getStringOr("Skin", ""));
        modernPlayerModel = tag.getBooleanOr("ModernPlayerModel", false);
        // Optional since 1.5.1: emissive werewolf eyes default to on.
        glowingEyes = !tag.contains("GlowingEyes") || tag.getBooleanOr("GlowingEyes", false);
        // Optional since 1.3.3: older saves show their equipment.
        equipmentShown = !tag.contains("ShowEquipment") || tag.getBooleanOr("ShowEquipment", false);
    }

    void copyFrom(WolfAppearance other) {
        skinId = other.skinId;
        modelSet = other.modelSet;
        modernPlayerModel = other.modernPlayerModel;
        glowingEyes = other.glowingEyes;
        equipmentShown = other.equipmentShown;
    }

    void set(WerewolfModelSet set, String value) {
        modelSet = set == null ? WerewolfModelSet.CLASSIC : set;
        skinId = WerewolfSkinIds.normalize(value, modelSet);
    }

    boolean isDefault() {
        return modelSet == WerewolfModelSet.MODERN && skinId.equals(modelSet.defaultSkinId())
                && equipmentShown && !modernPlayerModel && glowingEyes;
    }
}

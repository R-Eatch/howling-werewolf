/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.capability;

import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.howlingwerewolf.ability.ScentTracking;
import net.minecraft.nbt.CompoundTag;

final class WolfAbilityState {
    long wolfSpiritCooldownEnd;
    long wolfSpiritExpireTime;
    long bloodyBiteCooldownEnd;
    long pounceCooldownEnd;
    long seismicHowlCooldownEnd;
    long scentTrackingCooldownEnd;
    long scentTrackingExpireTime;
    ScentTracking.Mode scentMode =
            ScentTracking.Mode.ALL_CREATURES;
    String scentTrackedEntityId = "";
    long moonbloodSurgeCooldownEnd;
    long moonbloodCrashTime;
    long moonbloodCrashVisualEnd;
    boolean spiritRegistryInitialized;
    final List<UUID> spiritWolfIds = new ArrayList<>();

    void save(CompoundTag tag) {
        tag.putLong("WolfSpiritCooldownEnd", wolfSpiritCooldownEnd);
        tag.putLong("WolfSpiritExpireTime", wolfSpiritExpireTime);
        if (spiritRegistryInitialized) tag.putBoolean("SpiritRegistryInitialized", true);
        tag.putLong("BloodyBiteCooldownEnd", bloodyBiteCooldownEnd);
        tag.putLong("PounceCooldownEnd", pounceCooldownEnd);
        tag.putLong("SeismicHowlCooldownEnd", seismicHowlCooldownEnd);
        tag.putLong("ScentTrackingCooldownEnd", scentTrackingCooldownEnd);
        tag.putLong("ScentTrackingExpireTime", scentTrackingExpireTime);
        tag.putString("ScentMode", scentMode.id());
        if (!scentTrackedEntityId.isEmpty()) tag.putString("ScentTrackedEntity", scentTrackedEntityId);
        tag.putLong("MoonbloodSurgeCooldownEnd", moonbloodSurgeCooldownEnd);
        tag.putLong("MoonbloodCrashTime", moonbloodCrashTime);
        if (moonbloodCrashVisualEnd != 0L) tag.putLong("MoonbloodCrashVisualEnd", moonbloodCrashVisualEnd);
        ListTag spiritTag = new ListTag();
        for (UUID id : spiritWolfIds) spiritTag.add(StringTag.valueOf(id.toString()));
        tag.put("SpiritWolves", spiritTag);
    }

    void load(CompoundTag tag) {
        wolfSpiritCooldownEnd = Math.max(0L, tag.getLongOr("WolfSpiritCooldownEnd", 0L));
        spiritRegistryInitialized = tag.getBooleanOr("SpiritRegistryInitialized", false);
        wolfSpiritExpireTime = Math.max(0L, tag.getLongOr("WolfSpiritExpireTime", 0L));
        bloodyBiteCooldownEnd = Math.max(0L, tag.getLongOr("BloodyBiteCooldownEnd", 0L));
        pounceCooldownEnd = Math.max(0L, tag.getLongOr("PounceCooldownEnd", 0L));
        seismicHowlCooldownEnd = Math.max(0L, tag.getLongOr("SeismicHowlCooldownEnd", 0L));
        scentTrackingCooldownEnd = Math.max(0L, tag.getLongOr("ScentTrackingCooldownEnd", 0L));
        scentTrackingExpireTime = Math.max(0L, tag.getLongOr("ScentTrackingExpireTime", 0L));
        scentMode = ScentTracking.Mode.byId(tag.getStringOr("ScentMode", ""));
        scentTrackedEntityId = tag.contains("ScentTrackedEntity")
                ? tag.getStringOr("ScentTrackedEntity", "").trim() : "";
        moonbloodSurgeCooldownEnd = Math.max(0L, tag.getLongOr("MoonbloodSurgeCooldownEnd", 0L));
        moonbloodCrashTime = Math.max(0L, tag.getLongOr("MoonbloodCrashTime", 0L));
        moonbloodCrashVisualEnd = Math.max(0L, tag.getLongOr("MoonbloodCrashVisualEnd", 0L));
        spiritWolfIds.clear();
        ListTag spiritTag = tag.getListOrEmpty("SpiritWolves");
        for (int i = 0; i < spiritTag.size(); i++) {
            try { spiritWolfIds.add(UUID.fromString(spiritTag.getStringOr(i, ""))); }
            catch (IllegalArgumentException ignored) {}
        }
    }

    void copyFrom(WolfAbilityState other) {
        wolfSpiritCooldownEnd = other.wolfSpiritCooldownEnd;
        wolfSpiritExpireTime = other.wolfSpiritExpireTime;
        bloodyBiteCooldownEnd = other.bloodyBiteCooldownEnd;
        pounceCooldownEnd = other.pounceCooldownEnd;
        seismicHowlCooldownEnd = other.seismicHowlCooldownEnd;
        scentTrackingCooldownEnd = other.scentTrackingCooldownEnd;
        scentTrackingExpireTime = other.scentTrackingExpireTime;
        scentMode = other.scentMode;
        scentTrackedEntityId = other.scentTrackedEntityId;
        moonbloodSurgeCooldownEnd = other.moonbloodSurgeCooldownEnd;
        moonbloodCrashTime = other.moonbloodCrashTime;
        moonbloodCrashVisualEnd = other.moonbloodCrashVisualEnd;
        spiritRegistryInitialized = other.spiritRegistryInitialized;
        spiritWolfIds.clear(); spiritWolfIds.addAll(other.spiritWolfIds);
    }

    void clearCooldowns() {
        wolfSpiritCooldownEnd = 0L;
        bloodyBiteCooldownEnd = 0L;
        pounceCooldownEnd = 0L;
        seismicHowlCooldownEnd = 0L;
        scentTrackingCooldownEnd = 0L;
        moonbloodSurgeCooldownEnd = 0L;
    }

    void clearActive() {
        wolfSpiritExpireTime = 0L;
        scentTrackingExpireTime = 0L;
        moonbloodCrashTime = 0L;
        moonbloodCrashVisualEnd = 0L;
    }

    boolean isDefault() {
        return wolfSpiritCooldownEnd == 0L && wolfSpiritExpireTime == 0L && bloodyBiteCooldownEnd == 0L
                && seismicHowlCooldownEnd == 0L && pounceCooldownEnd == 0L
                && scentTrackingCooldownEnd == 0L && scentTrackingExpireTime == 0L
                && scentMode == ScentTracking.Mode.ALL_CREATURES && scentTrackedEntityId.isEmpty()
                && moonbloodSurgeCooldownEnd == 0L && moonbloodCrashTime == 0L && moonbloodCrashVisualEnd == 0L
                && spiritWolfIds.isEmpty();
    }
}

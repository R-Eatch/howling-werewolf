/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.capability;

import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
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
        wolfSpiritCooldownEnd = Math.max(0L, tag.getLong("WolfSpiritCooldownEnd"));
        spiritRegistryInitialized = tag.getBoolean("SpiritRegistryInitialized");
        wolfSpiritExpireTime = Math.max(0L, tag.getLong("WolfSpiritExpireTime"));
        bloodyBiteCooldownEnd = Math.max(0L, tag.getLong("BloodyBiteCooldownEnd"));
        pounceCooldownEnd = Math.max(0L, tag.getLong("PounceCooldownEnd"));
        seismicHowlCooldownEnd = Math.max(0L, tag.getLong("SeismicHowlCooldownEnd"));
        scentTrackingCooldownEnd = Math.max(0L, tag.getLong("ScentTrackingCooldownEnd"));
        scentTrackingExpireTime = Math.max(0L, tag.getLong("ScentTrackingExpireTime"));
        scentMode = ScentTracking.Mode.byId(tag.getString("ScentMode"));
        scentTrackedEntityId = tag.contains("ScentTrackedEntity", Tag.TAG_STRING)
                ? tag.getString("ScentTrackedEntity").trim() : "";
        moonbloodSurgeCooldownEnd = Math.max(0L, tag.getLong("MoonbloodSurgeCooldownEnd"));
        moonbloodCrashTime = Math.max(0L, tag.getLong("MoonbloodCrashTime"));
        moonbloodCrashVisualEnd = Math.max(0L, tag.getLong("MoonbloodCrashVisualEnd"));
        spiritWolfIds.clear();
        ListTag spiritTag = tag.getList("SpiritWolves", Tag.TAG_STRING);
        for (int i = 0; i < spiritTag.size(); i++) {
            try { spiritWolfIds.add(UUID.fromString(spiritTag.getString(i))); }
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

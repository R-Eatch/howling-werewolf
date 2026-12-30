/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.capability.ModAttachments;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;

/** Entry point for reading the decoupled Silver-Oath Hunter attachment on any player. */
public final class HunterApi {
    /** Immutable client-side mirror of server-configured Hunter tuning (affixes, forge XP, tier passives). */
    public record SyncedTuning(
            double[] affixPerRank,
            int[] enhanceXpLevels,
            int[] ascendXpLevels,
            float[] hostileDamageBonuses,
            double[] naturalDamageReductions) {}

    /** Client-side mirror of server-authoritative Hunter path toggle and tuning (cleared on logout). */
    private static volatile Boolean clientSyncedPathEnabled;
    private static volatile Boolean clientSyncedTier4VoidEnabled;
    private static volatile Boolean clientSyncedTier4BlockEnabled;
    private static volatile SyncedTuning clientSyncedTuning;
    private static volatile Thread serverThread;
    private static volatile Thread clientRenderThread;

    public static void setServerThread(Thread thread) {
        serverThread = thread;
    }

    public static void setClientRenderThread(Thread thread) {
        clientRenderThread = thread;
    }

    public static void setClientSyncedToggles(Boolean pathEnabled, Boolean tier4VoidEnabled, Boolean tier4BlockEnabled) {
        clientSyncedPathEnabled = pathEnabled;
        clientSyncedTier4VoidEnabled = tier4VoidEnabled;
        clientSyncedTier4BlockEnabled = tier4BlockEnabled;
    }

    public static void setClientSyncedTuning(SyncedTuning tuning) {
        clientSyncedTuning = tuning;
    }

    public static void clearClientSyncedToggles() {
        clientSyncedPathEnabled = null;
        clientSyncedTier4VoidEnabled = null;
        clientSyncedTier4BlockEnabled = null;
        clientSyncedTuning = null;
    }

    private static boolean useClientSync() {
        Thread current = Thread.currentThread();
        if (serverThread != null && current == serverThread) return false;
        if (clientRenderThread != null && current == clientRenderThread) return true;
        return !com.howlingwerewolf.HWConfig.SPEC.isLoaded();
    }

    public static boolean isPathEnabledOnCurrentSide() {
        Boolean synced = useClientSync() ? clientSyncedPathEnabled : null;
        return synced != null ? synced : com.howlingwerewolf.HWConfig.isHunterPathEnabled();
    }

    public static boolean isTier4VoidEnabledOnCurrentSide() {
        Boolean synced = useClientSync() ? clientSyncedTier4VoidEnabled : null;
        return synced != null ? synced : com.howlingwerewolf.HWConfig.isTier4SwordVoidDamageEnabled();
    }

    public static boolean isTier4BlockEnabledOnCurrentSide() {
        Boolean synced = useClientSync() ? clientSyncedTier4BlockEnabled : null;
        return synced != null ? synced : com.howlingwerewolf.HWConfig.isTier4SwordBlockEnabled();
    }

    public static double affixPerRank(com.howlingwerewolf.hunter.gear.HunterAffix affix) {
        if (affix == null) return 0.0D;
        SyncedTuning t = useClientSync() ? clientSyncedTuning : null;
        if (t != null && affix.ordinal() < t.affixPerRank().length) {
            return t.affixPerRank()[affix.ordinal()];
        }
        return com.howlingwerewolf.HWConfig.hunterAffixPerRank(affix);
    }

    public static int enhanceXpLevels(int gearTier) {
        SyncedTuning t = useClientSync() ? clientSyncedTuning : null;
        if (t != null && gearTier >= 0 && gearTier < t.enhanceXpLevels().length) {
            return t.enhanceXpLevels()[gearTier];
        }
        return com.howlingwerewolf.HWConfig.hunterEnhanceXpLevels(gearTier);
    }

    public static int ascendXpLevels(int targetTier) {
        SyncedTuning t = useClientSync() ? clientSyncedTuning : null;
        if (t != null && targetTier >= 0 && targetTier < t.ascendXpLevels().length) {
            return t.ascendXpLevels()[targetTier];
        }
        return com.howlingwerewolf.HWConfig.hunterAscendXpLevels(targetTier);
    }

    public static float tierHostileDamageBonus(int hunterTier) {
        int clamped = Math.clamp(hunterTier, 0, HunterTier.MAX_TIER);
        SyncedTuning t = useClientSync() ? clientSyncedTuning : null;
        if (t != null && clamped < t.hostileDamageBonuses().length) {
            return t.hostileDamageBonuses()[clamped];
        }
        return com.howlingwerewolf.HWConfig.hunterTierHostileDamageBonus(clamped);
    }

    public static double tierNaturalDamageReduction(int hunterTier) {
        int clamped = Math.clamp(hunterTier, 0, HunterTier.MAX_TIER);
        SyncedTuning t = useClientSync() ? clientSyncedTuning : null;
        if (t != null && clamped < t.naturalDamageReductions().length) {
            return t.naturalDamageReductions()[clamped];
        }
        return com.howlingwerewolf.HWConfig.hunterTierNaturalDamageReduction(clamped);
    }

    public static Optional<HunterData> get(Player player) {
        if (player == null) return Optional.empty();
        return Optional.of(player.getAttachedOrCreate(ModAttachments.HUNTER));
    }

    public static boolean canParticipate(Player player) {
        return com.howlingwerewolf.ability.SkillUse.canAct(player);
    }

    /** A frozen oath still prevents infection and conversion by commands. */
    public static boolean hasOath(Player player) {
        return get(player).map(HunterData::hasHunterOath).orElse(false);
    }

    public static boolean isHunter(Player player) {
        return get(player).map(HunterData::isHunter).orElse(false);
    }

    public static int tierLevel(Player player) {
        return get(player).map(HunterData::getTierLevel).orElse(0);
    }

    public static int reputation(Player player) {
        return get(player).map(HunterData::getReputationLevel).orElse(0);
    }

    public static boolean canUseEquipmentTier(Player player, int equipmentTier) {
        if (equipmentTier <= 0) return true;
        HunterData data = get(player).orElse(null);
        if (data == null || data.isSuspended() || equipmentTier > HunterTier.MAX_WEAPON_TIER) return false;
        if (data.canUseEquipmentTier(equipmentTier)) return true;
        if (!data.hunterPathEnabled() || Math.min(equipmentTier, HunterTier.MAX_TIER) > data.maxHunterTier()
                || equipmentTier == HunterTier.MAX_WEAPON_TIER && !data.tier4WeaponsEnabled()) return false;
        return com.howlingwerewolf.identity.Identity.grantsEquipment(player, equipmentTier);
    }

    private HunterApi() {}
}

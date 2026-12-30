/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.identity;

import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.entity.AlphaMinionEntity;
import com.howlingwerewolf.entity.AlphaWerewolfEntity;
import com.howlingwerewolf.entity.HunterEntity;
import com.howlingwerewolf.entity.SettlementLeaderEntity;
import com.howlingwerewolf.entity.TribeWerewolfEntity;
import com.howlingwerewolf.entity.WerewolfCompanionEntity;
import com.howlingwerewolf.entity.WerewolfEntity;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterRank;
import com.howlingwerewolf.trial.WerewolfTitle;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.Map;

/**
 * Read-only facts for interactions, never an entitlement to another mod's progression.
 * A missing rank is unknown. Unknown wolf form is human. Providers must not call of() recursively.
 */
public record Identity(boolean wolfBlood, boolean transformed, boolean hunter, boolean vampire,
                       WerewolfTitle wolfRank, HunterRank hunterRank, boolean crownedHunter) {
    public enum Role { PLAYER, WILD, TRIBE, CHIEF, MERCHANT, COMPANION, ALPHA, REINFORCEMENT,
        HUNTER, WARDEN, OTHER }
    public enum Attitude { DEFAULT, NEUTRAL, FRIENDLY, HOSTILE }

    public interface Provider {
        Identity identify(LivingEntity entity);

        /** Explicit opt-in only for an add-on managing both native HW progressions. */
        default boolean permitsNativeHybrid(Player player) { return false; }

        /** Optional equipment licence. Never grants an oath, skill, trial or forging rights. */
        default boolean grantsEquipment(Player player, int gearTier) { return false; }

        default Attitude attitude(LivingEntity observer, LivingEntity target) { return Attitude.DEFAULT; }
    }

    public static final Identity NONE = new Identity(false, false, false, false, null, null, false);
    private static final Identity WOLF = new Identity(true, true, false, false, null, null, false);
    private static final Identity ALPHA = new Identity(true, true, false, false, WerewolfTitle.ALPHA, null, false);
    private static final Identity HUNTER = new Identity(false, false, true, false, null, null, false);
    private static final Map<ResourceLocation, Provider> PROVIDERS = new java.util.concurrent.ConcurrentSkipListMap<>();

    public Identity {
        transformed &= wolfBlood;
        if (!wolfBlood) wolfRank = null;
        if (!hunter) hunterRank = null;
        crownedHunter &= hunter;
    }

    public static void register(ResourceLocation source, Provider provider) {
        if (PROVIDERS.putIfAbsent(source, provider) != null) throw new IllegalArgumentException(source.toString());
    }

    public static Role role(Entity target) {
        if (target instanceof Player) return Role.PLAYER;
        if (target instanceof HunterEntity) return Role.HUNTER;
        if (target instanceof SettlementLeaderEntity leader) return leader.isWarden() ? Role.WARDEN : Role.CHIEF;
        if (target instanceof WerewolfCompanionEntity companion) return companion.isRecruited() ? Role.COMPANION : Role.MERCHANT;
        if (target instanceof TribeWerewolfEntity) return Role.TRIBE;
        if (target instanceof AlphaWerewolfEntity) return Role.ALPHA;
        if (target instanceof AlphaMinionEntity) return Role.REINFORCEMENT;
        if (target instanceof WerewolfEntity wolf) return wolf.isSummonedByAlpha() ? Role.REINFORCEMENT : Role.WILD;
        return Role.OTHER;
    }

    public static Identity nativeIdentity(LivingEntity entity) {
        if (entity instanceof Player player) {
            var wolf = WerewolfApi.get(player).orElse(null);
            var hunter = HunterApi.get(player).orElse(null);
            return wolf == null || hunter == null ? NONE : from(wolf, hunter);
        }
        return switch (role(entity)) {
            case HUNTER, WARDEN -> HUNTER;
            case ALPHA -> ALPHA;
            case CHIEF, TRIBE, MERCHANT, COMPANION, REINFORCEMENT, WILD -> WOLF;
            default -> NONE;
        };
    }

    public static Identity from(WerewolfData wolf, HunterData oath) {
        boolean awake = wolf != null && wolf.isWerewolf();
        boolean hunter = oath != null && oath.isHunter();
        boolean blood = awake || wolf != null && wolf.isInfected();
        if (!blood && !hunter) return NONE;
        return new Identity(blood, awake && wolf.isTransformed(), hunter, false,
                awake ? wolf.getTitle() : null, hunter ? oath.rank() : null, hunter && oath.hasDefeatedHunterAlpha());
    }

    /** Query one external source without inferring ownership from merged flags. */
    public static Identity fromSource(ResourceLocation source, LivingEntity entity) {
        var provider = PROVIDERS.get(source);
        if (provider == null) return NONE;
        var result = provider.identify(entity);
        return result == null ? NONE : result;
    }

    public static Identity of(Entity target) {
        if (!(target instanceof LivingEntity living)) return NONE;
        Identity result = nativeIdentity(living);
        if (PROVIDERS.isEmpty()) return result;
        for (Provider provider : PROVIDERS.values()) {
            Identity extra = provider.identify(living);
            if (extra == null || extra == NONE) continue;
            result = new Identity(result.wolfBlood || extra.wolfBlood, result.transformed || extra.transformed,
                    result.hunter || extra.hunter, result.vampire || extra.vampire,
                    result.wolfRank != null ? result.wolfRank : extra.wolfRank,
                    result.hunterRank != null ? result.hunterRank : extra.hunterRank,
                    result.crownedHunter || extra.crownedHunter);
        }
        return result;
    }

    public static boolean grantsEquipment(Player player, int tier) {
        for (Provider provider : PROVIDERS.values()) if (provider.grantsEquipment(player, tier)) return true;
        return false;
    }

    /** Physical weakness is independent of a viewer's detection ability. */
    public static boolean exposedWolf(Entity entity) { return of(entity).transformed(); }

    public static boolean permitsNativeHybrid(Player player) {
        for (Provider provider : PROVIDERS.values()) if (provider.permitsNativeHybrid(player)) return true;
        return false;
    }

    static Attitude override(LivingEntity observer, LivingEntity target) {
        for (Provider provider : PROVIDERS.values()) {
            Attitude value = provider.attitude(observer, target);
            if (value != Attitude.DEFAULT) return value;
        }
        return Attitude.DEFAULT;
    }
}

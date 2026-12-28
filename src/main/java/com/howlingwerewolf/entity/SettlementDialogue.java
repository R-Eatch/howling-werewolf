package com.howlingwerewolf.entity;

import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.content.PeltArmor;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.trial.WerewolfTitle;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server-side settlement speech. Contextual triggers share a cooldown, and only the closest visitor hears ambient lines. */
public final class SettlementDialogue {
    private final SettlementLeaderEntity leader;
    private final Map<UUID, Long> recentTrades = new HashMap<>();
    private long nextAmbient;
    private long nextCombat;
    long nextHealShout;
    private long fullMoonDay = -1;

    SettlementDialogue(SettlementLeaderEntity leader) { this.leader = leader; }

    void greet(ServerPlayer player) {
        if (!allowTradeSpeech(player, 60)) return;
        var data = WerewolfApi.get(player).orElseThrow();
        var hunterData = com.howlingwerewolf.hunter.HunterApi.get(player).orElse(null);
        String context = resolveGreetingContext(leader.isWarden(), data, hunterData, PeltArmor.wearingSet(player));
        int alternatives = greetingAlternatives(leader.isWarden(), context);
        say(player, "greet." + context + "." + leader.getRandom().nextInt(alternatives));
        say(player, "trade.open");
    }

    /** Number of localized greeting variants registered for each leader/context pair (5 for all Alpha-victory tiers). */
    public static int greetingAlternatives(boolean isWarden, String context) {
        return switch (context) {
            case "alpha", "wolf_alpha", "hunter_alpha" -> 5;
            case "human" -> isWarden ? 3 : 2;
            default -> 2;
        };
    }

    /** Resolves the greeting dialogue category for both Moonwardens and Tribe Chiefs across all Hunter & Werewolf ranks. */
    public static String resolveGreetingContext(boolean isWarden, @Nullable WerewolfData wolf,
                                                @Nullable HunterData hunter, boolean wearingHunterGear) {
        if (isWarden) {
            if (wolf != null && wolf.isWerewolf()) {
                return "wolf_" + wolfTitleId(wolf);
            }
            if (wolf != null && wolf.isInfected()) {
                return "infected";
            }
            if (hunter != null && hunter.isHunter()) {
                return hunter.hasDefeatedHunterAlpha() ? "hunter_alpha" : "hunter_tier" + hunter.getTierLevel();
            }
            if (wearingHunterGear) {
                return "hunter_gear";
            }
            return "human";
        }
        if (hunter != null && hunter.isHunter()) {
            return hunter.hasDefeatedHunterAlpha() ? "hunter_alpha" : "hunter_tier" + hunter.getTierLevel();
        }
        if (wolf != null && wolf.isWerewolf()) {
            if (wolf.hasDefeatedAlpha() || wolf.isBeastMode()) {
                return "alpha";
            }
            if (wolf.isQuadrupedMode()) {
                return "quadruped";
            }
            return "wolf_" + wolfTitleId(wolf);
        }
        if (wolf != null && wolf.isInfected()) {
            return "infected";
        }
        return "human";
    }

    /** Resolves the Moonwarden's combat callout prefix when engaging a werewolf target. */
    public static String resolveWardenCombatCategory(@Nullable WerewolfData wolf) {
        if (wolf != null && wolf.isWerewolf()) {
            if (wolf.hasDefeatedAlpha() || wolf.isBeastMode()) return "combat.spot_alpha";
            if (wolf.getTitle() == WerewolfTitle.PRIME) return "combat.spot_prime";
        }
        return "combat.spot_werewolf";
    }

    private static String wolfTitleId(WerewolfData wolf) {
        return switch (wolf.getTitle()) {
            case ALPHA -> "alpha";
            case PRIME -> "prime";
            case BETA -> "beta";
            case GAMMA -> "gamma";
            case OMEGA -> "omega";
        };
    }

    public static String alphaSummonDialogueKey(boolean hunterTrial) {
        return hunterTrial
                ? "message.howlingwerewolf.hunter.alpha_trial.alpha_says_summon"
                : "message.howlingwerewolf.trial.alpha_says_summon";
    }

    void refuseSiegeHunter(ServerPlayer player) {
        if (!allowTradeSpeech(player, 40)) return;
        say(player, "refuse_siege_hunter." + leader.getRandom().nextInt(3));
    }

    void traded(ServerPlayer player) {
        if (allowTradeSpeech(player, 100)) say(player, "trade.done");
    }

    private boolean allowTradeSpeech(ServerPlayer player, long cooldown) {
        long now = leader.level().getGameTime();
        recentTrades.values().removeIf(until -> until <= now);
        return recentTrades.putIfAbsent(player.getUUID(), now + cooldown) == null;
    }

    void fighting(LivingEntity target) {
        if (leader.level().getGameTime() < nextCombat) return;
        ServerPlayer player = target instanceof ServerPlayer recipient ? recipient : nearestPlayer(16);
        if (player == null) return;
        if (leader.isWarden() && !HunterEntity.isWerewolfTarget(target)) return;
        String cue;
        if (leader.isWarden()) {
            WerewolfData targetWolf = target instanceof ServerPlayer sp ? WerewolfApi.get(sp).orElse(null) : null;
            cue = resolveWardenCombatCategory(targetWolf) + "." + leader.getRandom().nextInt(2);
        } else {
            cue = "combat.defend.0";
        }
        nextCombat = leader.level().getGameTime() + 300;
        say(player, cue);
    }

    void defendPlayer(ServerPlayer player) {
        if (leader.level().getGameTime() < nextCombat) return;
        nextCombat = leader.level().getGameTime() + 300;
        say(player, "combat.defend_player");
    }

    void healSquad() {
        long now = leader.level().getGameTime();
        if (now < nextHealShout || now < nextCombat) return;
        ServerPlayer player = nearestPlayer(14);
        if (player == null) return;
        nextHealShout = now + 20 * 60;
        nextCombat = now + 200;
        say(player, "combat.heal_squad");
    }

    void idle() {
        long now = leader.level().getGameTime();
        if (leader.isTrading() || now < nextAmbient) return;
        if (!leader.isWarden() && (!leader.hasSettlement() || !leader.isWithinHome())) return;
        if (nextAmbient == 0) {
            nextAmbient = now + 1200 + leader.getRandom().nextInt(1201);
            return;
        }
        long day = Math.floorDiv(leader.level().getOverworldClockTime(), 24000);
        boolean fullMoon = Math.floorMod(day, 8) == 0;
        if (fullMoon && (com.howlingwerewolf.world.SettlementPositions.isDay(leader.level()) || fullMoonDay == day)) return;
        ServerPlayer player = nearestPlayer(10);
        if (player == null) return;
        nextAmbient = now + 2400 + leader.getRandom().nextInt(1201);
        if (fullMoon) fullMoonDay = day;
        say(player, fullMoon ? "ambient.full_moon" : "ambient.idle." + leader.getRandom().nextInt(7));
    }

    private ServerPlayer nearestPlayer(double distance) {
        return leader.level().getNearestPlayer(leader.getX(), leader.getY(), leader.getZ(), distance,
                player -> player.isAlive() && !player.isSpectator()) instanceof ServerPlayer player ? player : null;
    }

    private void say(ServerPlayer player, String key) {
        String faction = leader.isWarden() ? "warden" : "chief";
        player.sendSystemMessage(Component.literal("<").append(leader.getName()).append("> ")
                .append(Component.translatable("dialogue.howlingwerewolf." + faction + "." + key)));
    }
}

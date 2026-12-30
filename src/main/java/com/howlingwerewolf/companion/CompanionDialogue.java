/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.companion;

import com.howlingwerewolf.identity.Identity;
import com.howlingwerewolf.trial.WerewolfTitle;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.hunter.HunterData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;

/** Original bilingual lines: fixed ritual vows, with restrained contextual variations. */
public final class CompanionDialogue {
    private static final Map<String, Integer> VARIANTS = Map.ofEntries(
            Map.entry("follow", 5), Map.entry("guard", 5), Map.entry("rest", 5),
            Map.entry("inventory", 2), Map.entry("upgrade", 2), Map.entry("renamed", 2),
            Map.entry("reskinned", 2), Map.entry("combat", 5), Map.entry("wounded", 4),
            Map.entry("victory", 4), Map.entry("farewell", 2), Map.entry("fallen", 2),
            Map.entry("idle_follow", 3), Map.entry("idle_guard", 3), Map.entry("idle_rest", 3),
            Map.entry("sort", 3), Map.entry("sort_idle_found", 2),
            Map.entry("sleep_start", 3), Map.entry("sleep_wake", 3), Map.entry("sleep_yield", 2),
            Map.entry("full_moon", 2), Map.entry("sunrise", 1), Map.entry("rain", 1),
            Map.entry("player_low_hp", 1), Map.entry("player_beast", 2),
            Map.entry("biome.taiga", 1), Map.entry("biome.nether", 3), Map.entry("biome.end", 3),
            Map.entry("location.village", 3), Map.entry("location.tribe", 3), Map.entry("water", 1));
    private static final Set<String> RELIABLE = Set.of(
            "follow", "guard", "rest", "sort", "sort_idle_found", "fallen", "wounded",
            "sleep_start", "sleep_wake", "sleep_yield");

    public static String key(String occasion, RandomSource random) {
        int count = VARIANTS.getOrDefault(occasion, 0);
        return "dialogue.howlingwerewolf.companion." + occasion + (count == 0 ? "" : "." + random.nextInt(count));
    }
    public static void say(ServerPlayer player, CompanionRecord record, String occasion) {
        if (!record.belongsTo(player.getUUID())) return;
        var server = player.level().getServer();
        var data = CompanionSavedData.get(server);
        // Keep the requested greeting/vow/hunt/return/revival lines reliable. Ambient responses
        // share a cooldown across entity replacements, so recall cannot reset their chat limit.
        if (VARIANTS.containsKey(occasion) && !RELIABLE.contains(occasion)
                && !data.allowSpeech(record.id, server.overworld().getGameTime())) return;
        sendLine(player, record, occasion, data);
    }

    static void sendLine(ServerPlayer player, CompanionRecord record, String occasion, CompanionSavedData data) {
        String custom = data.address(record.owner);
        Component address = custom.isEmpty() ? Component.translatable("dialogue.howlingwerewolf.companion.address_default") : Component.literal(custom);
        player.sendSystemMessage(Component.literal("<" + record.name() + "> ")
                .append(Component.translatable(key(occasion, player.getRandom()), address)));
    }
    public static String resolveMerchantKey(String occasion, @Nullable WerewolfData wolf,
                                            @Nullable HunterData hunter, int variantIndex) {
        return merchantKey(occasion, Identity.from(wolf, hunter), variantIndex);
    }

    private static String merchantKey(String occasion, Identity visitor, int variantIndex) {
        boolean variant = switch (occasion) {
            case "greeting", "traded", "idle", "farewell" -> true;
            default -> false;
        };
        String suffix = variant ? "." + variantIndex : "";
        if (visitor.wolfBlood()) {
            if (visitor.wolfRank() == WerewolfTitle.ALPHA) {
                return "dialogue.howlingwerewolf.merchant.wolf_alpha." + occasion + suffix;
            }
            return "dialogue.howlingwerewolf.merchant." + occasion + suffix;
        }
        if (visitor.hunter()) {
            if (visitor.crownedHunter() && "greeting".equals(occasion)) {
                return "dialogue.howlingwerewolf.merchant.hunter_alpha.greeting" + suffix;
            }
            return "dialogue.howlingwerewolf.merchant.hunter." + occasion + suffix;
        }
        return "dialogue.howlingwerewolf.merchant.human." + occasion + suffix;
    }

    public static void sendMerchant(ServerPlayer player, Component name, String occasion, RandomSource random) {
        String key = merchantKey(occasion, Identity.of(player), random.nextInt(2));
        player.sendSystemMessage(Component.literal("<").append(name).append("> ").append(Component.translatable(key)));
    }
    private CompanionDialogue() {}
}

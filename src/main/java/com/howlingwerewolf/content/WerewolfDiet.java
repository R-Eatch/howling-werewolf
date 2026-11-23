package com.howlingwerewolf.content;

import com.howlingwerewolf.HWConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Evaluates whether a food item counts as meat for transformed werewolves without Hard Life. */
public final class WerewolfDiet {
    private static volatile RuleSet cache = new RuleSet(List.of(), List.of());

    private record RuleSet(List<? extends String> source, List<Rule> rules) {}

    private record Rule(boolean tagOnly, String pattern) {
        boolean matches(String value) {
            return wildcardMatches(pattern, value);
        }
    }

    public static boolean isAllowedMeat(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(ModTags.WEREWOLF_MEAT)) return true;
        List<Rule> rules = compiledRules();
        if (rules.isEmpty()) return false;

        String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().toLowerCase(Locale.ROOT);
        List<String> tagIds = null;
        for (Rule rule : rules) {
            if (!rule.tagOnly() && rule.matches(itemId)) return true;
            if (tagIds == null) {
                tagIds = stack.typeHolder().tags()
                        .map(tag -> tag.location().toString().toLowerCase(Locale.ROOT))
                        .toList();
            }
            for (String tagId : tagIds) {
                if (rule.matches(tagId)) return true;
            }
        }
        return false;
    }

    private static List<Rule> compiledRules() {
        List<? extends String> raw = HWConfig.SPEC.isLoaded()
                ? HWConfig.ADDITIONAL_WEREWOLF_MEAT_ENTRIES.get()
                : List.of("*meat*", "#c:foods/raw_fish", "#c:foods/cooked_fish");
        RuleSet snapshot = cache;
        if (snapshot.source().equals(raw)) return snapshot.rules();

        List<? extends String> source = List.copyOf(raw);
        List<Rule> compiled = new ArrayList<>(source.size());
        for (String entry : source) {
            String trimmed = entry.trim().toLowerCase(Locale.ROOT);
            if (trimmed.isEmpty()) continue;
            boolean tagOnly = trimmed.startsWith("#");
            String pattern = tagOnly ? trimmed.substring(1).trim() : trimmed;
            if (!pattern.isEmpty()) compiled.add(new Rule(tagOnly, pattern));
        }
        RuleSet updated = new RuleSet(source, List.copyOf(compiled));
        cache = updated;
        return updated.rules();
    }

    /** Matches '*' wildcards without compiling a regular expression. */
    static boolean wildcardMatches(String pattern, String text) {
        int p = 0, t = 0, starIdx = -1, matchIdx = 0;
        while (t < text.length()) {
            if (p < pattern.length() && pattern.charAt(p) == text.charAt(t)) {
                p++;
                t++;
            } else if (p < pattern.length() && pattern.charAt(p) == '*') {
                starIdx = p++;
                matchIdx = t;
            } else if (starIdx != -1) {
                p = starIdx + 1;
                t = ++matchIdx;
            } else {
                return false;
            }
        }
        while (p < pattern.length() && pattern.charAt(p) == '*') p++;
        return p == pattern.length();
    }

    private WerewolfDiet() {}
}

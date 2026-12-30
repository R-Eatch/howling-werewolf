package com.howlingwerewolf.content;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class AlphaWerewolfBadgeItem extends Item {
    /** Isolated holder so offline unit tests can exercise tooltip formatting without triggering Item.<clinit>. */
    public static final class Tooltip {
        // Display only. The server always computes awards from its own common config.
        private static volatile String clientXpRate = "";

        public static void setClientXpRate(String rate) {
            clientXpRate = rate;
        }

        public static MutableComponent experienceTooltip() {
            String rate = clientXpRate;
            String key = "item.howlingwerewolf.alpha_werewolf_badge.desc2";
            if (rate.isEmpty()) return Component.translatable(key + ".default");
            if ("0".equals(rate)) return Component.translatable(key + ".disabled");
            return Component.translatable(key, rate);
        }

        private Tooltip() {}
    }

    public static void setClientXpRate(String rate) {
        Tooltip.setClientXpRate(rate);
    }

    public static MutableComponent experienceTooltip() {
        return Tooltip.experienceTooltip();
    }

    public AlphaWerewolfBadgeItem() {
        super(new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.howlingwerewolf.alpha_werewolf_badge.desc")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(experienceTooltip()
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.howlingwerewolf.alpha_werewolf_badge.desc3")
                .withStyle(ChatFormatting.GRAY));
    }
}

package com.howlingwerewolf.content;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;


public final class AlphaWerewolfBadgeItem extends Item {
    /** Pure display holder kept outside Item's static initializer so offline unit tests need no FML loader. */
    public static final class Tooltip {
        private static volatile String clientXpRate = "";

        public static void setClientXpRate(String rate) { clientXpRate = rate; }

        public static net.minecraft.network.chat.MutableComponent experienceTooltip() {
            String rate = clientXpRate;
            String key = "item.howlingwerewolf.alpha_werewolf_badge.desc2";
            if (rate.isEmpty()) return Component.translatable(key + ".default");
            if ("0".equals(rate)) return Component.translatable(key + ".disabled");
            return Component.translatable(key, rate);
        }

        private Tooltip() {}
    }

    public static void setClientXpRate(String rate) { Tooltip.setClientXpRate(rate); }

    public static net.minecraft.network.chat.MutableComponent experienceTooltip() { return Tooltip.experienceTooltip(); }

    public AlphaWerewolfBadgeItem(Item.Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("item.howlingwerewolf.alpha_werewolf_badge.desc")
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(experienceTooltip()
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("item.howlingwerewolf.alpha_werewolf_badge.desc3")
                .withStyle(ChatFormatting.GRAY));
    }
}

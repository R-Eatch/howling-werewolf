/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.client;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.content.HunterCrossbowItem;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperties;
import org.jetbrains.annotations.Nullable;

public final class HunterItemModelProperties {
    public static void register() {
        RangeSelectItemModelProperties.ID_MAPPER.put(Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "hunter_tier"), Tier.CODEC);
        RangeSelectItemModelProperties.ID_MAPPER.put(Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "crossbow_pull"), CrossbowPull.CODEC);
    }

    private record Tier() implements RangeSelectItemModelProperty {
        private static final MapCodec<Tier> CODEC = MapCodec.unit(Tier::new);

        @Override
        public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
            return HunterForgeRules.getTier(stack);
        }

        @Override
        public MapCodec<Tier> type() {
            return CODEC;
        }
    }

    private record CrossbowPull() implements RangeSelectItemModelProperty {
        private static final MapCodec<CrossbowPull> CODEC = MapCodec.unit(CrossbowPull::new);

        @Override
        public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
            LivingEntity user = owner == null ? null : owner.asLivingEntity();
            if (user == null || !user.isUsingItem() || user.getUseItem() != stack || CrossbowItem.isCharged(stack)) return 0;
            return Math.clamp(user.getTicksUsingItem() / (float) HunterCrossbowItem.chargeTicks(stack, user), 0.0F, 1.0F);
        }

        @Override
        public MapCodec<CrossbowPull> type() {
            return CODEC;
        }
    }

    private HunterItemModelProperties() {}
}

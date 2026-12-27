package com.howlingwerewolf.content;

import com.howlingwerewolf.HowlingWerewolf;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;

public final class ModTags {
    public static final TagKey<Item> WEREWOLF_MEAT = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "werewolf_meat"));
    /** Datapack hook for silver weapons supplied by other mods. */
    public static final TagKey<Item> SILVER_WEAPONS = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "silver_weapons"));
    /** Mobs immune to the transformed Alpha-slayer werewolf intimidation aura (in addition to bosses and Alpha minions). */
    public static final TagKey<EntityType<?>> ALPHA_FEAR_IMMUNE = TagKey.create(Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "alpha_fear_immune"));

    private ModTags() {}
}

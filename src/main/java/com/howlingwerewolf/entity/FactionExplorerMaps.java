package com.howlingwerewolf.entity;

import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.content.ModRegistry;
import com.howlingwerewolf.entity.WerewolfTrades.MerchantRole;
import com.howlingwerewolf.world.SettlementPositions;
import com.howlingwerewolf.world.VillageWatchtower;
import com.howlingwerewolf.world.WerewolfTribe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.EnumSet;
import java.util.Optional;
import java.util.function.BooleanSupplier;

final class FactionExplorerMaps {
    private static final int SEARCH_RADIUS = 8; // Rings in the structure placement grid.
    private static final int EMERALDS = 14;
    private static final int MAX_USES = 2;
    private static final String SEARCHES_TAG = "ExplorerMapSearches";

    private enum Destination {
        TRIBE("werewolf_tribe", WerewolfTribe.TAG, () -> HWConfig.GENERATE_WEREWOLF_TRIBES.get(),
                MerchantRole.WARDEN, MapDecorationTypes.TAIGA_VILLAGE),
        WATCHTOWER("hunter_watchtower", VillageWatchtower.TAG, () -> HWConfig.GENERATE_HUNTER_WATCHTOWERS.get(),
                MerchantRole.CHIEF, MapDecorationTypes.WOODLAND_MANSION);

        private final String id;
        private final TagKey<Structure> structures;
        private final BooleanSupplier generationEnabled;
        private final MerchantRole seller;
        private final Holder<MapDecorationType> decoration;

        Destination(String id, TagKey<Structure> structures, BooleanSupplier generationEnabled,
                    MerchantRole seller, Holder<MapDecorationType> decoration) {
            this.id = id;
            this.structures = structures;
            this.generationEnabled = generationEnabled;
            this.seller = seller;
            this.decoration = decoration;
        }

        private Component mapName() {
            return Component.translatable("item.howlingwerewolf." + id + "_explorer_map");
        }

        private boolean matches(MerchantOffer offer) {
            ItemStack result = offer.getResult();
            return result.is(Items.FILLED_MAP) && mapName().equals(result.get(DataComponents.ITEM_NAME));
        }

        private void applyMapModel(ItemStack map) {
            // 26.3 moved map icon colors from MAP_COLOR to item models.
            if (Identifier.withDefaultNamespace("filled_map").equals(map.get(DataComponents.ITEM_MODEL))) {
                map.set(DataComponents.ITEM_MODEL, ModRegistry.id(id + "_explorer_map"));
            }
        }

        private void addOffer(ServerLevel level, BlockPos origin, MerchantOffers offers) {
            var structuresInTag = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(structures);
            if (structuresInTag.isEmpty()) return;
            var generator = level.getChunkSource().getGenerator();
            var targets = structuresInTag.get();
            var match = generator.findNearestMapStructure(level, targets, origin, SEARCH_RADIUS, true);
            if (match == null) match = generator.findNearestMapStructure(level, targets, origin, SEARCH_RADIUS, false);
            if (match == null) return;
            BlockPos target = SettlementPositions.mainPieceCenter(level, match.getFirst(), match.getSecond());
            if (target == null) return;

            ItemStack map = MapItem.create(level, target.getX(), target.getZ(), (byte) 2, true, true);
            MapItem.renderBiomePreviewMap(level, map);
            MapItemSavedData.addTargetDecoration(map, target, "+", decoration);
            map.set(DataComponents.ITEM_NAME, mapName());
            applyMapModel(map);
            offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, EMERALDS),
                    Optional.of(new ItemCost(Items.COMPASS)), map, MAX_USES, 0, 0.0F));
        }
    }

    private final EnumSet<Destination> searched = EnumSet.noneOf(Destination.class);

    /** Prepare the explorer slots when the trading list is opened, including lists from older saves. */
    void prepare(ServerLevel level, BlockPos origin, MerchantOffers offers, MerchantRole role) {
        boolean canLocate = level.dimension() == Level.OVERWORLD
                && level.getServer().getWorldGenSettings().options().generateStructures();
        for (Destination destination : Destination.values()) {
            if (!canLocate || (role != destination.seller && role != MerchantRole.BROTHER)
                    || !destination.generationEnabled.getAsBoolean()) {
                offers.removeIf(destination::matches);
                searched.remove(destination);
            } else {
                var existing = offers.stream().filter(destination::matches).findFirst();
                existing.ifPresent(offer -> destination.applyMapModel(offer.getResult()));
                if (searched.add(destination) && existing.isEmpty()) {
                    destination.addOffer(level, origin, offers);
                }
            }
        }
    }

    void save(CompoundTag tag) {
        if (!searched.isEmpty()) tag.put(SEARCHES_TAG, saveSearches());
    }

    void load(CompoundTag tag) {
        loadSearches(tag.getCompound(SEARCHES_TAG));
    }

    void save(ValueOutput output) {
        if (!searched.isEmpty()) output.store(SEARCHES_TAG, CompoundTag.CODEC, saveSearches());
    }

    void load(ValueInput input) {
        loadSearches(input.read(SEARCHES_TAG, CompoundTag.CODEC));
    }

    private CompoundTag saveSearches() {
        CompoundTag searches = new CompoundTag();
        for (Destination destination : searched) searches.putBoolean(destination.id, true);
        return searches;
    }

    private void loadSearches(Optional<CompoundTag> saved) {
        searched.clear();
        saved.ifPresent(searches -> {
            for (Destination destination : Destination.values()) {
                if (searches.getBooleanOr(destination.id, false)) searched.add(destination);
            }
        });
    }
}

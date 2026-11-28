package com.howlingwerewolf.mixin;

import com.howlingwerewolf.world.SettlementPositions;
import com.howlingwerewolf.world.WerewolfTribe;
import com.howlingwerewolf.world.VillageWatchtower;
import com.mojang.datafixers.util.Pair;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.commands.LocateCommand;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LocateCommand.class)
abstract class LocateWatchtowerMixin {
    @ModifyVariable(method = "locateStructure", at = @At("STORE"), ordinal = 0)
    private static Pair<BlockPos, Holder<Structure>> howling$showSettlementPosition(Pair<BlockPos, Holder<Structure>> found,
                                                                             CommandSourceStack source) {
        if (found == null || !(found.getSecond().is(VillageWatchtower.TAG) || found.getSecond().is(WerewolfTribe.TAG))) return found;
        BlockPos center = SettlementPositions.mainPieceCenter(source.getLevel(), found.getFirst(), found.getSecond());
        return center == null ? found : Pair.of(center, found.getSecond());
    }
}

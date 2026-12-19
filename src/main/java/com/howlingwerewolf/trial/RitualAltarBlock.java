package com.howlingwerewolf.trial;

import com.howlingwerewolf.moonfall.MoonfallHints;
import com.howlingwerewolf.moonfall.MoonfallRitual;

import com.howlingwerewolf.companion.CompanionRitual;
import com.howlingwerewolf.trial.stage.StageTrialController;
import com.howlingwerewolf.trial.stage.StageTrialType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public final class RitualAltarBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = box(1.0D, 0.0D, 1.0D, 15.0D, 12.0D, 15.0D);
    private final boolean central;

    public RitualAltarBlock(Properties properties, boolean central) {
        super(properties);
        this.central = central;
    }

    public boolean isCentral() {
        return central;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                               CollisionContext context) {
        return SHAPE;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof RitualAltarBlockEntity altar)) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && held.isEmpty() && !altar.getOffering().isEmpty()) {
            if (!level.isClientSide && !altar.isCompanionRitualActive()) altar.returnOffering(player);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        boolean validOffering = !altar.isTrialActive() && !altar.isCompanionRitualActive()
                && (MoonOathRitual.acceptsOffering(held, central) || MoonfallRitual.accepts(held, central));
        if (validOffering && MoonfallRitual.reserved(player, pos)) return InteractionResult.CONSUME;
        if (altar.getOffering().isEmpty() && validOffering) {
            if (!level.isClientSide) {
                altar.setOffering(held.copyWithCount(1));
                if (!player.getAbilities().instabuild) held.shrink(1);
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME,
                        SoundSource.BLOCKS, 0.8F, central ? 0.72F : 1.15F);
                if (level instanceof net.minecraft.server.level.ServerLevel world) {
                    MoonfallHints.onOfferingPlaced(world, pos, central, altar.getOffering());
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        // Forge 1.20.1 retries PASS with the offhand. Claim an empty main-hand ritual click
        // on both sides, while leaving offhand offerings and unrelated item use available.
        if (!central || hand != InteractionHand.MAIN_HAND || !held.isEmpty()) return InteractionResult.PASS;
        if (MoonfallRitual.activate(player, altar)) return InteractionResult.sidedSuccess(level.isClientSide);
        boolean occupied = altar.isTrialActive() || altar.isCompanionRitualActive();
        boolean alpha = altar.hasExpectedOffering();
        if (!occupied && !alpha && !MoonOathRitual.SUMMON_BROTHER.matchesOffering(altar.getOffering(), true)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
        if (occupied) {
            AlphaTrialManager.reject(serverPlayer, "message.howlingwerewolf.trial.already_active");
        } else if (alpha) {
            AlphaTrialManager.tryStart(serverPlayer, pos);
        } else {
            var outer = MoonOathRitual.findOuterAltars(serverPlayer.serverLevel(), pos);
            if (MoonOathRitual.SUMMON_BROTHER.matchesOuterAltars(outer)) {
                CompanionRitual.tryStart(serverPlayer, pos);
            } else {
                for (StageTrialType stage : StageTrialType.values()) {
                    if (stage.ritual().matchesOuterAltars(outer)) {
                        StageTrialController.tryStart(serverPlayer, pos, stage);
                        return InteractionResult.CONSUME;
                    }
                }
                AlphaTrialManager.reject(serverPlayer, "message.howlingwerewolf.trial.structure_invalid");
            }
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState oldState, Level level, BlockPos pos, BlockState newState,
                         boolean moving) {
        if (!oldState.is(newState.getBlock())
                && level.getBlockEntity(pos) instanceof RitualAltarBlockEntity altar) {
            if (!level.isClientSide && altar.isTrialActive()) {
                AlphaTrialManager.fail(altar, AlphaTrialManager.FailureReason.ALTAR_BROKEN);
            } else if (!level.isClientSide && !central) {
                for (BlockPos offset : MoonOathRitual.OUTER_OFFSETS) {
                    BlockPos center = pos.subtract(offset);
                    if (level.hasChunkAt(center) && level.getBlockEntity(center) instanceof RitualAltarBlockEntity active
                            && active.isTrialActive() && active.getStageType() != null) {
                        AlphaTrialManager.fail(active, AlphaTrialManager.FailureReason.ALTAR_BROKEN);
                    }
                }
            }
            altar.dropOffering();
            CompanionRitual.cancel(altar);
        }
        super.onRemove(oldState, level, pos, newState, moving);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RitualAltarBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T>
    getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return central ? createTickerHelper(type, com.howlingwerewolf.content.ModBlockEntities.RITUAL_ALTAR.get(),
                    com.howlingwerewolf.client.ClientRitualVisuals::trackAltar) : null;
        }
        return createTickerHelper(type, com.howlingwerewolf.content.ModBlockEntities.RITUAL_ALTAR.get(),
                RitualAltarBlockEntity::serverTick);
    }
}

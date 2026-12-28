/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.forge;

import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.hunter.HunterTrialType;
import com.howlingwerewolf.hunter.content.HunterBlockEntities;
import com.howlingwerewolf.hunter.content.HunterItems;
import com.howlingwerewolf.hunter.trial.HunterAlphaTrialManager;
import com.howlingwerewolf.hunter.trial.HunterContractItem;
import com.howlingwerewolf.hunter.trial.HunterTrialManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Silver-Oath Tempering Anvil:
 * - Right-click normally to open gear tempering, rerolling, mending, and tier ascension (T0 -> T3 armor, T0 -> T4 weapons).
 * - Right-click with Eclipse Silver Cores (x4) and an Alpha Werewolf Badge to place offerings directly on the anvil
 *   and ignite the Tier 3 Hunter Alpha Trial sanctuary!
 * - Sneak-right-click empty hand to reclaim unconsumed offerings. Right-click a ready anvil to ignite.
 */
public final class SilverForgeAnvilBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape BASE = Block.box(2, 0, 2, 14, 4, 14);
    private static final VoxelShape X_STEM = Block.box(4, 4, 5, 12, 10, 11);
    private static final VoxelShape Z_STEM = Block.box(5, 4, 4, 11, 10, 12);
    private static final VoxelShape X_TOP = Block.box(0, 10, 3, 16, 16, 13);
    private static final VoxelShape Z_TOP = Block.box(3, 10, 0, 13, 16, 16);
    private static final VoxelShape X_SHAPE = Shapes.or(BASE, X_STEM, X_TOP);
    private static final VoxelShape Z_SHAPE = Shapes.or(BASE, Z_STEM, Z_TOP);

    public SilverForgeAnvilBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getClockWise());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction dir = state.getValue(FACING);
        return dir.getAxis() == Direction.Axis.X ? X_SHAPE : Z_SHAPE;
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SilverForgeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != HunterBlockEntities.SILVER_FORGE_ANVIL.get()) return null;
        return level.isClientSide
                ? (l, p, s, be) -> SilverForgeBlockEntity.clientTick(l, p, s, (SilverForgeBlockEntity) be)
                : (l, p, s, be) -> SilverForgeBlockEntity.serverTick(l, p, s, (SilverForgeBlockEntity) be);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        boolean isCore = stack.is(HunterItems.ECLIPSE_SILVER_CORE.get());
        boolean isBadge = stack.is(ModItems.ALPHA_WEREWOLF_BADGE.get());

        boolean isContract = stack.getItem() instanceof HunterContractItem;
        if (isCore || isBadge || isContract) {
            if (level.isClientSide) {
                return InteractionResult.SUCCESS;
            }
            if (!(player instanceof ServerPlayer serverPlayer)
                    || !(level.getBlockEntity(pos) instanceof SilverForgeBlockEntity anvil)) {
                return InteractionResult.CONSUME;
            }
            if (!com.howlingwerewolf.HWConfig.isHunterPathEnabled()) {
                serverPlayer.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.path_disabled")
                        .withStyle(ChatFormatting.RED));
                return InteractionResult.CONSUME;
            }
            if (anvil.isTrialActive()) {
                serverPlayer.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.alpha_trial.anvil_busy")
                        .withStyle(ChatFormatting.RED));
                return InteractionResult.CONSUME;
            }
            ServerLevel server = serverPlayer.serverLevel();

            if (isContract) {
                if (!com.howlingwerewolf.HWConfig.isHunterTrialsEnabled()) {
                    serverPlayer.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.trials_disabled")
                            .withStyle(ChatFormatting.RED));
                    return InteractionResult.CONSUME;
                }
                HunterTrialType trial = ((HunterContractItem) stack.getItem()).trial();
                if (anvil.hasAlphaOfferings()) {
                    serverPlayer.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.trial.anvil_has_offerings")
                            .withStyle(ChatFormatting.RED), true);
                    return InteractionResult.CONSUME;
                }
                if (anvil.hasPlacedContract()) {
                    if (anvil.getPlacedContract() == trial) {
                        HunterTrialManager.tryStart(serverPlayer, anvil, trial, false);
                    } else {
                        serverPlayer.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.trial.anvil_has_offerings")
                                .withStyle(ChatFormatting.RED), true);
                    }
                    return InteractionResult.CONSUME;
                }
                if (anvil.placeContract(trial)) {
                    if (!serverPlayer.getAbilities().instabuild) stack.shrink(1);
                    server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 1.0F, 1.25F);
                    server.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.9F, 1.05F);
                    server.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5D, pos.getY() + 1.18D,
                            pos.getZ() + 0.5D, 14, 0.30D, 0.25D, 0.30D, 0.04D);
                    HunterTrialManager.tryStart(serverPlayer, anvil, trial, false);
                }
                return InteractionResult.CONSUME;
            }

            if (!com.howlingwerewolf.HWConfig.isHunterTrialsEnabled()
                    || !com.howlingwerewolf.HWConfig.isTier4WeaponsEnabled()
                    || com.howlingwerewolf.HWConfig.maxHunterTier() < com.howlingwerewolf.hunter.HunterTier.MAX_TIER) {
                serverPlayer.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.alpha_trial.disabled")
                        .withStyle(ChatFormatting.RED));
                return InteractionResult.CONSUME;
            }
            if (anvil.hasPlacedContract()) {
                serverPlayer.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.trial.anvil_has_offerings")
                        .withStyle(ChatFormatting.RED), true);
                return InteractionResult.CONSUME;
            }
            if (isCore) {
                if (anvil.addCore()) {
                    if (!serverPlayer.getAbilities().instabuild) stack.shrink(1);
                    server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 1.0F, 1.18F);
                    server.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.35F, 1.55F);
                    server.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5D, pos.getY() + 1.15D,
                            pos.getZ() + 0.5D, 14, 0.35D, 0.25D, 0.35D, 0.04D);
                    if (anvil.hasAllOfferings()) {
                        HunterAlphaTrialManager.tryStart(serverPlayer, anvil);
                    } else {
                        serverPlayer.displayClientMessage(Component.translatable(
                                anvil.hasAlphaBadge()
                                        ? "message.howlingwerewolf.hunter.alpha_trial.placed_core"
                                        : "message.howlingwerewolf.hunter.alpha_trial.placed_core_need_badge",
                                anvil.getPlacedCores(), SilverForgeBlockEntity.REQUIRED_CORES)
                                .withStyle(ChatFormatting.AQUA), true);
                    }
                } else if (anvil.hasAllOfferings()) {
                    HunterAlphaTrialManager.tryStart(serverPlayer, anvil);
                } else {
                    serverPlayer.displayClientMessage(Component.translatable(
                            "message.howlingwerewolf.hunter.alpha_trial.cores_full_need_badge")
                            .withStyle(ChatFormatting.GOLD), true);
                }
                return InteractionResult.CONSUME;
            }

            // Alpha Werewolf Badge placement
            if (anvil.placeAlphaBadge()) {
                if (!serverPlayer.getAbilities().instabuild) stack.shrink(1);
                server.playSound(null, pos, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 1.0F, 0.85F);
                server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5D, pos.getY() + 1.25D,
                        pos.getZ() + 0.5D, 18, 0.30D, 0.30D, 0.30D, 0.04D);
                if (anvil.hasAllOfferings()) {
                    HunterAlphaTrialManager.tryStart(serverPlayer, anvil);
                } else {
                    int needed = SilverForgeBlockEntity.REQUIRED_CORES - anvil.getPlacedCores();
                    serverPlayer.displayClientMessage(Component.translatable(
                            "message.howlingwerewolf.hunter.alpha_trial.placed_badge_need_cores", needed)
                            .withStyle(ChatFormatting.GOLD), true);
                }
            } else if (anvil.hasAllOfferings()) {
                HunterAlphaTrialManager.tryStart(serverPlayer, anvil);
            } else {
                int needed = SilverForgeBlockEntity.REQUIRED_CORES - anvil.getPlacedCores();
                serverPlayer.displayClientMessage(Component.translatable(
                        "message.howlingwerewolf.hunter.alpha_trial.badge_ready_need_cores", needed)
                        .withStyle(ChatFormatting.GOLD), true);
            }
            return InteractionResult.CONSUME;
        }

        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            if (level.getBlockEntity(pos) instanceof SilverForgeBlockEntity anvil) {
                if (anvil.isTrialActive()) {
                    serverPlayer.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.alpha_trial.anvil_busy")
                            .withStyle(ChatFormatting.RED));
                    return InteractionResult.CONSUME;
                }
                if (serverPlayer.getMainHandItem().isEmpty() && anvil.hasAnyOfferings()) {
                    if (serverPlayer.isShiftKeyDown()) {
                        anvil.returnOfferings(serverPlayer);
                        serverPlayer.displayClientMessage(Component.translatable(
                                "message.howlingwerewolf.hunter.alpha_trial.offerings_returned")
                                .withStyle(ChatFormatting.GRAY), true);
                        return InteractionResult.CONSUME;
                    }
                    if (anvil.hasPlacedContract()) {
                        HunterTrialManager.tryStart(serverPlayer, anvil, anvil.getPlacedContract(), false);
                        return InteractionResult.CONSUME;
                    }
                    if (anvil.hasAllOfferings()) {
                        HunterAlphaTrialManager.tryStart(serverPlayer, anvil);
                        return InteractionResult.CONSUME;
                    }
                }
            }
            if (!com.howlingwerewolf.HWConfig.isHunterPathEnabled()) {
                serverPlayer.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.path_disabled")
                        .withStyle(ChatFormatting.RED));
                return InteractionResult.CONSUME;
            }
            if (!com.howlingwerewolf.HWConfig.isHunterGearForgingEnabled()) {
                serverPlayer.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.forging_disabled")
                        .withStyle(ChatFormatting.RED));
                return InteractionResult.CONSUME;
            }
            serverPlayer.openMenu(new SimpleMenuProvider(
                    (id, inventory, p) -> new SilverForgeMenu(id, inventory, ContainerLevelAccess.create(level, pos)),
                    Component.translatable("screen.howlingwerewolf.hunter_forge.title")));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof SilverForgeBlockEntity anvil) {
            if (anvil.isAlphaTrialActive()) {
                HunterAlphaTrialManager.fail(anvil, HunterAlphaTrialManager.FailureReason.ANVIL_BROKEN);
            } else if (anvil.isContractTrialActive()) {
                HunterTrialManager.failForAnvil(anvil, true);
            }
            // Forced trials do not consume pre-existing offerings.
            if (!movedByPiston) {
                anvil.dropOfferings();
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        boolean hasOfferings = level.getBlockEntity(pos) instanceof SilverForgeBlockEntity anvil
                && (anvil.hasAnyOfferings() || anvil.isTrialActive());
        if (random.nextInt(hasOfferings ? 2 : 5) == 0) {
            double x = pos.getX() + 0.25D + random.nextDouble() * 0.5D;
            double y = pos.getY() + 1.02D;
            double z = pos.getZ() + 0.25D + random.nextDouble() * 0.5D;
            level.addParticle(hasOfferings && random.nextBoolean() ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.END_ROD,
                    x, y, z, 0.0D, 0.022D, 0.0D);
        }
    }
}

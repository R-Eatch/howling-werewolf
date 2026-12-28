/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.forge;

import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.hunter.HunterTrialType;
import com.howlingwerewolf.hunter.content.HunterBlockEntities;
import com.howlingwerewolf.hunter.content.HunterItems;
import com.howlingwerewolf.hunter.trial.HunterAlphaTrialManager;
import com.howlingwerewolf.hunter.trial.HunterTrialManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Block entity backing the Silver-Oath Tempering Anvil.
 * Stores ritual offerings (up to 4 Eclipse Silver Cores + 1 Alpha Werewolf Badge) placed on the anvil
 * and synchronizes active Hunter Alpha Trial state (ignition progress, Alpha phase, revival phase)
 * to nearby clients for both Particle and Enhanced 3D barrier & summoning choreography.
 */
public final class SilverForgeBlockEntity extends BlockEntity {
    public static final int PHASE_IDLE = 0;
    public static final int PHASE_ACTIVATION = 1;
    public static final int PHASE_ALPHA = 2;
    public static final int PHASE_CONTRACT_ACTIVATION = 3;
    public static final int PHASE_CONTRACT_BATTLE = 4;
    public static final int REQUIRED_CORES = 4;

    private static volatile net.minecraft.world.level.block.entity.BlockEntityTicker<SilverForgeBlockEntity> clientTicker;

    public static void registerClientTicker(net.minecraft.world.level.block.entity.BlockEntityTicker<SilverForgeBlockEntity> ticker) {
        clientTicker = ticker;
    }

    private int placedCores;
    private boolean hasAlphaBadge;
    private int placedContract;
    private @Nullable UUID trialOwner;
    private int trialPhase = PHASE_IDLE;
    private int activeContract;
    private int ritualTicks;
    private @Nullable UUID alphaId;
    private boolean alphaRevived;
    private int missingAlphaTicks;

    private final Map<Integer, Long> barrierRipples = new HashMap<>();
    private long lastRippleCleanup;
    private long clientSnapshotTick;

    public SilverForgeBlockEntity(BlockPos pos, BlockState state) {
        super(HunterBlockEntities.SILVER_FORGE_ANVIL.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SilverForgeBlockEntity anvil) {
        if (anvil.isAlphaTrialActive()) {
            HunterAlphaTrialManager.tick(anvil);
        } else if (anvil.isContractTrialActive()) {
            HunterTrialManager.tickAnvil(anvil);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, SilverForgeBlockEntity anvil) {
        var ticker = clientTicker;
        if (ticker != null) ticker.tick(level, pos, state, anvil);
    }

    public static ItemStack contractStack(@Nullable HunterTrialType type) {
        if (type == null) return ItemStack.EMPTY;
        return switch (type) {
            case FOREST_PURGE -> new ItemStack(HunterItems.CONTRACT_FOREST_PURGE.get());
            case TRIBE_CRACKDOWN -> new ItemStack(HunterItems.CONTRACT_TRIBE_CRACKDOWN.get());
            case MOON_RECKONING -> new ItemStack(HunterItems.CONTRACT_MOON_RECKONING.get());
        };
    }

    public int getPlacedCores() { return placedCores; }
    public boolean hasAlphaBadge() { return hasAlphaBadge; }
    public boolean hasAlphaOfferings() { return placedCores > 0 || hasAlphaBadge; }
    public @Nullable HunterTrialType getPlacedContract() { return HunterTrialType.byTargetTier(placedContract); }
    public boolean hasPlacedContract() { return placedContract > 0; }
    public @Nullable HunterTrialType getActiveContract() { return HunterTrialType.byTargetTier(activeContract); }
    public boolean hasAnyOfferings() { return placedCores > 0 || hasAlphaBadge || placedContract > 0; }
    public boolean hasAllOfferings() { return placedCores >= REQUIRED_CORES && hasAlphaBadge; }

    public boolean addCore() {
        if (isTrialActive() || hasPlacedContract() || placedCores >= REQUIRED_CORES) return false;
        placedCores++;
        changedAndSync();
        return true;
    }

    public boolean placeAlphaBadge() {
        if (isTrialActive() || hasPlacedContract() || hasAlphaBadge) return false;
        hasAlphaBadge = true;
        changedAndSync();
        return true;
    }

    public boolean placeContract(@Nullable HunterTrialType type) {
        if (type == null || isTrialActive() || hasAnyOfferings()) return false;
        placedContract = type.targetTier();
        changedAndSync();
        return true;
    }

    public void consumeOfferingsForTrial() {
        placedCores = 0;
        hasAlphaBadge = false;
        changedAndSync();
    }

    public void consumeContractForTrial() {
        placedContract = 0;
        changedAndSync();
    }

    public void returnOfferings(Player player) {
        if (placedCores > 0) {
            ItemStack cores = new ItemStack(HunterItems.ECLIPSE_SILVER_CORE.get(), placedCores);
            placedCores = 0;
            if (!player.getInventory().add(cores)) player.drop(cores, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        if (hasAlphaBadge) {
            ItemStack badge = new ItemStack(ModItems.ALPHA_WEREWOLF_BADGE.get(), 1);
            hasAlphaBadge = false;
            if (!player.getInventory().add(badge)) player.drop(badge, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        if (placedContract > 0) {
            ItemStack contract = contractStack(getPlacedContract());
            placedContract = 0;
            if (!contract.isEmpty() && !player.getInventory().add(contract)) player.drop(contract, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        changedAndSync();
    }

    public void dropOfferings() {
        if (level == null || level.isClientSide()) return;
        if (placedCores > 0) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5D, worldPosition.getY() + 0.95D,
                    worldPosition.getZ() + 0.5D, new ItemStack(HunterItems.ECLIPSE_SILVER_CORE.get(), placedCores));
            placedCores = 0;
        }
        if (hasAlphaBadge) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5D, worldPosition.getY() + 0.95D,
                    worldPosition.getZ() + 0.5D, new ItemStack(ModItems.ALPHA_WEREWOLF_BADGE.get(), 1));
            hasAlphaBadge = false;
        }
        if (placedContract > 0) {
            ItemStack contract = contractStack(getPlacedContract());
            placedContract = 0;
            if (!contract.isEmpty()) {
                Containers.dropItemStack(level, worldPosition.getX() + 0.5D, worldPosition.getY() + 0.95D,
                        worldPosition.getZ() + 0.5D, contract);
            }
        }
    }

    public boolean isTrialActive() { return trialPhase != PHASE_IDLE; }
    public boolean isAlphaTrialActive() { return trialPhase == PHASE_ACTIVATION || trialPhase == PHASE_ALPHA; }
    public boolean isContractTrialActive() { return trialPhase == PHASE_CONTRACT_ACTIVATION || trialPhase == PHASE_CONTRACT_BATTLE; }
    public boolean isActivationPhase() { return trialPhase == PHASE_ACTIVATION || trialPhase == PHASE_CONTRACT_ACTIVATION; }
    public @Nullable UUID getTrialOwner() { return trialOwner; }
    public int getTrialPhase() { return trialPhase; }
    public int getRitualTicks() { return ritualTicks; }
    public @Nullable UUID getAlphaId() { return alphaId; }
    public boolean isAlphaRevived() { return alphaRevived; }
    public int incrementMissingAlphaTicks() { return ++missingAlphaTicks; }
    public void resetMissingAlphaTicks() { missingAlphaTicks = 0; }

    public void startTrial(UUID owner) {
        trialOwner = owner;
        trialPhase = PHASE_ACTIVATION;
        activeContract = 0;
        ritualTicks = 0;
        alphaId = null;
        alphaRevived = false;
        missingAlphaTicks = 0;
        barrierRipples.clear();
        changedAndSync();
    }

    public void startContractTrial(UUID owner, HunterTrialType type) {
        trialOwner = owner;
        trialPhase = PHASE_CONTRACT_ACTIVATION;
        activeContract = type.targetTier();
        ritualTicks = 0;
        alphaId = null;
        alphaRevived = false;
        missingAlphaTicks = 0;
        barrierRipples.clear();
        changedAndSync();
    }

    public void advanceRitualTick() {
        ritualTicks++;
        if (ritualTicks % 5 == 0) changedAndSync();
        else setChanged();
    }

    public void beginAlphaPhase(UUID id) {
        trialPhase = PHASE_ALPHA;
        alphaId = id;
        changedAndSync();
    }

    public void beginContractBattlePhase() {
        if (trialPhase != PHASE_CONTRACT_ACTIVATION) return;
        trialPhase = PHASE_CONTRACT_BATTLE;
        changedAndSync();
    }

    public void markAlphaRevived() {
        if (alphaRevived) return;
        alphaRevived = true;
        changedAndSync();
    }

    public void resetTrial() {
        trialOwner = null;
        trialPhase = PHASE_IDLE;
        activeContract = 0;
        ritualTicks = 0;
        alphaId = null;
        alphaRevived = false;
        missingAlphaTicks = 0;
        barrierRipples.clear();
        changedAndSync();
    }

    public boolean allowBarrierRipple(int entityId, long now) {
        if (now - lastRippleCleanup >= 20) {
            barrierRipples.values().removeIf(expiry -> expiry <= now);
            lastRippleCleanup = now;
        }
        if (barrierRipples.getOrDefault(entityId, Long.MIN_VALUE) > now) return false;
        barrierRipples.put(entityId, now + 8);
        return true;
    }

    public double clientRitualAge(double gameTime) {
        return ritualTicks + Math.clamp(gameTime - clientSnapshotTick, 0.0D, 5.0D);
    }

    private void changedAndSync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof net.minecraft.server.level.ServerLevel) {
            if (isAlphaTrialActive()) HunterAlphaTrialManager.fail(this, HunterAlphaTrialManager.FailureReason.ANVIL_BROKEN);
            else if (isContractTrialActive()) HunterTrialManager.failForAnvil(this, true);
            dropOfferings();
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void saveAdditional(ValueOutput tag) {
        super.saveAdditional(tag);
        if (placedCores > 0) tag.putInt("PlacedCores", placedCores);
        if (hasAlphaBadge) tag.putBoolean("HasAlphaBadge", true);
        if (placedContract > 0) tag.putInt("PlacedContract", placedContract);
        if (trialOwner != null) tag.store("TrialOwner", UUIDUtil.CODEC, trialOwner);
        if (trialPhase != PHASE_IDLE) tag.putInt("TrialPhase", trialPhase);
        if (activeContract > 0) tag.putInt("ActiveContract", activeContract);
        if (ritualTicks > 0) tag.putInt("RitualTicks", ritualTicks);
        if (alphaId != null) tag.store("AlphaId", UUIDUtil.CODEC, alphaId);
        if (alphaRevived) tag.putBoolean("AlphaRevived", true);
    }

    @Override
    protected void loadAdditional(ValueInput tag) {
        super.loadAdditional(tag);
        placedCores = Math.clamp(tag.getIntOr("PlacedCores", 0), 0, REQUIRED_CORES);
        hasAlphaBadge = tag.getBooleanOr("HasAlphaBadge", false);
        trialOwner = tag.read("TrialOwner", UUIDUtil.CODEC).orElse(null);
        placedContract = Math.clamp(tag.getIntOr("PlacedContract", 0), 0, 3);
        trialPhase = Math.clamp(tag.getIntOr("TrialPhase", 0), PHASE_IDLE, PHASE_CONTRACT_BATTLE);
        activeContract = Math.clamp(tag.getIntOr("ActiveContract", 0), 0, 3);
        ritualTicks = Math.max(0, tag.getIntOr("RitualTicks", 0));
        alphaId = tag.read("AlphaId", UUIDUtil.CODEC).orElse(null);
        alphaRevived = tag.getBooleanOr("AlphaRevived", false);
        if (level != null && level.isClientSide()) {
            clientSnapshotTick = level.getGameTime();
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        return saveWithoutMetadata(provider);
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

}

package com.howlingwerewolf.trial;

import com.howlingwerewolf.content.ModBlockEntities;
import com.howlingwerewolf.trial.stage.StageTrialType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class RitualAltarBlockEntity extends BlockEntity {
    public static final int PHASE_IDLE = 0;
    public static final int PHASE_ACTIVATION = 1;
    public static final int PHASE_HUNTERS = 2;
    public static final int PHASE_ALPHA = 3;

    private ItemStack offering = ItemStack.EMPTY;
    private UUID trialOwner;
    private int trialPhase;
    private byte trialKind;
    private int stageWave;
    private final Set<UUID> stageMobIds = new LinkedHashSet<>();
    private long stageStartedAt = -1;
    private final List<ItemStack> stageOfferings = new ArrayList<>();
    private int missingStageMobTicks;
    private int ritualTicks;
    private final List<UUID> hunterIds = new ArrayList<>();
    private UUID alphaId;
    private boolean alphaRevived;
    private final Map<Integer, Long> barrierRipples = new HashMap<>();
    private long lastRippleCleanup;
    private long clientSnapshotTick;
    private UUID companionSummoner;
    private int companionRitualTicks;

    public RitualAltarBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RITUAL_ALTAR.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  RitualAltarBlockEntity altar) {
        if (altar.isCentral() && altar.isTrialActive()) AlphaTrialManager.tick(altar);
        if (altar.isCentral() && altar.isCompanionRitualActive()) com.howlingwerewolf.companion.CompanionRitual.tick(altar);
    }

    public boolean isCentral() {
        return getBlockState().getBlock() instanceof RitualAltarBlock block && block.isCentral();
    }

    public ItemStack getOffering() {
        return offering;
    }

    public void setOffering(ItemStack stack) {
        offering = stack.copyWithCount(Math.min(1, stack.getCount()));
        changedAndSync();
    }

    public boolean hasExpectedOffering() {
        return MoonOathRitual.ALPHA_TRIAL.matchesOffering(offering, isCentral());
    }

    public void consumeOffering() {
        offering = ItemStack.EMPTY;
        changedAndSync();
    }

    public void returnOffering(Player player) {
        if (offering.isEmpty()) return;
        ItemStack returning = offering;
        offering = ItemStack.EMPTY;
        if (!player.getInventory().add(returning)) player.drop(returning, false);
        changedAndSync();
    }

    public void dropOffering() {
        if (offering.isEmpty() || level == null || level.isClientSide()) return;
        Containers.dropItemStack(level, worldPosition.getX() + 0.5D,
                worldPosition.getY() + 0.8D, worldPosition.getZ() + 0.5D, offering);
        offering = ItemStack.EMPTY;
    }

    public void startTrial(UUID owner) {
        startTrial(owner, null, List.of());
    }

    public void startTrial(UUID owner, @Nullable StageTrialType stage, List<ItemStack> offerings) {
        trialKind = stage == null ? 0 : (byte) stage.stageNumber();
        stageStartedAt = stage == null || level == null ? -1 : level.getGameTime();
        stageOfferings.clear();
        offerings.forEach(stack -> stageOfferings.add(stack.copy()));
        trialOwner = owner;
        trialPhase = PHASE_ACTIVATION;
        ritualTicks = 0;
        hunterIds.clear();
        alphaId = null;
        alphaRevived = false;
        barrierRipples.clear();
        changedAndSync();
    }

    public void resetTrial() {
        trialOwner = null;
        trialPhase = PHASE_IDLE;
        trialKind = 0;
        stageStartedAt = -1;
        stageWave = 0;
        stageMobIds.clear();
        stageOfferings.clear();
        missingStageMobTicks = 0;
        ritualTicks = 0;
        hunterIds.clear();
        alphaId = null;
        alphaRevived = false;
        barrierRipples.clear();
        changedAndSync();
    }

    public boolean isTrialActive() { return trialPhase != PHASE_IDLE; }
    public UUID getTrialOwner() { return trialOwner; }
    public int getTrialPhase() { return trialPhase; }
    public int getRitualTicks() {
        return stageStartedAt >= 0 && level != null
                ? (int) Math.clamp(level.getGameTime() - stageStartedAt, 0, Integer.MAX_VALUE) : ritualTicks;
    }
    public List<UUID> getHunterIds() { return hunterIds; }
    public byte getTrialKind() { return trialKind; }
    public @Nullable StageTrialType getStageType() { return StageTrialType.byNumber(trialKind); }
    public int getActivationTicks() {
        StageTrialType stage = getStageType();
        return stage == null ? AlphaTrialManager.ACTIVATION_TICKS : StageTrialType.IGNITION_TICKS;
    }
    public long getStageStartedAt() { return stageStartedAt; }
    public int getStageWave() { return stageWave; }
    public List<UUID> getStageMobIds() { return List.copyOf(stageMobIds); }
    public boolean tracksStageMob(UUID id) { return stageMobIds.contains(id); }
    public List<ItemStack> getStageOfferings() { return List.copyOf(stageOfferings); }
    public int updateMissingStageMobTicks(boolean missing) {
        missingStageMobTicks = missing ? missingStageMobTicks + 1 : 0;
        return missingStageMobTicks;
    }

    public void beginStageWave(int wave, List<UUID> mobs) {
        stageWave = wave;
        trialPhase = wave == StageTrialType.WAVES ? PHASE_ALPHA : PHASE_HUNTERS;
        stageMobIds.addAll(mobs);
        changedAndSync();
    }

    public void finishStageIgnition() {
        trialPhase = PHASE_HUNTERS;
        changedAndSync();
    }

    public void addStageMob(UUID id) {
        if (stageMobIds.add(id)) setChanged();
    }

    public void removeStageMob(UUID id) {
        if (stageMobIds.remove(id)) setChanged();
    }

    public UUID getAlphaId() { return alphaId; }
    public boolean isAlphaRevived() { return alphaRevived; }

    public void markAlphaRevived() {
        alphaRevived = true;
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

    public double clientRitualAge(double gameTime, boolean companion) {
        if (!companion && stageStartedAt >= 0) return Math.max(0, gameTime - stageStartedAt);
        int snapshot = companion ? companionRitualTicks : ritualTicks;
        return snapshot + Math.clamp(gameTime - clientSnapshotTick, 0, 5);
    }

    public void advanceRitualTick() {
        ritualTicks++;
        if (ritualTicks % 5 == 0) changedAndSync();
        else setChanged();
    }

    public void beginHunterPhase(List<UUID> hunters) {
        trialPhase = PHASE_HUNTERS;
        hunterIds.clear();
        hunterIds.addAll(hunters);
        changedAndSync();
    }

    public void beginAlphaPhase(UUID id) {
        trialPhase = PHASE_ALPHA;
        hunterIds.clear();
        alphaId = id;
        changedAndSync();
    }

    public boolean isCompanionRitualActive() { return companionSummoner != null; }
    public UUID getCompanionSummoner() { return companionSummoner; }
    public int getCompanionRitualTicks() { return companionRitualTicks; }
    public void startCompanionRitual(UUID owner) {
        companionSummoner = owner;
        companionRitualTicks = 0;
        changedAndSync();
    }
    public int advanceCompanionRitual() {
        companionRitualTicks++;
        if (companionRitualTicks % 5 == 0) changedAndSync(); else setChanged();
        return companionRitualTicks;
    }
    public void resetCompanionRitual() {
        companionSummoner = null;
        companionRitualTicks = 0;
        changedAndSync();
    }

    private void changedAndSync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) {
            if (isTrialActive()) {
                AlphaTrialManager.fail(this, AlphaTrialManager.FailureReason.ALTAR_BROKEN);
            } else if (!isCentral()) {
                for (BlockPos offset : MoonOathRitual.OUTER_OFFSETS) {
                    BlockPos center = pos.subtract(offset);
                    if (level.hasChunkAt(center) && level.getBlockEntity(center) instanceof RitualAltarBlockEntity active
                            && active.isTrialActive() && active.getStageType() != null) {
                        AlphaTrialManager.fail(active, AlphaTrialManager.FailureReason.ALTAR_BROKEN);
                    }
                }
            }
            dropOffering();
            com.howlingwerewolf.companion.CompanionRitual.cancel(this);
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!offering.isEmpty()) output.store("Offering", ItemStack.CODEC, offering);
        output.storeNullable("TrialOwner", UUIDUtil.CODEC, trialOwner);
        output.putInt("TrialPhase", trialPhase);
        output.putInt("RitualTicks", ritualTicks);
        if (trialKind != 0) {
            output.putByte("TrialKind", trialKind);
            if (stageStartedAt >= 0) output.putLong("StageStartedAt", stageStartedAt);
            output.putInt("StageWave", stageWave);
            var mobs = output.list("StageMobIds", UUIDUtil.STRING_CODEC);
            stageMobIds.forEach(mobs::add);
            var offerings = output.list("StageOfferings", ItemStack.CODEC);
            stageOfferings.forEach(offerings::add);
        }
        var hunters = output.list("HunterIds", UUIDUtil.STRING_CODEC);
        hunterIds.forEach(hunters::add);
        output.storeNullable("AlphaId", UUIDUtil.CODEC, alphaId);
        if (alphaRevived) output.putBoolean("AlphaRevived", true);
        output.storeNullable("CompanionSummoner", UUIDUtil.CODEC, companionSummoner);
        output.putInt("CompanionRitualTicks", companionRitualTicks);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        offering = input.read("Offering", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        trialOwner = input.read("TrialOwner", UUIDUtil.CODEC).orElse(null);
        trialPhase = input.getIntOr("TrialPhase", PHASE_IDLE);
        ritualTicks = Math.max(0, input.getIntOr("RitualTicks", 0));
        trialKind = (byte) Math.clamp(input.getByteOr("TrialKind", (byte) 0), 0, StageTrialType.MAX_STAGE);
        stageStartedAt = input.getLongOr("StageStartedAt", -1);
        stageWave = Math.clamp(input.getIntOr("StageWave", 0), 0, StageTrialType.WAVES);
        stageMobIds.clear();
        input.listOrEmpty("StageMobIds", UUIDUtil.STRING_CODEC).forEach(stageMobIds::add);
        stageOfferings.clear();
        input.listOrEmpty("StageOfferings", ItemStack.CODEC).forEach(stageOfferings::add);
        hunterIds.clear();
        input.listOrEmpty("HunterIds", UUIDUtil.STRING_CODEC).forEach(hunterIds::add);
        alphaId = input.read("AlphaId", UUIDUtil.CODEC).orElse(null);
        alphaRevived = input.getBooleanOr("AlphaRevived", false);
        if (level != null && level.isClientSide()) clientSnapshotTick = level.getGameTime();
        companionSummoner = input.read("CompanionSummoner", UUIDUtil.CODEC).orElse(null);
        companionRitualTicks = Math.clamp(input.getIntOr("CompanionRitualTicks", 0), 0, com.howlingwerewolf.companion.CompanionRitual.DURATION);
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

    @Override
    public void onDataPacket(Connection net, ValueInput input) {
        loadWithComponents(input);
    }
}

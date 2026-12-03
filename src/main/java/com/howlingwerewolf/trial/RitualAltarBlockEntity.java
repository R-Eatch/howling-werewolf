package com.howlingwerewolf.trial;

import com.howlingwerewolf.content.ModBlockEntities;
import com.howlingwerewolf.trial.stage.StageTrialType;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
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
        if (offering.isEmpty() || level == null || level.isClientSide) return;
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
                ? (int) Math.max(0, Math.min(level.getGameTime() - stageStartedAt, Integer.MAX_VALUE)) : ritualTicks;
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
        return snapshot + Mth.clamp(gameTime - clientSnapshotTick, 0, 5);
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
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!offering.isEmpty()) tag.put("Offering", offering.save(new CompoundTag()));
        if (trialOwner != null) tag.putUUID("TrialOwner", trialOwner);
        tag.putInt("TrialPhase", trialPhase);
        tag.putInt("RitualTicks", ritualTicks);
        if (trialKind != 0) {
            tag.putByte("TrialKind", trialKind);
            if (stageStartedAt >= 0) tag.putLong("StageStartedAt", stageStartedAt);
            tag.putInt("StageWave", stageWave);
            ListTag mobs = new ListTag();
            for (UUID id : stageMobIds) mobs.add(StringTag.valueOf(id.toString()));
            tag.put("StageMobIds", mobs);
            ListTag offerings = new ListTag();
            for (ItemStack stack : stageOfferings) offerings.add(stack.save(new CompoundTag()));
            tag.put("StageOfferings", offerings);
        }
        ListTag hunters = new ListTag();
        for (UUID id : hunterIds) hunters.add(StringTag.valueOf(id.toString()));
        tag.put("HunterIds", hunters);
        if (alphaId != null) tag.putUUID("AlphaId", alphaId);
        if (alphaRevived) tag.putBoolean("AlphaRevived", true);
        if (companionSummoner != null) tag.putUUID("CompanionSummoner", companionSummoner);
        tag.putInt("CompanionRitualTicks", companionRitualTicks);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        offering = tag.contains("Offering", Tag.TAG_COMPOUND)
                ? ItemStack.of(tag.getCompound("Offering")) : ItemStack.EMPTY;
        trialOwner = tag.hasUUID("TrialOwner") ? tag.getUUID("TrialOwner") : null;
        trialPhase = tag.getInt("TrialPhase");
        ritualTicks = Math.max(0, tag.getInt("RitualTicks"));
        trialKind = (byte) net.minecraft.util.Mth.clamp(tag.getByte("TrialKind"), 0, StageTrialType.MAX_STAGE);
        stageStartedAt = tag.contains("StageStartedAt", Tag.TAG_LONG) ? tag.getLong("StageStartedAt") : -1;
        stageWave = net.minecraft.util.Mth.clamp(tag.getInt("StageWave"), 0, StageTrialType.WAVES);
        stageMobIds.clear();
        readIds(tag.getList("StageMobIds", Tag.TAG_STRING), stageMobIds);
        stageOfferings.clear();
        ListTag offerings = tag.getList("StageOfferings", Tag.TAG_COMPOUND);
        for (int i = 0; i < offerings.size(); i++) {
            ItemStack stack = ItemStack.of(offerings.getCompound(i));
            if (!stack.isEmpty()) stageOfferings.add(stack);
        }
        hunterIds.clear();
        readIds(tag.getList("HunterIds", Tag.TAG_STRING), hunterIds);
        alphaId = tag.hasUUID("AlphaId") ? tag.getUUID("AlphaId") : null;
        alphaRevived = tag.getBoolean("AlphaRevived");
        if (level != null && level.isClientSide) clientSnapshotTick = level.getGameTime();
        companionSummoner = tag.hasUUID("CompanionSummoner") ? tag.getUUID("CompanionSummoner") : null;
        companionRitualTicks = Math.max(0, Math.min(com.howlingwerewolf.companion.CompanionRitual.DURATION, tag.getInt("CompanionRitualTicks")));
    }

    private static void readIds(ListTag tags, java.util.Collection<UUID> ids) {
        for (int i = 0; i < tags.size(); i++) {
            try { ids.add(UUID.fromString(tags.getString(i))); }
            catch (IllegalArgumentException ignored) {}
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public AABB getRenderBoundingBox() {
        // The activation renderer draws the outer offerings up to three blocks from the center.
        return isCentral() && (isTrialActive() || isCompanionRitualActive())
                ? new AABB(worldPosition).inflate(4.0D, 4.0D, 4.0D)
                : super.getRenderBoundingBox();
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet) {
        CompoundTag tag = packet.getTag();
        if (tag != null) load(tag);
    }
}

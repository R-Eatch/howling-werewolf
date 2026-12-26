package com.howlingwerewolf.entity;

import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.ModernSkin;
import com.howlingwerewolf.WerewolfSkin;
import com.howlingwerewolf.trial.stage.StageTrialEncounters;
import com.howlingwerewolf.trial.stage.StageTrialType;
import com.howlingwerewolf.hunter.trial.HunterAlphaTrialManager;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Shared biped werewolf entity. Wild werewolves use only the base attributes; Alpha-summoned
 * pack members opt into the trial buffs, attack effects and natural reduction through saved data.
 * 双足狼人共用实体：野生狼人仅使用基础属性，月冠召唤的狼群成员通过持久化标记获得试炼增益、攻击效果与自然减伤。
 */
public final class WerewolfEntity extends Monster implements WerewolfNpcAppearance {
    static final double FERAL_MAX_HEALTH = 40.0;
    private static final NpcAppearanceData.Keys APPEARANCE = new NpcAppearanceData.Keys(
            net.minecraft.network.syncher.SynchedEntityData.defineId(WerewolfEntity.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN),
            net.minecraft.network.syncher.SynchedEntityData.defineId(WerewolfEntity.class, net.minecraft.network.syncher.EntityDataSerializers.INT),
            net.minecraft.network.syncher.SynchedEntityData.defineId(WerewolfEntity.class, net.minecraft.network.syncher.EntityDataSerializers.STRING));
    private static final int SUMMONED_EFFECT_DURATION = 20 * 60 * 10;
    private static final int SUMMONED_RESISTANCE_DURATION = 20 * 30;

    private static final EntityDataAccessor<Byte> REALM_BOSS_STAGE =
            SynchedEntityData.defineId(WerewolfEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> CUSTOM_SCALE =
            SynchedEntityData.defineId(WerewolfEntity.class, EntityDataSerializers.FLOAT);

    private boolean summonedByAlpha;
    private UUID alphaOwner;

    public WerewolfEntity(EntityType<? extends WerewolfEntity> type, Level level) {
        super(type, level);
        xpReward = 10;
        NpcAppearanceData.initialize(this, APPEARANCE, true);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        NpcAppearanceData.define(entityData, APPEARANCE);
        entityData.define(REALM_BOSS_STAGE, (byte) 0);
        entityData.define(CUSTOM_SCALE, 1.0F);
    }

    @Override public com.howlingwerewolf.WerewolfModelSet getNpcModelSet() { return NpcAppearanceData.modelSet(entityData, APPEARANCE); }
    @Override public com.howlingwerewolf.ModernSkin getNpcCoat() { return NpcAppearanceData.coat(entityData, APPEARANCE); }
    @Override public WerewolfSkin getNpcClassicCoat() { return NpcAppearanceData.classicCoat(entityData, APPEARANCE); }
    @Override public com.howlingwerewolf.WerewolfForm getNpcForm() { return com.howlingwerewolf.WerewolfForm.WEREWOLF; }

    public void setTrialCoats(ModernSkin modern, WerewolfSkin classic) {
        NpcAppearanceData.setCoat(entityData, APPEARANCE, modern);
        NpcAppearanceData.setClassicCoat(entityData, APPEARANCE, classic);
    }

    public void setRealmTrialBoss(@Nullable StageTrialType stage) {
        entityData.set(REALM_BOSS_STAGE, (byte) (stage == null ? 0 : stage.stageNumber()));
    }

    public void setHunterScale(float scale) {
        entityData.set(CUSTOM_SCALE, net.minecraft.util.Mth.clamp(scale, 0.5F, 2.5F));
        refreshDimensions();
    }

    @Override
    public float getScale() {
        return super.getScale() * StageTrialType.bossScale(entityData.get(REALM_BOSS_STAGE)) * entityData.get(CUSTOM_SCALE);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (REALM_BOSS_STAGE.equals(key) || CUSTOM_SCALE.equals(key)) refreshDimensions();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, FERAL_MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, feralAttackDamage(Difficulty.NORMAL))
                .add(Attributes.MOVEMENT_SPEED, 0.30D)
                .add(Attributes.FOLLOW_RANGE, 36.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.20D);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, new LeapAtTargetGoal(this, 0.4F));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.16D, true));
        goalSelector.addGoal(6, new RandomStrollGoal(this, 0.88D));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));

        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers(WerewolfEntity.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, HunterEntity.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, 10,
                true, false, this::isAttackablePlayer));
    }

    private boolean isAttackablePlayer(@Nullable LivingEntity entity) {
        if (!(entity instanceof Player player) || player.isCreative() || player.isSpectator()) {
            return false;
        }
        if (summonedByAlpha) return true;
        return WerewolfApi.get(player)
                .map(data -> !data.isInfected() && !data.isWerewolf())
                .orElse(true);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType reason, @Nullable SpawnGroupData groupData,
                                        @Nullable CompoundTag tag) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, groupData, tag);
        applyDifficultyDamage(level.getDifficulty());
        setHealth(getMaxHealth());
        return result;
    }

    private void applyDifficultyDamage(Difficulty difficulty) {
        AttributeInstance attack = getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null) attack.setBaseValue(feralAttackDamage(difficulty));
    }

    static double feralAttackDamage(Difficulty difficulty) {
        return difficulty == Difficulty.HARD ? 9 : 6;
    }

    /** Configure an Alpha ally without changing the wild variant's behavior. / 配置月冠援军，不改变野生变体行为。 */
    public void configureForAlpha(UUID owner, com.howlingwerewolf.ModernSkin coat, @Nullable LivingEntity target) {
        summonedByAlpha = true;
        NpcAppearanceData.setCoat(entityData, APPEARANCE, coat);
        alphaOwner = owner;
        xpReward = 0;
        setPersistenceRequired();
        applyDifficultyDamage(level().getDifficulty());
        setHealth(getMaxHealth());
        refreshSummonedEffects();
        addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,
                SUMMONED_RESISTANCE_DURATION, 0, true, true, true));
        if (target != null) setTarget(target);
    }

    private void refreshSummonedEffects() {
        if (!summonedByAlpha) return;
        addEffect(new MobEffectInstance(MobEffects.GLOWING, SUMMONED_EFFECT_DURATION, 0,
                true, false, true));
        addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, SUMMONED_EFFECT_DURATION, 0,
                true, true, true));
        addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, SUMMONED_EFFECT_DURATION, 0,
                true, true, true));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        NpcAppearanceData.refresh(this, APPEARANCE);
        if (summonedByAlpha && level() instanceof ServerLevel server && tickCount % 20 == 0) {
            if (getPersistentData().contains(HunterAlphaTrialManager.HUNTER_ALPHA_TAG)
                    && HunterAlphaTrialManager.isOrphaned(server,
                    BlockPos.of(getPersistentData().getLong(HunterAlphaTrialManager.HUNTER_ALPHA_TAG)), alphaOwner)) {
                discard();
                return;
            }
            if (tickCount % (20 * 60 * 5) == 0) refreshSummonedEffects();
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (StageTrialEncounters.isWindingUp(this)) return false;
        boolean hurt = super.doHurtTarget(target);
        if (hurt && summonedByAlpha && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.HUNGER, 20 * 15, 1), this);
            living.addEffect(new MobEffectInstance(MobEffects.POISON, 20 * 5, 1), this);
        }
        return hurt;
    }

    @Override
    public boolean fireImmune() {
        return StageTrialEncounters.isFireImmune(this) || super.fireImmune();
    }

    @Override
    protected void actuallyHurt(DamageSource source, float amount) {
        if (summonedByAlpha
                && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            amount *= 0.90F;
        }
        super.actuallyHurt(source, amount);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return isAggressive() ? SoundEvents.WOLF_GROWL : SoundEvents.WOLF_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WOLF_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WOLF_DEATH;
    }

    public boolean isSummonedByAlpha() {
        return summonedByAlpha;
    }

    @Nullable
    public UUID getAlphaOwner() {
        return alphaOwner;
    }

    @Override
    protected net.minecraft.resources.ResourceLocation getDefaultLootTable() {
        return summonedByAlpha ? BuiltInLootTables.EMPTY : super.getDefaultLootTable();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("SummonedByAlpha", summonedByAlpha);
        NpcAppearanceData.save(this, APPEARANCE, tag);
        if (summonedByAlpha) tag.putBoolean("AlphaCoat", true);
        if (alphaOwner != null) tag.putUUID("AlphaOwner", alphaOwner);
        float customScale = entityData.get(CUSTOM_SCALE);
        if (Math.abs(customScale - 1.0F) > 0.001F) tag.putFloat("HunterScale", customScale);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setRealmTrialBoss(StageTrialEncounters.bossStage(this));
        if (tag.contains("HunterScale")) setHunterScale(tag.getFloat("HunterScale"));
        summonedByAlpha = tag.getBoolean("SummonedByAlpha");
        alphaOwner = tag.hasUUID("AlphaOwner") ? tag.getUUID("AlphaOwner") : null;
        xpReward = summonedByAlpha ? 0 : 10;
        // Alpha summons saved before 1.3.5 lack AlphaCoat and stay Ashen; newer ones keep their Alpha's coat.
        NpcAppearanceData.load(this, APPEARANCE, tag, summonedByAlpha && !tag.getBoolean("AlphaCoat"));
    }

    /** Hunters recognize transformed players as werewolves too. / 猎人也会把已变身玩家识别为狼人。 */
    public static boolean isTransformedWerewolfPlayer(@Nullable LivingEntity entity) {
        return entity instanceof Player player && !player.isCreative() && !player.isSpectator()
                && WerewolfApi.get(player).map(data -> data.isTransformed()).orElse(false);
    }
}

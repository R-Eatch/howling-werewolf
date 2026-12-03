package com.howlingwerewolf.entity;

import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.trial.stage.StageTrialEncounters;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.UUID;

public final class AlphaMinionEntity extends Wolf implements WerewolfNpcAppearance {
    private static final NpcAppearanceData.Keys APPEARANCE = new NpcAppearanceData.Keys(
            net.minecraft.network.syncher.SynchedEntityData.defineId(AlphaMinionEntity.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN),
            net.minecraft.network.syncher.SynchedEntityData.defineId(AlphaMinionEntity.class, net.minecraft.network.syncher.EntityDataSerializers.INT));
    private UUID alphaOwner;

    public AlphaMinionEntity(EntityType<? extends AlphaMinionEntity> type, Level level) {
        super(type, level);
        xpReward = 0;
        NpcAppearanceData.initialize(this, APPEARANCE, false);
    }

    @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        NpcAppearanceData.define(builder, APPEARANCE);
    }

    @Override public com.howlingwerewolf.WerewolfModelSet getNpcModelSet() { return NpcAppearanceData.modelSet(entityData, APPEARANCE); }
    @Override public com.howlingwerewolf.ModernSkin getNpcCoat() { return com.howlingwerewolf.ModernSkin.ASHEN; }
    @Override public com.howlingwerewolf.WerewolfForm getNpcForm() { return com.howlingwerewolf.WerewolfForm.QUADRUPED; }

    @Override public void aiStep() {
        super.aiStep();
        NpcAppearanceData.refresh(this, APPEARANCE);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Wolf.createAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.ATTACK_DAMAGE, 5.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.32D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, new LeapAtTargetGoal(this, 0.4F));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2D, true));
        goalSelector.addGoal(7, new RandomStrollGoal(this, 0.9D));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 10,
                true, false, (entity, level) -> entity instanceof Player player && !player.isCreative()
                && !player.isSpectator()
                && WerewolfApi.get(player).map(data -> data.isWerewolf()).orElse(false)));
    }

    public void configure(UUID owner, @org.jetbrains.annotations.Nullable LivingEntity target) {
        alphaOwner = owner;
        setPersistenceRequired();
        if (target != null) setTarget(target);
        setHealth(getMaxHealth());
        addEffect(new MobEffectInstance(MobEffects.SPEED, 20 * 10, 0));
    }

    public UUID getAlphaOwner() {
        return alphaOwner;
    }

    @Override
    public boolean fireImmune() {
        return StageTrialEncounters.isFireImmune(this) || super.fireImmune();
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, net.minecraft.world.entity.Entity target) {
        boolean hurt = super.doHurtTarget(level, target);
        if (hurt && target instanceof LivingEntity living && !StageTrialEncounters.isTrialMob(this)) {
            living.addEffect(new MobEffectInstance(MobEffects.HUNGER, 20 * 10, 0), this);
            living.addEffect(new MobEffectInstance(MobEffects.POISON, 20 * 10, 0), this);
        }
        return hurt;
    }

    @Override
    protected void dropFromLootTable(ServerLevel level, net.minecraft.world.damagesource.DamageSource source,
                                     boolean recentlyHit) {
        // Trial entities do not drop a loot table.
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput tag) {
        super.addAdditionalSaveData(tag);
        if (alphaOwner != null) tag.store("AlphaOwner", UUIDUtil.CODEC, alphaOwner);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput tag) {
        super.readAdditionalSaveData(tag);
        alphaOwner = tag.read("AlphaOwner", UUIDUtil.CODEC).orElse(null);
    }
}

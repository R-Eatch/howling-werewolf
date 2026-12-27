/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.content;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.entity.SettlementCombat;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.gear.HunterEquipmentEvents;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class HunterCrossbowItem extends CrossbowItem {
    private static final float WEREWOLF_DAMAGE_MULTIPLIER = 1.30F;
    private static final int WEAKNESS_TICKS = 40;
    private static final int WEAKNESS_COOLDOWN = 100;
    private static final Map<LivingEntity, Long> NEXT_WEAKNESS = new WeakHashMap<>();

    public HunterCrossbowItem(Properties properties) { super(properties.durability(465)); }

    /**
     * Authoritative charge duration combining Silver-Oath tier/reload affixes with vanilla
     * Quick Charge enchantments (clamped >= 6 ticks so Multishot & Quick Charge stack cleanly).
     */
    public static int chargeTicks(ItemStack stack, LivingEntity shooter) {
        int forgeTicks = HunterForgeRules.crossbowChargeTicks(stack);
        if (shooter == null) return forgeTicks;
        float seconds = EnchantmentHelper.modifyCrossbowChargingTime(stack, shooter, forgeTicks / 20.0F);
        return Math.max(6, Mth.floor(seconds * 20.0F));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int reqTier = HunterForgeRules.getTier(stack);
        if (reqTier > 0 && !HunterApi.canUseEquipmentTier(player, reqTier)) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                HunterEquipmentEvents.notifyTierBlocked(sp, reqTier);
            }
            return InteractionResult.FAIL;
        }
        boolean wasCharged = isCharged(stack);
        InteractionResult result = super.use(level, player, hand);
        if (wasCharged && result.consumesAction() && !level.isClientSide() && player instanceof ServerPlayer sp) {
            HunterNetwork.sendCue(sp, hand == InteractionHand.OFF_HAND
                    ? HunterNetwork.Cue.CROSSBOW_RECOIL_OFFHAND : HunterNetwork.Cue.CROSSBOW_RECOIL);
        }
        return result;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return chargeTicks(stack, entity) + 3;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int count) {
        if (!level.isClientSide()) {
            int duration = chargeTicks(stack, entity);
            int elapsed = getUseDuration(stack, entity) - count;
            SoundSource source = entity instanceof Player ? SoundSource.PLAYERS : SoundSource.HOSTILE;
            if (elapsed == 1) {
                level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                        SoundEvents.CROSSBOW_LOADING_START.value(), source, 0.5F, 1.0F);
            } else if (elapsed == Math.max(2, duration / 2)) {
                level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                        SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), source, 0.5F, 1.0F);
            }
        }
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        int elapsed = getUseDuration(stack, entity) - timeLeft;
        int needed = chargeTicks(stack, entity);
        if (elapsed >= needed && !isCharged(stack)) {
            if (!level.isClientSide() && loadEnchantedProjectiles(entity, stack)) {
                SoundSource source = entity instanceof Player ? SoundSource.PLAYERS : SoundSource.HOSTILE;
                level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                        SoundEvents.CROSSBOW_LOADING_END.value(), source,
                        1.0F, 1.0F / (level.getRandom().nextFloat() * 0.5F + 1.0F) + 0.2F);
                return true;
            }
        }
        return false;
    }

    /** Uses inherited ProjectileWeaponItem#draw so Multishot, Fireworks, and Creative work identically to vanilla. */
    private static boolean loadEnchantedProjectiles(LivingEntity shooter, ItemStack crossbow) {
        ItemStack ammo = shooter.getProjectile(crossbow);
        if (ammo.isEmpty()) return false;
        List<ItemStack> drawn = draw(crossbow, ammo, shooter);
        if (drawn.isEmpty()) return false;
        crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(drawn));
        return true;
    }

    public static boolean firedArrow(DamageSource source) {
        if (!source.is(DamageTypes.ARROW) || !(source.getDirectEntity() instanceof AbstractArrow arrow)) return false;
        ItemStack weapon = arrow.getWeaponItem();
        return weapon != null && weapon.is(ModItems.HUNTER_CROSSBOW.get());
    }

    public static float werewolfDamageMultiplier() {
        return Math.max(1.0F, com.howlingwerewolf.HWConfig.silverWeaponWerewolfMultiplier());
    }

    public static float damage(LivingEntity target, DamageSource source, float amount) {
        return firedArrow(source) && SettlementCombat.isWerewolf(target) ? amount * werewolfDamageMultiplier() : amount;
    }

    public static void onDamage(LivingEntity target, DamageSource source) {
        if (!target.isAlive() || !firedArrow(source) || !SettlementCombat.isWerewolf(target)) return;
        long now = target.level().getGameTime();
        if (now < NEXT_WEAKNESS.getOrDefault(target, 0L)) return;
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, WEAKNESS_TICKS), source.getEntity());
        NEXT_WEAKNESS.put(target, now + WEAKNESS_COOLDOWN);
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        NEXT_WEAKNESS.clear();
    }
}

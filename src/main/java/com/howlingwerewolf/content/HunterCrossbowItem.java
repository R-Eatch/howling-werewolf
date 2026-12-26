/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.content;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.entity.SettlementCombat;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.gear.HunterEquipmentEvents;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HunterCrossbowItem extends CrossbowItem {
    public static final String ARROW_MARKER = "howlingwerewolf.silver_oath_arrow";
    public static final String ARROW_GEAR_TAG = "howlingwerewolf.silver_oath_arrow_gear";
    private static final int WEAKNESS_TICKS = 40;
    private static final int WEAKNESS_COOLDOWN = 100;
    private static final Map<LivingEntity, Long> NEXT_WEAKNESS = new WeakHashMap<>();

    public HunterCrossbowItem(Properties properties) { super(properties.durability(465)); }

    @Override
    public int getMaxDamage(ItemStack stack) {
        int tier = HunterForgeRules.getTier(stack);
        return tier > 0 ? HunterForgeRules.maxDurabilityFor(stack, tier) : super.getMaxDamage(stack);
    }

    /**
     * Authoritative charge duration combining Silver-Oath tier/reload affixes with vanilla
     * Quick Charge enchantments (clamped >= 6 ticks so Multishot & Quick Charge stack cleanly).
     */
    public static int chargeTicks(ItemStack stack) {
        int forgeTicks = HunterForgeRules.crossbowChargeTicks(stack);
        int quickCharge = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.QUICK_CHARGE, stack);
        return Math.max(6, forgeTicks - 5 * quickCharge);
    }

    public static int chargeTicks(ItemStack stack, @Nullable LivingEntity shooter) {
        return chargeTicks(stack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int reqTier = HunterForgeRules.getTier(stack);
        if (reqTier > 0 && !HunterApi.canUseEquipmentTier(player, reqTier)) {
            if (!level.isClientSide && player instanceof ServerPlayer sp) {
                HunterEquipmentEvents.notifyTierBlocked(sp, reqTier);
            }
            return InteractionResultHolder.fail(stack);
        }
        boolean wasCharged = isCharged(stack);
        InteractionResultHolder<ItemStack> result = super.use(level, player, hand);
        if (wasCharged && result.getResult().consumesAction() && !level.isClientSide && player instanceof ServerPlayer sp) {
            HunterNetwork.sendCue(sp, hand == InteractionHand.OFF_HAND
                    ? HunterNetwork.Cue.CROSSBOW_RECOIL_OFFHAND : HunterNetwork.Cue.CROSSBOW_RECOIL);
        }
        return result;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return chargeTicks(stack) + 3;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int count) {
        if (!level.isClientSide) {
            int duration = chargeTicks(stack);
            int elapsed = getUseDuration(stack) - count;
            SoundSource source = entity instanceof Player ? SoundSource.PLAYERS : SoundSource.HOSTILE;
            if (elapsed == 1) {
                level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                        SoundEvents.CROSSBOW_LOADING_START, source, 0.5F, 1.0F);
            } else if (elapsed == Math.max(2, duration / 2)) {
                level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                        SoundEvents.CROSSBOW_LOADING_MIDDLE, source, 0.5F, 1.0F);
            }
        }
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        int elapsed = getUseDuration(stack) - timeLeft;
        int needed = chargeTicks(stack);
        if (elapsed >= needed && !isCharged(stack)) {
            if (!level.isClientSide && loadEnchantedProjectiles(entity, stack)) {
                SoundSource source = entity instanceof Player ? SoundSource.PLAYERS : SoundSource.HOSTILE;
                level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                        SoundEvents.CROSSBOW_LOADING_END, source,
                        1.0F, 1.0F / (level.getRandom().nextFloat() * 0.5F + 1.0F) + 0.2F);
            }
        }
    }

    /** Mirrors vanilla 1.20.1 CrossbowItem loading so Multishot, Fireworks, and Creative work identically. */
    private static boolean loadEnchantedProjectiles(LivingEntity shooter, ItemStack crossbow) {
        int multishot = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.MULTISHOT, crossbow);
        int count = multishot == 0 ? 1 : 3;
        boolean creative = shooter instanceof Player player && player.getAbilities().instabuild;
        ItemStack ammo = shooter.getProjectile(crossbow);
        ItemStack ammoCopy = ammo.copy();
        for (int i = 0; i < count; i++) {
            if (i > 0) ammo = ammoCopy.copy();
            if (ammo.isEmpty() && creative) {
                ammo = new ItemStack(Items.ARROW);
                ammoCopy = ammo.copy();
            }
            if (!loadOneProjectile(shooter, crossbow, ammo, i > 0, creative)) {
                return false;
            }
        }
        setCharged(crossbow, true);
        return true;
    }

    private static boolean loadOneProjectile(LivingEntity shooter, ItemStack crossbow, ItemStack ammo,
                                             boolean simulated, boolean creative) {
        if (ammo.isEmpty()) return false;
        boolean infinite = creative && ammo.getItem() instanceof ArrowItem;
        ItemStack loaded;
        if (!infinite && !creative && !simulated) {
            loaded = ammo.split(1);
            if (ammo.isEmpty() && shooter instanceof Player player) {
                player.getInventory().removeItem(ammo);
            }
        } else {
            loaded = ammo.copy();
        }
        CompoundTag tag = crossbow.getOrCreateTag();
        ListTag list = tag.contains("ChargedProjectiles", Tag.TAG_LIST)
                ? tag.getList("ChargedProjectiles", Tag.TAG_COMPOUND)
                : new ListTag();
        CompoundTag itemTag = new CompoundTag();
        loaded.save(itemTag);
        list.add(itemTag);
        tag.put("ChargedProjectiles", list);
        return true;
    }

    public static boolean firedArrow(DamageSource source) {
        if (!source.is(DamageTypes.ARROW) || !(source.getDirectEntity() instanceof AbstractArrow arrow)) return false;
        return arrow.getPersistentData().getBoolean(ARROW_MARKER);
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

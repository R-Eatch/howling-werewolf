/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.ability;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.network.SkillVisualPacket;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import javax.annotation.Nullable;

import java.util.List;

/** Visual marker for the effects successfully applied by a bite. */
@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public record BloodyBiteWound(int remainingTicks, int effects) {
    private static final String MOBS_TAG = "HowlingWerewolfBloodyBiteWound";

    public static final BlockParticleOption BLOOD_DROP =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.NETHER_WART_BLOCK.defaultBlockState());
    private record Debuff(MobEffect effect, int amplifier) {}
    private static final List<Debuff> DEBUFFS = List.of(new Debuff(MobEffects.WEAKNESS, 1),
            new Debuff(MobEffects.MOVEMENT_SLOWDOWN, 2), new Debuff(MobEffects.HUNGER, 0),
            new Debuff(MobEffects.POISON, 0));
    private static final int POISON_BIT = 1 << 3;

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("remainingTicks", remainingTicks);
        tag.putInt("effects", effects);
        return tag;
    }

    @Nullable
    public static BloodyBiteWound load(CompoundTag tag) {
        int duration = tag.getInt("remainingTicks");
        int mask = tag.getInt("effects") & ((1 << DEBUFFS.size()) - 1);
        return duration > 0 && mask != 0 ? new BloodyBiteWound(duration, mask) : null;
    }

    @Nullable
    private static BloodyBiteWound get(LivingEntity target) {
        if (target instanceof Player player) {
            return WerewolfApi.get(player).resolve().map(WerewolfData::getBloodyBiteWound).orElse(null);
        }
        CompoundTag tag = target.getPersistentData();
        return tag.contains(MOBS_TAG, Tag.TAG_COMPOUND) ? load(tag.getCompound(MOBS_TAG)) : null;
    }

    private static void set(LivingEntity target, @Nullable BloodyBiteWound wound, boolean sync) {
        if (target instanceof ServerPlayer player) {
            WerewolfApi.get(player).ifPresent(data -> {
                data.setBloodyBiteWound(wound);
                if (sync) ModNetwork.sync(player, data);
            });
        } else if (wound == null) {
            target.getPersistentData().remove(MOBS_TAG);
        } else {
            target.getPersistentData().put(MOBS_TAG, wound.save());
        }
    }

    public static void apply(LivingEntity target, LivingEntity attacker, int duration) {
        int applied = 0;
        for (int i = 0; i < DEBUFFS.size(); i++) {
            Debuff debuff = DEBUFFS.get(i);
            if (target.addEffect(new MobEffectInstance(debuff.effect(), duration, debuff.amplifier()), attacker)) {
                applied |= 1 << i;
            }
        }
        if (applied != 0 && target.isAlive()) {
            set(target, new BloodyBiteWound(duration, applied), true);
            ModNetwork.showSkill(target, new SkillVisualPacket.WoundMark(duration, (applied & POISON_BIT) != 0));
        }
    }

    @SubscribeEvent
    public static void trackWound(PlayerEvent.StartTracking event) {
        if (!(event.getTarget() instanceof LivingEntity target)
                || !(event.getEntity() instanceof ServerPlayer viewer)) return;
        BloodyBiteWound wound = get(target);
        if (wound == null || wound.remainingTicks <= 0 || !target.isAlive()) return;
        int active = wound.activeEffects(target);
        if (active != 0) {
            ModNetwork.showSkillTo(viewer, target, new SkillVisualPacket.WoundMark(wound.remainingTicks,
                    (active & POISON_BIT) != 0));
        }
    }

    @SubscribeEvent
    public static void tick(LivingEvent.LivingTickEvent event) {
        LivingEntity target = event.getEntity();
        if (!(target.level() instanceof ServerLevel)) return;
        BloodyBiteWound wound = get(target);
        if (wound == null) return;
        // The lifetime advances with the mob effects, which pause in unloaded chunks.
        int ticks = wound.remainingTicks - 1;
        int active = target.isAlive() && ticks > 0 ? wound.activeEffects(target) : 0;
        if (active == 0) {
            set(target, null, true);
            ModNetwork.showSkill(target, new SkillVisualPacket.WoundMark(0, false));
            return;
        }
        boolean poisonChanged = (wound.effects & POISON_BIT) != (active & POISON_BIT);
        set(target, new BloodyBiteWound(ticks, active), poisonChanged);
        if (poisonChanged) {
            ModNetwork.showSkill(target, new SkillVisualPacket.WoundMark(ticks, (active & POISON_BIT) != 0));
        }
    }

    private int activeEffects(LivingEntity target) {
        int active = 0;
        for (int i = 0; i < DEBUFFS.size(); i++) {
            if ((effects & (1 << i)) == 0) continue;
            Debuff debuff = DEBUFFS.get(i);
            MobEffectInstance instance = target.getEffect(debuff.effect());
            if (instance != null && instance.getDuration() != 0 && instance.getAmplifier() == debuff.amplifier()) {
                active |= 1 << i;
            }
        }
        return active;
    }
}

package com.howlingwerewolf.ability;

import com.howlingwerewolf.form.InstinctService;
import com.howlingwerewolf.form.FullMoonService;
import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.combat.WerewolfDamageEvents;
import com.howlingwerewolf.event.WerewolfGuide;
import com.howlingwerewolf.form.WerewolfAttributeModifiers;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.network.SkillVisualPacket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

public final class BloodyBiteAbility {
    private static final int BLOODY_BITE_COOLDOWN_TICKS = 20 * 60;
    private static final int BLOODY_BITE_EFFECT_TICKS = 20 * 15;

    private static final float BLOODY_BITE_MULTIPLIER = 1.8F;

    private static final ThreadLocal<BiteHit> BLOODY_BITE_DAMAGE = new ThreadLocal<>();

    private record BiteHit(DamageSource source, LivingEntity target) {}

    public static void cast(ServerPlayer player, int targetId) {
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isTransformed() || !data.hasAbility(WerewolfAbility.BLOODY_BITE)) return;
            if (InstinctService.rejectSkill(player, data)) return;
            if (!player.getMainHandItem().isEmpty()) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.bloody_bite_requires_claws")
                        .withStyle(ChatFormatting.GRAY));
                return;
            }
            long gameTime = player.level().getGameTime();
            if (!data.isNoCooldown() && gameTime < data.getBloodyBiteCooldownEnd()) {
                long seconds = (data.getBloodyBiteCooldownEnd() - gameTime + 19L) / 20L;
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.bloody_bite_cooldown", seconds)
                        .withStyle(ChatFormatting.GRAY));
                return;
            }
            Entity entity = player.level().getEntity(targetId);
            if (!(entity instanceof LivingEntity target) || !target.isAlive() || target == player
                    || player.isAlliedTo(target) || isOwnedBy(target, player)) {
                sendBloodyBiteTargetError(player);
                return;
            }
            double reach = player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
            double allowedDistance = reach + target.getBbWidth() * 0.5D;
            if (player.distanceToSqr(target) > allowedDistance * allowedDistance || !player.hasLineOfSight(target)) {
                sendBloodyBiteTargetError(player);
                return;
            }

            WerewolfAttributeModifiers.refreshClawDamage(player, data);
            float clawDamage = (float)player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            clawDamage *= WerewolfDamageEvents.attackMultiplier(data);
            float biteDamage = clawDamage * BLOODY_BITE_MULTIPLIER;
            DamageSource source;
            if (data.isBeastMode() && HWConfig.BEAST_VOID_DAMAGE.get()) {
                Holder<DamageType> voidType = player.level().registryAccess()
                        .lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypes.FELL_OUT_OF_WORLD);
                source = new DamageSource(voidType, player, player);
            } else {
                source = player.damageSources().playerAttack(player);
            }

            boolean hurt;
            BiteHit previous = BLOODY_BITE_DAMAGE.get();
            BLOODY_BITE_DAMAGE.set(new BiteHit(source, target));
            try {
                hurt = WerewolfDamageEvents.applyDamage(target, source, biteDamage);
            } finally {
                if (previous == null) BLOODY_BITE_DAMAGE.remove();
                else BLOODY_BITE_DAMAGE.set(previous);
            }
            if (!hurt) return;

            BloodyBiteWound.apply(target, player, BLOODY_BITE_EFFECT_TICKS);
            data.setBloodyBiteCooldownEnd(gameTime + FullMoonService.cooldown(player, data, BLOODY_BITE_COOLDOWN_TICKS));
            player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
            ServerLevel level = player.level();
            Vec3 strike = target.position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
            if (strike.lengthSqr() < 1.0E-6) {
                strike = Vec3.directionFromRotation(0.0F, player.getYRot());
            }
            ModNetwork.showSkill(player, target, new SkillVisualPacket.BloodyBite(target.getId(), target.position(),
                    strike.normalize(), target.getBbWidth(), target.getBbHeight()));
            level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT,
                    SoundSource.PLAYERS, 1.0F, 0.75F);
            level.playSound(null, target.blockPosition(), SoundEvents.EVOKER_FANGS_ATTACK,
                    SoundSource.PLAYERS, 0.76F, 0.65F);
            WerewolfGuide.firstActiveSkill(player);
            ModNetwork.sync(player, data);
        });
    }

    private static void sendBloodyBiteTargetError(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.bloody_bite_no_target")
                .withStyle(ChatFormatting.GRAY));
    }

    private static boolean isOwnedBy(LivingEntity entity, ServerPlayer player) {
        return entity instanceof TamableAnimal tameable && tameable.isOwnedBy(player);
    }

    public static boolean isApplyingDamage(DamageSource source, LivingEntity target) {
        BiteHit bite = BLOODY_BITE_DAMAGE.get();
        return bite != null && bite.source() == source && bite.target() == target;
    }

    private BloodyBiteAbility() {}
}

package com.howlingwerewolf.ability;

import com.howlingwerewolf.identity.SkillEffects;
import java.util.Map;
import java.util.WeakHashMap;
import com.howlingwerewolf.form.InstinctRules;
import com.howlingwerewolf.form.InstinctService;
import com.howlingwerewolf.form.FullMoonService;
import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.event.WerewolfGuide;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.network.SkillVisualPacket;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariants;
import net.minecraft.world.phys.Vec3;

public final class PounceAbility {
    public static final int COOLDOWN = 15 * 20;
    public static final int MAX_FLIGHT_TICKS = 70;
    private static final int WINDUP = 3;
    private static final ResourceKey<DamageType> IMPACT = ResourceKey.create(Registries.DAMAGE_TYPE,
            Identifier.fromNamespaceAndPath("howlingwerewolf", "pounce"));

    public enum Motion { WINDUP, FLIGHT, LAND, CLEAR }

    public record Flight(ServerLevel level, WerewolfForm form, Vec3 forward, Vec3 target, long startedAt,
                         boolean launched, boolean airborne, double startY) {}

    /** Transient live-entity flight state; never serialized, copied on death, or tied to a loader attachment. */
    private static final Map<ServerPlayer, Flight> ACTIVE_FLIGHTS = new WeakHashMap<>();

    private static Flight flight(ServerPlayer player) {
        return ACTIVE_FLIGHTS.get(player);
    }

    private static void setFlight(ServerPlayer player, Flight flight) {
        ACTIVE_FLIGHTS.put(player, flight);
    }

    public static void cancel(ServerPlayer player) {
        if (ACTIVE_FLIGHTS.remove(player) != null) ModNetwork.showPounce(player, Motion.CLEAR);
    }

    public static void clearTransientTracking(ServerPlayer player) {
        ACTIVE_FLIGHTS.remove(player);
    }

    public static void start(ServerPlayer player, Vec3 target) {
        WerewolfData data = WerewolfApi.get(player).orElseThrow();
        if (!data.hasAbility(WerewolfAbility.POUNCE) || !data.isTransformed() || !player.onGround() || invalid(player)) return;
        if (InstinctService.rejectSkill(player, data)) return;
        long now = player.level().getGameTime();
        if (flight(player) != null || (!data.isNoCooldown() && now < data.getPounceCooldownEnd())) {
            long seconds = Math.max(1, (data.getPounceCooldownEnd() - now + 19) / 20);
            player.sendOverlayMessage(Component.translatable("message.howlingwerewolf.pounce_cooldown", seconds));
            return;
        }
        if (PounceTargeting.launchVelocity(player, data.getForm(), target) == null) {
            player.sendOverlayMessage(Component.translatable("message.howlingwerewolf.pounce_invalid"));
            return;
        }
        Vec3 forward = target.subtract(player.position()).multiply(1, 0, 1).normalize();
        setFlight(player, new Flight(player.level(), data.getForm(), forward, target, now, false, false, player.getY()));
        ModNetwork.showPounce(player, Motion.WINDUP);
    }

    public static void tick(ServerPlayer player, WerewolfData data) {
        Flight flight = flight(player);
        if (flight == null) return;
        long now = player.level().getGameTime();
        if ((!flight.launched() && InstinctRules.blocksSkills(player, data))
                || invalid(player) || !data.hasAbility(WerewolfAbility.POUNCE) || data.getForm() != flight.form()
                || player.level() != flight.level() || now - flight.startedAt() > MAX_FLIGHT_TICKS) {
            end(player, data, Motion.CLEAR);
            return;
        }
        if (!flight.launched()) {
            if (!player.onGround()) end(player, data, Motion.CLEAR);
            else if (now >= flight.startedAt() + WINDUP) launch(player, data, flight, now);
            return;
        }
        if (!player.onGround()) {
            if (!flight.airborne() && player.getY() > flight.startY() + 0.125) {
                setFlight(player, new Flight(flight.level(), flight.form(), flight.forward(), flight.target(),
                        flight.startedAt(), true, true, flight.startY()));
            }
        } else if (flight.airborne()) {
            end(player, data, Motion.LAND);
            impact(player, data, flight);
            SkillEffects.add(player, SkillEffects.Path.WOLF, new MobEffectInstance(MobEffects.SPEED, 100));
        } else if (now - flight.startedAt() > WINDUP + 6) end(player, data, Motion.CLEAR);
    }

    private static void launch(ServerPlayer player, WerewolfData data, Flight flight, long now) {
        Vec3 velocity = PounceTargeting.launchVelocity(player, flight.form(), flight.target());
        if (velocity == null) {
            end(player, data, Motion.CLEAR);
            player.sendOverlayMessage(Component.translatable("message.howlingwerewolf.pounce_invalid"));
            return;
        }
        player.setDeltaMovement(velocity);
        player.setIgnoreFallDamageFromCurrentImpulse(true, player.position());
        player.setOnGround(false);
        player.syncVelocity = true;
        Vec3 forward = velocity.multiply(1, 0, 1).normalize();
        setFlight(player, new Flight(flight.level(), flight.form(), forward, flight.target(), now, true, false, player.getY()));
        data.setPounceCooldownEnd(now + FullMoonService.cooldown(player, data, COOLDOWN));
        WerewolfGuide.firstActiveSkill(player);
        ModNetwork.sync(player, data);
        ModNetwork.showPounce(player, Motion.FLIGHT);
        ModNetwork.showSkill(player, new SkillVisualPacket.PounceLaunch(
                player.position(), velocity.normalize(), flight.form()));
        flight.level().playSound(null, player.blockPosition(), SoundEvents.WOLF_SOUNDS.get(WolfSoundVariants.SoundSet.CLASSIC).adultSounds().growlSound().value(), SoundSource.PLAYERS, 0.6F,
                flight.form() == WerewolfForm.BEAST ? 0.65F : 0.95F);
    }

    private static void impact(ServerPlayer player, WerewolfData data, Flight flight) {
        ServerLevel level = flight.level();
        boolean beast = flight.form() == WerewolfForm.BEAST;
        boolean wolf = flight.form() == WerewolfForm.QUADRUPED;
        double radius = PounceTargeting.impactRadius(flight.form());
        float landingDamage = (beast ? 10.0F : 7.0F) * (float) data.clawDamageMultiplier()
                * HWConfig.WEREWOLF_CLAW_DAMAGE_MULTIPLIER.get().floatValue();
        var damage = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(IMPACT), player);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius, 1.25, radius),
                target -> AreaSkillTargets.eligible(player, target))) {
            Vec3 horizontal = target.position().subtract(player.position()).multiply(1, 0, 1);
            if (horizontal.lengthSqr() > radius * radius || !player.hasLineOfSight(target)) continue;
            if (wolf) {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 64, 0), player);
            } else if (target.hurtServer(level, damage, landingDamage) && beast) {
                target.knockback(1.1, -horizontal.x, -horizontal.z, damage, landingDamage);
            }
        }
        ModNetwork.showSkill(player, new SkillVisualPacket.PounceImpact(player.position(), flight.form(), (float) radius));
        level.playSound(null, player.blockPosition(), beast ? SoundEvents.ANVIL_LAND : SoundEvents.PLAYER_SMALL_FALL,
                SoundSource.PLAYERS, beast ? 0.48F : 0.68F, beast ? 0.62F : 0.93F);
    }

    public static boolean invalid(Player player) {
        return !player.isAlive() || player.isSpectator() || player.isPassenger() || player.isInWater()
                || player.isInLava() || player.isFallFlying() || player.getAbilities().flying || player.isUsingItem();
    }

    private static void end(ServerPlayer player, WerewolfData data, Motion motion) {
        ACTIVE_FLIGHTS.remove(player);
        if (motion == Motion.LAND) player.setDeltaMovement(Vec3.ZERO);
        ModNetwork.showPounce(player, motion);
    }

    private PounceAbility() {}
}

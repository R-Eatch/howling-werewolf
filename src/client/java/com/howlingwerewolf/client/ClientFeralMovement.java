/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.capability.InstinctState.Stage;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.combat.FeralTargeting;
import com.howlingwerewolf.form.InstinctRules;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

public final class ClientFeralMovement {
    private static LivingEntity quarry;
    private static final FeralWander WANDER = new FeralWander();
    private static int pursueUntil;
    private static boolean feral;

    static void tick(boolean active) {
        feral = active;
        if (!active) {
            quarry = null;
            WANDER.reset();
        }
    }

    private static boolean active(Minecraft mc) {
        var player = mc.player;
        return mc.level != null && player != null && player.isAlive() && !player.isSpectator()
                && WerewolfApi.get(player).map(data -> data.isWerewolf() && data.isTransformed()
                    && InstinctRules.stage(player, data) == Stage.FERAL).orElse(false);
    }

    static void pursue(Minecraft mc, int targetId) {
        if (mc.player == null || mc.level == null) return;
        quarry = targetId >= 0 && mc.level.getEntity(targetId) instanceof LivingEntity target ? target : null;
        pursueUntil = mc.player.tickCount + FeralTargeting.TARGET_TIMEOUT;
    }

    public static Motion move(Minecraft mc) {
        if (quarry == null && !feral) return null;
        var player = mc.player;
        if (!active(mc)) {
            tick(false);
            return null;
        }
        if (quarry != null && (player.tickCount >= pursueUntil || quarry.level() != mc.level || !quarry.isAlive()
                || !FeralTargeting.withinRange(player, quarry)
                || quarry.isInvisibleTo(player) || !player.hasLineOfSight(quarry))) quarry = null;
        if (player.isPassenger() || player.isSleeping() || player.isFallFlying() || ClientPouncePose.flyingLocally()) return null;
        if (quarry == null) {
            if (player.getAbilities().flying) return null;
            float yaw = WANDER.nextHeading(player.getRandom(), player.horizontalCollision);
            float relative = (yaw - player.getYRot()) * Mth.DEG_TO_RAD;
            return new Motion(new Vec2(-Mth.sin(relative), Mth.cos(relative)), false);
        }
        WANDER.reset();
        player.lookAt(Anchor.EYES, quarry.getEyePosition());
        if (player.getAbilities().flying) return null;
        boolean chase = !FeralTargeting.inReach(player, quarry);
        return new Motion(chase ? new Vec2(0, 1) : Vec2.ZERO, chase && player.horizontalCollision && player.onGround());
    }

    public record Motion(Vec2 vector, boolean jump) {
        public Input keys(Input input) {
            return new Input(vector.y > 0, vector.y < 0, vector.x > 0, vector.x < 0,
                    jump || input.jump(), false, input.sprint());
        }
    }

    /** Mouse input runs between ticks. Track the interpolated target just before the camera is positioned. */
    public static void track(Minecraft mc, float partialTick) {
        var player = mc.player;
        if (quarry == null || player == null || mc.isPaused() || mc.getCameraEntity() != player
                || !active(mc) || player.isSleeping() || player.isPassenger()
                || player.isFallFlying() || ClientPouncePose.flyingLocally() || player.tickCount >= pursueUntil
                || !quarry.isAlive() || quarry.level() != mc.level) return;
        var direction = quarry.getEyePosition(partialTick).subtract(player.getEyePosition(partialTick));
        player.lookAt(Anchor.EYES, player.getEyePosition().add(direction));
    }

    private ClientFeralMovement() {}
}

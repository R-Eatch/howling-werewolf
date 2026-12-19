/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.animation.FirstPersonTransformAnimator;
import com.howlingwerewolf.moonfall.client.ClientMoonfall;
import com.howlingwerewolf.moonfall.client.MoonfallPose;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.jetbrains.annotations.Nullable;

/** Adapter to the package-private rigs. Applies only after normal setupAnim, never to gameplay state. */
@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, value = Dist.CLIENT)
public final class MoonfallActor {
    private static @Nullable MoonfallPose gesture(AbstractClientPlayer player) {
        var gesture = ClientMoonfall.pose(player);
        if (gesture == null || WerewolfSkinRenderContext.isPreview(player) || FirstPersonBodyCompat.active(null)
                || player.isSpectator() || player.isInvisible() || !player.isAlive() || player.isSleeping()
                || player.swinging || player.isUsingItem() || player.isScoping() || !player.getMainHandItem().isEmpty()
                || !player.getOffhandItem().isEmpty() || player.isCrouching() || player.isSprinting()
                || player.isPassenger() || player.isSwimming() || player.isFallFlying() || player.isAutoSpinAttack()
                || ClientPouncePose.active(player)) return null;
        return gesture;
    }

    public static void pose(Entity actor, EntityModel<?> model, float speed) {
        if (!(actor instanceof AbstractClientPlayer player)) return;
        var g = gesture(player);
        if (g == null || FormTransitionRender.frame(player) != null
                || ClientFormPresentation.frame(player, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)) != null) return;
        float w = g.weight() * (1 - .53F * Mth.clamp(speed, 0F, 1F));
        switch (model) {
            case HumanoidModel<?> human -> {
                upper(g, w, human.body, human.head, null, human.rightArm, human.leftArm);
                human.hat.copyFrom(human.head);
                if (human instanceof PlayerModel<?> skin) {
                    skin.jacket.copyFrom(skin.body);
                    skin.rightSleeve.copyFrom(skin.rightArm);
                    skin.leftSleeve.copyFrom(skin.leftArm);
                }
            }
            case WerewolfPlayerModel<?> wolf -> {
                var chest = wolf.root().getChild("torso").getChild("chest");
                upper(g, w, chest, chest.getChild("head"), null, chest.getChild("right_arm"), chest.getChild("left_arm"));
            }
            case BeastPlayerModel<?> beast -> {
                var torso = beast.root().getChild("torso");
                var head = torso.getChild("head");
                var right = torso.getChild("right_upper_arm");
                var left = torso.getChild("left_upper_arm");
                upper(g, w, torso, head, head.getChild("jaw"), right, left);
                bend(g, w, right.getChild("right_forearm"), left.getChild("left_forearm"));
            }
            case QuadrupedWerewolfModel<?> wolf -> look(g, w, wolf.root().getChild("head"));
            case ModernPlayerModel<?> modern -> {
                var bones = modern.rig.bones();
                var form = WerewolfSkinRenderContext.getForm(player);
                if (form == WerewolfForm.QUADRUPED) {
                    look(g, w, bones.get("head"));
                } else {
                    var body = bones.getOrDefault("body_upper", bones.get("body"));
                    upper(g, w, body, bones.get("head"), form == WerewolfForm.BEAST ? bones.get("jaw") : null,
                            bones.get("rightArm"), bones.get("leftArm"));
                    bend(g, w, bones.get("right_forearn"), bones.get("left_forearn"));
                }
            }
            default -> {}
        }
    }

    private static void look(MoonfallPose g, float w, @Nullable ModelPart head) {
        if (head != null) head.xRot = Mth.lerp(w * .86F, head.xRot, g.headPitch());
    }

    private static void upper(MoonfallPose g, float w, @Nullable ModelPart body, @Nullable ModelPart head,
                              @Nullable ModelPart jaw, @Nullable ModelPart right, @Nullable ModelPart left) {
        look(g, w, head);
        if (body != null) body.xRot += w * g.lean();
        if (jaw != null) jaw.xRot += w * g.howl() * (.46F + .04F * g.breath());
        arm(g, w, right, 1);
        arm(g, w, left, -1);
    }

    private static void arm(MoonfallPose g, float w, @Nullable ModelPart arm, int side) {
        if (arm == null) return;
        arm.xRot = Mth.lerp(w, arm.xRot, g.raise(side));
        arm.yRot = Mth.lerp(w, arm.yRot, side * g.spread());
        arm.zRot = Mth.lerp(w, arm.zRot, side * (.16F + .39F * g.howl()) + .06F * g.wave());
    }

    private static void bend(MoonfallPose g, float w, @Nullable ModelPart right, @Nullable ModelPart left) {
        float curl = w * (.15F + .58F * g.draw());
        if (right != null) right.xRot -= curl;
        if (left != null) left.xRot -= curl;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void hands(RenderHandEvent event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty()) return;
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || player != mc.getCameraEntity()) return;
        var g = gesture(player);
        if (g == null || WerewolfSkinRenderContext.getForm(player) == WerewolfForm.QUADRUPED
                || FirstPersonTransformAnimator.frame(player, event.getPartialTick()) != null
                || !(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        event.setCanceled(true);
        hand(event, renderer, player, g, HumanoidArm.RIGHT);
        hand(event, renderer, player, g, HumanoidArm.LEFT);
    }

    private static void hand(RenderHandEvent event, PlayerRenderer renderer, AbstractClientPlayer player,
                             MoonfallPose g, HumanoidArm arm) {
        var pose = event.getPoseStack();
        float w = g.weight(), side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float lowered = arm == player.getMainArm() ? event.getEquipProgress() * .6F : 1.04F;
        pose.pushPose();
        try {
            pose.translate(side * w * (-.075F - .12F * g.draw() + .23F * g.howl()),
                    w * (.025F * g.breath() - .08F * g.draw()) - (1 - w) * lowered, w * .063F * g.draw());
            pose.mulPose(Axis.XP.rotationDegrees(w * (12 * g.lift() - 5 * g.draw() + 3 * side * g.wave())));
            pose.mulPose(Axis.YP.rotationDegrees(side * w * (3 + 6 * g.draw() - 5 * g.howl())));
            // The normal empty-hand pivot keeps vanilla sleeves and RenderArmEvent claws aligned.
            pose.translate(side * .64000005F, -.6F, -.72F);
            pose.mulPose(Axis.YP.rotationDegrees(side * 45));
            pose.translate(-side, 3.6, 3.5);
            pose.mulPose(Axis.ZP.rotationDegrees(side * 120));
            pose.mulPose(Axis.XP.rotationDegrees(200));
            pose.mulPose(Axis.YP.rotationDegrees(side * -135));
            pose.translate(side * 5.6, 0, 0);
            // World-space relighting runs before the hands. Carry its rise and blackout into the arm pass.
            int ambient = event.getPackedLight();
            int fire = Math.round(w * (6 + 6 * g.lift() + 3 * g.howl()) * (1 - g.draw()));
            int light = LightTexture.pack(Math.max(fire, LightTexture.block(ambient)), LightTexture.sky(ambient));
            if (arm == HumanoidArm.RIGHT) renderer.renderRightHand(pose, event.getMultiBufferSource(), light, player);
            else renderer.renderLeftHand(pose, event.getMultiBufferSource(), light, player);
        } finally {
            pose.popPose();
        }
    }

    private MoonfallActor() {}
}

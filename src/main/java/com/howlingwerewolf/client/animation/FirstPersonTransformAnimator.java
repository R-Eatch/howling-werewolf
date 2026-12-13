/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.animation;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.client.ClientFormPresentation;
import com.howlingwerewolf.client.FormTransitionRender;
import com.howlingwerewolf.client.WerewolfSkinCatalog;
import com.howlingwerewolf.network.SkillVisualPacket.Transform;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import org.jetbrains.annotations.Nullable;

/** Visual playback for the local player's empty first-person hand. */
public final class FirstPersonTransformAnimator {
    private record Playback(AbstractClientPlayer player, Transform transform, long startTick) {}

    private static final float[] BAND_START = {0.15F, 0.28F, 0.42F};
    private static final float[] BAND_END = {0.42F, 0.58F, 0.72F};
    private static @Nullable Playback active;

    public static void start(AbstractClientPlayer player, Transform transform, long now) {
        if (Minecraft.getInstance().player != player) return;
        active = transform.from() != transform.to() && enabled() ? new Playback(player, transform, now) : null;
    }

    public static void reset() { active = null; }

    public static @Nullable Frame frame(AbstractClientPlayer player, float partialTick) {
        Playback playback = active;
        if (playback == null || playback.player() != player || !enabled()) return null;
        float ticks = Math.max(0, player.level().getGameTime() - playback.startTick() + partialTick);
        WerewolfForm from = playback.transform().from();
        WerewolfForm to = playback.transform().to();
        float progress = ticks / duration(from, to);
        if (progress >= 1) {
            reset();
            return null;
        }
        return ClientFormPresentation.form(player) == to
                ? new Frame(from, to, progress, FormTransitionTiming.authoredSeconds(ticks, to)) : null;
    }

    private static boolean enabled() {
        return HWClientConfig.transformAnimationStyle() == TransformAnimationStyle.DYNAMIC;
    }

    static float duration(WerewolfForm from, WerewolfForm to) {
        float base = switch (to) {
            case QUADRUPED -> 11;
            case HUMAN -> 17;
            default -> from == WerewolfForm.HUMAN ? 27 : 19;
        };
        return FormTransitionTiming.duration(base, to);
    }

    public record Frame(WerewolfForm from, WerewolfForm to, float progress, float seconds) {
        public boolean switching() { return biped(from) && biped(to); }

        public boolean drawsFurMesh() { return from != WerewolfForm.QUADRUPED; }

        public WerewolfForm coatForm() { return to == WerewolfForm.HUMAN ? from : to; }

        float growth() { return to == WerewolfForm.HUMAN ? 1 - progress : progress; }

        public float humanScale(boolean overlay) {
            if (to == WerewolfForm.QUADRUPED) {
                return overlay || !biped(from) ? 1 : smooth(0.05F, 0.38F, progress);
            }
            if (from == WerewolfForm.QUADRUPED && biped(to)) return overlay ? 1 : 0;
            if (switching() && !overlay) return 0;
            // Keep the wrist visible until the growing wolf forearm can cover it.
            if (from == WerewolfForm.HUMAN && to == WerewolfForm.WEREWOLF && !overlay)
                return 1 - smooth(0.64F, 0.80F, progress);
            return overlay ? (switching() ? smooth(0.12F, 0.56F, progress) : 1)
                    : 1 - smooth(0.52F, 0.78F, growth());
        }

        public float bodyArmScale(boolean overlay) {
            if (to == WerewolfForm.QUADRUPED) return 1 - smooth(0.04F, 0.55F, progress);
            if (from == WerewolfForm.QUADRUPED && biped(to)) {
                return Mth.lerp(smooth(0, 0.55F, progress), 0.65F, 1)
                        + 0.06F * crest(0.35F, 0.55F, 1, progress);
            }
            float p = growth();
            float start = switching() ? 0.18F : overlay ? 0.28F
                    : from == WerewolfForm.HUMAN && to == WerewolfForm.WEREWOLF ? 0.42F : 0.52F;
            float end = overlay ? 0.76F : 0.78F;
            float growth = smooth(start, end, p);
            float overshoot = overlay ? 0.10F : coatForm() == WerewolfForm.BEAST ? 0.22F : 0.08F;
            return growth + overshoot * crest(start + 0.12F, end, 1, p);
        }

        public float oldArmScale() {
            return 1 - smooth(0.12F, 0.68F, progress);
        }

        public float flex() {
            return crest(0.45F, 0.68F, 1, growth()) - 0.28F * crest(0.78F, 0.91F, 1, growth());
        }

        float band(int index) {
            return smooth(BAND_START[index], BAND_END[index], furProgress());
        }

        float bandBounce(int index) {
            float end = BAND_END[index];
            return crest(end - 0.08F, end, end + 0.13F, furProgress());
        }

        private float furProgress() { return to == WerewolfForm.QUADRUPED ? progress * 1.45F : growth(); }

        float furHandoff() {
            return 1 - smooth(0.72F, 0.98F, growth());
        }

        float clawLength() {
            if (to == WerewolfForm.QUADRUPED) return 0;
            float p = growth();
            float length = smooth(switching() ? 0.21F : 0.45F, 0.72F, p)
                    + 0.25F * crest(0.52F, 0.72F, 0.92F, p);
            return length * (1 - smooth(0.92F, 1, p));
        }

        float wristSettle() {
            float t = Mth.clamp((growth() - 0.78F) / 0.22F, 0, 1);
            float back = t - 1;
            return (1 - (1 + 2.70158F * back * back * back + 1.70158F * back * back))
                    * smooth(0.65F, 0.78F, growth());
        }

        float drop() {
            if (to == WerewolfForm.QUADRUPED) return smooth(0.18F, 0.94F, progress);
            return from == WerewolfForm.QUADRUPED ? 1 - smooth(0, 0.82F, progress) : 0;
        }

        public void moveHand(PoseStack pose, HumanoidArm arm) {
            float p = growth();
            float side = arm == HumanoidArm.RIGHT ? 1 : -1;
            float inspection = crest(0, 0.24F, 0.78F, p);
            float tremor = Mth.sin(seconds * 42) * crest(0, 0.10F, 0.36F, p);
            pose.translate(-0.095F * side * inspection, 0.065F * inspection - 0.86F * drop() + 0.008F * tremor,
                    0.048F * inspection);
            pose.mulPose(Axis.ZP.rotationDegrees(side * (7 * inspection + 1.5F * tremor)));
            pose.mulPose(Axis.XP.rotationDegrees(5 * inspection + 8 * wristSettle()));
        }
    }

    static boolean biped(WerewolfForm form) { return form == WerewolfForm.WEREWOLF || form == WerewolfForm.BEAST; }

    static float smooth(float start, float end, float p) {
        float t = Mth.clamp((p - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }

    static float crest(float start, float peak, float end, float p) {
        return smooth(start, peak, p) * (1 - smooth(peak, end, p));
    }

    public static boolean validScale(float value) { return Float.isFinite(value) && value >= 1e-4F; }

    public static boolean validScale(ModelPart part) {
        return validScale(part.xScale) && validScale(part.yScale) && validScale(part.zScale);
    }

    public static ModelPart drawSurface(RenderArmEvent event, Frame frame, WerewolfModelSet modelSet, String skinId,
                                        float humanSize) {
        boolean right = event.getArm() == HumanoidArm.RIGHT;
        AbstractClientPlayer player = event.getPlayer();
        boolean slim = player.getSkin().model() == PlayerModelType.SLIM;
        PlayerModel model = slim ? HumanModels.SLIM : HumanModels.WIDE;
        ModelPart arm = right ? model.rightArm : model.leftArm;
        ModelPart sleeve = right ? model.rightSleeve : model.leftSleeve;
        arm.resetPose();
        sleeve.resetPose();

        arm.zRot = right ? 0.1F : -0.1F;
        PoseStack pose = event.getPoseStack();
        if (validScale(humanSize)) {
            Identifier skin = player.getSkin().body().texturePath();
            // In 26.1.2 the sleeve is a child of the arm and inherits its complete pose.
            sleeve.visible = player.isModelPartShown(right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE);
            drawHumanPart(arm, event, skin, humanSize);
        }
        if (!frame.drawsFurMesh() || !validScale(arm)) return arm;
        var coat = WerewolfSkinCatalog.texture(skinId, modelSet, frame.coatForm());
        pose.pushPose();
        try {
            arm.translateAndRotate(pose);
            int light = event.getPackedLight();
            event.getSubmitNodeCollector().submitCustomGeometry(pose, RenderTypes.entityCutout(coat),
                    (transform, consumer) -> FirstPersonFurMesh.draw(transform, consumer, light, frame, modelSet, slim, right));
        } finally {
            pose.popPose();
        }
        return arm;
    }

    private static void drawHumanPart(ModelPart part, RenderArmEvent event, Identifier skin, float size) {
        if (!validScale(part)) return;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        try {
            // Scale around the shoulder while leaving the submitted model part at its rest pose.
            pose.translate(part.x / 16, part.y / 16, part.z / 16);
            pose.scale(size, size, size);
            pose.translate(-part.x / 16, -part.y / 16, -part.z / 16);
            FormTransitionRender.submitPart(part, pose, event.getSubmitNodeCollector(), RenderTypes.entityCutout(skin),
                    event.getPackedLight(), OverlayTexture.NO_OVERLAY, -1);
        } finally {
            pose.popPose();
        }
    }

    private static final class HumanModels {
        private static final PlayerModel WIDE = bake(false);
        private static final PlayerModel SLIM = bake(true);

        private static PlayerModel bake(boolean slim) {
            return new PlayerModel(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, slim), 64, 64)
                    .bakeRoot(), slim);
        }
    }

    private FirstPersonTransformAnimator() {}
}

package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfSkinIds;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.capability.InstinctState;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.form.InstinctRules;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/** Cosmetic and animation inputs captured on the extraction thread. */
public record WerewolfRenderData(WerewolfForm form, WerewolfModelSet modelSet, String skinId, boolean preview,
                          boolean modernPlayerModel, boolean glowingEyes, EyeEffect eyeEffect, boolean armoredInstinct, boolean sprinting,
                          float beastRunAmount, float beastProwlAmount,
                          float beastLeapAmount, ItemStackRenderState mouthItem, @Nullable ClientPouncePose.Sample pounce,
                          @Nullable ClientFormPresentation.Frame transition, FormTransitionRender.ArmHandoff arms,
                          @Nullable CinematicMesh.Exchange exchange,
                          @Nullable ClientCombatAnimator.SampledPose combat,
                          @Nullable com.howlingwerewolf.moonfall.client.MoonfallPose moonfall,
                          @Nullable Component perceptionSuffix) {
    private static final RenderStateDataKey<WerewolfRenderData> KEY = RenderStateDataKey.create(() -> "howlingwerewolf:werewolf_render");
    enum EyeEffect { NORMAL, MOONBLOOD, FERAL }

    private static final WerewolfRenderData EMPTY = new WerewolfRenderData(WerewolfForm.HUMAN,
            WerewolfModelSet.CLASSIC, WerewolfSkinIds.DEFAULT_ID, false, false, false, EyeEffect.NORMAL, false, false, 0, 0, 0, new ItemStackRenderState(), null, null, null, null, null, null, null);

    static WerewolfRenderData get(HumanoidRenderState state) {
        return ((FabricRenderState) state).getDataOrDefault(KEY, EMPTY);
    }

    static void set(HumanoidRenderState state, WerewolfRenderData data) {
        ((FabricRenderState) state).setData(KEY, data);
    }

    public static void pose(HumanoidRenderState state, net.minecraft.client.model.EntityModel<?> model) {
        if (state instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState avatar
                && FormTransitionRender.frame(avatar) != null) return;
        var data = get(state);
        if (data.combat != null) WerewolfCombatRig.apply(state, model, data.combat);
        MoonfallActor.pose(data, model, state.walkAnimationSpeed);
    }

    static HumanoidArm swingArm(HumanoidRenderState state) {
        return state.currentSwing == null ? state.mainArm : state.currentSwing.hand().asArm(state.mainArm);
    }

    private static EyeEffect eyeEffect(LivingEntity entity) {
        if (entity instanceof AbstractClientPlayer player && player.isAlive()
                && WerewolfApi.get(player).map(data -> data.isTransformed()
                && InstinctRules.stage(player, data) == InstinctState.Stage.FERAL).orElse(false)) {
            return EyeEffect.FERAL;
        }
        return ClientSkillVisuals.hasMoonbloodEyes(entity) ? EyeEffect.MOONBLOOD : EyeEffect.NORMAL;
    }

    static WerewolfRenderData forEntity(LivingEntity entity) {
        return forEntity(entity, 1.0F);
    }

    static WerewolfRenderData forEntity(LivingEntity entity, float partialTick) {
        if (entity instanceof com.howlingwerewolf.entity.WerewolfNpcAppearance npc) {
            return new WerewolfRenderData(npc.getNpcForm(), npc.getNpcModelSet(), npc.getNpcSkinId(),
                    false, false, !entity.isSleeping() && com.howlingwerewolf.HWConfig.NPC_GLOWING_EYES.get(),
                    eyeEffect(entity), false, entity.isSprinting(), 0, 0, 0, new ItemStackRenderState(), null, null, null, null, null, null, null);
        }
        if (entity instanceof AbstractClientPlayer player) {
            boolean preview = WerewolfSkinRenderContext.isPreview(player);
            var motion = preview ? new ModernBeastRunState.Sample(0, 0, 0) : ModernBeastRunState.sample(player, partialTick);
            var transition = ClientFormPresentation.frame(player, partialTick);
            var exchange = transition != null && transition.morphing() ? new CinematicMesh.Exchange() : null;
            return new WerewolfRenderData(WerewolfSkinRenderContext.getForm(player),
                    WerewolfSkinRenderContext.getModelSet(player), WerewolfSkinRenderContext.getSkinId(player), preview,
                    WerewolfSkinRenderContext.usesModernPlayerModel(player), WerewolfSkinRenderContext.glowsEyes(player),
                    preview ? EyeEffect.NORMAL : eyeEffect(player),
                    preview || WerewolfApi.get(player).map(data -> data.hasAbility(WerewolfAbility.ARMORED_INSTINCT) && data.showsEquipment()).orElse(false),
                    player.isSprinting(), motion.run(), motion.prowl(), motion.leap(), new ItemStackRenderState(),
                    preview ? null : ClientPouncePose.sample(player, partialTick),
                    transition, new FormTransitionRender.ArmHandoff(), exchange,
                    preview ? null : ClientCombatAnimator.sample(player, WerewolfSkinRenderContext.getForm(player), partialTick),
                    preview ? null : MoonfallActor.gesture(player),
                    preview ? null : ClientPerception.nameTagSuffix(player));
        }
        return new WerewolfRenderData(WerewolfForm.HUMAN, WerewolfModelSet.CLASSIC, WerewolfSkinIds.DEFAULT_ID,
                false, false, false, EyeEffect.NORMAL, false, entity.isSprinting(), 0, 0, 0, new ItemStackRenderState(), null, null, null, null, null, null, null);
    }
}

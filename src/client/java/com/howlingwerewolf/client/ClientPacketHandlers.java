package com.howlingwerewolf.client;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.content.ModSounds;
import com.howlingwerewolf.network.InstinctSyncPacket;
import net.minecraft.sounds.SoundSource;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.network.SkillVisualPacket;
import com.howlingwerewolf.network.SyncWerewolfDataPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.Iterator;
import java.util.Map;

public final class ClientPacketHandlers {
    /**
     * Dimension/respawn packets can arrive while the client is between LocalPlayer instances.
     * Keep those authoritative snapshots briefly instead of silently discarding them.
     */
    private static final int MAX_PENDING = 64;
    private static final int PENDING_TICKS = 100;
    private static final Map<Integer, PendingSync> PENDING_SYNCS = new LinkedHashMap<>();
    private static int clientTick;

    private record PendingSync(CompoundTag data, int expires) {}

    public static void skillVisual(SkillVisualPacket packet) {
        ClientSkillVisuals.receive(packet);
    }

    public static void applySync(SyncWerewolfDataPacket packet) {
        int entityId = packet.entityId();
        PENDING_SYNCS.remove(entityId);
        if (tryApply(entityId, packet.data())) return;
        if (PENDING_SYNCS.size() >= MAX_PENDING) {
            PENDING_SYNCS.remove(PENDING_SYNCS.keySet().iterator().next());
        }
        PENDING_SYNCS.put(entityId, new PendingSync(packet.data().copy(), clientTick + PENDING_TICKS));
    }

    public static void pursue(int targetId) {
        ClientFeralMovement.pursue(Minecraft.getInstance(), targetId);
    }

    public static void applyInstinct(InstinctSyncPacket packet) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        boolean self = packet.playerId() == mc.player.getId();
        Entity entity = self ? mc.player : mc.level.getEntity(packet.playerId());
        if (!(entity instanceof Player player)) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (self) data.instinct().applySnapshot(packet.value(), packet.end(), packet.protection(), packet.fury());
            else data.instinct().applyPublicSnapshot(packet.end(), packet.fury());
        });
        if (packet.howl() && HWClientConfig.instinctAudio()) {
            mc.level.playLocalSound(player.getX(), player.getEyeY(), player.getZ(),
                    ModSounds.FERAL_HOWL.get(), SoundSource.PLAYERS, 1.0F, 1.0F, false);
        }
    }

    public static void clearPendingSyncs() {
        PENDING_SYNCS.clear();
    }

    public static void applyPendingSyncs() {
        clientTick++;
        Iterator<Map.Entry<Integer, PendingSync>> iterator = PENDING_SYNCS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Integer, PendingSync> entry = iterator.next();
            PendingSync sync = entry.getValue();
            if (clientTick - sync.expires() >= 0 || tryApply(entry.getKey(), sync.data())) iterator.remove();
        }
    }

    private static boolean tryApply(int entityId, CompoundTag tag) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return false;
        Entity entity = minecraft.player != null && minecraft.player.getId() == entityId
                ? minecraft.player : minecraft.level.getEntity(entityId);
        if (!(entity instanceof Player player)) return false;

        if (tag.getBooleanOr("Public", false) == (player == minecraft.player)) return true;
        final boolean[] applied = {false};
        WerewolfApi.get(player).ifPresent(data -> {
            boolean wasTransformed = data.isTransformed();
            boolean vision = data.isNightVisionEnabled();
            if (tag.getBooleanOr("Public", false)) data.applyPresentation(tag);
            else data.deserializeNBT(tag);
            if (player == minecraft.player) {
                com.howlingwerewolf.content.AlphaWerewolfBadgeItem.setClientXpRate(tag.getStringOr("NetworkBadgeXpRate", ""));
            }
            if (wasTransformed && data.isTransformed() && vision != data.isNightVisionEnabled())
                ClientCombatAnimator.start(player, com.howlingwerewolf.client.animation.WerewolfCombatMotion.FOCUS);
            if (tag.contains("NetworkInstinct") && tag.contains("NetworkMoonBlessing")) {
                data.setSyncedRules(tag.getBooleanOr("NetworkInstinct", true), tag.getBooleanOr("NetworkMoonBlessing", true),
                        tag.getBooleanOr("NetworkMoonfall", true));
            }
            player.refreshDimensions();
            applied[0] = true;
        });
        return applied[0];
    }

    public static void showBadgeActivation() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) minecraft.player.displayItemActivation(new ItemStack(ModItems.ALPHA_WEREWOLF_BADGE.get()));
    }

    private ClientPacketHandlers() {}
    public static void companionView(com.howlingwerewolf.network.CompanionViewPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) return;
        CompoundTag data = packet.data();
        if (data.getStringOr("View", "").equals("recruit") && packet.open()) {
            java.util.UUID npc;
            try { npc = java.util.UUID.fromString(data.getStringOr("Npc", "")); }
            catch (IllegalArgumentException invalid) { return; }
            minecraft.gui.setScreen(new net.minecraft.client.gui.screens.ConfirmScreen(confirmed -> {
                minecraft.gui.setScreen(null);
                if (confirmed) net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                        new com.howlingwerewolf.network.CompanionActionPacket(
                                com.howlingwerewolf.network.CompanionActionPacket.Action.RECRUIT, npc));
            }, Component.translatable("screen.howlingwerewolf.companion.recruit_title"),
                    Component.translatable("screen.howlingwerewolf.companion.recruit_body", data.getStringOr("Name", ""))));
        } else if (data.getStringOr("View", "").equals("manage")) {
            if (minecraft.gui.screen() instanceof CompanionFrameScreen screen) screen.receive(data, packet.open());
            else if (packet.open()) minecraft.gui.setScreen(new CompanionScreen(minecraft.gui.screen(), data));
        }
    }
}

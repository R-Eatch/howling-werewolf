package com.howlingwerewolf.ability;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.network.SkillVisualPacket;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Tracks only summoned wolves by UUID, including those in unloaded chunks. */
@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class WolfSpiritRegistry extends SavedData {
    private static final long REVOKED = 0L;
    private static final Codec<WolfSpiritRegistry> CODEC = Codec.unboundedMap(Codec.STRING, Codec.LONG)
            .fieldOf("Wolves").codec().xmap(WolfSpiritRegistry::new, registry -> registry.expiries);
    private static final SavedDataType<WolfSpiritRegistry> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("howlingwerewolf", "spirits"), WolfSpiritRegistry::new, CODEC, null);

    public static WolfSpiritRegistry get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    private final Map<String, Long> expiries;

    private WolfSpiritRegistry() { this(Map.of()); }

    private WolfSpiritRegistry(Map<String, Long> expiries) { this.expiries = new HashMap<>(expiries); }

    public boolean contains(Wolf wolf) {
        return expiries.containsKey(wolf.getStringUUID());
    }

    public void remember(UUID id, long expiry) {
        if (expiries.putIfAbsent(id.toString(), expiry) == null) setDirty();
    }

    public void revoke(UUID id) {
        Long previous = expiries.replace(id.toString(), REVOKED);
        if (previous != null && previous != REVOKED) setDirty();
    }

    public void forget(UUID id) {
        if (expiries.remove(id.toString()) != null) setDirty();
    }

    @SubscribeEvent
    public static void trackSpirit(PlayerEvent.StartTracking event) {
        if (!(event.getTarget() instanceof Wolf wolf) || !(event.getEntity() instanceof ServerPlayer viewer)) return;
        var server = viewer.level().getServer();
        Long expiry = get(server).expiries.get(wolf.getStringUUID());
        if (expiry != null && expiry > server.overworld().getGameTime()) {
            ModNetwork.showSkillTo(viewer, wolf, new SkillVisualPacket.SpiritTrail());
        }
    }

    public static boolean expire(Wolf wolf) {
        if (!(wolf.level() instanceof ServerLevel level)) return false;
        MinecraftServer server = level.getServer();
        WolfSpiritRegistry spirits = get(server);
        Long expiry = spirits.expiries.get(wolf.getStringUUID());
        if (expiry == null) return false;
        if (wolf.isDeadOrDying()) {
            spirits.forget(wolf.getUUID());
            return false;
        }
        if (expiry > REVOKED && server.overworld().getGameTime() < expiry) return false;
        wolf.discard();
        spirits.forget(wolf.getUUID());
        return true;
    }
}

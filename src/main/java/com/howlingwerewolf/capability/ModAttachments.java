package com.howlingwerewolf.capability;
import com.howlingwerewolf.ability.BloodyBiteWound;
import com.howlingwerewolf.content.ModRegistry;
import com.howlingwerewolf.hunter.HunterData;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.minecraft.nbt.CompoundTag;
public final class ModAttachments {
    public static final AttachmentType<WerewolfData> WEREWOLF = AttachmentRegistry.create(ModRegistry.id("werewolf"), builder -> builder
        .initializer(WerewolfData::new)
        .persistent(CompoundTag.CODEC.xmap(tag -> { var data=new WerewolfData(); data.deserializeNBT(tag); return data; }, WerewolfData::serializeNBT))
        .copyOnDeath());
    public static final AttachmentType<HunterData> HUNTER = AttachmentRegistry.create(ModRegistry.id("hunter_data"), builder -> builder
        .initializer(HunterData::new)
        .persistent(CompoundTag.CODEC.xmap(tag -> { var data=new HunterData(); data.deserializeNBT(tag); return data; }, HunterData::serializeNBT))
        .copyOnDeath());
    public static final AttachmentType<CompoundTag> LEGACY = AttachmentRegistry.create(ModRegistry.id("legacy_player_data"), builder -> builder
        .initializer(CompoundTag::new).persistent(CompoundTag.CODEC).copyOnDeath());
    public static final AttachmentType<BloodyBiteWound> BLOODY_BITE_WOUND = AttachmentRegistry.create(
            ModRegistry.id("bloody_bite_wound"), builder -> builder.persistent(BloodyBiteWound.CODEC));
    public static final AttachmentType<CompoundTag> REALM_TRIAL_MOB = AttachmentRegistry.create(
            ModRegistry.id("realm_trial_mob"), builder -> builder.persistent(CompoundTag.CODEC));
    public static final AttachmentType<Long> HUNTER_ALPHA_TRIAL_CENTER = AttachmentRegistry.create(
            ModRegistry.id("hunter_alpha_trial_center"), builder -> builder.persistent(Codec.LONG));
    public static void initialize() { }
    private ModAttachments() { }
}

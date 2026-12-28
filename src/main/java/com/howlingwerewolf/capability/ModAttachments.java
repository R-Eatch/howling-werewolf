/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.capability;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.ability.BloodyBiteWound;
import com.howlingwerewolf.ability.PounceAbility;
import java.util.Optional;
import com.howlingwerewolf.hunter.HunterData;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** NeoForge data attachments used by the mod. */
public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HowlingWerewolf.MOD_ID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<WerewolfData>> WEREWOLF =
            ATTACHMENT_TYPES.register("werewolf_data", () -> AttachmentType.serializable(WerewolfData::new)
                    .copyOnDeath()
                    .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<BloodyBiteWound>> BLOODY_BITE_WOUND =
            ATTACHMENT_TYPES.register("bloody_bite_wound", () -> AttachmentType
                    .builder(() -> new BloodyBiteWound(0, 0)).serialize(BloodyBiteWound.CODEC).build());

    /** Decoupled attachment storing Silver-Oath Hunter membership, tier, trials, and reputation. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<HunterData>> HUNTER =
            ATTACHMENT_TYPES.register("hunter_data", () -> AttachmentType.serializable(HunterData::new)
                    .copyOnDeath()
                    .build());

    /** A flight belongs to the live entity only. No serialization, death copy or automatic sync. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<PounceAbility.Flight>>> FLIGHT =
            ATTACHMENT_TYPES.register("pounce_flight", () -> AttachmentType
                    .builder(() -> Optional.<PounceAbility.Flight>empty()).build());

    private ModAttachments() {}
}

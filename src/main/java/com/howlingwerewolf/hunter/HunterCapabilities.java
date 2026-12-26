/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;

public final class HunterCapabilities {
    public static final Capability<HunterData> HUNTER = CapabilityManager.get(new CapabilityToken<>() {});

    private HunterCapabilities() {}
}

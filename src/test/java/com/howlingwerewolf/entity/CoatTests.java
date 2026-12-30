/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.entity;

import com.google.gson.JsonParser;
import com.howlingwerewolf.ModernSkin;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.WerewolfSkin;
import com.howlingwerewolf.WerewolfSkinIds;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.client.WerewolfEyeTextures;
import com.howlingwerewolf.network.SetWerewolfSkinPacket;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import com.howlingwerewolf.client.WerewolfSkinCatalog;
import com.howlingwerewolf.client.WerewolfSkinTemplate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

public final class CoatTests {
    private static void check(boolean value, String label) {
        if (!value) throw new AssertionError(label);
    }

    public static void pairs() {
        var order = List.of("ashen", "onyx", "chestnut", "pale", "adrian", "ivory", "spotted", "stripped", "woods");
        check(WerewolfSkin.CATALOG.stream().map(WerewolfSkin::getId).toList().equals(order), "Classic ordering");
        check(ModernSkin.values().length == order.size(), "Nine paired colors");
        check(WerewolfSkin.counterpart("other:adrian") == null, "Custom namespaces are independent");
        check(WerewolfSkin.byId("unknown") == WerewolfSkin.ADRIAN, "Legacy fallback");
        for (var modern : ModernSkin.values()) {
            var classic = WerewolfSkin.fromModern(modern);
            check(classic.modern() == modern, "Pair " + modern);
            check(classic.skinId().equals(WerewolfSkinIds.canonicalize(classic.getId())), "Bare ID " + classic);
            check(classic.skinId().equals(WerewolfSkin.counterpart(modern.skinId())), "Classic " + classic);
            check(modern.skinId().equals(WerewolfSkin.counterpart(classic.skinId())), "Modern " + modern);
            var tag = new CompoundTag();
            tag.putString("ModernCoat", modern.id());
            var expected = new NpcAppearanceData.Coats(modern, classic);
            check(expected.equals(NpcAppearanceData.savedCoats(tag, false, ModernSkin.ASHEN)), "Legacy " + modern);
            tag.remove("ModernCoat");
            tag.putString("ClassicCoat", classic.getId());
            check(expected.equals(NpcAppearanceData.savedCoats(tag, false, ModernSkin.ASHEN)), "Reverse " + classic);
            for (String id : List.of(classic.skinId(), modern.skinId())) {
                var family = id.equals(classic.skinId()) ? WerewolfModelSet.CLASSIC : WerewolfModelSet.MODERN;
                var request = new SetWerewolfSkinPacket(family.id(), id, false, true, false);
                var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
                try {
                    SetWerewolfSkinPacket.STREAM_CODEC.encode(buffer, request);
                    check(request.equals(SetWerewolfSkinPacket.STREAM_CODEC.decode(buffer)) && !buffer.isReadable(),
                            "Selection packet " + id);
                } finally {
                    buffer.release();
                }
                check(WerewolfSkinIds.matchesModelSet(id, family), "Allowed " + id);
                var data = new WerewolfData();
                data.setAppearance(family, id);
                var restored = new WerewolfData();
                restored.deserializeNBT(data.serializeNBT());
                check(restored.getModelSet() == family && id.equals(restored.getSkinId()) && restored.getSkin() == classic,
                        "Saved selection " + id);
                var coat = WerewolfSkin.classicFor(id);
                check(coat == classic && coat.modern() == modern,
                        "Recruitment " + id);
            }
        }
        var tag = new CompoundTag();
        check(NpcAppearanceData.savedCoats(tag, true, ModernSkin.BLACK).classic() == WerewolfSkin.ASHEN,
                "Pre-coat Alpha pack");
        tag.putString("ModernCoat", "woods");
        tag.putString("ClassicCoat", "adrian");
        check(NpcAppearanceData.savedCoats(tag, false, ModernSkin.BLACK).classic() == WerewolfSkin.ADRIAN,
                "Preserve an explicit Classic coat");
    }

    public static void assets() throws Exception {
        var classic = WerewolfSkinCatalog.entries(WerewolfModelSet.CLASSIC);
        var modern = WerewolfSkinCatalog.entries(WerewolfModelSet.MODERN);
        check(classic.size() == 9 && modern.size() == 9, "Built-in catalog");
        var paths = new HashSet<ResourceLocation>();
        var tmp = Files.createTempDirectory("werewolf-classic-kit-");
        try {
            for (int i = 0; i < 9; i++) {
                var skin = classic.get(i);
                check(modern.get(i).id().equals(WerewolfSkin.counterpart(skin.id())), "Catalog " + skin.name());
                var kit = WerewolfSkinTemplate.export(tmp, WerewolfModelSet.CLASSIC, skin.id());
                var assets = kit.resolve("assets");
                try (var dirs = Files.list(assets)) {
                    var atlas = dirs.findFirst().orElseThrow().resolve("textures/entity");
                    for (var form : List.of(WerewolfForm.WEREWOLF, WerewolfForm.BEAST, WerewolfForm.QUADRUPED)) {
                        var location = skin.textures().get(form);
                        check(paths.add(location), "Duplicate texture " + location);
                        String file = form == WerewolfForm.QUADRUPED ? "quadruped_werewolf" : form.id();
                        byte[] bytes;
                        try (var in = CoatTests.class.getResourceAsStream("/assets/howlingwerewolf/" + location.getPath())) {
                            bytes = Objects.requireNonNull(in, location.toString()).readAllBytes();
                        }
                        check(Arrays.equals(bytes, Files.readAllBytes(atlas.resolve(file + ".png"))), "Export " + location);
                        var bb = JsonParser.parseString(Files.readString(kit.resolve("blockbench/" + form.id() + ".bbmodel")));
                        String embedded = bb.getAsJsonObject().getAsJsonArray("textures").get(0).getAsJsonObject()
                                .get("source").getAsString().split(",", 2)[1];
                        check(Arrays.equals(bytes, Base64.getDecoder().decode(embedded)), "Blockbench " + location);
                        var image = ImageIO.read(new ByteArrayInputStream(bytes));
                        var eyes = ImageIO.read(new ByteArrayInputStream(
                                WerewolfEyeTextures.extractEyePng(bytes, WerewolfModelSet.CLASSIC, form)));
                        boolean quad = form == WerewolfForm.QUADRUPED;
                        check(image.getWidth() == (quad ? 64 : 128) && image.getHeight() == (quad ? 32 : 128),
                                "Dimensions " + location);
                        int count = 0;
                        for (int y = 0; y < eyes.getHeight(); y++) for (int x = 0; x < eyes.getWidth(); x++) {
                            if (eyes.getRGB(x, y) >>> 24 != 0) count++;
                        }
                        check(count == (quad ? 2 : form == WerewolfForm.BEAST ? 6 : 4), "Eyes " + location);
                    }
                }
            }
        } finally {
            try (var files = Files.walk(tmp)) {
                for (var file : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
            }
        }
    }

    private CoatTests() {}
}

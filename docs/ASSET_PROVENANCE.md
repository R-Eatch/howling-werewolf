# Howling Werewolf asset provenance

Copyright © 2026 R_Eatch.

Original art assets are governed by `LICENSE-ASSETS.md` (`CC-BY-SA-4.0`), except for the
official logo and project branding identified there. Original source code is governed by
`LICENSE.md` (`MPL-2.0`). Third-party materials retain their own terms.

This file records the provenance policy for the public release branch.

## 1.1.6.1 standard-resolution items and blocks

- The Alpha Werewolf Badge, Moonbane Pearl, Wolfsbane flower, Silver Ore and
  Deepslate Silver Ore artwork was adapted from this project's existing textures
  with the built-in OpenAI image-generation editing workflow, retaining each
  subject and its color direction on a 16×16 pixel grid.
- The resulting PNGs are exported at exactly 16×16. Each ore uses the same
  artwork for its existing top and side texture paths, as before; seven runtime
  files are updated in total. The eleven existing 16×16 item/block images are
  retained unchanged.
- Entity UV atlases, player coats, model geometry and the project logo are
  unchanged. No third-party texture pixels are copied into these adaptations.

## 1.1.3 coat refinements

- Ashen, Onyx, and Ivory now have matching eyes in all three forms. Werewolf
  eyes have darker inner pixels mirrored around the nose; each Beast eye has
  a darker center between lighter edges. Beast
  forearms use a consistent fur palette with the denser pixel clusters and
  five-tone shading of the 1.1.2 non-palm fur, with distinct markings on each
  arm. The contrasting palm-like patches have been removed.
- These are byte-for-byte copies of Forge 1.1.3 pixel edits to the project's 1.1.2 textures using the existing
  programmatic painting workflow. All other pixels, original Adrian textures,
  alpha channels, geometry, UVs, and claw details are preserved.
- The internal Forge `design/skins-1.1.3/` archive retains the correction script,
  matching editable models, before/after swatches, and texture manifest.

## 1.1.2 player coats and public painting templates

- Ashen and Onyx were repainted, and Ivory was added, for all three forms. New
  face/body material masks, surface-space pixel clusters and guard-hair strokes
  define the fur independently of the original pixel brightness. Ashen has a gray
  facial mask and pale chest; Onyx has dark guard hairs and gold eyes; Ivory has
  cold white fur and stylized crimson eyes. Original Adrian files are byte-identical.
- Minecraft's newer wolf variants (introduced in Java 1.20.5 and present in 1.21.1)
  informed broad marking placement and pixel density. No Mojang wolf texture pixels,
  third-party photographs or other mods' assets are copied into the distributed art.
- The owner's explicit programmatic painting authorization covers this UV-preserving
  implementation. Original dimensions, alpha, geometry and UVs are retained, while
  eye colors and new fur markings are intentional design changes.
- `examples/custom-skin-pack/` publishes sanitized painting copies of this project's
  original three model geometries, embedding the matching Adrian PNGs. These are
  CC BY-SA 4.0 authoring templates, not a runtime model importer. Internal concept
  images, tools and third-party style references are not included.
- The internal `design/skins-1.1.2/` archive contains the reproducible painter,
  material masks, nine matching Blockbench copies and a texture SHA256 manifest.

## 1.1.0 player coats

- `textures/entity/skins/ashen/{werewolf,beast,quadruped_werewolf}.png`
  and `textures/entity/skins/onyx/{werewolf,beast,quadruped_werewolf}.png`
  - Original gray-wolf and black-wolf coat variants of this project's owner-edited player textures.
  - The built-in OpenAI image-generation workflow established the Ashen silver/charcoal/pale-muzzle
    and Onyx near-black/charcoal/gray-guard-hair design directions. Its generated concept atlases
    are internal references only; they are not distributed as runtime textures.
  - With the owner's explicit approval, deterministic, face-aware palette mapping and sparse
    guard-hair pixels realize those directions on the original UV grids. Texture dimensions,
    alpha, eye pixels, dark nose/pupil/claw pixels, geometry and UV positions are preserved.
  - The original brown `werewolf.png`, `beast.png`, and `quadruped_werewolf.png` are unchanged
    and remain the Adrian coat. No third-party wolf photographs or mod textures are bundled.
  - Generation prompts, concept masters, the reproducible exporter, SHA256 manifest and six
    matching editable Blockbench copies are retained in the project's internal design archive.

## 1.0.2 owner-updated assets

- `textures/entity/hunter.png`
  - Updated by the project owner through the textured Forge 1.0.2 Blockbench handoff, then copied byte-for-byte to this port's runtime texture.
- `textures/entity/quadruped_werewolf.png`
  - Updated by the project owner through the aligned Forge 1.0.2 Blockbench handoff, then copied byte-for-byte to this port's runtime texture. The accepted 1.0.1 geometry remains unchanged.

## 0.3.2 current assets

- `assets/howlingwerewolf/textures/entity/werewolf.png`
  - Original UV atlas for Howling Werewolf's independent `ModelPart` werewolf geometry.
  - Repainted from scratch in the 0.3.2 debug/model pass.
  - Palette and visual direction were guided by the user-supplied werewolf reference: grey-brown upper fur, cream muzzle/chest/forearms/lower legs, amber eyes and dark claws.
  - No pixels or UV islands were copied from Howling Moon or Howling Moon Rising.
- `assets/howlingwerewolf/textures/entity/beast.png`
  - Original UV atlas for the independent Beast geometry.
  - Repainted for the current integer-aligned UV layout; no third-party model texture is used.
- `assets/howlingwerewolf/textures/item/wolfsbane_potion.png`
  - Original 16x16 Minecraft-style potion icon drawn for Howling Werewolf.
- `assets/howlingwerewolf/textures/item/werewolf_potion.png`
  - Original 16x16 Minecraft-style potion icon drawn for Howling Werewolf.
- `assets/howlingwerewolf/textures/item/silver_ingot.png`
  - Original pixel icon created from scratch for Howling Werewolf.
- `assets/howlingwerewolf/textures/item/silver_sword.png`
  - Original pixel icon created from scratch for Howling Werewolf.
- `assets/howlingwerewolf/textures/item/moonbane_pearl.png`
  - Project-specific Moonbane Pearl artwork.
- `assets/howlingwerewolf/textures/block/wolfsbane_flower.png`
  - Project-specific wolfsbane artwork.

## Audio / models

- No third-party werewolf howl audio is distributed. Transformation audio uses Minecraft sound events at runtime.
- Normal werewolf and Beast model geometry, UV definitions and animations are implemented directly in the Howling Werewolf source tree and do not require GeckoLib.

## Release policy

Before public releases, third-party assets should be added only when their source and redistribution license are recorded here. Development references may guide palette, theme or general subject matter, but final distributed assets must be original or have a documented redistribution license.

## 0.6.4 current assets

- `src/main/resources/logo.png`
  - Original project-specific icon generated with the built-in OpenAI image-generation workflow
    for the 0.6.3 “月厄狼人” identity, then deterministically reduced to 128×128.
  - The 0.6.2 dark crescent/claw icon was used only as a style-density reference. The new emblem
    instead centers a Moonbane Pearl marked by three crimson claw gouges between angular wolf-fang
    shapes and does not reuse
    the old composition.
  - The generated master and 512×512 release image live under `design/branding/`; the exact old
    runtime icon is preserved as `design/branding/logo-0.6.2-original.png`.
- Werewolf hurt audio
  - No Minecraft audio file is copied or redistributed. Runtime code references Minecraft's
    built-in `SoundEvents.WOLF_HURT` only for wild Feral Werewolves, so clients use the legally
    installed game asset. The Alpha and transformed players retain their ordinary hurt sounds.
- `client/QuadrupedWerewolfModel.java`
  - Contains this project's local vanilla-compatible 64×32 box-layer definition and player-driven
    animation. The compiled model class is packaged in the JAR; no Mojang source or model file is
    bundled as a separate asset.

## 0.6.2 current assets

- `textures/entity/hunter.png`
  - Preserves the project-owner-supplied 0.6.1 head and torso artwork from
    `art-backup/hunter_wolf/hunter.png`.
  - `tools/generate_hunter_0_6_2_texture.py` deterministically completes the missing independent
    left/right arm and leg UV islands in the existing brown/green/metal palette. The new pixels
    include visible hands, cuffs, seams, knee reinforcement, boots, soles, and all four limb overlays.
  - Hunter rendering continues to use the complete non-slim player-skin layout; the repair is in
    the texture itself and does not mirror one model limb onto the other.
- `design/blockbench/hunter_0.6.2-player-skin-model.bbmodel`
  - Generated locally from the matching runtime geometry and embeds the completed 0.6.2 texture.
- `textures/entity/quadruped_werewolf.png` and
  `design/blockbench/quadruped_wolf_0.6.1-vanilla-wolf-rig.bbmodel`
  - The runtime texture remains unchanged from the project-owner-supplied 0.6.1 artwork. In 0.8.0,
    the editable model's tail root was centered to match the compiled model; the existing `(9,18)`
    UV island and all runtime texture bytes remain unchanged.

## 0.8.0 model handoff maintenance

- `design/blockbench/quadruped_wolf_0.6.1-vanilla-wolf-rig.bbmodel`
  - Tail geometry was centered from X `-2..0` to `-1..1` and its root moved to X `0`, matching
    `QuadrupedWerewolfModel.java`. No texture generation or repaint was performed.
- Blockbench texture paths
  - Hunter and quadruped editable models and their generators now use project-relative paths rather
    than a developer-machine absolute path. Embedded texture data and runtime textures were not
    replaced by this portability cleanup.

## 0.6.0 current assets

- `textures/entity/werewolf_entity.png`
  - Derived deterministically from this project's original `werewolf.png` with sparse black-fur
    pixels and dark-red healed scratches. `tools/generate_texture_masks.ps1` reproduces the exact
    runtime atlas without moving UV islands or painting transparent space.
- `design/texture-masks/`
  - Project-generated painting bases, UV coverage masks, and a constrained feral-werewolf edit
    mask for the biped werewolf, quadruped player wolf, and Hunter atlases. These are authoring
    aids and are not loaded at runtime.

## 0.5.0 current assets

- `design/concepts/0.5.0-hunter-altars-alpha-concept.png`
  - AI-generated development concept sheet made for this project in the `stylized-concept`
    workflow. It established the charcoal/brown Hunter silhouette, stone-and-wolfsbane
    altar palette, gold/diamond central-altar accents, and the Alpha's warm brown/crimson
    visual direction. It is a design reference and is not loaded by the game.
- `textures/entity/quadruped_werewolf.png`, `hunter.png`, and `alpha_werewolf.png`
  - Original deterministic pixel atlases generated by `tools/generate_0_5_assets.py`.
    They follow Minecraft-compatible UV layouts without copying third-party mod pixels.
    The quadruped uses Minecraft's built-in Wolf model geometry at runtime.
- `textures/block/ritual_altar_side.png`, `ritual_altar_top.png`,
  `central_ritual_altar_side.png`, and `central_ritual_altar_top.png`
  - Original deterministic 16x16 textures generated by the same project script. Their
    visible stone brick, wolfsbane-purple, gold, and diamond cues correspond to recipes.


## 0.3.4 current assets

- `textures/entity/werewolf.png`
  - Repainted again in the 0.3.4 normal-model refinement pass.
  - Goal: softer fur transitions, sharper wolf ears / snout identity, and support for the new pelvis / snout_bridge UVs.
- `textures/entity/beast.png`
  - Retained from the 0.3.2 debug/model pass except for script regeneration compatibility.


## 0.3.5 current assets

- `textures/entity/werewolf.png` and `textures/entity/beast.png`
  - Repainted together in the 0.3.5 model-only pass.
  - Goal: shared coyote-inspired fur identity, stronger color separation, and a less rabbit-like / more wolf-like head read.


## 0.3.7 current assets

The current entity textures and ear fine-tuning were supplied via the user-edited 0.3.7 Blockbench handoff and merged without changing the project's original animation/gameplay implementation.

- `textures/entity/werewolf.png` and `textures/entity/beast.png`
  - Repainted in a warmer 0.3.0-inspired brown palette.
  - Chest, abdomen, forearms, lower legs and tail are intentionally more separated now.
- `WerewolfPlayerModel.java` / `BeastPlayerModel.java`
  - Head presentation simplified: smaller cube ears and a clearer protruding muzzle volume.

## 1.1.5 spawn egg artwork for Minecraft 26.1.2

- `textures/item/werewolf_spawn_egg.png`, `hunter_spawn_egg.png`, and `alpha_werewolf_spawn_egg.png` are new original, mob-specific inventory sprites created for this mod with the built-in OpenAI image-generation workflow and exported as transparent 16×16 PNGs.
- Installed Minecraft 26.1.2 spawn eggs informed only the broad oval silhouette, pixel density, and mob-specific visual style. No vanilla texture pixels are copied into these three distributed sprites.
- Werewolf artwork uses brown fur and a pale muzzle; Hunter artwork uses charcoal, forest green, leather and silver; the Alpha uses dark red-brown fur and a gold forehead marking.
- The two legacy Minecraft 1.21.1 generic egg layers previously bundled for compatibility have been removed. The new item model definitions reference only the mod's own dedicated textures and do not apply legacy color tints.
- Generated masters, prompts, reference previews and export metadata are retained locally as authoring material; only the final sprites and their documentation preview are distributed with the source tree. The new artwork follows the project's asset license.

## 1.2.0 Modern player models

- Maintainer-supplied Blockbench projects from `design/blockbench/Modern/Werewolf Form.bbmodel`, `Wolf form.bbmodel`, and `Beast form.bbmodel` are copied byte-for-byte to `assets/howlingwerewolf/models/entity/modern/{werewolf,quadruped,beast}.bbmodel`.
- Each project embeds Ashen, Black, Chestnut, Pale, Rusty, Snowy, Spotted, Stripped and Woods PNG palettes. Their original names and pixel data are retained. No author/license metadata is added to the supplied projects.
- Runtime geometry and textures are loaded from these projects. The original files have no animation keyframes. Existing project animation code is retargeted to their skeletons, with a new quadrupedal Beast sprint. The authoring-only variable placeholders are not executed.
- This addition is limited to player transformations; Alpha, feral werewolf and Classic resources are retained.

## 1.2.1 model naming and artist credit

- The maintainer identified the Modern model/texture artist as thewolfulti and the Classic artist as R_Eatch. The skin-screen switch and built-in coat attribution use these credits. Source project bytes remain unchanged.
- The public/runtime family name is Modern, with `modern` used for IDs, resource paths and skin-pack model fields.
- Modern Ashen is used for the Alpha and its summoned pack, while wild/spawn-egg werewolf palettes are selected by the server and saved. The server NPC model setting can switch all of these to Classic Adrian.

## 1.2.2 Modern contribution and shared asset license

- **thewolfulti** designed, created, and shared the Modern **Werewolf, Quadruped
  Wolf, and Beast** models, with **nine skins for each model** (27 form textures).
  Thank you for creating and sharing these appearances with the project.
- The three runtime bbmodel projects, their embedded PNG palettes, and exported
  painting-template geometry and textures follow the project's existing
  **CC BY-SA 4.0** asset license, as specified by the maintainer for this update.
- Credit **thewolfulti** for the Modern models and skins. Classic models and
  artwork remain credited to **R_Eatch**. Source project bytes remain unchanged;
  attribution and distribution terms are recorded in the public guides and
  [LICENSE-ASSETS.md](../LICENSE-ASSETS.md).

## 1.3.0 progression screen textures

- `assets/howlingwerewolf/textures/gui/moon/` holds `moon.png`, `moon_phase.png`, `soft.png`, `disc.png` and `ring.png`. All five are original procedural images generated for this project with a deterministic NumPy script: value noise, Gaussian shading and analytic disc, ring and phase shapes. They use no reference images or third-party art. The script is retained locally as authoring material.
- The layout of the screen takes its broad idea, a world-hiding canvas with options floating around the player, from the public description of the Shooting Star mod. No code, images or other assets from that mod were used.

## 1.3.6 altar and potion textures, Modern Beast muzzle

- The four 16 × 16 altar side and top PNGs and the 16 × 16 Wolfsbane and Werewolf potion PNGs use the project's original texture drafts, under CC BY-SA 4.0. The altar designs depict their stone brick, wolfsbane, gold and diamond ingredients.
- The Modern Beast project mirrors its existing cheek fur onto the other side of the muzzle. The original model and embedded palettes are by thewolfulti. All nine embedded palette images are retained.

## 1.3.7 Moonblood howl, altar sides, Hunter

- `assets/howlingwerewolf/sounds/moonblood_howl.ogg` is cut from "Cooper Creek 20160313_014852 solitary wolf howl, very clear" by betchkal on Freesound (sound 500646, https://freesound.org/people/betchkal/sounds/500646/), released under CC0 1.0. One howl (29.2–31.3 s and 34.0–37.7 s of the recording) was joined by a crossfade, high-passed at 120 Hz, faded out, peak-normalised to −1.5 dBFS and encoded as mono Ogg Vorbis.
- The feral and tribe werewolf voices are original synthesized effects. The mono Ogg Vorbis clips combine a pitched voice with filtered breath. They use no samples from Minecraft or external recordings and are covered by the repository's original asset license.
- The two altar side PNGs drop the wolfsbane panel for plain stone brick; the central altar keeps its gold bands, gold frame and diamonds. Original 16 × 16 work under CC BY-SA 4.0. The top textures are unchanged.
- The Hunter model (hat crown and brim, high collar, front and back coat tails on the vanilla humanoid skeleton) and its two 64 × 64 textures, `hunter.png` and `hunter_watcher.png` for the Silver-Oath Watcher, are original work under CC BY-SA 4.0 and replace the earlier Hunter look.
- `textures/item/silver_sword.png` is redrawn: a slim silver blade with a fuller, a gold crescent guard, a white-wrapped grip and a moonstone pommel. Original 16 × 16 work under CC BY-SA 4.0.
- `textures/item/alpha_werewolf_badge.png` uses the 16 × 16 moon-oath seal selected by the author for 1.3.8. The 1.3.7 version used a 32 × 32 seal made for this project with the OpenAI image-generation workflow. CC BY-SA 4.0.

## 1.4.5 Modern biped player overlay

- `assets/howlingwerewolf/models/entity/modern/werewolf_player.bbmodel` extracts the geometry and UVs of the ears, claws, and tail from the maintainer-supplied `design/blockbench/Modern/Werewolf (Player) 2.bbmodel`.
- The overlay reads the nine existing Modern Werewolf PNGs by thewolfulti. Each matches the corresponding embedded PNG in the supplied overlay project byte-for-byte.

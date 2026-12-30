# Make your own werewolf skin

For **Howling Werewolf 1.8.6 · Minecraft 1.21.1 NeoForge**. No extra mod is required. [简体中文](CUSTOM_SKINS-zh.md)

## Built-in coat pairs

Switching model families keeps the built-in color pairing. Classic retains its existing IDs. Adrian pairs with Rusty, Onyx with Black and Ivory with Snowy. The other six share their names across both models (Ashen, Chestnut, Pale, Spotted, Stripped and Woods). Each model has its own UV layout, so use its matching template.

## Start in the game

1. Open the werewolf menu (default **K**) → **Skins & Animations**, choose **Classic / Modern** in the upper-right corner, then select **Create Template**. A new resource-pack folder opens with the selected set's three textures, Blockbench painting templates and this guide. Both models export the selected built-in coat. For a custom skin, Classic uses Adrian and Modern uses Ashen. Repeated exports create separate folders and never overwrite your artwork.
2. Open a `.bbmodel` from `blockbench` in [Blockbench](https://www.blockbench.net/), switch to **Paint**, and draw the coat, markings and eyes. Keep the geometry, UV layout and transparent areas. You can start with just one form.
3. **Export PNG** from the texture panel and replace the matching file below. **Saving the `.bbmodel` alone does not update the game texture.** Unpainted forms keep the supplied coat.
4. Return to **Skins & Animations → Resource Packs**, enable the new **My Wolf** pack, and select Done. Select the same Classic / Modern set and use the skin page arrows to find **My Wolf**, preview all three forms and select **Apply**.
5. After editing an enabled pack, press **F3 + T** to reload textures and skin entries. No restart is needed.

| Painting template | PNG path inside the resource pack | Base size |
|---|---|---|
| `blockbench/werewolf.bbmodel` | `assets/mywolf/textures/entity/werewolf.png` | 128 × 128 |
| `blockbench/quadruped.bbmodel` | `assets/mywolf/textures/entity/quadruped_werewolf.png` | 64 × 32 |
| `blockbench/beast.bbmodel` | `assets/mywolf/textures/entity/beast.png` | 128 × 128 |

The table above lists **Classic** sizes. **Modern** uses a **128 × 128** UV base for Werewolf and Quadruped Wolf, and **256 × 256** for Beast. Its supplied PNGs are 512 × 512, 512 × 512 and 1024 × 1024 respectively. Exported PNGs match their model.

In-game exports replace `mywolf` with a unique `wolfskin_…` namespace to keep creations separate. Use the paths in your actual folder. Edit `name`, `description` and `author` in `assets/<your namespace>/werewolf_skins/custom.json`. The `"model": "classic"` or `"model": "modern"` field selects the model set; omitting it defaults to Classic. Edit `description` in `pack.mcmeta` to change the pack's description; its title in the resource-pack list comes from the folder or ZIP filename.

Modern also offers a **Full Model / Player Overlay** switch beside the model set in the Skins & Animations screen. Both biped styles use the selected coat’s Werewolf texture. Player Overlay uses your Minecraft skin and animations for the body and the selected coat for its ears, claws, and tail.

### Glowing eyes (`*_eye.png`)

Full models support emissive glowing eyes (toggled in **Skins & Animations → Glowing Eyes**, enabled by default). In-game template exports also generate `werewolf_eye.png`, `quadruped_werewolf_eye.png`, and `beast_eye.png` with transparent backgrounds and only the eye pixels filled. Repaint any `*_eye.png` (or add a matching `*_eye.png` next to any built-in or custom skin texture, or declare an optional `"eyes"` block in `custom.json`) to customize the glowing eye color; if no `*_eye.png` is supplied, the mod extracts the eye pixels from the base texture automatically.

With enhanced skill visuals enabled, Moonblood Surge temporarily tints the glowing eye layer crimson. The eye texture still defines its shape, and the glowing eyes setting controls whether the layer is visible. [Configuration guide](CONFIG.md)

## Sharing and troubleshooting

- Zip the pack with `pack.mcmeta` and `assets` directly at the ZIP root. Friends put it in `resourcepacks` and enable it with version 1.8.6 of this mod. A server can also distribute it through Minecraft's standard server resource-pack feature.
- Multiplayer synchronizes the model set and skin ID; it does not upload artwork. A viewer missing the pack sees Adrian for Classic or Ashen for Modern. Your selected ID remains saved and works again when the pack is enabled. Keep the namespace folder and JSON filename stable after sharing: together they define the skin ID.
- Regular 64 × 64 human player skins cannot be used directly. Supply all three PNGs at the base sizes above or an exact **2×, 3× or 4×** scale, with each file at most **1 MiB**.
- Skin JSON is limited to 16 KiB: name and author at most 48 characters each, description at most 160. The `howlingwerewolf` namespace is reserved. Invalid entries are skipped; see `logs/latest.log` for the reason.
- Custom packs' `blockbench/*.bbmodel` files remain painting and UV references. PNGs and skin JSON add coats; geometry/animation edits in that directory are not loaded. Modern's own projects are read by a separate loader from `assets/howlingwerewolf/models/entity/modern/` inside the mod. The full models use the mod’s animations. Player Overlay follows the poses supplied by the player renderer.

The source repository also includes `examples/custom-skin-pack`; copy that whole folder to `resourcepacks` to start manually.

Classic template artwork is by R_Eatch under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). When sharing adaptations, credit the original artist, identify changes and retain the same license. See [the asset license](../LICENSE-ASSETS.md).

Modern Werewolf, Quadruped Wolf, and Beast models and their nine skins per model
were designed, created, and shared by **thewolfulti**. These assets and their
painting templates follow the same **CC BY-SA 4.0** license. Credit thewolfulti when
sharing adaptations, identify your changes, and retain the same license.

## Hunter models

A resource pack can replace Hunter geometry with a Blockbench 5.0 `modded_entity` project. Use box UV and flip Y. Match the project's UV resolution to the PNG atlas, which is 64 × 64 for the bundled textures. Place files under `assets/howlingwerewolf/` and press **F3+T** to reload.

| Variant | Model | External PNG |
| --- | --- | --- |
| Hunter | `models/entity/hunter.bbmodel` | `textures/entity/hunter.png` |
| Silver-Oath Watcher | `models/entity/hunter_watcher.bbmodel` (optional) | `textures/entity/hunter_watcher.png` |
| Hunter Captain | `models/entity/hunter_captain.bbmodel` (optional) | `textures/entity/hunter_captain.png` |

Keep the PNGs as separate files. The loader skips invalid overrides and logs the reason in `logs/latest.log`. If a variant has no valid model, it uses the active `hunter.bbmodel`.

Keep the six top-level bones `head`, `body`, `right_arm`, `left_arm`, `right_leg` and `left_leg` for humanoid animations, held items and armor. You can add child bones such as a quiver or cape. The `hat` bone is optional, and the optional `front_tail` and `back_tail` bones under `body` follow leg swings.

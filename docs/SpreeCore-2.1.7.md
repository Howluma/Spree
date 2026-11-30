# SpreeCore 2.1.7 / Spree SMP 1.17 — Development build

This is a **draft** binary overlay of the user's 2.1.6 plugin, not a clean build of the stale 2.0.8-era main source tree. Do **not** merge this PR as a production release until its native paths are reconciled and Paper 1.21.11 smoke tests pass.

## Changes

* Hailstorm's native FinalLegendaries1868 shot simulation now drives a model-backed ItemDisplay projectile. Normal Icebreaker bolts use the new 18-element 16x16-UV ice-ball model; Glacial Rail charging and traveling shots use the **same model** at a larger scale. Native hit detection remains authoritative and existing BlockDisplay falls back if a custom model fails to spawn.
* The Hailstorm gun texture returns to the source plasma-rifle's dark gunmetal palette, with a more blue interior/core.
* The item-model definitions include Parallax's bow drawn states and a custom-model-data fallback for native bow registration. This is statically validated; actual client rendering must be verified.
* The inventory rule **onClick**, **onDrag**, **onHeld** and scheduled inventory **audit** paths skip the Spree item normalizer for genuinely Creative-mode players. Standard player/survival restrictions remain, and the separate legendary-storage guard still prevents inserting legendary items into containers and displays.
* One UnifiedLegendaryLore catalog hides locked tier names, ability details, inputs and cooldowns until that tier is reached, across all 12 weapons, for both physical tooltips and the native /legendary browser. Level requirements remain visible.
* Streak color tiers are made consistent. Spree 10-14 is vanilla **yellow**; 15-19 gold. Other tiers retain differentiated palette colors.

## Static verification

* 12 legendary IDs × 8 streak values × 4 ability names = **384 spoiler/visibility assertions** across both tooltips and menu previews, all passing.
* All **24** effect models have non-empty geometry, matching item definitions and existing textures, and valid JSON. All resource-pack references audited; ZIP integrity passed.
* SpreeCore Java extension successfully compiled with Java 21. Patched class files parse; JAR integrity passed and all unmodified original classes are byte-identical to 2.1.6.
* Native launchIce, removeShot and rail methods contain hooks into HailstormVisuals, verified by javap.

## Known limitations / must-test cases

1. **No live Paper server test has been run.** Confirm Icebreaker model movement and Glacial Rail charge/release in multiplayer, and that displays clean up after hit, disconnect and reload.
2. **Glow color flicker depends on scoreboard ownership.** ZonePractice's external `zpp_hidden_nametag` team can override independent per-player glow colors. SpreeCore already intentionally avoids overwriting externally owned teams. The palette fix does not guarantee non-flickering outlines until the ZonePractice scoreboard conflict is resolved. In particular verify tier 10 yellow on the client, not merely in tab text.
3. Confirm all 24 models appear through the `/legendary previewfx` test command, including long-range orientations and first-/third-person visuals. A static asset audit does not prove effects are all wired to all old abilities.
4. Confirm creative-to-creative moves, creative inventory clicks, drag, hotbar swap and creative-to-chest transfer. Container storage protection must remain active for legendary items.
5. Confirm original and newly made Parallax bows have the custom item_model and no glint; confirm no ammo is required or consumed.
6. Confirm existing enchanted weapons do not show enchantment/attack-stat tooltips and unlocked ability sections follow the native streak manager.

## Reproducibility, licensing and release process

`tools/build_spree217.py` overlays the new classes/patch onto a **locally supplied** SpreeCore 2.1.6 JAR. `tools/build_pack_117.py` reads the locally supplied Spree SMP 1.16 pack and supplied original plasma model texture. The JAR and ZIP are delivered to the user as `SpreeCore-2.1.7.jar` and `Spree-SMP-1.17.zip`; they are not embedded in the public GitHub repository.

The resource pack includes user-supplied purchased/reused Pantheon, scythe and plasma-rifle assets. They are deliberately **not committed publicly** until redistribution permission is established. Keep the pull request in draft and test on a backed-up practice server.

# SpreeCore 2.1.4 / Spree SMP resource pack 1.13

Status: **practice-server candidate, not yet verified on a live Paper 1.21.11 server**.

This is a compatibility patch to the supplied `SpreeCore-2.1.3.jar` (which itself was patched from the user's original SpreeCore 2.0.8 JAR). The source files for the expansion and unified lore are under `src/main/java/dev/howluma/spreecore/expansion/`, and `tools/SpreePatch214.java` contains the two bytecode adapters. This branch is a *draft* because the main repository's original Java sources lag behind the uploaded binary.

## Behavior

- All **12** legendaries have one lore format: per-weapon accent-colored separator, ability name, activation, unlocked/locked state, descriptions, cooldown, and streak requirements.
- Visible lore omits vanilla enchantments, attack-damage/attack-speed rows, and raw weapon stat summaries. Vanilla tooltip enchantment and attribute flags are hidden.
- Item metadata explicitly sets `enchantment_glint_override=false` and the exact `item_model` (`howluma:<weapon>` or an older canonical model ID).
- Legacy `ModelData.apply` continues setting numeric Custom Model Data for compatibility, then reapplies the exact item model and tooltip/glint styling before it returns.
- Deadpoint now uses a **Copper Spear**, while Crescendo and Flicker use **Copper Swords**. Existing authenticated copies of these three new legendaries are converted in player inventories to copper bases while preserving metadata.
- Faultline must remain a `MACE`, Parallax a `BOW`, and Hailstorm a `CROSSBOW` to preserve their native item mechanics; there are no vanilla copper variants for those categories. Older original legendary swords/axes were already based on copper.
- Deadpoint maintains an 8-damage / 1.0-speed custom base with hidden Sharpness V. Flicker maintains 6 / 2.0 with hidden Sharpness V. Crescendo uses a copper sword whose custom base and hidden Sharpness IV preserve the intended Sharpness IV Netherite sword damage equivalent.
- Previously implemented legendary container restrictions are preserved unchanged.
- Inventory/streak lore refresh runs roughly every second while players are online, plus targeted refreshes for join and inventory interactions.

## Resource-pack integration

The separate **Spree-SMP-1.13.zip** is a full merge from the user's original Spree SMP 1.10 resource pack and licensed/Pantheon model uploads. It repairs the vanilla copper-sword Custom Model Data fallbacks, and preserves `assets/howluma/items/` declarations for all 12 weapon models. The new plugin's explicit `item_model` value is authoritative and avoids unreliable fallback ranges.

The new effect assets are **not flat sprite models**. The resource pack contains 21 effect-specific JSON mesh models made with a total of 186 nonzero-volume, textured cuboids. Each effects texture atlas is exactly 16x16 pixels, with no bilinear smoothing. Models include phantom spear, shockwave rings, crystal shards, humanoid spectral archers, and a flicker afterimage. Where the expansion already calls an effect, it spawns an ItemDisplay using the matching `howluma:fx_<name>` item model. Some historical original-ability handlers (including parts of Blood's Bane / Crimson Thread) still do not summon the new effects on every activation; this work needs live integration tests.

The full pack intentionally isn't committed into this **public** GitHub repository, because some weapon models are supplied paid third-party assets and their redistribution rights have not been checked.

## Local validations performed

- Java 21 extension compile succeeds; ASM patch detects exact ModelData and LegendaryType method patterns.
- All 12 legendries render the correct unlock counts at spree 0, 1, 2, 3, 4, 5, 6 and 7.
- Mock player migration covers 7 -> 3 spree, color styling, model path, hidden glint and tooltip flags, copper type conversion and hidden Sharpness V.
- JAR and ZIP entries pass archive integrity; 88 pack JSONs parse.
- All 21 effect JSON models have 3D volume, six faces per cuboid, valid model files and exact 16x16 PNG atlases.

**Not performed:** live Paper 1.21.11 combat tests, survival item interactions, compatibility with SMPCore rituals, in-game render screenshots/first-person animation quality checks.

## Practice-server smoke tests

1. Back up the existing JAR and pack; replace the old plugin JAR instead of installing two at once.
2. Load the matching pack; use F3+T after resource-pack replacement.
3. Inspect every legendary in inventory and in the browser: correct item model, weapon-specific lore color, no glint and no vanilla enchant/attribute text.
4. Change a player's streak from 0 -> 3 -> 5 -> 7 and verify each unlock section switches without reissuing the item.
5. Check **existing** Netherite Deadpoint/Crescendo/Flicker are migrated to copper, retaining abilities/attributes/PDC and no glint.
6. Verify Parallax draw states and no-arrow firing, Faultline mace smashes and damage cap, and Deadpoint jab/charge/Lunge.
7. Test each ability's visible 3D effect from first and third person, plus nearby sound audibility.
8. Try all chest, shelf, bundle, shulker, hopper and item-frame storage paths and verify legendary insertions remain blocked.

### SHA-256

- SpreeCore-2.1.4.jar: `21c8f730dd848a574190d3723aa0203c4f7f1df29de47165c1f7701751fba917`
- Spree-SMP-1.13.zip: `e20574b5a28ee7a2bf24fca1e8fc4562d18a9afc9d2ec4caa556aa0eb7d0e70b`

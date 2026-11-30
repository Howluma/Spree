# SpreeCore 2.1.6 and Spree SMP 1.16 — integration hotfix

This is a draft compatibility update based on the user's deployed `SpreeCore-2.1.5.jar`. **The repository's `main` source is older than the deployed binary, so this is not yet an independently reproducible source-only release.** Do not merge into `main` or deploy to production until a Paper 1.21.11 integration run passes.

## Why 2.1.5 failed

The live server log displayed an `IllegalAccessException` for `CraftMetaItem.getPersistentDataContainer` and `CraftMetaItem.setDisplayName` (also DarkheartEffects). These are methods on a non-public implementation class of Paper's `ItemMeta` interface. Reflecting directly on a method declared by that class fails. The compatibility layer now obtains a public API method from Bukkit interfaces/supertypes, bypassing this access restriction. **An existing 22-spree message showed that the player's stored streak itself was not missing.**

The five new legends were also using a separate reflective progression lookup; their tiers now directly query the original `SpreeCorePlugin.streaks().streak(Player)` path, as the seven original weapons do.

## Main changes

- **Same native killstreak path:** tier 0 / 3 / 5 / 7 checks use the original StreakManager; existing test-copy override only affects test weapons.
- **Item/meta creation:** fixes non-public `CraftMetaItem` reflection across legendary creation, lore, storage, and Darkheart effects; native `ModelData.legendary(ItemMeta, LegendaryType)` and explicit namespaced `item_model` apply to generated weapons.
- **Native GUI:** patches the existing `SpreeVisualBridge.finishLegendaryMenu` return path to decorate all twelve menu icons. All previews use the same native `ModelData.legendary()` as created legendary weapons, including the copper spear.
- **Lore:** one formatter across all 12 types with consistent ability headings and 0/3/5/7 unlock presentation; distinct per-weapon hex-gradient borders. Existing items migrate their lore while keeping identified original data. Normal enchant and attack attribute lines are hidden and glint disabled; base stats and hidden enchant effects are preserved.
- **3D effects:** 23 modeled ability assets, including a modeled spectral archer and Crossfire beam, detailed Phantom Thrust spear, rocky Faultline waves, Flicker afterimage, and Soul Bound chain links. `AbilityModelRenderer` now spawns real ItemDisplay models and animates their position/scale, using `howluma:fx_*` item model components instead of silent particle-only fallbacks.
- **Resource-pack selectors:** `Spree-SMP-1.16.zip` contains Custom Model Data fallback mappings for copper spear (`Deadpoint`), mace (`Faultline`), bow (`Parallax`), and crossbow (`Hailstorm`).

## Diagnostics

With the 1.16 resource pack actually loaded on the client and 2.1.6 on Paper, an admin can run:

```
/legendary previewfx list
/legendary previewfx phantom_thrust
/legendary previewfx parallax_archer
/legendary previewfx parallax_beam
/legendary previewfx soulbound_chain
```

These commands should visibly spawn custom 3D geometry approximately three blocks in front of the player. A render failure logs a single warning starting `[Legendary FX]`, rather than failing silently.

Test `/legendary` at an existing 22-killstreak and at exact tiers 0/3/5/7, both equipped weapons and their menu previews, plus old items whose metadata is being migrated. Ensure the Paper log no longer prints `CraftMetaItem` access errors or the former slot-90 `RulesListener` exception.

## Verification and limits

Performed locally: Java compilation, JAR integrity, preserved base JAR entries, model JSON and resource pack integrity, reflective public-interface mock cases, 12 legendary tier descriptions 0 through 7, model identifiers, hidden tooltip enchantments/attributes and glint.

Not performed: live Paper 1.21.11 server event integration, visual tests with client, combat balancing or all older ability model hooks, actual animator fidelity, client-side redraw of every weapon. A valid 3D JSON model alone is insufficient unless the corresponding server event spawns the item display and the client has this pack enabled.

**Third-party model assets remain outside this public GitHub repository pending permission to redistribute.** To build locally from this draft, use tools/build_spree216.py after supplying your owned 2.1.5 binary; do not commit the purchased base model textures without checking their licenses.

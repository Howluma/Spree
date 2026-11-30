# Spree SMP Legendary Expansion 2.1.2 (draft)

This branch contains a reviewable **in-place extension** for the supplied SpreeCore **2.0.8** binary, preserving the installed plugin's existing implementations. The repository's Java source on `main` does **not** match that deployed 2.0.8 JAR, so this change cannot be treated as a clean source rebuild yet.

## New legendary designs

| Weapon | Legacy Pantheon mesh | Tier 0 | Tier 3 | Tier 5 | Tier 7 |
| --- | --- | --- | --- | --- | --- |
| Deadpoint | Varatha / Warbringer | Vanguard (Lunge III, 10s CD) | Riposte + Phantom Thrust | Sweet Spot | Breakneck |
| Faultline | Pyrotheus / Hephaestus hammer | Unrelenting Impact (4 hearts, no special mace CD) | Upheaval | Second Wind (Wind Burst I) | Earthsplitter |
| Parallax | Kynthia / Artemis bow | Bankshot (no ammunition, 10s shot CD) | Arcshift | Deadeye | Crossfire |
| Crescendo | Thyrsus / Dionysus staff | Spellweave | Runebreak | Harmonic Guard | Grand Finale |
| Flicker | Peitho / Aphrodite dagger | Blindside | Feintstep | Quickdraw | Blade Waltz |

All tier unlocks: 0 / 3 / 5 / 7 killstreak. Independently useful tier abilities are intended. Deadpoint base 8 damage/1.0 speed; Flicker 6 damage/2.0 speed; Crescendo netherite Sharpness IV equivalent; Faultline Density II equivalent with a 4-heart final direct-hit cap; Breakneck 7-heart final-hit cap. Parallax fully charged shot aims for 3 hearts against endgame gear, needs no arrows, and can fire once every 10 seconds.

## Build / integration note

**This is NOT a ready-to-merge production source release.** `LegendaryExpansion.java` uses reflective Bukkit/Paper event registration to extend the newer supplied bytecode; a bytecode installer was used to invoke `LegendaryExpansion.install(plugin)` at the end of `SpreeCorePlugin.onEnable()`, `shutdown(plugin)` at disable, and to bypass the old mace cooldown/privilege entry points for Faultline. The legacy main-source tree needs an actual source-code refresh from the 2.0.8 binary before a normal reproducible build will work. Rebuild with Paper **1.21.11** and Java 21.

The generated local JAR was checked for Java compilation and ZIP integrity; **no live Paper integration test or end-to-end PvP check has been performed**. In particular, verify the following before deploying:
- Faultline no-cooldown and final-damage cap under Spree's old mace handlers / existing privileges.
- Deadpoint native spear jab vs charge differentiation, Lunge timing, missed Phantom Thrusts, and Breakneck cap.
- Parallax drawing from a truly empty inventory without consuming items, ricochet after a block collision, Arcshift, and Crossfire chain targets.
- Crescendo's shield reduction, independently available abilities, and 4-heart Grand Finale aggregate cap.
- Flicker's server-authoritative damage, afterimage appearance, and weapon-switch detection.
- Unified lore and migration for all 12 legendaries is compiled and mock-tested; live item inventories, GUI previews and progression changes still need Paper server verification. SMPCore ritual compatibility remains a separate integration task.
- Model rendering in first and third person, animation/draw states, custom effects and nearby combat sound clarity.

## Assets and licensing

The separate Spree SMP 1.12 resource pack was generated locally from the user's supplied Spree SMP 1.10, Pantheon 1.8.24 and purchased model assets. It contains five recolored weapon models, supplied Darkheart/Hailstorm weapon models and 21 separate **16x16 pixel** item-effect sprites and 13 sound cues. The original source textures may have larger atlases to preserve Blockbench UVs. These third-party assets are **not committed to this public GitHub repo** until the seller's redistribution/license rights have been checked.

The 2.1.2 extension should be tested on a **practice server** with backup before promotion.

## Unified lore system (2.1.2)

There is now **one canonical renderer**: `src/main/java/dev/howluma/spreecore/expansion/UnifiedLegendaryLore.java`. It contains every weapon's display data and four ability definitions, uses the exact same 0/3/5/7 progression presentation (with accurate trigger labels, including Hailstorm's Right Click firing), preserves each legendary's unique accent color, and displays locked abilities consistently. Cooldowns share the same format, using actual plugin config keys for existing legendaries and the new weapons' designed cooldown values. Old configurable unlock thresholds (Tundra Tanto, Blood Butcher, Stormbreaker, Aquifer, Blood's Bane) read from the active SpreeCore configuration rather than using an unrelated hardcoded number. Test copies unlock all descriptions but retain their test marker.

`tools/SpreeLorePatch212.java` redirects `LegendaryManager.buildLore`, `LegendaryLore1841` migration/create/forItem methods, and `FinalLegendaries1868.lore` to this renderer. The patch preserves legacy return-value fallback for unknown/non-legendary types. No gameplay ability handler is modified by this lore patch. `LegendaryExpansion.java` now calls the same renderer when creating or refreshing new weapons; the old duplicate ability-description registry was removed.

Existing **PDC-tagged** legendary items update automatically on join, inventory GUI open/click/drag, pickup, and periodically when the player's spree changes. It scans carried inventories, ender chests, and currently open inventories; **closed arbitrary chests are updated only when a player opens them**. It changes lore only, not enchantments, stats, PDC identifiers, models or items. Untagged legacy items still need the plugin's original recognition/migration process before the canonical renderer can safely identify them.

**Local tests completed:** all 12 legendries render with the same header and four ability blocks; test mode displays all unlocked; lock/unlock states and config-level override; replacing lore on carried items, ender chest and open container/cursor; no changes to unrelated items; idempotent subsequent refresh; version and JAR archive integrity checks; patched class bytecode inspected. The checked build SHA-256 is `98b50711a3d11b46ddb94e9b32e6a874b899fc0da972c3bb997d351906743d64`.

**Not yet tested:** running Paper 1.21.11 with real client inventories, opening the browse GUI, old untagged relic migration across joins, and observing every killstreak transition in live combat. This PR stays in draft until server integration checks pass. The binary is built from the supplied 2.1.1 JAR because the GitHub `main` Java source is behind the deployed 2.0.8 code; source integration and reproducible Gradle build remain to be completed before merging.

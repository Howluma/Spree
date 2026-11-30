# Spree SMP Legendary Expansion 2.1.0 (draft)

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
- Lore normalization for *older* legendary items, item migration, GUI integration and SMPCore ritual compatibility. The new class formats new item lore similarly; it has **not** migrated all old lore.
- Model rendering in first and third person, animation/draw states, custom effects and nearby combat sound clarity.

## Assets and licensing

The separate Spree SMP 1.11 resource pack was generated locally from the user's supplied Spree SMP 1.10, Pantheon 1.8.24 and purchased model assets. It contains five recolored weapon models, supplied Darkheart/Hailstorm weapon models and 19 separate **16x16 pixel** item-effect sprites. The original source textures may have larger atlases to preserve Blockbench UVs. These third-party assets are **not committed to this public GitHub repo** until the seller's redistribution/license rights have been checked.

The 2.1.0 extension should be tested on a **practice server** with backup before promotion.
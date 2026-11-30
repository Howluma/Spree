# SpreeCore 2.1.8 / Spree SMP 1.18

This is a **practice-server test build**, based on the user's 2.1.7 JAR and 1.17 resource pack. The repository's older main source is not a full source reconstruction of that 2.1.7 runtime. Do not merge the draft PR or deploy directly to production until the Paper 1.21.11 combat flows have been tested.

## Changes

- **Visual rollback:** Replaced 24 large voxel effect JSON models with vanilla-style flat 16x16 sprites and particle effects, keeping lightweight optional ItemDisplays for selected telegraphs. Existing weapon models are preserved.
- **Deadpoint:** Replaced the incorrect Pantheon Varatha/bident geometry with the **Enyalios spear**, using `ares_spear2.0.png` recolored crimson and steel. Kept the original UV atlas and copper spear item mapping.
- **Palettes:** Distinct colors (Deadpoint crimson; Faultline dark orange; Parallax gold; Crescendo rose; Flicker mint/green), including tooltip frame/background sprites, lore, and gradient name color.
- **Abilities:** Patched `FinalLegendaries1868.swap` and `.fire`, plus `LegendaryManager.damage` and `.shot`, so the five new weapons reach the **same native Bukkit event entry points** as the original legendary combat code. These route to `LegendaryExpansion.nativeSwap/nativeInteract/nativeDamage/nativeShoot`. The expansion still has a fallback listener with event deduplication, and optional visual startup failures no longer suppress event registration. Existing weapons fall through to their original handlers.
- **Deadpoint jab:** An armed Phantom Thrust now triggers from a successful native melee hit, as well as the regular left-click path.
- **Glowing:** Extend `LegendaryDropGlow1845`'s **existing** dropped-legendary color and team maps for the new five, instead of competing with it using a parallel task. This affects **dropped legendary item glow**; it is not a verified fix for ZonePractice's separate player scoreboard-team/glowing conflicts.
- **Lore:** Existing unified lore format, hidden locked abilities, hidden enchantments/attributes and progression integration remain in place, with new weapon names refreshed to their color gradients.

## Development files

- `src/main/java/dev/howluma/spreecore/expansion/LegendaryExpansion.java`
- `src/main/java/dev/howluma/spreecore/expansion/AbilityModelRenderer.java`
- `src/main/java/dev/howluma/spreecore/expansion/LegendaryVisualParity.java`
- `src/main/java/dev/howluma/spreecore/expansion/UnifiedLegendaryLore.java`
- `src/main/java/dev/howluma/spreecore/expansion/DarkheartEffects.java`
- `tools/Spree218Patch.java` — injection into the original runtime classes
- `tools/build_spree218.py` — build from **an existing** 2.1.7 JAR, not a standalone source compiler
- `tools/build_pack_118.py` — build from locally supplied 1.17, 1.12, and Pantheon zip assets. **Does not publish those third-party asset files to GitHub.**

The build scripts use `/mnt/data` temporary workspace paths; adapt these paths to your environment if running outside ChatGPT.

## Verification performed

- Java source compilation and JAR archive integrity.
- Native listener bytecode injection and class inspection (`javap`).
- 24 flat FX model references, all JSON parsing, sprite texture paths, and pack archive integrity.
- Static tests for the five gradients, all five dropped-glow registry entries, and locked/unlocked lore outputs.

## Not verified / deployment caution

- No running Paper 1.21.11 PvP server integration test was available. **Do not describe these five weapons as fully verified or all abilities as fixed.**
- Test the F-key activation for tiers 3/7; Deadpoint jab/riposte; Faultline knock-up/cap; Parallax projectile draw/release and ammunition-free logic; Crescendo third-hit and shields; Flicker sidestep/afterimage, weapon-switch bonus and strike combos.
- Confirm right-click/left-click handling, event cancellation, model appearance in hand/menu, dropped-weapon outlines, and absence of errors during server startup.
- Player spree glowing colors can still be controlled by ZonePractice scoreboard teams (e.g. `zpp_hidden_nametag`); dropped legendary glow and player spree glow are different systems.
- Back up the 2.1.7 JAR and 1.17 pack before trying this on a practice server.

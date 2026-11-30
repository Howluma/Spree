# SpreeCore 2.1.3 — legendary lore and storage QA

The release JAR was built locally by applying a small reflective extension delta to the user's **SpreeCore 2.1.2** binary. The binary is NOT produced by building this repository's older `main` source. Keep the pull request in **draft** until the main source tree has been reconciled with the user's newer 2.0.8 binary.

## Canonical lore

- `UnifiedLegendaryLore.render(type, spree, test, plugin)` is the shared 12-weapon lore layout. Original 7 and new 5 have the same header, weapon subtitle, ability-progression line, 4 sections, tier unlocks, passive/active labels, descriptions, lock states, cooldown rows and final section.
- Newbie, level-5, level-7 and test-copy preview states are rendered by the same formatter; native creation, migration and 2.1.2 preview bytecode entry points already forward to it.
- 2.1.3 also reflows authenticated **already-issued** relics from inventories and opened containers, including recognition of legitimate untagged legacy relics through `LegendaryManager.type()`. Unknown items are never rewritten.
- Each item preserves enchantments, stats, custom model and PDC IDs. Only Deadpoint and Flicker get hidden Sharpness V added or corrected (through an idempotent migration). Crescendo intentionally keeps Sharpness IV equivalent.
- Deadpoint retains **8 base attack damage / 1.0 attack speed**, Flicker retains **6 base attack damage / 2.0 attack speed**. Sharpness V adds damage on qualifying hits **in addition to** those raw base attributes. In Java, that usually adds 3 attack damage before defensive reductions.

## Inventory and display protection

`LegendaryStorageGuard` recognizes all 12 IDs through `spreecore:relic` (or native legacy detection) and cancels attempts to **store** them. It never deletes, transfers or clones items, and retrieving an older stored item is allowed.

Intercepted input methods:
- Chest, barrel, ender chest, shulker, hopper, crafting/smithing, furnace and plugin GUI clicks; shift-click into top inventory, hotbar number-key and offhand swaps, cursor placement and drag.
- Bundle inventory right-click / cursor exchange.
- Hopper and minecart inventory transfers and hopper pickup.
- Oak/other wood shelves (all `*_SHELF` materials) and other direct-use container-like blocks.
- **Powered shelves:** may swap up to nine hotbar slots, so conservatively block activation if ANY hotbar slot holds a legendary.
- Ordinary and glow item frames, armor-stand equipment, and non-player entity pickup.

This is event-based protection. External plugins, NBT editors or admin commands that directly mutate inventories without firing Bukkit events are not covered. It also does not remove legendary items that were already placed in offline chunks or item frames before installation.

## Local QA

- Javac compiled `LegendaryExpansion`, `UnifiedLegendaryLore` and `LegendaryStorageGuard` on Java 21.
- Mock-event tests covered all 12 PDC IDs, native-legacy recognition, lore unlock formatting, migration idempotence, new and old item treatment, chest placement/shift-click/hotbar/offhand, bundles, inventory drag, hopper operations, shelves including powered shelf slot swaps, item frames and glow frames, armor stands, non-player pickup, and retrieval.
- Built archive passed ZIP integrity, `plugin.yml` 2.1.3 and class replacement checks. Unmodified legacy class bytes match the supplied 2.1.2 base.
- No live Paper 1.21.11 gameplay or plugin-compatibility testing has been performed. Production use is **not** verified.

## Art and licensing

No resource pack assets changed in 2.1.3. The existing **Spree-SMP-1.12.zip** contains 21 custom 16x16 effect sprites and 13 registered ability sound events. Purchased Pantheon/Plasma/scythe models and music were deliberately **not committed to public GitHub** pending license confirmation.

## Release inputs

Use `tools/build_spree213.py` with the prior user-provided SpreeCore-2.1.2.jar and source files; run the smoke suite before installing. Keep 2.1.2 as rollback and test on the practice server first.

# SpreeCore 2.1.1 / Spree SMP 1.12

## Scope
Prepared from the user-supplied **SpreeCore 2.0.8** JAR and **Spree SMP 1.10** resource pack, incorporating the five custom recolored Pantheon models and two user-supplied purchased weapon models. The base repository's original source is not identical to the supplied 2.0.8 binary; this remains a **draft source-integration PR**, not a fully reproducible standalone branch build.

## InventoryClickEvent crash
**Root:** the existing `dev.howluma.spreecore.rules.RulesListener.collect()` calls `InventoryView.getItem(90)` when the open container has indices `0..89`. The plugin's scan does not guard against virtual out-of-range slots on Paper 1.21.11. The binary now uses a `safeGetItem(view, index)` wrapper to catch `IndexOutOfBoundsException` and treat the invalid index as an empty slot, leaving inventory rule checks intact. Not yet verified on a live server.

## Weapon tier table
| Weapon | Level 0 passive | Level 3 active | Level 5 passive | Level 7 ultimate |
| --- | --- | --- | --- | --- |
| Deadpoint | Vanguard: Lunge III, 10s activation cooldown | Riposte blocks half incoming damage; next jab within 5s emits knockback Phantom Thrust | Sweet Spot: far-reach jab damage + lunge cooldown reduction | Breakneck: fast dash synergizing with spear charge; capped at 7 **actual** hearts |
| Faultline | Unrelenting Impact: no special mace cooldown, 4 **actual** hearts damage cap | Upheaval: cone launch of enemies and self | Second Wind: Wind Burst I | Earthsplitter: 3 delayed seismic waves |
| Parallax | Bankshot: one arrow ricochet; no inventory ammo; fully charged ~3 hearts, 10s firing cooldown | Arcshift: redirect airborne arrow | Deadeye: bonus damage/cooldown on a trickshot | Crossfire: two spectral archers merge a beam shot which chains nearby players |
| Crescendo | Spellweave: every third melee hit generates a ranged slash | Runebreak: independent ranged magical slash | Harmonic Guard: independent melee-hit ward | Grand Finale: 3 individually aimed summoned blades |
| Flicker | Blindside: additional flank damage | Feintstep: lateral/backwards evasive dash and afterimage | Quickdraw: swap from another held weapon to prime armor-piercing hit | Blade Waltz: 3 escalating cuts during a timed buff |

Base stats: Deadpoint 8 attack damage / 1.0 attack speed; Flicker 6 / 2.0; Crescendo equivalent to netherite sword Sharpness IV; Faultline Density II equivalent while retaining its final-damage cap; Parallax generates projectiles and does not require player arrows.

## Native registry and GUI
Extended `LegendaryType` enum from 7 to 12 entries, hooked `LegendaryManager.create` and `buildLore` so native spawning and identification recognize the five new items, and normalized old lore headers without removing legacy ability text. **The original 27-slot browser is deliberately unchanged:** it places all 12 weapons in slots 10–21, and its click handler already converts the same slots to `LegendaryType.values()` indexes. The temporary menu-layout patch was excluded because it would mis-map clicks.

**Lore limitation:** existing items and dynamically generated legacy lore require server tests. This normalizes the title/header but does not claim every original weapon's paragraphs and sections are now completely identical to the five new weapons. A complete legacy item-lore migration is pending.

## Resource-pack assets
The separate, user-only **Spree-SMP-1.12.zip** contains recolored Pantheon meshes, user-supplied scythe and plasma rifle models and these **21 original 16×16 effect sprites**:
- New: `phantom_thrust`, `deadpoint_dash`, `faultline_wave`, `faultline_launch`, `parallax_beam`, `parallax_archer`, `parallax_ricochet`, `crescendo_rune`, `crescendo_slash`, `crescendo_blade`, `flicker_afterimage`, `flicker_cut`.
- Existing-weapon additions: `darkheart_sweep`, `hailstorm_bullet`, `hailstorm_frenzy`, `stormbreaker_cloud`, `aquifer_wave`, `tundra_freeze`, `blood_butcher_cleave`, `bloodsbane_echo`, `crimson_thread`.

The pack includes **13 custom ability sound events**: `deadpoint`, `deadpoint_dash`, `faultline`, `parallax`, `crescendo`, `flicker`, `tundra`, `butcherer`, `stormbreaker`, `aquifer`, `darkheart`, `hailstorm`, and `bloodsbane`. All were checked as valid OGG/Vorbis assets. The sprite/models and registered sound events are checked for missing files. Not all sprites are integrated into exact legacy attack actions yet, especially `crimson_thread`, and the archers are **stylized billboard sprites**, not rigged or animated 3D NPC models.

## Tests performed
- Java 21 class compilation for `LegendaryExpansion`.
- Standalone JVM class-init validation of the patched `LegendaryType` enum with stubs: all 12 IDs load.
- `javap` bytecode inspection of modified `RulesListener` and `LegendaryManager`.
- JAR and ZIP full integrity checks and unique archive entry verification.
- All resource-pack JSON parsed, 21 effect textures 16×16 and model/item references verified, 13 registered custom sounds present, OGG duration check.

**Not tested:** actual Paper boot/load, player combat, hit damage with armor/perks, non-consumption of Parallax arrows in every inventory state, block ricochets, no-cooldown Faultline under all other plugins, all old legends' exact lore under migration, or SMPCore altar crafting. Practice-server verification is essential.

## GitHub integration
Source: `src/main/java/dev/howluma/spreecore/expansion/LegendaryExpansion.java`, `tools/SpreePatch211.java`, `tools/BytecodeSplice.java`, `tools/build_spree211.py`. The patcher makes native bytecode adaptations to the supplied 2.0.8 binary rather than replacing unrelated legacy systems. Preserve the original JAR to rebuild/rollback.

## Rituals and asset licensing
Native LegendaryType recognition is connected; the separate **SMPCore** altar configuration is *not* present in this codebase and **new altar recipes/15-minute coordinate reveal rituals are not installed**. Those require editing the deployed SMPCore configuration/plugin after its current format is checked.

**Do not commit or redistribute third-party paid model files publicly** unless the specific seller license permits it. The resource-pack ZIP is distributed privately to the user, not in this public GitHub repo.

## Practice-server smoke test
1. Back up worlds, existing plugin and pack; shut down Paper fully, replace `plugins/SpreeCore*.jar` with exactly one `SpreeCore-2.1.1.jar`, and install the matching Spree SMP pack.
2. Confirm boot without `NoClassDefFoundError` or `VerifyError`. Verify `/legendary` shows all 12 entries, spawn each new one as op, and test every level 0/3/5/7 tier with realistic spree counts.
3. Shift-click/drag in a full container until the previous slot-90 crash scenario is reproduced; confirm no console error and no item loss.
4. Test Parallax with zero arrows and full/empty inventories, quick weapon swapping, bow drawing, crossfire chaining and no item duplication.
5. Test mace cap and cooldown after wind burst and armor, spear charge damage cap, Creeper/other hostile mob damage handling, and every old legendary ability.
6. Test lore refresh/migration, all custom sounds with the correct pack, and SMPCore ritual integration in a separate step.

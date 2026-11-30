# SpreeCore 2.1.5 / Spree SMP 1.14

This update aligns the five added legendary weapons with the original seven weapons' naming, tooltip, lore, feedback and progression presentation. It also extends existing Darkheart abilities without replacing the original cooldown or target selection logic.

## Darkheart

- Soul Bound: the actual native caster-target binding spawns a chain of nonpersistent ItemDisplay links, using the howluma:fx_soulbound_chain resource-pack model. Links follow endpoints and are removed when native chains end, break, or plugin shuts down.
- Weakness I: only the bound target receives a short, repeatedly refreshed Weakness I effect while the actual binding is active; existing stronger or longer Weakness is preserved.
- Abyssal Exchange: only after both native teleports complete successfully, the affected target receives Blindness for 100 ticks (5 seconds) and Wither V (amplifier 4) for 100 ticks (5 seconds). Both locations briefly render the howluma:fx_abyssal_exchange model. Native cooldown and mechanics remain unchanged.

## All twelve legendary weapons

- The five new weapons—Deadpoint, Faultline, Parallax, Crescendo, Flicker—now receive individual gradients and the original seven's animated tooltip-frame presentation. Original seven name palettes remain unchanged.
- The new weapons' short ability notifications use original SpreeCore action bars rather than chat.
- The shared lore formatter describes Darkheart's Weakness and exchange debuffs while retaining progression and cooldown data.
- Previously implemented custom base stats, copper bases where applicable, model assignments, no-glint tooltip rules, and storage protection are retained from the supplied 2.1.4 JAR.

## Art assets: Spree SMP 1.14

The client pack adds five dedicated animated nine-slice tooltip frames and backgrounds, matching existing Spree legendary UI conventions, plus two actual 3D JSON geometry effects using 16x16 pixel textures:

- assets/howluma/models/item/fx_soulbound_chain.json — interlocking chain links
- assets/howluma/models/item/fx_abyssal_exchange.json — fractured void sigil

The pack is generated locally from the user's supplied 1.13 pack. Third-party weapon textures/meshes are not uploaded to this public repository until redistribution rights are verified.

## Build and compatibility

The checked-in main source is older than the supplied deployed binary. The 2.1.5 JAR is a binary patch based on SpreeCore-2.1.4.jar, with original classes otherwise retained.

Build with Java 21 and Python:
    python tools/build_spree215.py --base SpreeCore-2.1.4.jar --out SpreeCore-2.1.5.jar

The patcher strictly checks expected native method signatures and fails if bytecode differs. Keep 2.1.4 for rollback and never install both JARs at once.

## Verification and remaining risks

Passed locally:
- Java compilation, ZIP/JAR integrity, static bytecode inspection for both native chain tick hooks and the post-success exchange hook.
- Native name/frame smoke tests across 12 weapons, preserving the original seven.
- Simulated Bukkit environment: binding begin/move/end; visible chain-display spawn/update/removal; Weakness target only; exchange Blindness and Wither V effects with exactly 100 ticks, target only.

NOT performed: live Paper 1.21.11 PvP testing, client render verification, or a production release. The presence of model files and mock tests does not guarantee appearance in a live client. Test before main-server deployment.

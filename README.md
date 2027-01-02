# SpreeCore 3.116

The Spree SMP plugin for Minecraft Java 1.21.11 (Paper or Purpur, Java 21): Spree progression, Talents, legendary weapons, custom enchanting, opening day tools and events. [CHANGELOG.md](CHANGELOG.md) lists what changed from 3.58 to 3.116.

The Java files were recovered from the 3.57 plugin JAR by decompiling it, then repaired and developed further. [RECOVERY.md](RECOVERY.md) has the details.

## Install

1. Stop the server and back up the world and `plugins/SpreeCore/`.
2. Replace the old SpreeCore JAR in `plugins/` with the new one. Keep only one SpreeCore JAR there.
3. Start the server.

GitHub Actions builds the JAR for every push. Open the latest run in the Actions tab and download `SpreeCore-jar`.

## What to open

| Location | Contents |
| --- | --- |
| `SpreeCore/src/main/java/` | 240 Java files including the Season 3 implementation |
| `SpreeCore/src/main/resources/` | Plugin metadata, default configuration and packaged data |
| `SpreeCore/src/test/java/` | Offline regression checks |
| `Build.java` | The Java 21 build script |
| `RECOVERY.md` | How the source was recovered, with limits and original file hashes |
| `releases/`, `resource-pack-bridge/` | Notes and model placeholders from the older 1.x versions |

## Compile and run checks

1. Clone or download this repository. Install a full **JDK 21** and check `java -version`.
2. Open a terminal in the folder containing `Build.java`. On Windows you can type `cmd` in File Explorer's address bar while viewing that folder and press Enter.
3. Run the command below.

```sh
java Build.java --test
```

Run `java Build.java` to compile without the checks. The build uses only the recovered production Java files, their resources and the server dependencies.

On first use, the script downloads Purpur 1.21.11 build 2568 and Mojang's matching server JAR, verifies their SHA-256 digests and runs Paperclip in patch-only mode. This prepares the mapped Minecraft classes needed by Core. It uses curl as a fallback if Java cannot download the files. The cache lives under `.spree-deps/`. It does not start Minecraft or change your live server. Subsequent builds reuse the cache.

For an offline build, you can point the script to an existing local Purpur 1.21.11 installation containing `libraries/` and `versions/1.21.11/`. For example, on Windows run the following with your actual folder.

```bat
java Build.java --test --server "C:\Minecraft\Purpur"
```

Output goes to `build/SpreeCore-3.116-recovered.jar`. On Windows, `build-windows.bat` runs the same build and checks.

Player data, server settings, datapacks, SpreePractice and the texture pack are not in this repository.

## Where to edit

Core classes are under `SpreeCore/src/main/java/dev/howluma/spreecore/`.

| Area | Starting points |
| --- | --- |
| Core startup and registrations | `SpreeCorePlugin.java`, `Season3.java` |
| Spree levels, rolls, prerequisites and saved state | `SeasonProgress.java`, `SpreeMath.java`, `Season3.java` |
| Upgrades (kind - marks a removed one) | `SpreeCore/src/main/resources/season3/catalog.tsv` |
| 61 achievements and eight header nodes | `SpreeAchievements.java`, `SpreeCore/src/main/resources/season3/achievements.json` |
| Menus and balance | `SeasonUI.java`, `SeasonAdmin.java`, `SeasonSettings.java`, `SeasonTalentBalance.java`, `AbilityBalance.java` |
| Talent cooldown display and negative effect bars | `TalentStatus.java`, `TalentFeedback.java`, `SpreeUi20.java` |
| Saving in the background, spreading checks over ticks, cached method lookups | `SaveQueue.java`, `TickSpread.java`, `MethodCache.java` |
| Onslaught | `Onslaught.java` |
| Leech and Bloodlust | `CombatExtensions.lifesteal`, `Season3.bloodlust` |
| Saved data changes for the 3.77 balance, limits on perk copies | `Season77.java`, `AbilityBalance.maxCopies` |
| Spear damage cap, armor wear per spear hit | `SpearCap.java`, `SpearArmorWear.java`, `combat.spear` in config.yml |
| Lancer: Lunge on every spear | `Season11Fix.wrapLunge` |
| Upgrade cycles and replacements | `UpgradePool.java`, `season3.rotation` in config.yml |
| Upgrades removed in 3.105, moved settings | `Season105.java` |
| One major category, Shield Bash | `SeasonProgress.java`, `Season3.java`, `CombatExtensions.java` |
| Upgrades brought back in 3.106 | `ReturnedUpgrades.java`, `TotemTalents.java`, `RicochetTnt.java` |
| Hiding your own ability particles (`/spree particles`) | `OwnParticles.java` |
| Oak saplings that activate observers | `SaplingPulses.java` |
| King of the Hill event | `KingOfTheHill.java` |
| Explosion and decay rules near villagers, around 0, 0 and in `/spreezone` areas | `CombatZoneRules.java`, `spawn-zone` in `config.yml` |
| Vanilla menu background | `VanillaMenus.java` |
| Global death sounds | `DeathSounds.java`, `combat-feedback.global-death` in `config.yml` |
| Carry limits | `rules/CarryPolicy.java`, `AbilityBalance.carryLimit` |
| Opening day: spawn protection, /start, grace | `SeasonLaunch.java` |
| Spree, Crafted Spree and Fate Sigil descriptions | `SpreeItemText.java` |
| Legendary weapon descriptions | `expansion/UnifiedLegendaryLore.java` |
| Player guide: /help pages, upgrade browser | `SpreeHelp.java`, `help.yml`, `UpgradeGuide.java` |
| Claimed happy ghasts: shovel, menu, /ghast | `HappyGhastClaims.java`, `happy-ghasts` in `config.yml` |
| Wandering traders | `WanderingTraders.java` |
| Saved-upgrade swaps | `UpgradeSwap.java`, menu in `Season3.build` |
| Free Spirit steering, Overflow and other absorption | `AirSteering.java`, `Season14Absorption.java` |
| Enchanting table: menu, odds, reroll, Privilege rules | `EnchantTable.java`, `EnchantRolls.java`, `enchanting` in config.yml |
| Who opened a container and what they took | `ContainerHistory.java`, `container-history` in config.yml |
| Combat | `SeasonMechanics.java`, `TalentEffects.java`, `SpearTntAssist.java`, `WindTntAssist.java` |
| Legendary weapons and the dragon fight | `LegendaryManager.java`, `expansion/LegendaryExpansion.java`, `DragonEvent254.java` |
| Arena capture, reset scheduling and restoration | `TerrainRestore.java`, `ArenaMap.java` |

Some older classes coexist with later fixes. Follow the calls from the plugin's startup method to identify active code. Keep package names intact when editing. Several integrations locate classes and methods by name.

## Third-party code

`eu/zjck/cartDebuffer/util/ExplosionMath.java` comes from [CartDebuffer](https://modrinth.com/mod/cartdebuffer), licensed under Apache-2.0. The copy here was recovered from compiled code, so it differs in form from the original source. The license text is in [licenses/CartDebuffer-Apache-2.0.txt](licenses/CartDebuffer-Apache-2.0.txt).

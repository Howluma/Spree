# Changelog

## SpreeCore 3.116 (2027-01-02)

### Achievements load again after an update

- Fixed: "Setup failed ... Missing or incompatible advancement spree:completionist" at startup. The world keeps its own copy of every achievement, and the server loads that copy first. 3.105 changed Completionist, so every world that ran an older version kept the old copy, and SpreeCore turned all achievements off.
- SpreeCore now replaces outdated copies at startup by itself, so later changes to achievements cannot cause this again. The log says "Updating ... achievements saved by an older version" once.
- Achievements that no longer exist (Bank Shot, Double Down and Demolition Expert, removed in 3.105) leave the tab, and changed titles and descriptions now show.
- Players keep the achievements and steps they earned. Achievements that should have been earned while the system was off are not added afterwards, except those SpreeCore checks when a player joins, such as Spree levels.

### No more warning about a deprecated event

- Blastlift uses Paper's current knockback event instead of the deprecated one. The launch strength did not change.

Install: stop the server, back up the plugins/SpreeCore folder, the world folder and the old JAR, then replace the SpreeCore JAR. This includes 3.99 to 3.115. The resource pack did not change since 3.81. To go back to 3.104 or older, restore the backups.

Files: SpreeAchievements.java, CombatExtensions.java, plus version numbers.

## SpreeCore 3.115 (2027-01-02)

### Crossbow shots make TNT minecarts hurt more

- A TNT minecart that a crossbow shot ignites deals half a heart more to every player it damages, including the shooter. Carts ignited in any other way, such as with a bow, did not change.
- The half heart is added last, after armor, distance and damage reductions, so it also goes past the 6 heart cart cap: up to 6.5 hearts.
- A blast that does no damage gets no extra, for example behind full cover or a raised shield.
- A cart that another explosion sets off counts as ignited by that explosion, not by the crossbow.
- Demolitionist's description names the extra damage. Change the amount in Demolitionist's balance menu: "Extra crossbow cart damage past the cap". 0 turns it off.

Install: stop the server, back up the plugins/SpreeCore folder and the old JAR, then replace the SpreeCore JAR. This includes 3.99 to 3.114. The resource pack did not change since 3.81. To go back, restore both the old JAR and the backed up folder.

Tested on a Purpur 1.21.11 server with simulated players and real arrows: bow and crossbow side by side close up, at a distance, with armor, with Blast Guard and with golden hearts; a raised shield, a wall, an arrow that is not burning lighting a moving cart, a shot that does not ignite the cart, and the amount set to 0. The earlier cart cover, balance and description tests still pass. Crossbow firework rockets were not tested. Not tried with a real game client.

Files: CartCrossbow.java (new), CombatExtensions.java, SeasonTalentBalance.java, SpreeCorePlugin.java, catalog.tsv.

## SpreeCore 3.114 (2027-01-02)

### Gust Chain works with one left click

- Left-click in mid-air with a wind charge in your main hand: it bursts on you at once and launches you opposite your aim. Sneaking and a first throw are no longer needed.
- It still uses one wind charge, resets your fall distance and has a 12 second cooldown. The launch strength did not change.
- It works right after a normal throw, without waiting for the wind charge's own half second.
- It does nothing on the ground, in water or lava, on a ladder, or in a vehicle. Right-click throws are normal wind charges for everyone.
- Scavenger can now save the wind charge that Gust Chain uses.
- The setting gust_chain.window is gone, because there is no second throw.

Install: stop the server, back up the plugins/SpreeCore folder and the old JAR, then replace the SpreeCore JAR. This includes 3.99 to 3.113. The resource pack did not change since 3.81. To go back, restore both the old JAR and the backed up folder.

Tested on a Purpur 1.21.11 server with a simulated player that sends the game's own click messages: looking down and sideways, a held click, right after a throw, right click, sneak throw, dropping an item, off hand, on the ground, in water, creative mode, a punch on an enemy, a blocked launch, and Scavenger. The Shield Bash tests still pass. Not tried with a real game client.

Files: CombatExtensions.java, SeasonTalentBalance.java, catalog.tsv.

## SpreeCore 3.113 (2027-01-02)

### Villager rules around 0, 0

- Everywhere within 200 blocks of 0, 0 in the overworld, at every height, the rules are now the same as near a villager. No villager needs to be there.
- Explosions there break only cobwebs, packed ice, TNT, netherrack, wool and regular stone, and start no fires. This also covers an explosion outside the area that reaches into it.
- Placed cobwebs and packed ice there disappear after 2.5 minutes. This includes those that players placed before this update, for example in a build: they disappear 2.5 minutes after their chunk loads. Blocks from WorldEdit or world generation stay.
- Players can still break and place blocks by hand. Villagers keep their own 50 blocks everywhere else, and /spreezone areas work as before. /spreezone check shows whether the spot you stand on is covered.
- The area is a circle. It does not exist in the Nether, the End or on a server with SpreePractice.
- New setting spawn-zone.radius, also under Settings, Server Utilities. 0 turns it off.

/help: the explosion line names both areas. A help.yml that was not edited is updated.

Install: stop the server, back up the plugins/SpreeCore folder and the old JAR, then replace the SpreeCore JAR. This includes 3.99 to 3.112. The resource pack did not change since 3.81. To go back, restore both the old JAR and the backed up folder.

Tested on a Purpur 1.21.11 server with a simulated player and no villagers near 0, 0: ten block types at 0, 0 and five far away, the bottom and top of the world, the edge on two sides, blasts from outside reaching in, a block explosion with fire, the Nether, decay of cobwebs and packed ice inside and outside, radius 0, and a villager far from 0, 0. The 2.5 minutes were shortened in the test. Not tried with a real game client, and not tested with SpreePractice installed.

Files: CombatZoneRules.java, ZoneMath.java, SeasonSettings.java, SpreeHelp.java, config.yml, help.yml, CoreChecks.java.

## SpreeCore 3.112 (2027-01-02)

### King of the Hill

- An admin stands in the middle of the hill and uses /koth set, or /koth set <radius> for another size. Gold particles show the edge. Then /koth start begins the event, for 30 minutes or /koth start <minutes>.
- The player with the most total time on the hill wins. The winner is announced in chat, as a title and with a sound, with the times of the first three. The plugin does not give a reward.
- During the event every player sees a bar with the time left, the leader and their own time. Chat reminders come at 15, 5 and 1 minutes and at 10 seconds.
- Everyone on the hill gains time, also when several players are on it. The setting pause-when-contested stops the time of all players while more than one is there.
- With equal times, the player who stood on the hill first is ahead. Players in creative or spectator mode, hidden admins and dead players do not count. The hill reaches 10 blocks above and 3 below its middle.
- Times stay when a player dies or leaves. After a server restart the event goes on where it stopped.
- /koth shows all players where the hill is, the time left and the 5 best times, and the last winner when no event is running. /koth finish ends the event early with a winner, /koth cancel without one.
- Blocks on the hill are not protected by this.
- New settings under king-of-the-hill, also under Settings, Server Utilities.

Install: stop the server, back up the plugins/SpreeCore folder and the old JAR, then replace the SpreeCore JAR. This includes 3.99 to 3.111. The resource pack did not change since 3.81. To go back, restore both the old JAR and the backed up folder.

Tested on a Purpur 1.21.11 server with simulated players, starting from the 3.111 config: setting and starting, time for one and several players, the edges of the hill, death, leaving, reminders, the winner, canceling and a restart during the event. The full 30 minutes were shortened in the test. Not tried with a real game client.

Files: KingOfTheHill.java (new), SpreeCorePlugin.java, SeasonSettings.java, plugin.yml, config.yml, CoreChecks.java.

## SpreeCore 3.111 (2027-01-02)

### Softer deaths

- A player who wore no armor for more than a minute loses no Spree when they die, whatever killed them. Killing them already gave nothing. Elytra, heads and pumpkins are not armor, as before.
- After a death, a player loses no Spree for 5 minutes. Every death starts the 5 minutes again. When a player dies with Spree and keeps it, a chat message says so.
- A death that costs no Spree also drops no Spree on the ground. Spree items in the inventory and the ender chest still drop as before.

### Losing upgrades takes 3 deaths

- Half of the upgrades are lost after 3 deaths in a row without a kill, before it was 2.
- Only kills by players count. A death does not count if the player wore no armor for more than a minute, or if they had already died in the 15 minutes before it.
- The warning comes after the second counted death. Any kill still clears the count.

### Shulker boxes for everyone

- Both recipes, a chest with 2 shulker shells and a chest with 4 diamond blocks around it, are in every player's recipe book from the start. Crafting them has needed no upgrade since 3.105, but the recipe book did not show them, and with the limited crafting game rule on, a recipe that is not in the book cannot be crafted.
- The Crafter block can make them from diamond blocks too.

Settings: new spree.death-penalty.keep-spree-minutes (5, and 0 turns it off). On the first start, deaths-without-kill changes from 2 to 3 if it was still 2, and natural-deaths changes to false. This happens once. All of them are under Progression & Rules in the admin menu.

/help: the 5 minutes, the 3 deaths and the shulker box recipes. A help.yml that was not edited is updated.

Install: stop the server, back up the plugins/SpreeCore folder and the old JAR, then replace the SpreeCore JAR. This includes 3.99 to 3.110. The resource pack did not change since 3.81. To go back, restore both the old JAR and the backed up folder. SpreePractice 1.8.0 works with this version.

Tested on a Purpur 1.21.11 server with simulated players, starting from the 3.110 config: kills and own deaths with and without armor, before and after 5 and 15 minutes, the loss at the third kill, both shulker recipes in a crafting table by a player without op, and SpreePractice 1.8.0. Not tried with a real game client or in a Crafter block.

Files: StreakManager.java, DeathSafety221.java, RecentDeath.java, NoArmorProtection.java, DeathPenalty.java, ShulkerTalent206.java, SpreeCorePlugin.java, SpreeHelp.java, config.yml, help.yml, CoreChecks.java, plus version numbers.

## SpreeCore 3.110 (2027-01-01)

### Riptide for everyone

- The Tidewalker upgrade is removed. Everyone can use Riptide tridents, without an upgrade and without a cooldown.
- The enchanting table offers Riptide to everyone.
- A player who owns Tidewalker gets 3 new options for that slot. If Tidewalker is in the current cycle, another upgrade takes its place. The cycle and its end do not change.
- Momentum still works with Riptide launches. There are now 36 combat and 81 major upgrades.

### Your own ability particles

- /spree particles turns off the particles of your own abilities, upgrades and legendaries, and turns them on again. Also /spree particles on, off and status. It is on by default and saved for each player.
- Other players still see your particles, and you still see theirs.
- Particles of Minecraft itself stay, such as potion swirls, wind charge bursts and damage hearts. So does the burst when a player is killed.

### Oak saplings and observers

- An oak sapling gives a block update that activates observers next to it, at a random time every 1 to 3 minutes, so about every 2 minutes. It needs no light. The sapling does not change or grow from it.
- This works for saplings in loaded chunks, without going through the world: each one waits for its own time.
- New settings oak-saplings.observer-updates (true), minimum-seconds (60) and maximum-seconds (180), also under Settings, Server Utilities.

/help: the Riptide line is gone from the banned items, and /spree particles is on the commands page. A help.yml that was not edited is updated.

Install: stop the server, back up the plugins/SpreeCore folder and the old JAR, then replace the SpreeCore JAR. This includes 3.99 to 3.109. The resource pack did not change since 3.81. To go back, restore both the old JAR and the backed up folder. SpreePractice 1.8.0 works with this version.

Tested on a Purpur 1.21.11 server with simulated players: two Riptide launches in a row without an upgrade, particles of the upgrades and all 12 legendaries as seen by the owner and by another player, observers next to saplings in full darkness, saved data from 3.104 and 3.109, and SpreePractice 1.8.0. Not tried with a real game client.

Files: OwnParticles.java and SaplingPulses.java (new), Season3.java, Season105.java, EnchantTable.java, UpgradePool.java, catalog.tsv, help.yml, config.yml, CoreChecks.java, and every class that shows ability particles.

## SpreeCore 3.109 (2026-12-31)

### Most upgrades stay each cycle

- When a cycle ends after 7 days, 20 of the 30 rotating upgrades stay and 10 change. Before, all 30 changed.
- The 10 that leave are the ones that have been in use the longest without a break, 5 passive and 5 combat upgrades. The ones that were out the longest take their places. Ties are random. Nothing stays longer than 3 cycles in a row, and nothing is out for more than 5.
- The next cycle is chosen again when the server starts with this version. The current cycle and its end do not change.
- New setting season3.rotation.changes (10): how many change with each cycle, also under Settings in the admin menu.
- Menus no longer say when an upgrade turns off or works again. /spree says "New upgrades join in" instead. Players whose own upgrade leaves still get one chat message a day before.
- /spreeadmin rotation lists what is leaving and joining next.
- /help: Your Build says that about 10 upgrades change each week.

Install: stop the server, back up the plugins/SpreeCore folder and the old JAR, then replace the SpreeCore JAR. This includes 3.99 to 3.108. The resource pack did not change since 3.81. To go back, restore both the old JAR and the backed up folder.

## SpreeCore 3.108 (2026-12-31)

### Ability descriptions

- All 91 Perks and Major Upgrades are described in one style, including those outside the current cycle. Perks read "+2% melee damage per copy, up to 5 copies", repeated hits always read "3 melee hits in a row on the same player, each within 12s", and so on.
- Checked against the code. What the texts now get right: Harpoon hurts when you reel in a hooked enemy, not when the bobber hits. Recovery does not shorten mace smashes or the wait between enchanted golden apples. Combo Breaker's count resets when you take a melee hit. Interruption works with any damage. Lancer does not cover legendary spears. Hits have to be in a row on the same player.
- Concussive Blow and Breakthrough show "No legendaries" under the text. Forbidden Fruit shows its wait on a Cooldown line like the other abilities.
- What the abilities do and their numbers did not change.

### Admin settings

- Changing a balance setting or a cooldown updates the description at once, also in menus that players already have open.
- Enchanted apple time and wait, mace smash cooldown and four Flame Rod settings exist twice: under Settings and in the balance menu. A value saved in the balance menu blocked the other one without a message. Now the newest change counts, for the ability and its description.
- Mace smash cooldown, enchanted apple time and Sixth Sense time change in whole seconds, because the game already rounded them. The description could show a quarter second that did not exist.
- Still written by hand: the carry limits for totems and enchanted golden apples in help.yml.

Install: stop the server, back up the plugins/SpreeCore folder and the old JAR, then replace the SpreeCore JAR. This includes 3.99 to 3.107. The resource pack did not change since 3.81. To go back, restore both the old JAR and the backed up folder.

SpreePractice 1.7.14 needs SpreeCore 3.104, so it does not work with this version.

Tested on a Purpur 1.21.11 server with simulated players: every description in the menus, and open menus after changing balance settings, cooldowns and config settings. The build checks change every balance setting and every cooldown and compare the text. Not tried with a real game client.

Files: AbilityText.java (new), catalog.tsv, SeasonTalentBalance.java, SeasonUI.java, SeasonProgress.java, AbilityBalance.java, SeasonAdmin.java, ConfigEditor.java, Season3.java and CoreChecks.java.

## SpreeCore 3.107 (2026-12-31)

### One category for major rewards

- Infusions, Talents and Privileges are now all Major Upgrades. At 0, 3, 6, 9, 12 and 15 Spree a player gets 3 options from everything that is available, without picking a type first. Perks stay as they are.
- 0 Spree works like the other slots. The rules from 3.106 are gone: no Privilege only offers, no automatic trade, no forced choice.
- When an upgrade leaves the cycle, the 3 new options can be any major upgrade. The cycle itself does not change: 30 upgrades rotate every 7 days, and Mace Wielder, TNT User, Demolitionist, Netherite Specialist, Undying and Forbidden Fruit are always available.
- Your Build, /spree upgrades, the Fate Sigil, the admin menus, /help and all messages show one category. /spreeadmin catalog takes P or M.
- Five achievements counted types. They now ask for 2, 3, 4 or 6 active Major Upgrades, or for 3 active upgrades that unlock banned items. Nobody loses an achievement.
- Players who had picked a type but no upgrade yet get new options once. A Fate Sigil reroll that was not finished also gets new options.

### Shield Bash

- Fixed: the hit check stopped after 2 ticks without movement. With about 100 ms of ping or more, the dash had not reached the server by then, so only an enemy within about 1 block was hit. The check now waits for the player's connection.
- The hitbox reaches 1.5 blocks in front of the player's body and is wider: 1.2 blocks to each side instead of 0.78, measured between the middles of both players.
- It starts as soon as the shield goes up, and with a left-click up to 0.3s after lowering it. Before, the shield had to be up for 0.25s.
- A bash right after another hit counts. Before, the enemy's short protection after a hit swallowed it. The bash also no longer weakens the next hit.
- Hitting an enemy during the dash bashes them, instead of doing nothing.
- Damage 4 hearts before armor instead of 1.5, dash 5 blocks instead of 3.5, slow and no jumping for 4s instead of 3s. The cooldown is still 12s.
- New balance settings: reach in front of the shield, and extra reach to each side. Shield Bash numbers that were changed in the balance menu stay as they are.

Install: stop the server, back up the plugins/SpreeCore folder and the old JAR, then replace the SpreeCore JAR. This includes 3.99 to 3.106. The resource pack did not change since 3.81. To go back, restore both the old JAR and the backed up folder.

## SpreeCore 3.106 (2026-12-31)

### 0 Spree is a Privilege for everyone

- Players who still have an Infusion or Talent at 0 Spree trade it with their first Privilege. For example, Weaver at 0 and Mace Wielder at 6 become Mace Wielder at 0 and Weaver at 6. This happens when they join or when the plugin starts, and they get a message.
- Players without a Privilege have to choose one for 0 Spree in /spree. Their Infusion or Talent moves to the first free major slot. If all slots are full, it is gone.

### Replacements stay

- When an upgrade leaves the cycle, its owner picks 1 of 3 new ones for that slot, and that choice is final. The old upgrade no longer comes back by itself. It can be offered again when it is in the cycle.
- season3.rotation.replacement is now permanent or none. A saved "temporary" counts as permanent. Upgrades that 3.105 kept waiting are dropped.

### 12 upgrades are back

They join the pool for later cycles and are not in the first one. The pool now has 39 Infusions and 37 Talents. The 9 Perks and 6 Privileges do not change.

- Infusions that were Perks. You can have each once, so they are stronger than one copy was: Precision (15% more melee critical damage), Piercing (melee hits remove 50% more absorption), Recovery (Talent cooldowns 20% shorter), Guard Recovery (your shield stays disabled 1.5s shorter), Velocity (projectiles and bobbers 25% faster), Resilience (harmful effects 35% shorter), Blast Guard (20% less explosion damage) and Quickload (bows and crossbows load in 25% less time).
- Infusion that was a Privilege: Rapid Impact (mace smash cooldown 50% shorter, needs Mace Wielder).
- Talents that were Privileges: Ricochet (TNT you light while sneaking hops and bounces off walls, 12s cooldown, needs TNT User), Death's Defiance (a totem anywhere in your inventory saves you, 60s cooldown, needs Undying) and Resurrection (your totem restores all of your health and you keep your good effects, 60s cooldown, needs Undying).
- Players who saved Ricochet, Rapid Impact, Death's Defiance or Resurrection in 3.104 and skip 3.105 keep them, but they leave the cycle right away and are replaced.
- All numbers can be changed in the balance menu.

### Other

- /help: Your Build says that a replacement is for good. Pages of a help.yml that were edited by hand are kept.

Install: stop the server, back up the plugins/SpreeCore folder and the old JAR, then replace the SpreeCore JAR. This includes 3.99 to 3.105. The resource pack did not change since 3.81. To go back, restore both the old JAR and the backed up folder, because saved upgrades change when the server starts.

SpreePractice 1.7.14 needs SpreeCore 3.104, so it does not work with this version.

Tested on a Purpur 1.21.11 server with simulated players: every returned upgrade with and without it, the trade at 0 Spree, choosing a Privilege, cycle changes, and loading 3.104 data. Not tried with a real game client.

Files: ReturnedUpgrades.java, TotemTalents.java and RicochetTnt.java (new), UpgradePool.java, UpgradeSwap.java, SeasonProgress.java, Season3.java, Season105.java, SeasonMechanics.java, CombatExtensions.java, TalentEffects.java, AbilityBalance.java, SeasonTalentBalance.java, DeathPenalty.java, SeasonAdmin.java, config.yml, help.yml and catalog.tsv.

## SpreeCore 3.105 (2026-12-31)

### Upgrades take turns

- 15 Infusions and 15 Talents are in use each cycle. A cycle lasts 7 days. All 30 Infusions and 34 Talents stay in the plugin. The ones that sat out go in first.
- The first cycle starts with this update. Infusions: Fleetfoot, Regeneration, Overflow, Resolve, Flowstate, Replenishment, Windrunner, Onslaught, Executioner, Sunder, Sixth Sense, Reflex, Weaver, Invigorated, Mastery. Talents: Combo Breaker, Bloodlust, Momentum, Riposte, Second Wind, Iron Will, Escape Artist, Interruption, Armorer, Lancer, Shield Bash, Concussive Blow, Pursuit, Gust Chain, Rearm.
- When an upgrade leaves the cycle, its owner picks 1 of 3 new ones of the same kind. The old upgrade comes back when it is in the cycle again, and the replacement goes. A Fate Sigil used on that slot ends the wait for the old one.
- Players are warned a day before. Menus show when an upgrade leaves or works again. The next cycle is already known, so /spreeadmin rotation shows both.
- Settings in season3.rotation: enabled, days (7), infusions (15), talents (15), first-cycle, and replacement. "permanent" does not give the old upgrade back, "none" only turns it off until it is back. Changes to first-cycle apply while the first cycle runs, after /spreeadmin reload.
- /spreeadmin rotation next starts the next cycle now. /spreeadmin rotation restart starts again with the first one.
- The rotation is off while SpreePractice is installed.

### 0 Spree is a Privilege

- The upgrade at 0 Spree can only be a Privilege, also after a reroll or a lost upgrade. The menu goes straight to the 3 options.
- Players who already have an Infusion or Talent there keep it until it is lost, rerolled or leaves the cycle. Privileges can still be picked at the other major levels.

### Perks: 9 stay

- Power, Dexterity, Vitality, Fortitude, Leech, Restoration, Agility, Stability and Attrition, up to 5 of each (settings such as power.max).
- Removed: Reach, Piercing, Explosive Power, Recovery, Alchemist, Scale, Swiftness, Consumption, Guard Recovery, Velocity, Capacity, Impact, Fieldcraft, Resilience, Blast Guard, Endurance, Efficiency, Preservation, Insight, Quickload and Precision.
- Players who had a removed Perk, or more than 5 of one, choose again in /spree. Stacks that Capacity enlarged go back to the normal size, and nothing is lost.

### Privileges: 6 stay

- Mace Wielder, TNT User, Demolitionist, Netherite Specialist, Undying and Forbidden Fruit. Players who had a removed one choose again.
- Tidewalker, Lancer, Shield Bash and Gust Chain are Talents now, and players who have one keep it.
- Lancer gives every spear you use Lunge III, with a 15s cooldown and no enchantment needed. Without Lancer, no spear lunges. The enchanting table no longer offers Lunge. Setting: lancer.level.
- TNT has no damage cap. It still gets weaker toward the edge of the blast (tnt_user.falloff, 40%). TNT minecarts keep their 6 heart cap.
- Banned for everyone: tipped arrows, Turtle Master potions and Punch. The table no longer offers Punch.
- Everyone can craft shulker boxes.
- Spear hits stay capped at 3 hearts for everyone. This and the armor wear per hit are now in combat.spear in config.yml. Numbers that were changed in the balance menu move along.

### Vanilla menu background

- Spree's menus use Minecraft's normal menu background instead of the blue one. The icons are the same. This covers the Spree menu, upgrade choices, Your Build, All Upgrades, the admin and settings menus, and `/legendary`, which also loses its blue and black glass panes.
- The names that were drawn on the blue background are gone with it. Hovering an icon still shows its name and description.
- Setting: `season3.custom-menu-backgrounds`, now false. In game: Spree Admin, Settings, Display & Feedback, "Custom Menu Backgrounds". A saved `true` is turned off once, and other saved settings are kept.
- The resource pack does not change for this. Keep it installed, because the icons come from it.

### Other

- /help: the kit, Your Build and Banned Items pages follow the new rules. Pages of a help.yml that were edited by hand are kept.
- Achievements: the ones for removed upgrades are gone, and Untouchable now asks for 3 active movement upgrades.
- Removed the code of the old upgrades.

Install: stop the server, back up the plugins/SpreeCore folder and the old JAR, then replace the SpreeCore JAR. This includes 3.99 to 3.104. The resource pack did not change since 3.81. To go back, restore both the old JAR and the backed up folder, because saved upgrades change when the server starts.

SpreePractice 1.7.14 needs SpreeCore 3.104, so it does not work with this version.

Tested on a Purpur 1.21.11 server with simulated players: loading 3.104 data, four cycle changes, replacements, Lunge with three kinds of spears, TNT, bans, crafting, menus, balance, legendary healing, launch and help. Not tried with a real game client.

Files: UpgradePool.java, Season105.java, SpearCap.java and VanillaMenus.java (new), RicochetIgnition.java, ArrowDurationFix.java, CapacitySync.java and PotionDurationMath.java (removed), SeasonProgress.java, Season3.java, SeasonMechanics.java, Season11Fix.java, CombatExtensions.java, EnchantTable.java, PrivilegeRules.java, DeathPenalty.java, UpgradeSwap.java, config.yml, help.yml, catalog.tsv, achievements.json and others.

## SpreeCore 3.104 (2026-12-30)

### See who took items from a container

- Any player can shift + right-click a chest to see who opened it, when, and what they took or put in. No op or permission is needed. It works for chests of every kind, barrels, shulker boxes, hoppers, dispensers, droppers, crafters, furnaces and brewing stands.
- Use an empty hand, a tool or a weapon. With a block in hand, shift + right-click still places it, so hoppers and signs can be put on chests. Food, potions, pearls, bows, shields and spears also keep their use.
- The newest 6 visits show first. Clicking again shows older ones. When a visit has many different items, hover over the line for all of them.
- Items that a player puts back within 10 minutes cancel out. Two players in the same chest are counted separately.
- It also says who broke, blew up or placed a container and what was inside. The history belongs to the place, so a chest that was destroyed can be placed there again to read it.
- A renamed item also shows what it really is.
- The history starts with this update, lasts 7 days and is kept through restarts, in plugins/SpreeCore/container-history.jsonl. Each container keeps its last 100 entries.
- Ender chests are private and left out. Admins in spectator mode are not listed. Items that hoppers move, chest minecarts, chest boats, shelves and decorated pots are not recorded.
- Shift + right-click with two empty hands no longer opens a container. A normal right-click does.
- New settings container-history.enabled and container-history.days, also under Server Utilities in the admin menu. An existing config.yml works without adding them.
- The Banned Items page of /help says that stealing is banned and how to check. Pages of a help.yml that were edited by hand are kept.

Install: stop the server, back up the JAR, and replace the SpreeCore JAR. This includes 3.99 to 3.103. The resource pack did not change since 3.81. To go back, use the older JAR.

Tested on a Purpur 1.21.11 server with simulated players without op: taking, dropping, splitting, moving and giving back items, two players at once, double chests, breaking, TNT, a hopper under the chest, items in hand, pages, leaving with the chest open and a restart. Not tried with a real game client.

Files: ContainerHistory.java (new), CombatManager.java, SeasonSettings.java, SpreeCorePlugin.java, SpreeHelp.java, config.yml, help.yml, plus version numbers.

## SpreeCore 3.103 (2026-12-30)

### Claiming happy ghasts

- Shift right-click a happy ghast with any shovel to claim it.
- A claimed happy ghast takes no damage and no longer moves by itself. Explosions, hits and leads do not move it either. Only /kill and falling out of the world remove it.
- Only the owner and the players they add can drive it. Others cannot get on by themselves, take or change the harness, or use a lead or name tag on it. They can ride along behind a driver, and cannot steer when the driver gets off.
- Shift right-click it with a shovel again to open its menu: click a player to add or remove them, or click Unclaim.
- /ghast add <player>, /ghast remove <player>, /ghast list and /ghast unclaim do the same for the happy ghast you ride, look at or stand next to. They also work for players who are offline.
- Admins (spree.admin) can open the menu of every claimed happy ghast and unclaim it. They cannot drive it without being added.
- A happy ghast that another player rides or holds on a lead cannot be claimed.
- When an added player leaves the server while driving, the happy ghast stays where it is. With its owner alone on it, it leaves and comes back with them, as in the normal game.
- The claim is saved on the happy ghast. Happy ghasts that nobody claimed did not change.
- New setting happy-ghasts.claiming (true). False stops new claims. An existing config.yml works without adding it.
- /help has a new page, Happy Ghasts. Pages of a help.yml that were edited by hand are kept.

Install: stop the server, back up the JAR, and replace the SpreeCore JAR. This includes 3.99 to 3.102. The resource pack did not change since 3.81. To go back, unclaim the happy ghasts first and then use the older JAR. Otherwise they stay without AI, and anyone can hurt and drive them.

Tested on a Purpur 1.21.11 server with simulated players: claiming, damage, explosions, driving, riding along, the menu, the command, leaving and joining again, and unclaiming. Not tried with a real game client.

Files: HappyGhastClaims.java (new), SpreeCorePlugin.java, SpreeHelp.java, config.yml, help.yml, plugin.yml, CoreChecks.java, plus version numbers.

## SpreeCore 3.102 (2026-12-30)

### Spree dropping from ender chests

- Dying in the void deleted all Spree from the ender chest, because the server deletes items that far down. It now lands on the nearest ground, such as the End island the player fell from, or near the world spawn when there is none close by. Spree and Fate Sigils from the inventory do the same.
- Dying right after a teleport, while the chunk was still loading, dropped Spree and also kept it in the ender chest, so it was duplicated. It now drops once and leaves the ender chest.
- Spree that a player was moving with the mouse when they died was deleted. It now drops.

### Crafted Spree only in ender chests

- The "any container" setting is turned off once when this version first starts. /spree craftedstorage any still turns it on again.
- With the setting off, Crafted Spree already in other containers drops out the next time someone opens them, as before.
- A bundle or shulker box thrown out of an ender chest no longer takes Spree with it. The Spree lands next to it.

Install: stop the server, back up the JAR and plugins/SpreeCore/config.yml, and replace the SpreeCore JAR. This includes 3.99 to 3.101. The resource pack did not change since 3.81. To go back, use the older JAR and the older config.yml.

Tested on a Purpur 1.21.11 server with simulated players, next to 3.98: 15 ways to die, 13 kinds of container with 7 ways to put an item in, decorated pots, shelves, hoppers and a crafter. If another plugin refuses the dropped item, the Spree stays in the ender chest. Not tried with SMPCore or a real game client.

Files: EnderSpreeBank.java, SpreeStorage243.java, CustomItemProtection206.java, SpreeCorePlugin.java, plus version numbers.

## SpreeCore 3.101 (2026-12-30)

### /info for players without op

- /info could be missing from the command list of players without op while admins still saw it. The server let any plugin that starts after SpreeCore take the name /info, so an admin-only /info replaced the guide. /help was safe from this, because the server protects a command under its main name.
- /info is now a command of its own with the same protection. If a plugin still replaces /help or /info, SpreeCore takes it back the next time a player joins or types it.
- /help and /info stay in every player's command list when another plugin hides commands from that list. If such a plugin also blocks the command itself, it has to be allowed there.
- Another plugin's own /info still works with its plugin name in front, such as /otherplugin:info.

Install: stop the server, back up the JAR, and replace the SpreeCore JAR. This includes 3.99 and 3.100. The resource pack did not change since 3.81. To go back, use the older JAR.

Tested on a Purpur 1.21.11 server with simulated players, with and without op, next to 3.98. The plugins that took or hid the command were stand-ins. Not tried with SMPCore or a real game client.

Files: SpreeHelp.java, plus version numbers.

## SpreeCore 3.100 (2026-12-30)

### Unburdened no longer gives speed

- Holding a spear ready with Unburdened made a player move 2.4 times as fast, for as long as the button was held. Unburdened makes up for the slowdown of using an item, but spears have no slowdown, so all of it became extra speed. It now looks at how much the held item really slows you, so spears get nothing.
- Quickly tapping food, a bow, a crossbow or a trident also gave short bursts of that speed. The help now starts after the item has been used for a quarter of a second.
- Eating, drinking and using a bow, crossbow or trident still have 35% less slowdown, and the setting in the config menu still works.
- The Unburdened description no longer mentions spears.
- Players who had the speed lose it by themselves. It is never saved with the player.

Install: stop the server, back up the JAR, and replace the SpreeCore JAR. This includes 3.99. The resource pack did not change since 3.81. To go back, use the older JAR.

Tested on a Purpur 1.21.11 server with a simulated player, next to 3.98, which has the bug: spears, food, bow, crossbow, trident, shield and goat horn, tapping, switching slots, creative mode, losing Unburdened and a leftover speed boost. Not tried with a real game client.

Files: SeasonMechanics.java, season3/catalog.tsv, plus version numbers.

## SpreeCore 3.99 (2026-12-30)

### Losing upgrades after two deaths without a kill

- A player who dies twice in a row without killing a player loses a random half of their upgrades, rounded down. Perks and majors both count, also those saved above the current Spree.
- Every lost slot gets new options in /spree. A lost major also gets a new category choice. Slots above the current Spree open again when that Spree is regained.
- The first death shows a warning, and the second one lists what was lost. Then the count starts over. Any kill of a player clears it, also one that gives no Spree.
- Natural deaths count too. Nothing is counted during a Spree Freeze. The count is saved through restarts and starts at 0 for everyone.
- An upgrade that another one needs is never lost while the other one is kept.
- New settings under spree.death-penalty: deaths-without-kill (2, and 0 turns it off) and natural-deaths (true). Both are also in the settings menu under Progression & Rules.
- An unfinished Fate Sigil reroll above the current Spree no longer blocks claiming other upgrades.
- The Your Build page of /help has the rule. Pages of a help.yml that were edited by hand are kept.

Install: stop the server, back up the JAR and the plugins/SpreeCore folder, and replace the SpreeCore JAR. This includes 3.98. The resource pack did not change since 3.81. To go back, use the older JAR. Upgrades that were already lost only come back with the older folder.

Tested on a Purpur 1.21.11 server with simulated players: deaths by players and natural deaths, a kill in between, choosing all lost upgrades again in the menu, a Spree Freeze and both settings. Not tried with a real game client.

Files: DeathPenalty.java (new), StreakManager.java, PlayerDataStore.java, CleanProfiles.java, Season3.java, Season25.java, SeasonSettings.java, SpreeHelp.java, config.yml, help.yml, plus version numbers.

## SpreeCore 3.98 (2026-12-28)

### Missing custom trades on villagers

- Masons get iron ingots, gold ingots and obsidian again, and cartographers get all three of their trades. SpreeCore stopped at the number in Custom-Trades-Per-Level and skipped trades whose biome was not ALL, and that also kept TradeManager from adding the rest. TradeManager uses neither for 100% trades in PERCENT mode in its free edition, so SpreeCore no longer does either.
- With the premium edition, trades for a certain biome, weather or time are still left to TradeManager.
- Rerolling a villager in the open trade menu showed only its vanilla trades until the menu was opened again. This affected every villager with custom trades, such as butchers. The custom trades now appear in the open menu right away.
- Villagers that already exist get their missing trades once, when they are loaded. Prices and stock did not change, and the TradeManager config needs no edit.

Install: stop the server, back up the JAR, and replace the SpreeCore JAR. This includes 3.97. The resource pack did not change since 3.81. To go back, use the older JAR.

Tested on a Purpur 1.21.11 server with simulated players, the real TradeManager 2.0.2 and the live trade config, next to 3.97. SMPCore was not there, so the reroll was simulated in two ways. Not tried with a real game client.

Files: TradeMigrationPlan207.java, TradeManagerSync207.java, TradeManagerBridge207.java, plus version numbers.

## SpreeCore 3.97 (2026-12-28)

### Copying armor trims

- One paper and one armor trim craft two of that armor trim, in any order. It works for all 18 trims, in the inventory's 2x2 grid, a crafting table and a crafter.
- The Netherite Upgrade is not an armor trim, so it cannot be copied this way. The normal copying recipes with diamonds still work.
- The Special Items page of /help has the recipe. A help.yml that was edited by hand is kept.

Install: stop the server, back up the JAR, and replace the SpreeCore JAR. This includes 3.96. The resource pack did not change since 3.81. To go back, use the older JAR.

Tested on a Purpur 1.21.11 server with a simulated player: all 18 trims, whole stacks, the 2x2 grid, a crafter and /spreeadmin reload. Not tried with a real game client.

Files: TrimCopy.java (new), SpreeCorePlugin.java, SpreeUpdate206.java, SpreeHelp.java, help.yml, plus version numbers.

## SpreeCore 3.96 (2026-12-28)

### Invisibility potions

- Every Invisibility potion becomes a drinkable one that lasts 3:00. This covers splash, lingering and 8:00 potions, new ones and those that players already have.
- Existing potions change in inventories, ender chests, shulker boxes and bundles, on the ground, and in chests when somebody opens them.
- Brewing always gives the drinkable 3:00 potion. Redstone and gunpowder do nothing to it, so the brewing stand gives them back.
- Villagers sell the drinkable potion, also when TradeManager is configured with a splash or 8:00 one. Villagers that already have the old offer change once.
- A dispenser does not throw an old splash potion. It keeps it, changes it, and drops the drinkable one at the next signal.
- A custom name or lore with "Splash", "Lingering" or a time is corrected. Other effects on the same potion stay.
- Tipped arrows of Invisibility stay as they are. New ones cannot be crafted, because they need a lingering potion.
- New setting item-rules.invisibility.duration-seconds (180), also under Progression & Rules in the admin menu. 0 leaves Invisibility potions alone. An existing config.yml works without adding it.
- The Kit page of /help has the new rule. A help.yml that was edited by hand is kept.

Install: stop the server, back up the JAR, and replace the SpreeCore JAR. This includes 3.95. The resource pack did not change since 3.81. To go back, use the older JAR. Potions that were already changed stay changed.

Tested on a Purpur 1.21.11 server with simulated players and a stand-in for TradeManager. Not tried with a real game client.

Files: ItemNormalizer.java, RulesListener.java, SpreeRulesModule.java, TradeMigrationPlan207.java, SeasonSettings.java, SpreeHelp.java, config.yml, help.yml, plus version numbers.

## SpreeCore 3.95 (2026-12-28)

### Alerts for admins

- Admins get a chat message when two or more players damage the same player within 15 seconds. It names the victim, the attackers and their number of hits. Hover shows the place, and a click writes /tp with the victim's name.
- Fights with several players on each side are left out: if somebody else fights the attackers, the victim has help. The last player standing in a teamfight still counts as part of it. Attackers who fight each other do not count as a team.
- Each attacker must land 2 hits, or one hit of 2 hearts or more. Arrows, TNT, crystals, carts and other credited damage count. Hits that a shield blocks do not.
- The message comes 5 seconds after the attack is noticed, so that a teamfight that just started is recognized.
- One message per fight. It is not repeated while the fight goes on or when another attacker joins. The same group and victim count as a new fight after 5 minutes without damage.
- When a player makes a kill while invisible, admins get one message with the real name of the killer. What other players see did not change.
- Players with the new permission spree.alerts see both. Operators and spree.admin have it. Both are also in the console.
- New settings under admin-alerts, also under Server Utilities in the admin menu. An existing config.yml works without adding them.
- The alerts are off on a server with SpreePractice.

Install: stop the server, back up the JAR, and replace the SpreeCore JAR. This includes 3.94. The resource pack did not change since 3.81. To go back, use the older JAR.

Tested on a Purpur 1.21.11 server with simulated players. Not tried with a real game client.

Files: AdminAlerts.java and TeamFights.java (new), StreakManager.java, SeasonSettings.java, SpreeCorePlugin.java, config.yml, plugin.yml, CoreChecks.java, plus version numbers.

## SpreeCore 3.94 (2026-12-28)

### Players who died recently

- A player who died in the past 15 minutes gives nobody Spree. Before, players they had damaged since that death could still get it.
- The ☠ in the tab list, the message to the killer and the setting spree.anti-farm.recent-death-minutes stay as they were.
- The /help page has the new rule. A help.yml that was edited by hand is kept.

Install: stop the server, back up the JAR, and replace the SpreeCore JAR. This includes 3.93. The resource pack did not change since 3.81. To go back, use the older JAR.

Tested on a Purpur 1.21.11 server with simulated players. Not tried with a real game client.

Files: RecentDeath.java, StreakManager.java, CombatManager.java, PlayerDataStore.java, CleanProfiles.java, SpreeCorePlugin.java, SpreeHelp.java, config.yml, help.yml, CoreChecks.java, plus version numbers.

## SpreeCore 3.93 (2026-12-28)

### Kills that give no Spree

- Admins can choose players who never give Spree: /spreeadmin nospree <player> [on|off], or the new button in the player editor (/spreeadmin, Players). /spreeadmin nospree shows the list. It works for offline players too and is saved with the player data.
- Killing a chosen player gives nothing, no Spree drops when they die without a killer, and they cannot use /spree withdraw. They still gain Spree from kills and lose it on death. Spree items they already carry still drop.
- A player who wore no armor at all for over a minute gives no Spree. One piece of armor is enough to count as armored. Elytra, heads and pumpkins are no armor. The minute starts again after a respawn, and putting on armor ends the protection at once.
- Neither rule shows a message to players when a kill gives nothing, and /help does not mention them.
- New setting spree.anti-farm.no-armor-seconds (60), also under Progression & Rules in the admin menu. 0 turns it off. An existing config.yml works without adding it.

Install: stop the server, back up the JAR, and replace the SpreeCore JAR. This includes 3.92. The resource pack did not change since 3.81. To go back, use the older JAR.

Tested on a Purpur 1.21.11 server with simulated players. Not tried with a real game client.

Files: NoArmorProtection.java (new), StreakManager.java, PlayerDataStore.java, CleanProfiles.java, CleanCommands.java, SeasonAdmin.java, SpreeCorePlugin.java, config.yml, CoreChecks.java, plus version numbers.

## SpreeCore 3.92 (2026-12-28)

### Less server lag

- SpreeCore uses about a quarter of the time per tick that it did. In a load test with 40 simulated players fighting, its average went from 22.6 ms to 5.9 ms per tick, and its worst tick from 118 ms to 18 ms. A tick has 50 ms in total. Before, 98 of 400 ticks took longer than that, and now none did. A real server will show other numbers.
- The biggest cause was the way older code calls the server: it copied the full list of a class's methods for every single call, thousands of times per tick. The methods are now remembered.
- The check of carry limits worked out a player's limits again for every inventory slot. It now does so once per player.
- Checks that ran for every player in the same tick, once or twice per second, are spread over the ticks. Each player is still checked as often as before.
- Player data, upgrades, the Spree history, legendary holders, combat zones, lore and the regular save of the dragon fight are written to disk in the background. A slow disk no longer holds up the game. Stopping the server waits until everything is written. If a file cannot be written, the old one stays and the console says so.
- A carried legendary was replaced and sent to the player again every second, even when nothing had changed. That no longer happens.
- A chain of explosions looks up the villagers in the world once per tick instead of once per explosion.
- /start saves its file once when players get their villager eggs, not once per player.
- Abilities, weapons, items, limits and settings work as before.

Install: stop the server, back up the JAR, and replace the SpreeCore JAR. This includes 3.91. The resource pack did not change since 3.81. To go back, use the older JAR. The saved files have the same format.

Tested on a Purpur 1.21.11 server with simulated players. Not tried with a real game client or on the live server.

Files: MethodCache.java, SaveQueue.java and TickSpread.java (new), Season3.java, SeasonProgress.java, SeasonMechanics.java, SeasonVisuals.java, SeasonLaunch.java, CleanProfiles.java, PlayerDataStore.java, SpreeCorePlugin.java, SpreeAudit239.java, SpreeLore.java, SpreeReflectionFix.java, CombatZoneRules.java, DragonEvent254.java, PublicLegendaryCatalog.java, InventoryController.java, SpreeRulesModule.java, LegendaryExpansion.java, UnifiedLegendaryLore.java, the older legendary classes that call the server by name, CoreChecks.java, plus version numbers.

## SpreeCore 3.91 (2026-12-28)

### Shorter descriptions

- Perk, Infusion, Talent and Privilege descriptions leave out remarks, repeats and side notes. What an ability does, its numbers, time windows, cooldowns and most exceptions are still there, and the numbers still follow the settings menu. 79 of the 120 texts changed, and the total length is about 17% lower.
- "Ordinary melee" is now "melee". One gray line under such an ability says which weapons do not count: mace, spear, trident and legendaries.
- Legendary weapons: filler lines are gone, and vague lines say what the ability does. The tooltip no longer repeats "Spree SMP", "UNLOCKED" and "LOCKED".
- Three legendary texts were wrong and are fixed: Blindside has a cooldown of 3s per target, not 5s; Quickdraw has no cooldown, but the dagger must be put away for 2s first; Slipstream says how to get the second dash.
- Spree, Crafted Spree, Fate Sigils and the D.E.V. have shorter text. Spree items and Sigils that players already have are updated by themselves and still stack.
- Some achievement and command descriptions are shorter.
- Nothing about how abilities, weapons or items work changed. The /help guide did not change.

Install: stop the server, back up the JAR, and replace the SpreeCore JAR. The resource pack did not change since 3.81. To go back, use the older JAR.

Tested on a Purpur 1.21.11 server with simulated players. Not tried with a real game client.

Files: catalog.tsv, achievements.json, plugin.yml, SeasonUI.java, UnifiedLegendaryLore.java, SpreeItemText.java, DevWeapon.java, EnchantTable.java, CoreChecks.java, plus version numbers.

## SpreeCore 3.90 (2026-12-28)

### Players who died recently

- The tab list shows a red ☠ after the name of every player who died in the past 15 minutes, for any cause of death. It goes away by itself, also while the player is invisible.
- Killing a player who died in the past 15 minutes gives no Spree, unless that player damaged the killer since that death. At 15 Spree, such a kill drops nothing either. The killer sees the reason above the hotbar.
- Melee hits, projectiles, TNT, minecarts, crystals and Flame Rod fire count as damage, also when they only cost absorption hearts. Thorns does not count. Hitting one player only lifts the protection for that player, and every death starts the 15 minutes again.
- The victim still loses Spree as before. The 30 minutes before the same player gives Spree again did not change, and a kill without a reward does not start them.
- The times are saved, so a restart does not reset them.
- New setting spree.anti-farm.recent-death-minutes (15), also under Progression & Rules in the admin menu. 0 turns the rule and the symbol off. The symbol is display.streak-indicators.recent-death-symbol. An existing config.yml works without adding them.
- The /help page explains both. A help.yml that was edited by hand is kept.

Install: stop the server, back up the JAR, and replace the SpreeCore JAR. The resource pack did not change since 3.81. To go back, use the older JAR.

Tested on a Purpur 1.21.11 server with simulated players. Not tried with a real game client.

Files: RecentDeath.java (new), StreakManager.java, StreakIndicators.java, CombatManager.java, PlayerDataStore.java, CleanProfiles.java, SpreeCorePlugin.java, SpreeHelp.java, config.yml, help.yml, CoreChecks.java, plus version numbers.

## SpreeCore 3.89 (2026-12-28)

### Villagers

- Villagers and wandering traders take no damage from anything: players, mobs, zombies, explosions, fire, lava, falling, drowning, suffocation and so on. Lightning no longer turns villagers into witches.
- Only /kill and falling out of the world still remove them, so they cannot get stuck below the map.
- New setting villagers.immune-to-damage (true), also under Server Utilities in the admin menu. An existing config.yml works without adding it.
- Explosions spare blocks within 50 blocks of villagers instead of 100. The cobwebs and packed ice that disappear near villagers use the same distance. /spreezone zones did not change.
- The /help page has the new distance and says that villagers cannot be hurt. A help.yml that was edited by hand is kept.

Install: stop the server, back up the JAR, and replace the SpreeCore JAR. This includes 3.88. The resource pack did not change since 3.81. To go back, use the older JAR.

Tested on a Purpur 1.21.11 server with simulated players. Not tried with a real game client.

Files: VillagerProtection.java (new), LegendaryManager.java, ZoneMath.java, SeasonSettings.java, SpreeCorePlugin.java, SpreeHelp.java, config.yml, help.yml, CoreChecks.java, plus version numbers.

## SpreeCore 3.88 (2026-12-28)

### Villagers are no longer converted again and again

- Villagers that already have the configured TradeManager trades are left alone. Before, opening a villager changed its Spree trades to a price of 1 and stock 999999, and the trade updater changed them back straight away, on every visit.
- A trade that TradeManager builds differently each time it reads the config (for example a random item) made SpreeCore update every loaded villager every 10 seconds. SpreeCore now recognizes such trades and keeps the one each villager has.
- Endless stock given by another plugin no longer counts as a wrong trade.
- Prices, items and endless stock are the same as before. Missing or wrong trades are still repaired, once.

### Explosions near villagers

- TNT and other explosions now also break netherrack, wool (all 16 colors) and regular stone within 100 blocks of villagers and in /spreezone zones, next to cobwebs, packed ice and TNT. Everything else there stays protected, including cobblestone, stone bricks and smooth stone.
- Unlike cobwebs and packed ice, these blocks do not disappear over time.
- The /help page says "most blocks" instead of "terrain". A help.yml that was edited by hand is kept.

Install: stop the server, back up the JAR, and replace the SpreeCore JAR. The resource pack did not change since 3.81. To go back, use the older JAR.

Tested on a Purpur 1.21.11 server with simulated players and a stand-in for TradeManager 2.0.2. Not tried with the real TradeManager, the live trade config or a real game client.

Files: MerchantRules208.java, TradeManagerSync207.java, TradeMigrationPlan207.java, CombatZoneRules.java, SpreeHelp.java, help.yml, plus version numbers.

## SpreeCore 3.87 (2026-12-28)

### Lifesteal

- Restoration (+5% healing received per copy) now also boosts Bloodlust, Leech and the Blood Butcherer's Bloodthirst. Before, these three ignored it. Healing that Overflow stores from Bloodlust and Leech gets the bonus too.
- Leech now also heals from projectiles (arrows, tridents, wind charges, harming potions), TNT, TNT minecarts, end crystals, respawn anchors and beds. It uses the damage that really landed, after armor, shields and caps.
- These hits also count for Bloodlust, one per hit, and can be mixed with melee hits. Ordinary melee hits still need to be fully charged.
- Not changed: maces, spears and legendary weapons in melee, Thorns, and the extra damage of Harpoon and Laceration still give no Leech or Bloodlust. Damage to yourself or teammates never heals.
- With Restoration, Bloodthirst can go above its limit of 1 heart per hit by the same percentage.
- The three descriptions say this.

Install: stop the server, back up the JAR, and replace the SpreeCore JAR. The resource pack did not change since 3.81. To go back, use the older JAR.

Tested on a Purpur 1.21.11 server with simulated players. Not tried with a real game client.

Files: CombatExtensions.java, Season3.java, CombatManager.java, BloodButcherTierBridge.java, Season14Absorption.java, SeasonTalentBalance.java, catalog.tsv, plus version numbers.

## SpreeCore 3.86 (2026-12-27)

### TNT minecart cover

- Cover now works like a normal Minecraft explosion: the damage follows how much of the player the blast can reach. Before, every solid block in the way removed only 15%, so players one block below a cart still took most of the damage, and so did players fully behind blocks.
- A player one block lower beside the cart now takes about 2.2 hearts (was 4.6). A player fully behind blocks takes none. Every block that stops a normal explosion counts, including glass, which gave no cover before.
- Damage in the open, the caps, the distance falloff, Overload, Ballistic Demolition and Cart Breach are unchanged.
- New setting in config.yml: combat.tnt-minecart.debuffer.entity-damage.modes.distance-falloff.cover-mode. "exposure" is the new rule and also applies when the line is missing. "blocks" brings back the reduction per block.

Install: stop the server, back up the JAR, and replace the SpreeCore JAR. The resource pack did not change since 3.81. To go back, use the older JAR. This version replaces the separate 3.82 proposal, which was built on 3.81; do not install 3.82.

Tested on a Purpur 1.21.11 server with simulated players. Not tried with a real game client.

Files: CartDebufferIntegration.java, config.yml, CoreChecks.java, plus version numbers.

## SpreeCore 3.85 (2026-12-27)

### Sunder, Tenacity and Pursuit count every shield disable

- Shields disabled by Breach Charge and Cart Breach now count for all three. Breakthrough, which already counted for Sunder, now also counts for Tenacity and Pursuit. Axes work as before.
- Sunder makes a Breach Charge disable last 3s instead of 2s, and a Cart Breach disable 6s instead of 5s. Guard Recovery still shortens them.
- With Cart Breach, Tenacity starts after the blast, so the damage that goes through is not reduced.
- The three descriptions say this.

### Fixed

- Breakthrough started the shield's cooldown but did not lower a shield that was already raised, so a player who kept holding it still blocked. It now lowers the shield, as axes, Breach Charge and Cart Breach do.

Install: stop the server, back up the JAR and data folder, and replace the SpreeCore JAR. The resource pack did not change since 3.81. To go back, use the older JAR. 3.82 is a separate cart proposal and is not part of this version.

Tested on a Purpur 1.21.11 server with simulated players. Not tried with a real game client.

Files: Season3.java, CombatExtensions.java, catalog.tsv, plus version numbers.

## SpreeCore 3.84 (2026-12-27)

### Descriptions of every perk, Infusion, Talent and Privilege

- All 120 descriptions were compared with the code, and most were rewritten. They now name the effects, limits, time windows and downsides that were missing. Examples: Forbidden Fruit's 30s wait between apples, Escape Artist's Speed III and Slowness removal, the time windows of Momentum, Crosswind and Aftershock, and the recipe of Shulker Crafter.
- Descriptions that promised too much are corrected. Sunder, Tenacity and Pursuit say which shield disables count, Versatility says that legendaries are excluded, and Replenishment lists what it refills.
- Every number that can be changed in the in-game balance menu is now read from that setting. Before, there were two texts per upgrade, and some settings were missing from the second one. Fine-tuning settings such as pull speeds are still not shown.
- Upgrades that mention "ordinary melee" explain it in a gray line: swords, axes, tools and fists, without legendaries.

### Fixed

- Ambrosia did nothing. Enchanted golden apple effects now last up to 120s with it, as its description and setting always said. Without Ambrosia they still last up to 60s. Regeneration keeps its normal length.
- The two enchanted apple duration settings in the balance menu had no effect. They work now. The wait between apples is a new setting there, under Forbidden Fruit. The values in config.yml are the defaults.
- The Recovery perk did not shorten Escape Artist's cooldown. It does now, as for the other Talents.

Install: stop the server, back up the JAR and data folder, and replace the SpreeCore JAR. The resource pack did not change since 3.81. To go back, use the older JAR. 3.82 is a separate cart proposal and is not part of this version.

Tested on a Purpur 1.21.11 server with simulated players: the menus, the balance settings and the fixes. The other descriptions were checked by reading the code. Not tried with a real game client.

Files: catalog.tsv, SeasonTalentBalance.java, AbilityBalance.java, SeasonUI.java, Season3.java, PrivilegeRules.java, TalentEffects.java, SpreeFeatures250.java, CoreChecks.java, plus version numbers.

## SpreeCore 3.83 (2026-12-27)

### Flame Rod: all projectiles are on fire

- Everything the player shoots or throws is now on fire. This replaces the Flame I enchantment that Flame Rod gave to fishing rods.
- Arrows, tridents, snowballs and eggs burn the players and mobs they hit for 4 seconds. A shield facing the shot stops the fire.
- These four also set off TNT and TNT minecarts, like arrows from a Flame bow. Lighting TNT still needs the TNT User Privilege.
- Bobbers work as before: they burn players and light TNT.
- Potions, ender pearls, wind charges, experience bottles and firework rockets only look like they are burning. Wind charges do not set anyone on fire.
- Arrows from a Flame bow still do not burn players without Flame Rod. Rain and water put burning arrows out, as in the normal game.
- The fire duration is the existing setting in the in-game balance menu, under Flame Rod.
- Rods that still carry the old Flame I lose it when their owner joins, or when a container holding them is opened.

Install: stop the server, back up the JAR and data folder, and replace the SpreeCore JAR. The resource pack did not change since 3.81. To go back, use the older JAR. 3.82 is a separate cart proposal and is not part of this version.

Tested on a Purpur 1.21.11 server with simulated players. Not tried with a real game client.

Files: FlameRodTalent.java, FlameRodMath.java, SpreeFix1866.java, SeasonTalentBalance.java, ProgressionCatalog.java, catalog.tsv, CoreChecks.java, plus version numbers.

## SpreeCore 3.81 (2026-12-26)

### New Infusion: Onslaught replaces Silkstride

- Onslaught: charged falling hits are critical even while the player is sprinting. The game normally refuses those. The hit deals the same damage as a normal critical hit and keeps the sprint knockback.
- Precision and Laceration count these hits as critical hits.
- Mace hits do not change. The game's other conditions still apply: no critical hits in water, on ladders, in vehicles or with Blindness.
- The extra damage is a setting in the in-game balance menu, under Onslaught: "Critical damage while sprinting" (50%, the same as a normal critical hit).
- Players who own Silkstride get that choice back. Its web speed is gone.

### Fixed

- When a replaced upgrade was taken out of a player's build, the category saved for another of their upgrades could be removed instead of its own.

Install: stop the server, back up the JAR and data folder, and replace the SpreeCore JAR. Use the 3.81 resource pack with it, which has the new icon and label. To go back, use the older JAR and pack and restore the data folder backup, because Silkstride is removed from player data.

Tested on a Purpur 1.21.11 server with simulated players. Not tried with a real game client.

Files: Onslaught.java (new), SeasonMechanics.java, Season3.java, Season61.java, SeasonTalentBalance.java, SeasonVisuals.java, SpreeCorePlugin.java, catalog.tsv, CoreChecks.java, plus version numbers.

## SpreeCore 3.80 (2026-12-26)

### Spears

- A spear hit now takes 1 durability from each armor piece the target wears, for jabs and charges with every spear. Before, it took a quarter of the hit's damage, which was up to 5 per piece in tests.
- Unbreaking still has its normal chance to save that 1 durability. Attrition, Preservation and Failsafe apply to the 1.
- Spear damage, the spear's own durability, shield wear and Thorns wear are unchanged. Other weapons wear armor as before.
- The number is a setting in the in-game balance menu, under Spear Mastery: "Armor wear per spear hit". It applies to all spears, with or without Spear Mastery.

Install: stop the server, back up the JAR and data folder, and replace the SpreeCore JAR. The resource pack did not change since 3.79. To go back, use the older JAR.

Tested on a Purpur 1.21.11 server with simulated players. Not tried with a real game client.

Files: SpearArmorWear.java (new), SeasonTalentBalance.java, SpreeCorePlugin.java, CoreChecks.java, plus version numbers.

## SpreeCore 3.79 (2026-12-26)

### Interruption

- It no longer stops players from eating or drinking. Hitting a player who is eating a golden apple now weakens their golden apples for 4s: 75% less hunger, saturation, regeneration time and absorption. The apple they are eating counts. The cooldown is still 25s.
- A normal golden apple then gives 1 hunger, 2.4 saturation, 1.25s of Regeneration II and half an absorption heart. Hearts from Golden Aegis are weakened too. Absorption the player already has is not taken away.
- Enchanted golden apples are weakened the same way. Their Resistance and Fire Resistance stay as they are.
- Only golden apples trigger it, so hitting someone who eats bread or drinks a potion no longer uses the cooldown.
- The four reductions and the 4s are separate settings in the in-game balance menu, under Interruption. The old 1s lockout setting is gone.
- The hit player sees a "Golden apples weakened" boss bar. Cleanse ends the weakness, but the apple that triggers Cleanse is still weak.

Install: stop the server, back up the JAR and data folder, and replace the SpreeCore JAR. The 3.79 resource pack has the new description. To go back, use the older JAR.

Tested on a Purpur 1.21.11 server with simulated players. Not tried with a real game client.

Files: GoldenAppleWeakness.java (new), SeasonMechanics.java, Season14Absorption.java, Season3.java, PrivilegeRules.java, TalentStatus.java, SeasonTalentBalance.java, SpreeCorePlugin.java, catalog.tsv, CoreChecks.java, plus version numbers.

## SpreeCore 3.78 (2026-12-25)

### Two new perks

- Deflection is replaced by Leech: ordinary melee hits on players heal 6% of the damage dealt per copy, up to 5 copies. It counts damage after armor.
- Marksman is replaced by Piercing: ordinary melee hits deal 10% more damage to absorption hearts per copy. The bonus stops when the absorption is gone. It does not add damage to normal hearts or wear on armor.
- Players who own Deflection or Marksman (or the older Featherweight or Springstep) get those perk selections back.
- The numbers are in the in-game balance menu.

Install: stop the server, back up the JAR and data folder, and replace the SpreeCore JAR. Use the 3.78 resource pack with it. 3.78 includes everything in 3.77, so 3.77 does not need to be installed first. To go back, use the older JAR and restore the data folder backup, because replaced perks are removed from player data.

Tested on a Purpur 1.21.11 server with simulated players. Not tried with a real game client.

Files: CombatExtensions.java, PerkManager.java, AbilityBalance.java, SeasonTalentBalance.java, Season77.java, catalog.tsv, CoreChecks.java, plus version numbers.

## SpreeCore 3.77 (2026-12-25)

### Talents

- Combo Breaker: every third consecutive melee hit deals 30% more (was every fourth).
- Emergency Rations: below 5 hearts (was 4), the next consumable takes 75% less time (was half).
- Cart Breach: disables the shield for 5s (was 2s), half of the blast's damage goes through, 40s cooldown (was 24s).
- Damage bonuses raised: Momentum 35% to 45%, Riposte 50% to 60%, Crosswind 35% to 45%.

### Privileges

- Unrestrained: TNT hits on other players lose damage further from the center: 2.5% at 2 blocks, 10% at 4, 22% at 6, 40% at 8.
- Demolitionist: cart cap 6 hearts (was 8). Overload keeps the same cap.
- Ballistic Demolition: cart cap 8 hearts (was 9).
- New carry limit: 16 of each tipped arrow type, 32 with Expanded Reserves. Long and strong versions count as the same type. Shot arrows stay on the ground when the limit is reached.

### Infusions and perks

- Vital Exchange: healing potions fully restore hunger and add half of the saturation bar (was 2 and 2).
- Executioner: 25% more melee damage to players below 50% health (was 20% below 30%).
- Recovery: 7% less Talent cooldown (was 3%).
- Consumption: 5% faster (was 3%).
- Scale: 6% smaller per copy (was 5%), up to 3 copies.
- Guard Recovery: shield stuns are 0.5s shorter per copy (was 5%), up to 2 copies.
- Capacity: +2 as before, and cobwebs, XP bottles and TNT picked up near the limit now join the larger stack.
- Featherweight is replaced by Deflection: 4% less projectile damage per copy.
- Springstep is replaced by Marksman: 3% more bow and crossbow arrow damage per copy.
- Players who own Featherweight, Springstep, more than 3 Scale or more than 2 Guard Recovery get those perk selections back.

### Global death sound

- Everyone online hears a player die. It gets more dramatic above 5 Spree, above 10 and at 15. Sounds, volume and an off switch are under `combat-feedback.global-death` in config.yml.

### Also changed

- `/spreerules` and the carry limit message show the reader's own limits, including XP bottles and tipped arrows.
- The Kit page in `/help` lists tipped arrows. An older help.yml is updated once; pages you edited stay.
- New numbers in the in-game balance menu: Cart Breach damage through, Unrestrained falloff, tipped arrow limits, copy limits.

Saved settings: values you saved in the balance menu for the numbers above are replaced once, so the new ones apply. The old file is kept as season3-talent-balance.pre-3.77.properties. A saved Momentum, Riposte or Crosswind bonus that is already higher stays. Other saved values are not touched.

Install: stop the server, back up the JAR and data folder, and replace the SpreeCore JAR. Use the 3.77 resource pack with it. To go back, use the 3.76 JAR and restore the data folder backup, because replaced perks are removed from player data.

Tested on a Purpur 1.21.11 server with simulated players. Not tried with a real game client.

Files: Season77.java and DeathSounds.java (new), catalog.tsv, SeasonTalentBalance.java, AbilityBalance.java, SeasonProgress.java, Season3.java, SeasonAdmin.java, CombatExtensions.java, CombatManager.java, CombatBalance244.java, CartDebufferIntegration.java, PerkManager.java, PrivilegeRules.java, SpreeUpdate206.java, SpreeCorePlugin.java, rules/CarryPolicy.java, rules/InventoryController.java, rules/RulesListener.java, rules/SpreeRulesModule.java, SpreeHelp.java, help.yml, help-versions/4.yml, config.yml, CoreChecks.java, plus version numbers.

## SpreeCore 3.76 (2026-12-24)

### Added: the Spree story

- `/help` has a new last page, The Story of Spree. In help.yml, a section can now hold `text`, a story without dots in front of its lines.
- All 12 legendaries, Spree, Crafted Spree, Fate Sigils and the Dragon Egg have a story line in gray italics under their name. Ability and rules text is unchanged. Items that already exist are updated when a player joins, picks them up or uses an inventory. A Dragon Egg that already has a description keeps it.
- Story messages in chat, next to the existing messages: `/start`, end of grace, Spree Freeze start and end, the dragon waking and dying, a player's first time at 15 Spree, and a legendary's first owner.
- The first player kill on the server that gives Spree is announced to everyone.
- Private story messages: first Spree gained, dropping to 0 Spree, and a rewarded kill while already at 15.
- The dragon message appears when the event dragon is first there, not when `/dragon start` arms the event. Making a running freeze longer does not repeat the freeze message.
- The first-time messages are remembered in the new file lore.yml. Players and legendaries from before this version count as already seen. `/start` and `/spreelaunch reset` clear the list, so a test run does not use them up. Legendaries taken in creative mode do not count.
- An older help.yml is updated once at startup. Pages you did not edit are replaced, edited pages stay, and the new page is added. The old file is saved as help-old.yml.

Install: stop the server, back up the JAR and data folder, and replace the SpreeCore JAR. Do not do this between `/spreelaunch setup` and the end of grace. To go back, use the 3.75 JAR and rename help-old.yml to help.yml. Dragon Eggs keep their story line.

Tested on a Purpur 1.21.11 server with simulated players. The dragon's death message was tested by ending the event by hand, not with a real fight. Not tried with a real game client.

Files: SpreeLore.java (new), UnifiedLegendaryLore.java, SpreeItemText.java, StreakManager.java, SeasonLaunch.java, EventManager.java, DragonEvent254.java, PublicLegendaryCatalog.java, SpreeCorePlugin.java, SpreeHelp.java, help.yml, help-versions/3.yml, CoreChecks.java, plus version numbers.

## SpreeCore 3.75 (2026-12-24)

- Spears of every material now have no minimum range. Before, stone, copper, iron and gold spears still had one. The setting is still named `rod-combat-tuning.diamond-netherite-spear-close-range`; wooden spears keep their own.
- `/info` opens the same guide as `/help`.
- New guide page, The Kit: gear, base attack damage and carry limits.
- Locked Gear is now Banned Items and lists everything that is banned without its Privilege, one per line.
- Killing the same player gives Spree again after 30 minutes instead of 5 (`spree.anti-farm.same-victim-cooldown-seconds: 1800`). A saved 300 is changed once at startup; any other value stays.
- `/spreerules` no longer shows a wind charge limit. There was none.
- An older help.yml is updated once at startup. Pages you did not edit are replaced, edited pages stay, and the new page is added. The old file is saved as help-old.yml.

Install: stop the server, back up the JAR and data folder, and replace the SpreeCore JAR. Do not do this between `/spreelaunch setup` and the end of grace. To go back, use the 3.74 JAR, rename help-old.yml to help.yml, and set the cooldown back to 300 if you want 5 minutes.

Tested on a Purpur 1.21.11 server with simulated players. Not tried with a real game client.

Files: KillCooldown.java (new), StreakManager.java, SpreeCorePlugin.java, SpearRangePolicy.java, SpreeHelp.java, InventoryController.java, help.yml, help-versions (new), config.yml, CoreChecks.java, plus version numbers.

## SpreeCore 3.74 (2026-12-24)

### Added: server guide in /help

- `/help` now has 7 pages: Commands, Chat Voice & Images, Server Info, How Spree Works, Your Build, Locked Gear and Special Items. Click a page number, or the name of the next page. Every page fits an open chat.
- `help.yml` can now hold plain information (`lines`) and clickable buttons (`button`).
- An existing help.yml is updated once at startup. An untouched file is replaced. An edited file keeps its pages and gets the five new ones behind them. The old file is saved as help-old.yml.

### Added: upgrade browser

- `/spree upgrades`, also a button on page 5 of `/help`, opens a menu of all Perks, Infusions, Talents and Privileges with what each one does. Upgrades active in the player's build are marked. Disabled upgrades are left out. It cannot change a build.

### Install and rollback

Stop the server, back up the JAR and data folder, and replace the SpreeCore JAR. Do not do this between `/spreelaunch setup` and the end of grace. To go back, use the 3.73 JAR and rename help-old.yml to help.yml.

### Tested

Built and checked, then run on a Purpur 1.21.11 server with simulated players, including both help.yml updates and every menu category. Not tried with a real game client.

### Files

SpreeHelp.java, UpgradeGuide.java (new), CleanCommands.java, help.yml, CoreChecks.java, plus version numbers.

## SpreeCore 3.73 (2026-12-24)

### Fixed: maxed enchantments from weak enchanting tables

- Without bookshelves, a table could sell Sharpness V for 1 level, because the item rule that raises Sharpness to V also applied to weak rolls. Weak rolls now stay weak: without bookshelves gear gets level I, rarely II.
- Levels grow with the level an option requires. Only a level 30 option (15 bookshelves, third option) gives maximum levels. Its odds are unchanged, including the 10% for a full set.
- Mending, Silk Touch, Infinity and other enchantments with a single level need an option of level 20 or more on gear.
- Cheaper options give a second enchantment less often.
- Low Sharpness from the table keeps its level, also through an anvil. All other Sharpness gear still becomes Sharpness V.

### Changed: books need a level 30 option

- Books still hold one maximum-level enchantment, so only level 30 options offer them. Set `enchanting.book-minimum-level` to 1 for the old behavior, or to any level between.

### Fixed: enchantments that were not listed

- With a stack of books, a double-click bought the listed book and then a second one from the new options, before they could be read. Clicks on options now wait half a second after an enchant or a reroll.
- Another plugin could add enchantments, or raise levels, while an item was being enchanted. The table now gives only what it listed, and the console names the plugins that watch enchanting.
- If another plugin forces the vanilla enchanting menu open, Spree's menu replaces it.

### Install and rollback

Stop the server, back up the JAR and data folder, and replace the SpreeCore JAR. Do not do this between `/spreelaunch setup` and the end of grace. To go back, use the 3.72 JAR; low Sharpness gear made by 3.73 then becomes Sharpness V.

### Tested

Built and checked, then run on a Purpur 1.21.11 server with simulated players. Both reported problems were reproduced there on 3.72 and are gone on 3.73. Not tried with a real game client.

### Files

EnchantTable.java, EnchantRolls.java, ItemNormalizer.java, RulesListener.java, ConfigEditor.java, CoreChecks.java, config.yml, plus version numbers.

## SpreeCore 3.72 (2026-12-24)

- `/spree achievements`, and the achievements button in the Spree menu, now only say "Press L to open achievements." instead of listing progress. Players who changed that key see their own key. The achievements themselves are unchanged.
- The `/spree achievements` line in `/help` says the same. A help.yml made by 3.71 gets the new line if it was not edited.
- From this version, releases contain only SpreeCore. SpreePractice 1.7.11 accepts only SpreeCore 3.71, so a Practice server stays on that pair. Its last source is in the 3.71 source ZIP.
- To install, stop the server, back up the JAR and data folder, and replace the SpreeCore JAR. To go back, use the 3.71 JAR.
- Files: SpreeAchievements.java, SpreeHelp.java, help.yml, Build.java, plus version numbers. The SpreePractice folder was removed.

## SpreeCore 3.71 (2026-12-24)

### Added: /help for players

- `/help` now shows a Spree-styled command guide in two pages: Spree, items and playtime, then chat, voice chat and images. Click a command to type it, or a page name to open it.
- A command is only listed if it exists on the server and that player may use it.
- The text is in `plugins/SpreeCore/help.yml`. Edit it and run `/spreeadmin reload`. If the file has a mistake, the last working text stays and the console says so.
- The console, and admins who add a topic such as `/help SpreeCore`, still get the server's own help. `/bukkit:help` also still works. On a server with SpreePractice, `/help` is unchanged.

### ImageFrame

Its create, get and delete commands are for operators only by default, so players do not see them in `/help` until they are allowed. `permissions.yml` beside the JARs does that without a permissions plugin: put it in the main server folder (not plugins), or add its lines to the one already there, and restart.

### Install and rollback

Stop the server, back up both JARs and the data folders, and replace SpreeCore and SpreePractice together (SpreeCore 3.71 with SpreePractice 1.7.11). Without SpreePractice, replace only SpreeCore. The 3.61 resource pack still fits. To go back, put the 3.70 and 1.7.10 JARs in place; help.yml is then ignored.

### Tested

Built and checked, then run on a Purpur 1.21.11 server with ImageFrame 2026.1.7.0 and simulated players. `/playtime`, `/recipes`, `/reply` and `/voicechat` were stand-ins there. Not tried with a real game client.

### Files

SpreeCore: SpreeHelp.java (new), help.yml (new), SpreeCorePlugin.java, CoreChecks.java, plus version numbers. SpreePractice 1.7.11: only the accepted SpreeCore version.

## SpreeCore 3.70 (2026-12-24)

### Added: Crafted Spree storage command

- `/spree craftedstorage` (or `/spreeadmin craftedstorage`) switches where Crafted Spree can be stored: any container, or only ender chests and inventories. Add `any` or `ender` to pick one, or `status` to check. It needs the `spree.admin` permission.
- It starts on ender chests and inventories only, as before. The setting is `spree.crafted-spree-any-container`, also in the admin menu under Progression & Rules.
- With any container allowed, Crafted Spree works in chests, barrels, hoppers, bundles, shulker boxes, shelves and decorated pots. Item frames, armor stands, allays and mobs still cannot take it.
- Crafted Spree in an ender chest still drops when its owner dies, with either rule. In other containers it does not.
- Switching back does not empty containers at once. Crafted Spree left in one drops out the next time someone opens it.
- Regular Spree is not affected and stays limited to ender chests and inventories.
- The Crafted Spree description follows the setting.

### Changed: legendary unlock levels

- Tundra Tanto, Blood Butcher, Stormbreaker, Aquifer and Blood's Bane now unlock abilities at 5, 10 and 15 Spree, like the other seven. Their descriptions and messages match.
- Levels saved in config.yml move from 3, 5 and 7 once, on the first start. A level you changed yourself stays.

### Install

Stop the server, back up both JARs and the data folders, and replace SpreeCore and SpreePractice together (SpreeCore 3.70 with SpreePractice 1.7.10). Without SpreePractice, replace only SpreeCore. The 3.61 resource pack still fits.

Do not update between `/spreelaunch setup` and the end of grace.

### Roll back

Stop the server and put 3.69 and 1.7.9 back together, with the backed up SpreeCore config.yml. Without that file, the unlock levels stay at 5, 10 and 15.

### Changed files

SpreeCore: LegendaryUnlocks.java (new), SpreeStorage243.java, EnderSpreeBank.java, SpreeItemText.java, CraftedSpree.java, CleanCommands.java, SeasonSettings.java, SpreeCorePlugin.java, UnifiedLegendaryLore.java, the legendary classes that read unlock levels, config.yml, plugin.yml, CoreChecks.java, plus version numbers. SpreePractice 1.7.10: only the accepted SpreeCore version.

## SpreeCore 3.69 (2026-12-24)

### Changed: item descriptions and background

- Spree, Crafted Spree and Fate Sigils now share the same tooltip background, the blue Spree one. Before, Fate Sigils had their own and Crafted Spree had none.
- Spree and Crafted Spree now say that they stop at 15 Spree, can only be stored in your ender chest, drop from it when you die, and do not work during a Spree Freeze.
- Fate Sigils now say what one Sigil rerolls: up to 3 Perks, or 1 Privilege, Talent or Infusion, which can switch category.
- Items players already have are updated when they join, pick them up, or open the inventory they are in. Old and new items then stack. Custom names stay.

### Fixed: wrong unlock levels in legendary text

- Tundra Tanto, Blood Butcher, Stormbreaker, Aquifer and Blood's Bane unlock abilities at 3, 5 and 7 Spree, but their descriptions said 5, 10 and 15. The descriptions now show the levels from config.yml.
- The other seven do unlock at 5, 10 and 15, but their action bar message said 3 or 7. That message is now correct.
- When abilities unlock has not changed.

### Install

Stop the server, back up both JARs and the data folders, and replace SpreeCore and SpreePractice together (SpreeCore 3.69 with SpreePractice 1.7.9). Without SpreePractice, replace only SpreeCore. The 3.61 resource pack still fits.

Do not update between `/spreelaunch setup` and the end of grace.

### Roll back

Stop the server and put 3.68 and 1.7.8 back together. Items keep the new text until they are made again.

### Changed files

SpreeCore: SpreeItemText.java (new), FateSigil.java, CraftedSpree.java, StreakManager.java, TooltipFrameBridge.java, LegendaryCopperBridge.java, UnifiedLegendaryLore.java, LegendaryExpansion.java, LegendaryRework242.java, FinalLegendaries1868.java, SpreeCorePlugin.java, CoreChecks.java, plus version numbers. SpreePractice 1.7.9: only the accepted SpreeCore version.

## SpreeCore 3.68 (2026-12-24)

### Changed: fewer enchantments per roll

- At level 30, gear gets every enchantment it can hold 10% of the time (before, about 41% for a sword). This is the same for every item.
- Otherwise the second enchantment has a 70% chance, a third is half as likely, and so on. A typical roll has one to three.
- Items that only take Unbreaking and Mending, such as shields, now usually get one of the two.
- Levels are unchanged: the level 30 option still gives maximum levels. Books and SMPCore's enchantment limits are unchanged.
- New settings, also in the admin menu under Progression & Rules: `enchanting.full-set-chance-percent` (10) and `enchanting.second-enchant-chance-percent` (70). They replace `enchanting.extra-enchant-chance-percent`, and an old value in config.yml is ignored.
- Options that players have not used yet change once after the update.

### Install

Stop the server, back up both JARs and the data folders, and replace SpreeCore and SpreePractice together (SpreeCore 3.68 with SpreePractice 1.7.8). Without SpreePractice, replace only SpreeCore. The 3.61 resource pack still fits.

Do not update between `/spreelaunch setup` and the end of grace.

### Roll back

Stop the server and put 3.67 and 1.7.7 back together.

### Changed files

SpreeCore: EnchantRolls.java, EnchantTable.java, ConfigEditor.java, config.yml, CoreChecks.java, plus version numbers. SpreePractice 1.7.8: only the accepted SpreeCore version.

## SpreeCore 3.67 (2026-12-24)

### Changed: opening day

- `/spreelaunch setup` stops time and weather, clears rain or thunder that is already falling, and stops mobs from spawning in the overworld. Wild hostile mobs inside the spawn square are removed. Commands, spawn eggs and plugins can still place mobs, and new terrain outside the square still gets its animals.
- `/start` puts time, weather and mob spawning back to how they were before setup. Before, time stayed stopped until grace ended.
- Setup also turns off pillager patrols and phantoms. They stay off for the season.
- `/spreelaunch reset` undoes the launch in any phase, also after grace: the border, time, weather, patrol and phantom rules go back to how they were before setup, and everyone can get the /start eggs again. `/spreelaunch cancel` still works and does the same. Items, chosen majors and Spree are not reset.
- `/spreelaunch skip` jumps to the last 15 seconds of grace. `/spreelaunch end` still ends it at once.
- After a launch, setup asks for a reset first, so it cannot close a running SMP by accident.
- If time or weather was already stopped by a game rule before setup, it stays stopped after /start, and setup says so.
- The border, grace period and spawn protection work as before.
- Removed setting: `launch.time-resumes-at-start`. An old value in config.yml is ignored.

### Added: wandering traders

- Traders with a name, or sitting in a boat, never despawn. A trader without a name that leaves its boat gets its remaining time back.
- Traders spawn 35% more often.
- Settings: `wandering-traders.keep-named-or-in-boats` (true) and `wandering-traders.spawn-rate-multiplier` (1.35), also under Server Utilities in the admin menu.

### Install

Do not update between setup and the end of grace. Stop the server, back up both JARs and the data folders, and replace SpreeCore and SpreePractice together (SpreeCore 3.67 with SpreePractice 1.7.7). Without SpreePractice, replace only SpreeCore. The 3.61 resource pack still fits.

### Roll back

Stop the server and put 3.66 and 1.7.6 back together.

### Changed files

SpreeCore: WanderingTraders.java (new), SeasonLaunch.java, SeasonSettings.java, ConfigEditor.java, SpreeCorePlugin.java, config.yml, plugin.yml, CoreChecks.java, plus version numbers. SpreePractice 1.7.7: only the accepted SpreeCore version.

## SpreeCore 3.66 (2026-12-24)

### Changed: follows SMPCore's settings

- The enchanting table respects `enchant-limits` in SMPCore's config.yml. Enchantments set to 0 are never offered, on gear or books, and a higher number caps the level. -1 or a missing entry means no limit. Before, players could pay for enchantments that SMPCore then takes away. SpreeCore reads the limits from SMPCore, so there is nothing to copy over.
- SMPCore's `/stopgrace` also ends Spree's grace period, and `/spreelaunch end` also ends SMPCore's.

### Install

Stop the server, back up both JARs and the data folders, and replace SpreeCore and SpreePractice together (SpreeCore 3.66 with SpreePractice 1.7.6). Without SpreePractice, replace only SpreeCore. The 3.61 resource pack still fits.

In SMPCore's config.yml, set `enchant-limits.punch` to 1 if Heavy Draw and Punch books should work, and `config.start_border_size` to 4000 to match SpreeCore.

### Roll back

Stop the server and put 3.65 and 1.7.5 back together.

### Changed files

SpreeCore: EnchantTable.java, SeasonLaunch.java, ShieldPolicy.java, plus version numbers. SpreePractice 1.7.6: only the accepted SpreeCore version.

## SpreeCore 3.65 (2026-12-24)

### Added

- /start gives every online player 2 villager spawn eggs. Players who were offline then get theirs if they join while grace is running. Each player gets them once per launch, also after relogging or a restart. Players who only join after grace get none.
- With a full inventory, the eggs drop at the player's feet and only that player can pick them up.
- Setting: `launch.villager-eggs` (2, and 0 turns it off), also under Server Utilities in the admin menu. An existing config.yml works without adding it.

### Install

Stop the server, back up both JARs and the data folders, and replace SpreeCore and SpreePractice together (SpreeCore 3.65 with SpreePractice 1.7.5). Without SpreePractice, replace only SpreeCore. The 3.61 resource pack still fits.

### Roll back

Stop the server and put 3.64 and 1.7.4 back together.

### Changed files

SpreeCore: SeasonLaunch.java, ConfigEditor.java, config.yml, plus version numbers. SpreePractice 1.7.5: only the accepted SpreeCore version.

## SpreeCore 3.64 (2026-12-23)

### Changed: works alongside SMPCore's /start

- From `/spreelaunch setup` until grace ends, SpreeCore keeps the border and the stopped clock at its own settings. If SMPCore's /start changes them, even after a delay, they are put back within a second. To change the border during that time, use `launch.border-size`, not `/worldborder`.
- If SMPCore adds its /start late (for example after `/recheck`), SpreeCore hands the command over to it. SMPCore's part runs first and SpreeCore's follows. Before, only SpreeCore's part would have run.

### Install

Stop the server, back up both JARs and the data folders, and replace SpreeCore and SpreePractice together (SpreeCore 3.64 with SpreePractice 1.7.4). Without SpreePractice, replace only SpreeCore. The 3.61 resource pack still fits.

### Roll back

Stop the server and put 3.63 and 1.7.3 back together.

### Changed files

SpreeCore: SeasonLaunch.java, plus version numbers. SpreePractice 1.7.4: only the accepted SpreeCore version.

## SpreeCore 3.63 (2026-12-23)

### Changed: enchanting tables

Right-clicking an enchanting table opens Spree's own menu.

- Each of the three options lists every enchantment it gives, and gives exactly those.
- Reroll replaces all three options for 1 level. Offers stay the same until you enchant or reroll, also after closing the menu.
- Click an item in your inventory to choose it. The item in your main hand or offhand is chosen for you. It never leaves your inventory, so closing the menu cannot lose it.
- Everything that takes enchantments works, including shields, flint and steel, shears, elytra, brushes and fishing rods. Legendaries and items that are already enchanted are refused.
- Level requirements, bookshelves and the 1 to 3 levels and lapis per option work as in vanilla.

Gear:

- The level 30 option always gives maximum levels, with Protection capped at III.
- Sharpness, Protection, Efficiency and Power are by far the most likely, and options hold more enchantments than in vanilla. Mending can roll.
- Thorns, Blast Protection, Projectile Protection, Lunge, Knockback, Bane of Arthropods, Smite and Punch only roll on books. Fire Aspect never rolls.

Books:

- Always one enchantment at its maximum level (Protection III, Punch I). Every enchantment is equally likely. Knockback I and II share the chance of one book.

Privileges:

- Lunge rolls only with Lancer, Punch only with Heavy Draw, Riptide only with Tidewalker, and Density and Breach only with Mace Wielder. This covers books too.
- Fixed: Lunge worked without Lancer when `spear-tnt-assist.enabled` was off. The other rules were already enforced in combat.

Settings are under `enchanting` in config.yml, and the numbers and switches are also in the admin menu under Progression & Rules. An existing config.yml works without adding them. `enchanting.enabled: false` brings back the vanilla table.

### Install

Stop the server, back up both JARs and the data folders, and replace SpreeCore and SpreePractice together (SpreeCore 3.63 with SpreePractice 1.7.3). Without SpreePractice, replace only SpreeCore. The 3.61 resource pack still fits.

### Roll back

Stop the server and put 3.62 and 1.7.2 back together. Items enchanted on 3.63 keep their enchantments.

### Changed files

SpreeCore: EnchantTable.java (new), EnchantRolls.java (new), SpearTntAssist.java, SeasonSettings.java, ConfigEditor.java, SpreeCorePlugin.java, config.yml, plugin.yml, spreecore-hotfix.json, CoreChecks.java. SpreePractice 1.7.3: only the accepted SpreeCore version.

## SpreeCore 3.62 (2026-12-23)

### Added: opening day

Nothing changes on a server until an admin runs `/spreelaunch setup`.

1. `/spreelaunch setup` closes the overworld border to 20x20 around 0, 0, moves survival players there, and stops time and weather. In that square nobody can fight, take damage, lose hunger, or break, place or change blocks. Admins in creative can still build. The first major (0 Spree) cannot be claimed yet.
2. `/start` opens the border to 4000x4000 (2000 blocks each way) and starts 30 minutes of grace: no damage, no harmful effects, constant Saturation, and a countdown bar. The first major unlocks. The spawn square stays protected and time stays stopped.
3. When grace ends, damage, hunger, PvP, time and weather are back on and spawn is no longer protected. The border stays at 4000.

- If SMPCore or another plugin owns `/start`, its command runs first and SpreeCore's part follows. Otherwise SpreeCore provides `/start`. It needs `spree.admin`.
- `/spreelaunch cancel` undoes the setup before /start. `/spreelaunch end` ends grace early. `/spreelaunch status` shows the phase and which plugin handles /start.
- The grace timer survives restarts and does not count while the server is off.
- Falling into the void and `/kill` still kill during grace.
- Only the main overworld's border changes. The Nether and End are not touched.
- Settings, also under Server Utilities in the admin menu: `launch.spawn-size` (20), `launch.border-size` (4000), `launch.grace-minutes` (30), `launch.time-resumes-at-start` (false), `launch.major-waits-for-grace-end` (false). An existing config.yml works without adding them.

### Install

Stop the server, back up both JARs and the data folders, and replace SpreeCore and SpreePractice together (SpreeCore 3.62 with SpreePractice 1.7.2). Without SpreePractice, replace only SpreeCore. The 3.61 resource pack still fits.

### Roll back

Run `/spreelaunch cancel` or `/spreelaunch end` first so time runs again, then stop the server and put 3.61 and 1.7.1 back together.

### Changed files

SpreeCore: SeasonLaunch.java (new), Season3.java, LegendaryManager.java, SeasonSettings.java, ConfigEditor.java, SpreeCorePlugin.java, config.yml, plugin.yml, spreecore-hotfix.json, CoreChecks.java. SpreePractice 1.7.2: only the accepted SpreeCore version.

## SpreeCore 3.61 (2026-12-23)

### New upgrades (still 30 per category)

- Repulse (Talent) replaces Adrenaline: dropping below four hearts throws enemies within 5 blocks away from you and gives 40% speed for 4s. 35s cooldown.
- Cart Breach (Talent, needs Demolitionist) replaces Chainbreaker: when an enemy blocks your TNT minecart blast, their shield is disabled for 2s. 24s cooldown.
- Heavy Draw (Privilege) replaces Portable Cache: unlocks Punch I on bows. **Punch does nothing without it.** Bows with a higher Punch level act as Punch I. The enchantment on the bow itself is not changed, and legendary bows are not affected.
- Players who owned a replaced upgrade get that slot back as an unclaimed choice.

### Added

- Upgrade swaps: in Your Build, a player can click an upgrade that is saved above their current Spree and trade it for an active one. The two trade places, so the one swapped out is saved at the higher Spree. Majors trade with majors and perks with perks. A swap that would break a prerequisite is greyed out with the reason. Swaps wait 10s after a hit between players and are not possible during a Fate Sigil reroll.
- Settings: `season3.upgrade-swaps.enabled` (true), `season3.upgrade-swaps.combat-seconds` (10), `spear-tnt-assist.same-tnt-hit-interval-ticks` (10). An existing config.yml works without adding them.

### Fixed and changed

- TNT: one player can no longer hit the same TNT twice within 0.5s by swapping to a spear. Each swap opened a new assisted jab that skipped the normal jab interval. Other players and other TNT are not limited.
- Free Spirit: air control now works. The server used to overwrite the player's velocity with an outdated value; it now adds steering on top. Default control is 100% extra (was 30%), up to normal sprint speed, and launch speed is kept.
- Cleanse: also ends bleeding, shield disables, eating interruption and the Shield Bash slow.
- Overflow: stacks with golden apple absorption, and healing that arrives at full health now counts. Natural hunger regeneration does not.
- Iron Will: the 20% reduction now includes the four-heart hit that triggers it.
- Siphon: no longer spends its cooldown when there is no saturation to steal, and tells the attacker how much was taken.
- Lancer: no crouching needed to Lunge. While Lunge recharges, spears still jab normally.
- Netherite Specialist: netherite weapons deal normal damage. Ancient Edge: +0.5 damage on top. Existing weapons update when held.
- Living Fortress: Turtle Master potions no longer give Slowness.

### Settings that reset

The old admin values for Adrenaline, Chainbreaker, the netherite penalty and the Living Fortress Slowness level are dropped because those effects are gone. If you changed Free Spirit's control value, your value is kept.

### Install

Stop the server, back up both JARs, the SpreeCore and SpreePractice data folders, and replace SpreeCore and SpreePractice together (SpreeCore 3.61 with SpreePractice 1.7.1). Without SpreePractice, replace only SpreeCore. Keep one JAR per plugin. Install the 3.61 resource pack at the same time: the older pack has no icons for the three new upgrades.

### Roll back

Stop the server, restore the data folders from the backup, and put SpreeCore 3.60, SpreePractice 1.7.0 and the 3.47 resource pack back together. The backup matters because 3.61 removes the replaced upgrades from player builds.

### Changed files

SpreeCore: AirSteering.java, Season61.java, UpgradeSwap.java (new), AbilityBalance.java, CombatExtensions.java, PrivilegeRules.java, Season3.java, Season11Fix.java, Season14Absorption.java, Season15Fix.java, Season27Netherite.java, SeasonMechanics.java, SeasonProgress.java, SeasonTalentBalance.java, SeasonVisuals.java, SpearTntAssist.java, SpreeCorePlugin.java, TalentStatus.java, catalog.tsv, achievements.json, config.yml, plugin.yml, spreecore-hotfix.json, CoreChecks.java.

## SpreePractice 1.7.1 (2026-12-23)

- Requires SpreeCore 3.61.
- The default bow enchantments use Punch I instead of Punch II.

## SpreeCore 3.60 (2026-12-23)

- Added: the action bar shows every active Talent, with the seconds left while it recharges and a green check when it is ready. With more than three Talents, the three soonest cooldowns are named and the rest are counted.
- Added: when any of the 30 Talents comes off cooldown, its player gets a READY message on the action bar, a chat line and a sound. Before this, only Escape Artist and a normal mace slam did. The ready particles are now visible only to that player.
- Added: the "activated" chat line includes the cooldown length, and Your Build shows Ready or the time left on each Talent.
- Added: a boss bar that drains while a negative ability effect is on you, with a warning, a sound, and a message when it ends. Covers Laceration (bleeding), Concussive Blow, Breakthrough, Breach Charge, Interruption, and the Shield Bash Privilege. The bar goes away early if the effect is removed early.
- Added: each bleed tick has its own sound and particles.
- Added: a one-time warning when Harpoon, Fracture, Siphon or Seismic Landing hits you.
- New settings in Display & Feedback: `talents.feedback.cooldown-display` and `talents.feedback.negative-effects`, both on by default. An existing config.yml works without adding them.
- Unchanged: damage, cooldown lengths, effect durations, player data and legendary weapons. `/spree actionbar off` still hides the action bar; the chat line, sounds and effect bars stay.

### Install

Stop the server, back up both JARs and SpreePractice's data folder, and replace SpreeCore and SpreePractice together (SpreeCore 3.60 with SpreePractice 1.7.0). On a server without SpreePractice, replace only SpreeCore. Keep one JAR per plugin.

### Roll back

Stop the server and put SpreeCore 3.59 and SpreePractice 1.6.6 back together.

### Changed files

SpreeCore: TalentStatus.java (new), TalentFeedback.java, TalentEffects.java, SpreeUi20.java, Season3.java, SeasonMechanics.java, Season11Fix.java, SeismicLanding.java, CombatExtensions.java, SpreeCorePlugin.java, config.yml, plugin.yml, spreecore-hotfix.json, CoreChecks.java. SpreePractice: the accepted SpreeCore version in PracticeProgression.java.

## SpreePractice 1.7.0 (2026-12-23)

- Added: players can give themselves real Fate Sigils in the arena with `/sigil [1-64]` (`/practicesigil`), or from the build menu (left-click for 1, right-click for 16). They work exactly as on the SMP. Sigils that do not fit are not created, so nothing drops on the ground.
- Added: named build presets. `/presets` opens a menu to save, load, update and delete them. `/preset save|load|delete <name>` does the same by name. A preset stores the Spree level, perks and majors, and is private to its player.
- Loading a preset keeps running cooldowns, so switching builds cannot refresh a Talent. Upgrades that were disabled or removed since saving are left empty, and the player is told how many.
- New setting: `progression.max-build-presets` (default 9, up to 27). It is added to an existing config.yml automatically.
- Unchanged: the existing free rerolls, kits and arena resets. Like kit changes, both features wait until the combat tag ends and are unavailable in the kit editor.

### Data

Presets are saved in SpreePractice's `kits.yml` under each player's `builds`. Existing kits are not changed. Older versions ignore the extra data.

### Changed files

SpreePractice: BuildPresets.java (new), PracticeProgression.java, SpreePractice.java, plugin.yml, config.yml, PracticeChecks.java. Also Build.java and README.md.

## SpreeCore 3.59 and SpreePractice 1.6.6 (2026-12-23)

- Fixed: Versatility did nothing when switching to a mace while Aftershock was active. Aftershock adds Wind Burst to the mace during the switch, and Versatility then treated it as a different item and dropped the saved recharge.
- Fixed: Versatility now also works when switching weapons with the swap-hands key (F).
- Unchanged: Versatility still ignores legendary weapons, and switching to a non-weapon item still clears the recharge. No balance values, player data or config changed.
- SpreePractice 1.6.6 only changes the SpreeCore version it accepts, from 3.58 to 3.59.

### Install

Stop the server, back up both JARs, and replace them together. On a server without SpreePractice, replace only SpreeCore. Keep one JAR per plugin. No config or data changes are needed.

### Roll back

Stop the server and put SpreeCore 3.58 and SpreePractice 1.6.5 back together.

### Changed files

SpreeCore: Season15Fix.java, SpreeCorePlugin.java, plugin.yml, spreecore-hotfix.json. SpreePractice: PracticeProgression.java, plugin.yml.

## SpreeCore 3.58 and SpreePractice 1.6.5 (2026-12-22)

- Fixed: the mace cooldown did not stop smash damage or the Wind Burst launch. Paper reports a smash after its damage has landed, and Wind Burst checks only fall distance, so blocking the smash event stopped neither. While the cooldown runs, an airborne mace hit is now an ordinary hit.
- Fixed: Aftershock's smash chain was ended by the same hit that started it. Successful smashes inside the chain window now continue it, as the Talent describes. The cooldown starts when the chain ends.
- Unchanged: cooldown length, damage caps, Faultline, saved player data and config.
- SpreePractice 1.6.5 only changes the SpreeCore version it accepts, from 3.57 to 3.58.

### Install

Stop the server, back up both JARs, and replace them together. On a server without SpreePractice, replace only SpreeCore. Keep one JAR per plugin. No config or data changes are needed.

### Roll back

Stop the server and put SpreeCore 3.57 and SpreePractice 1.6.4 back together. Both are in `originals/`.

### Changed files

SpreeCore: MaceCooldownGate.java (new), TalentEffects.java, SeasonMechanics.java, SpreeCorePlugin.java, plugin.yml, spreecore-hotfix.json, CoreChecks.java.
SpreePractice: PracticeProgression.java, plugin.yml. Also Build.java and README.md.

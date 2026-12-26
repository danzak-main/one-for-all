<p align="center"><img src="preview/logo.png" width="128" alt="One For All logo"></p>

# One For All

One menu for the settings of all your Hypixel SkyBlock mods.

[![Support me on Ko-fi](https://img.shields.io/badge/Ko--fi-Support%20One%20For%20All-FF5E5B?logo=ko-fi&logoColor=white)](https://ko-fi.com/ofaskyblock)

One For All is a client-side Fabric mod for **Minecraft 26.2 and 26.3**. It reads the settings of the SkyBlock mods you have installed and puts them all in one searchable menu. They're sorted by what they're for (Mining, Dungeons, Garden, Diana and so on) instead of by which mod they come from. Each feature gets one switch. If it has more options, they pop out on their own little floating island next to the menu.

Open it with the **]** key (you can change it in Controls), `/oneforall` or `/ofa`. Add a search after the command to jump straight to results, for example `/ofa croesus`.

![The Mining category](preview/1-mining.png)

## Supported mods

| Mod | How it's read |
|---|---|
| SkyHanni | MoulConfig |
| Skyblocker | YACL |
| Feesh, SkyOcean | ResourcefulConfig |
| Skyblock Overhaul (SBO) | its own config system |
| Butcher | its own config fields |
| Odin | its module list |

Other mods that use YACL or ResourcefulConfig usually show up too. You don't need all of them. One For All shows whatever you have installed and skips the rest.

## The menu

- **Islands.** Click a card with a small island button in its corner and its options pop out beside the menu. Drag an island by its top to move it, open as many as you like, and close them with the X, Esc or "Close all". They stay open while you look through other categories.
- **Search** across every mod at once, names and descriptions. Just start typing.
- **One switch per feature.** If two mods do the same thing (Croesus helpers, waypoints, timers), they share one card, and its island asks which mod should run it. The other one gets switched off.
- **Sorted by what it's for**, in 19 categories, not by mod.
- **Opens the mod's own menu** for anything One For All can't edit itself (colours, keybinds, HUD positions), then brings you back to where you were.

- **More** (top right) has the rest: showing only one mod's features, the list of changes, backups, changing the menu's key and the donate link.

![A feature's options on its own island](preview/2-island.png)

![Two mods have the same feature, so the island asks which one to use](preview/3-pick-a-mod.png)

## One For All's own features

These are things One For All adds on top of reading other mods' settings. Find these settings at the top in the One For All category.

### Mining Tracker

A box on screen that counts what you mine, with a rate per hour and a timer that pauses when you stop.

- **Ores and metals:** Mithril, Titanium, Diamond, Gold, Iron, Coal, Lapis, Redstone, Emerald, Copper, Quartz, Umber, Tungsten, Glacite and Sulphur. Raw Iron, Raw Gold and Raw Copper count too.
- **Blocks:** Obsidian, Glowstone, Red Sand, Sand, Mycelium, Netherrack, End Stone, Gravel, Flint, Ice, Snowballs, Hard Stone, Cobblestone and Stone.
- **Gemstones and powder:** all 12 gemstones, plus Mithril, Gemstone and Glacite Powder.
- Gemstones are counted in Rough ones: a Flawed is 80, a Fine 6,400 and a Flawless 512,000. Pristine drops are included. Gems you compact or craft aren't counted again.
- Enchanted items count as what they're made of (an Enchanted Diamond is 160 Diamonds, an Enchanted Hard Stone is 576 Hard Stone), so a compactor doesn't throw the numbers off. What a compactor makes inside your sacks isn't counted again.
- Counts what goes into your sacks and what lands in your inventory. Taking items out of your sacks isn't counted as mining, and neither is anything that changes while a chest, trade or other menu is open.
- Powder comes from the scoreboard, or from the tab list's Powders widget if your scoreboard doesn't show it.
- Shows up in the Dwarven Mines, Crystal Hollows, Mineshafts, Golemforge and Deep Caverns, or anywhere else you've mined in the last 10 minutes. You can move it, resize it and pick which items it shows.
- Keep Hypixel's sack notifications on (in `/settings`). The tracker reads them to see what went into your sacks. Hiding them with SkyHanni or a chat filter is fine.
- Not counted: items from menus (Bazaar, trades, storage), supercrafting, the Bazaar, corpse loot, Crystal Nucleus bundles, Metal Detector finds, your stash, items you drop and pick back up, and powder refunds.
- Treasure chests you find while mining do count. So does anything on the list you get from mobs or fishing, because Hypixel's messages don't say where those came from.
- If a number looks wrong, `/ofa tracker debug` shows every amount it counts and where it came from.

### Mining goals

Set a goal like "100k Mithril" and the tracker shows a progress bar, how much is left, and how long that'll take at your current rate. You get a chat message when you hit it.

![The Mining Tracker with two goals](preview/7-mining-goals.png)

- Set them in the menu (Mining > Mining Tracker > Goals) or with a command: `/ofa goal mithril 100k`. Amounts like `25000`, `25,000`, `100k`, `1.5m` all work.
- A goal counts what you mine **from when you set it**. One For All can't see what's already in your sacks, so it can't do "have 100k", only "mine 100k more".
- Progress is saved, so it carries on after a restart or a tracker reset.
- Changing a goal's amount keeps the progress. Clearing it throws the progress away.
- The time left is based on your rate this session, so it's blank until you've mined that item for a bit.

### Favourites and categories

- **Favourites**: star any feature (click the star on its card, or right-click it) and it shows under Favourites at the top of the sidebar.
- **Move features** to another category (right-click a card) if you think they're in the wrong place. Moves are saved, and "Put back" undoes one.

### Undo

The **Undo** button or **Ctrl+Z** undoes your last change. More > Changes lists everything you changed this session, newest first, with what it was before and after, and you can undo any one of them or all of them.

### Conflict warnings

If the same feature is switched on in two mods at once (say Croesus in both Skyblocker and Odin), its card gets a red outline and a Conflicts list shows up at the top of the sidebar. Open the card's island and pick which mod should keep it.

### Config backups

One For All backs up your SkyBlock mods' settings files once each game and keeps the last 5. You can also click "Back up now" under More > Backups. A restore happens the **next time the game starts**, before any mod loads its settings, because mods would just write their old settings back over a restore made while the game is running. Your current files are backed up first, in case you change your mind.

## Commands

| Command | What it does |
|---|---|
| `/ofa` or `/oneforall` | Opens the menu |
| `/ofa <search>` | Opens the menu with a search, like `/ofa croesus` |
| `/ofa tracker` | Opens the menu at the Mining Tracker's settings |
| `/ofa tracker reset` | Resets the tracker's counts and timer (goals keep their progress) |
| `/ofa tracker debug` | Shows every amount the tracker counts in chat, with where it came from |
| `/ofa goal` | Lists your goals |
| `/ofa goal <item> <amount>` | Sets a goal, like `/ofa goal titanium 5k` |
| `/ofa goal <item> clear` | Removes a goal |
| `/ofa goal <item> restart` | Starts a goal's progress from zero |

Items for goals: `mithril`, `titanium`, `diamond`, `gold`, `iron`, `coal`, `lapis`, `redstone`, `emerald`, `copper`, `quartz`, `umber`, `tungsten`, `glacite`, `sulphur`, `obsidian`, `glowstone`, `red_sand`, `sand`, `mycelium`, `netherrack`, `end_stone`, `gravel`, `flint`, `ice`, `snowball`, `hard_stone`, `cobblestone`, `stone`, `ruby`, `amethyst`, `jade`, `sapphire`, `amber`, `topaz`, `jasper`, `opal`, `aquamarine`, `citrine`, `onyx`, `peridot`, `mithril_powder`, `gemstone_powder`, `glacite_powder`. Tab completes them.

## Status

The floating island menu is new in 1.1.0. It's been through automated tests in the game on 26.2 and 26.3 with the real mods installed, but not a real session on Hypixel yet.

Everything before that was tested in-game on Hypixel with the Skyblocker modpack for 26.2 (Skyblocker, SkyHanni, Feesh, SkyOcean, SBO) plus Butcher and Odin. The 26.3 version is newer and has only been through automated tests in the game, not a real session on Hypixel. The Mining Tracker's counting was reworked in 1.0.0, and gemstones and blocks are new in 1.3.0 and haven't been checked against a real mining session yet. If a number looks off, `/ofa tracker debug` shows where each count came from, and an issue with that output helps a lot.

Some things to know:

- **Mod updates can break a mod's settings here.** SBO, Odin and Butcher don't have a config API, so One For All reads them through their internals. If one of them changes how it stores settings, its settings go missing until One For All is updated. The rest of the menu keeps working. More > Mods shows it in red with the reason, or look for `[One For All]` lines in `logs/latest.log`, to see why.
- **It writes to other mods' config files.** That's the point, but it's also why the backups exist.
- **Minecraft 26.2 and 26.3**, with a separate download for each. The version is in the file name. On 26.3 you can only use the SkyBlock mods that have been updated to it themselves.

## Is it allowed on Hypixel?

One For All doesn't automate anything or give you information the game doesn't already show you. It changes other mods' settings and counts what's in your chat, inventory, scoreboard and tab list. That said, Hypixel's rules on mods are theirs to decide, and you use mods at your own risk.

## Feature Suggestions
Comment either on here or on Ko-fi if you want any specific feature added and I will add it if possible. 

## Reporting a problem

Open an [issue](../../issues) and include:

- which mods you have and their versions,
- what you did and what happened,
- the `[One For All]` lines from `logs/latest.log`, if there are any.

Please don't report One For All problems to the developers of the mods it reads. This is an unofficial mod, not made by or affiliated with any of them.

## Disclaimer
This mod is fully made by AI, specifically Claude. I know that many people don't like the use of AI, however I do not know Java and I do not know how to make these mods, and I do not have the time to learn to do so. This was supposed to be a mod I kept to myself, but I thought I might as well release it cuz why not. 

## Support

One For All is free and always will be. If it saves you time and you'd like to say thanks, you can fund my Claude subscription on [Ko-fi](https://ko-fi.com/ofaskyblock). It's completely optional and doesn't unlock anything.

## Building

```
./gradlew build -Pmc=26.2
./gradlew build -Pmc=26.3
```

Needs Java 25. The jars end up in `build/libs/`. Each Minecraft version has a file in `versions/` and its own small `Platform` class in `src/mc<version>`; everything else is shared. GitHub Actions builds and tests every push to `main`. When `mod_version` in `gradle.properties` is new, it also publishes a release with a jar for each Minecraft version and that version's notes from `CHANGELOG.md`. `dev-tests/` has the offline test harness and the tool that renders the preview images above (see its README).

## License

MIT. See [LICENSE](LICENSE).

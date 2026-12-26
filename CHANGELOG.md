# Changelog

## 1.3.0

**The Mining Tracker counts blocks and every other ore.** Everything in Hypixel's Mining collections is in now:

- Obsidian, Red Sand, Sand, Glowstone, Mycelium, Netherrack, End Stone, Gravel, Ice, Hard Stone and Cobblestone, plus Flint, Snowballs and Stone.
- Quartz, Copper, Umber, Tungsten, Glacite and Sulphur.
- Goals work for all of them, like `/ofa goal obsidian 50k`. Hide the ones you don't care about under "Shown blocks".

**Fixed for Hypixel's December mining update:**

- Raw Iron and Raw Gold count as Iron and Gold. Ores drop those now if you don't have a Smelting Talisman, and the tracker missed them.
- The box shows up in the Golemforge, which used to be the Gold Mine.
- It also shows up anywhere else you mine, like the Crimson Isle and The End. It was supposed to already, but didn't.

**Search looks at everything now.** It already searched the text on each card, but not the descriptions of the options inside. Now it does both.

- The card shows the line that matched, and which option it belongs to, with your word picked out in gold.
- Opening a result goes straight to the option that matched.
- Whole words come first, so searching "rat" doesn't start with "Duration".

**The Mining Tracker counts gemstones.** All 12 of them: Ruby, Amethyst, Jade, Sapphire, Amber, Topaz, Jasper, Opal, Aquamarine, Citrine, Onyx and Peridot, each with its own rate per hour. Only the ones you've mined show up in the box, and you can hide any of them.

- Counted in Rough ones: a Flawed is 80, a Fine 6,400 and a Flawless 512,000.
- Pristine drops are included. Flawed gems you craft or compact aren't, because the Rough ones they're made of already counted.
- Goals work too, like `/ofa goal ruby 500k`.
- Gems from corpses, Crystal Nucleus bundles and the Metal Detector don't count, because you didn't mine them. Treasure chests do.

**Bazaar fixes, for ores as well.** Instant buys and items handed back from a cancelled sell offer aren't counted as mined. If you claimed two orders in a row, only the last one used to be left out. And if you claim an order for something while you're mining it, what you mined still counts.

## 1.1.0

**A new menu.** Categories are down the left with their own colours, features are cards with a switch, and that's most of what you see.

- **Options pop out as floating islands.** Click a card that has more options and they open on their own island beside the menu. Drag islands around by the top, open several at once, and close them with the X, Esc or "Close all". They stay open when you switch category.
- If two mods have the same feature, its island asks which one should run it.
- Conflicts have their own list at the top of the sidebar when there are any.
- **Undo** in the top bar undoes your last change. The full list of changes, Backups and Donate moved under **More**.
- The mod tabs are gone. To see only one mod's features, use More > Mods.
- More > Change key takes you to the key binds.

**No more cards that are just called "Enabled".** Some SkyHanni pages (Tunnel Maps, Compact Tab List, Damage Indicator, Custom Wardrobe and a few others) used to be split into a card called "Enable" or "Enabled" plus a pile of loose options. Each is one card with the right name now. If you had starred or moved one of those old cards, you'll have to do it again. Your other favourites and moves stay.

## 1.0.5

**Fixed: the Mining Tracker counted ores twice if you use a Personal Compactor.** Since Hypixel's compactor rework, compactors work inside your sacks. The tracker counted the ore when you mined it and then again as an enchanted item when it was compacted, so numbers came out around twice too high. Switching a compactor on for ores you already had counted those as well.

- Also fixed for compactors that put the enchanted item in your inventory because you don't have the enchanted sack. Enchanted items that land in your inventory now show up in the count after about 35 seconds, once the sack message has had time to arrive.
- Supercrafting from your inventory into your sacks no longer counts.
- `/ofa tracker debug` now also says what it left out and why.
- A goal you set before this update keeps the progress it had, including what was counted twice. Start it over with `/ofa goal <item> restart`.

## 1.0.4

**Minecraft 26.3: typing works.** The search box and the boxes for numbers and text didn't get any letters on 26.3. If you play on 26.3, update.

**The menu opens with ] now** instead of Right Shift, because Odin's menu uses Right Shift too. If you've already played with One For All, Minecraft remembers your old key: change it under Options > Controls > Key Binds, or keep using `/ofa`.

## 1.0.3

**If you're on 1.0.1 or 1.0.2, update.** Some of Skyblocker's settings are boxes you type a number in, like the scale of the dungeon map. One For All showed those as sliders with no sensible limits, so dragging one could set a scale to almost 0 or to something absurdly big. They're boxes to type in now, and they only take numbers the mod allows. If something of Skyblocker's went missing or looks huge after you touched one of those sliders, set its scale back to 1.

**Undo puts sliders back exactly.** It used to round to the slider's nearest step, so 100 could come back as 100.4.

## 1.0.2

One For All moved to [github.com/OFASkyblock/one-for-all](https://github.com/OFASkyblock/one-for-all). The links and author name in Mod Menu now point there. Nothing else changed, so if you already have 1.0.1 you don't need to update.

## 1.0.1

**There are two downloads now, one for Minecraft 26.2 and one for 26.3.** Pick the one that matches your game: the version is in the file name (`mc26.2` or `mc26.3`). They have the same features. To take your favourites and goals to a new profile, copy its `config` folder over.

**Fixed: Skyblocker's settings didn't show up.** Its tab said "couldn't read its settings: UnsupportedOperationException" and only had a link to Skyblocker's own menu. Skyblocker's menu has buttons in it, and one button was enough to make One For All give up on the whole mod. Buttons are now links to the mod's own menu, and all the other settings can be changed here. The same goes for any other mod that uses YACL.

If a mod has a single option One For All can't read, only that option turns into a link now, instead of the whole mod.

## 1.0.0

The first full release. One For All is out of beta: it's been used in-game on Hypixel with SkyHanni, Skyblocker, Feesh, SkyOcean, SBO, Butcher and Odin. This version also fixes the Mining Tracker counting things you didn't mine, like your inventory after a warp, dropped items and things from menus.

**Fixed: the Mining Tracker counted your inventory again after changing servers.** When you warp or switch lobbies, Minecraft starts you with an empty inventory and Hypixel fills it back in a moment later. The tracker took the refill as mining, so every warp added everything you were carrying (a stack of Enchanted Emerald is 10,240 emeralds). It now waits 5 seconds after a server change before counting the inventory.

Also no longer counted as mining:
- Items you drop and pick back up within a minute.
- A compactor's change when the game delivers it over two ticks.
- Items that arrive just after you close a menu, such as a Bazaar buy or a trade.
- Picking up your item or material stash.
- Powder refunded by resetting your Heart of the Mountain.

**Fixed: nothing counted from sacks if another mod hid the sack message.** SkyHanni's "Hide Sacks Change" and chat filters that hide "[Sacks]" messages stopped the tracker from seeing them. It now reads them either way.

**New: `/ofa tracker debug`.** Shows every amount the tracker counts in chat, with where it came from (sack, inventory, scoreboard or tab list). Run it again to turn it off. If a count looks wrong, this shows why.

**New: a donate link in the menu.** A small, faint "Donate" next to the Undo and Backups buttons, which goes to Ko-fi. Clicking it asks before opening anything, and it hides on small windows. Donating is optional and doesn't unlock anything.

If you set a goal on an earlier version, restart it with `/ofa goal <item> restart`.

## 0.6.1 (beta)

**Fixed: the Mining Tracker counted sack drops several times.** Hypixel attaches the item list to several pieces of the "[Sacks] +N items" message, and each piece was counted, so anything going into your sacks came out two to four times too high. Goals finished far too early because of it. Each sack message is now read once.

If you set a goal before this version, its progress is inflated. Start it again with `/ofa goal <item> restart`.

Also no longer counted as mining:
- Supercrafting. Turning 16,000 Iron into 100 Enchanted Iron used to count as 16,000 iron mined.
- Items claimed from the Bazaar into your sacks.
- Moving your stash into your sacks.

**Other changes**
- The mod's Mod Menu page has a Ko-fi link.

## 0.6.0 (beta)

**New: mining goals.** Set a goal like "100k Mithril" and the Mining Tracker shows a progress bar, how much is left, and how long it'll take at your current rate. You get a chat message when you reach it.

- Set goals in the menu under Mining > Mining Tracker > Goals, or with `/ofa goal <item> <amount>` (for example `/ofa goal mithril 100k`). Amounts like `25000`, `25,000`, `100k` and `1.5m` work. `/ofa goal` lists them, and `clear` or `restart` instead of an amount removes one or starts it from zero.
- A goal counts what you mine from when you set it. One For All can't see what's already in your sacks.
- Goal progress is saved, so it survives restarts and `/ofa tracker reset`. Changing a goal's amount keeps its progress; mining past a goal still counts, so raising it later carries on from everything you mined.
- An item with a goal always shows in the box, even if you've hidden it or haven't mined any yet.
- The time left uses this session's rate, so it shows once you've been mining that item for 20 seconds or so.

**Other changes**
- The README now has a section for One For All's own features, a commands table and a guide to reporting problems.
- The mod's info (in Mod Menu and the Modrinth app) links to the GitHub page.

## 0.5.0 (beta)

**New: Mining Tracker.** A box on screen that counts what you mine this session, with a rate per hour and a mining timer that pauses when you stop.

- Tracks Mithril, Titanium, Diamond, Gold, Iron, Coal, Lapis, Redstone and Emerald, plus Mithril, Gemstone and Glacite Powder. Only things you've actually mined get a row.
- Enchanted items count as 160 of the base item (Enchanted Diamond Block as 25,600), so a compactor doesn't throw the numbers off.
- Counts what goes into your sacks (from Hypixel's "[Sacks]" message) and what lands in your inventory. Taking items out of your sacks, or putting them in by hand, isn't counted as mining. Neither is anything that changes while a chest, trade or other menu is open.
- Powder is read from the scoreboard, or from the tab list's Powders widget when the scoreboard doesn't show it.
- Shows in the Dwarven Mines, Crystal Hollows, Mineshafts, Gold Mine and Deep Caverns, or anywhere you've mined in the last 10 minutes.
- Its settings are in the hub under Mining > Mining Tracker: on/off, position, size, per-hour rates, the timer, which items to show, and Reset. `/ofa tracker reset` resets it too.
- Counts are for this game session and start from zero after a restart.

## 0.4.0 (beta)

First release, and a beta: it hasn't been tested in-game yet. Back up your `config` folder before trying it. The built-in Backups button does this too.

**Install:** put `oneforall-0.4.0.jar` in your `mods` folder (Minecraft 26.2, Fabric Loader 0.19+, Fabric API). If you have an older `settingshub-*.jar` or `oneforall-0.3.x.jar`, remove it first.

**What's in it**
- One searchable menu for SkyHanni, Skyblocker, Feesh, SkyOcean, SBO, Butcher and Odin settings, sorted into 19 categories.
- One switch per feature. When two mods have the same feature, you pick which one runs it.
- Conflict warnings when a feature is on in two mods at once.
- Favourites, and moving features to a different category (both are saved).
- Undo list and Ctrl+Z for changes made this session.
- Config backups: one made automatically each game, plus one whenever you click. Restores happen on the next start.
- Returns to the hub after you close a mod's own menu.

**Known limits**
- SBO, Odin and Butcher are read through their internals, so an update to one of them can turn its tab red until One For All is updated. The rest of the hub keeps working.
- Built for Minecraft 26.2 only.

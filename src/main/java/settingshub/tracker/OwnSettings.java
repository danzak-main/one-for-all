package settingshub.tracker;

import java.util.List;
import settingshub.core.ModEntry;
import settingshub.core.Setting;

/** One For All's own settings, listed in the hub like any other mod's. */
public final class OwnSettings {
	private OwnSettings() {}

	public static ModEntry entry(String id) {
		ModEntry entry = new ModEntry(id, "One For All");
		entry.source = "built in";
		TrackerConfig c = TrackerConfig.INSTANCE;
		List<String> where = List.of("Mining");
		List<String> group = List.of("Mining Tracker");
		List<String> shown = List.of("Mining Tracker", "Shown items");
		List<String> shownGems = List.of("Mining Tracker", "Shown gemstones");
		List<String> shownBlocks = List.of("Mining Tracker", "Shown blocks");
		String path = "Mining Tracker";

		Setting on = Setting.toggle(entry, "Enabled",
				"Counts the ores, metals, gemstones, powder and blocks like Obsidian and Red Sand you get while mining, with rates per hour, in a box on screen. "
						+ "Enchanted items count as what they're made of, so an Enchanted Diamond is 160. Gemstones are counted in Rough ones: a Flawed is 80, a Fine is 6,400.",
				path, () -> c.enabled, v -> c.enabled = v);
		on.primary = true;
		entry.settings.add(on.place(where, group));
		entry.settings.add(Setting.toggle(entry, "Only in mining areas",
				"Shows the box in the Dwarven Mines, Crystal Hollows, Mineshafts, Golemforge and Deep Caverns, or anywhere else you've mined in the last 10 minutes.",
				path, () -> c.onlyInMiningAreas, v -> c.onlyInMiningAreas = v).place(where, group));
		entry.settings.add(Setting.toggle(entry, "Show per hour", "How much of each you get per hour of mining.",
				path, () -> c.showPerHour, v -> c.showPerHour = v).place(where, group));
		entry.settings.add(Setting.toggle(entry, "Show time", "Time spent mining. It pauses after a minute without anything coming in.",
				path, () -> c.showTime, v -> c.showTime = v).place(where, group));
		entry.settings.add(Setting.slider(entry, "Position across", "0 is the left edge of the screen, 100 the right.",
				path, 0, 100, 1, true, () -> c.x, v -> c.x = v).place(where, group));
		entry.settings.add(Setting.slider(entry, "Position down", "0 is the top of the screen, 100 the bottom.",
				path, 0, 100, 1, true, () -> c.y, v -> c.y = v).place(where, group));
		entry.settings.add(Setting.slider(entry, "Size", "How big the box is drawn.",
				path, 0.5, 2, 0.1, false, () -> c.scale, v -> c.scale = v).place(where, group));
		entry.settings.add(Setting.action(entry, "Reset counts", "Starts the counts and the timer from zero.",
				path, "Reset", MiningTracker.INSTANCE::reset).place(where, group));
		for (MiningTracker.Resource r : MiningTracker.Resource.values()) {
			entry.settings.add(Setting.toggle(entry, r.label, "Show " + r.label + " in the box once you've mined some. It always shows while it has a goal.",
					path, () -> !c.hidden.contains(r), v -> {
						if (v) c.hidden.remove(r);
						else c.hidden.add(r);
					}).place(where, r.gemstone ? shownGems : r.block ? shownBlocks : shown));
		}
		List<String> goals = List.of("Mining Tracker", "Goals");
		List<String> blockGoals = List.of("Mining Tracker", "Block goals");
		List<String> gemGoals = List.of("Mining Tracker", "Gemstone goals");
		for (MiningTracker.Resource r : MiningTracker.Resource.values()) {
			entry.settings.add(Setting.text(entry, r.label + " goal",
					"How much " + r.label + (r.gemstone ? ", in Rough gemstones," : "") + " to mine, like 100k, 1.5m or 25,000. The box shows how much is left and, "
							+ "at your current rate, how long it'll take. Counts from when you set it; changing the amount keeps "
							+ "the progress, clearing the box removes the goal. Also: /ofa goal " + Goals.commandName(r) + " <amount>",
					path, () -> c.goals.has(r) ? Goals.plain(c.goals.target(r)) : "", text -> {
						long amount = Goals.parse(text);
						if (amount < 0) return false;
						c.goals.set(r, amount);
						return true;
					}).place(where, r.gemstone ? gemGoals : r.block ? blockGoals : goals));
		}
		entry.setSaver(c::save);
		return entry;
	}
}

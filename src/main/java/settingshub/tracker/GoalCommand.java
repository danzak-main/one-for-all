package settingshub.tracker;

import java.util.List;
import settingshub.tracker.MiningTracker.Resource;

/** What "/ofa goal ..." does and says back, without Minecraft so it can be tested. */
public final class GoalCommand {
	private static final String TAG = "§6[One For All]§r ";

	private GoalCommand() {}

	/** "/ofa goal": the goals that are set. */
	public static String list(TrackerConfig c, MiningTracker t) {
		List<Resource> set = c.goals.set();
		if (set.isEmpty()) return TAG + "No goals set. Try §e/ofa goal mithril 100k§r.";
		StringBuilder out = new StringBuilder(TAG + "Goals:");
		for (Resource r : set) {
			out.append("\n §7-§r ").append(r.label).append(": ")
					.append(Goals.plain(c.goals.progress(r))).append(" / ").append(Goals.plain(c.goals.target(r)))
					.append(" §7(").append(TrackerHud.goalLine(t, c.goals, r)).append(")§r");
		}
		return out.toString();
	}

	/** "/ofa goal <item> <amount | clear | restart>". */
	public static String run(TrackerConfig c, MiningTracker t, String item, String amount) {
		Resource r = Goals.resource(item);
		if (r == null) return TAG + "§cNo item called \"" + item + "\".§r Type §e/ofa goal §rand press Tab to see them all.";
		String a = amount == null ? "" : amount.trim().toLowerCase(java.util.Locale.ROOT);
		switch (a) {
			case "clear", "off", "none", "remove" -> {
				if (!c.goals.has(r)) return TAG + "There's no " + r.label + " goal.";
				c.goals.clear(r);
				c.save();
				return TAG + "Cleared the " + r.label + " goal.";
			}
			case "restart", "reset" -> {
				if (!c.goals.has(r)) return TAG + "There's no " + r.label + " goal.";
				c.goals.restart(r);
				c.save();
				return TAG + r.label + " goal starts from zero again.";
			}
			default -> {
			}
		}
		long n = Goals.parse(a);
		if (n <= 0) return TAG + "§c\"" + amount + "\" isn't an amount.§r Use something like 100k, 1.5m or 25000, or \"clear\".";
		boolean had = c.goals.has(r);
		c.goals.set(r, n);
		c.save();
		String msg = TAG + "Goal: §a" + Goals.plain(n) + " " + r.label + "§r";
		if (had) return msg + " (kept your progress: " + Goals.plain(c.goals.progress(r)) + ").";
		return msg + ". Counting from now.";
	}
}

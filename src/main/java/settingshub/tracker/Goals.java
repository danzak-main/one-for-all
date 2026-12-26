package settingshub.tracker;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import settingshub.tracker.MiningTracker.Resource;

/**
 * Mining goals: "mine 100k Mithril". A goal counts what you mine from when you set it (the
 * tracker can't see what's already in your sacks), and its progress is kept across restarts and
 * tracker resets. Changing the amount of a goal keeps its progress; clearing it throws it away.
 * No Minecraft in here.
 */
public final class Goals {
	/** Bigger than anyone will type, small enough that sums can't overflow. */
	static final long MAX = 1_000_000_000_000L;

	private final EnumMap<Resource, Long> target = new EnumMap<>(Resource.class);
	private final EnumMap<Resource, Long> progress = new EnumMap<>(Resource.class);
	private final List<Resource> reached = new ArrayList<>();
	private boolean dirty;

	/** Sets a goal, or clears it when {@code amount <= 0}. */
	public void set(Resource r, long amount) {
		if (amount <= 0) {
			clear(r);
			return;
		}
		amount = Math.min(amount, MAX);
		if (!target.containsKey(r)) progress.put(r, 0L);
		target.put(r, amount);
		reached.remove(r);
		dirty = true;
	}

	public void clear(Resource r) {
		if (target.remove(r) != null) dirty = true;
		progress.remove(r);
		reached.remove(r);
	}

	/** Starts a goal's progress from zero again. */
	public void restart(Resource r) {
		if (!target.containsKey(r)) return;
		progress.put(r, 0L);
		reached.remove(r);
		dirty = true;
	}

	/** Something was mined. */
	public void add(Resource r, long amount) {
		Long goal = target.get(r);
		if (goal == null || amount <= 0) return;
		// Keeps counting past the goal, so raising it later carries on from everything mined
		long before = progress.getOrDefault(r, 0L);
		long after = Math.min(before + amount, MAX);
		progress.put(r, after);
		if (before < goal && after >= goal) reached.add(r);
		dirty = true;
	}

	public boolean has(Resource r) {
		return target.containsKey(r);
	}

	public long target(Resource r) {
		return target.getOrDefault(r, 0L);
	}

	public long progress(Resource r) {
		return progress.getOrDefault(r, 0L);
	}

	public long left(Resource r) {
		return Math.max(0, target(r) - progress(r));
	}

	public boolean done(Resource r) {
		return has(r) && left(r) == 0;
	}

	/** 0 to 1. */
	public double fraction(Resource r) {
		long t = target(r);
		return t <= 0 ? 0 : Math.min(1, progress(r) / (double) t);
	}

	/** How long the rest takes at {@code perHour}, in ms; -1 when there's no rate to go on. */
	public static long eta(long left, double perHour) {
		if (left <= 0) return 0;
		if (!(perHour > 0)) return -1;
		return (long) Math.ceil(left / perHour * 3_600_000.0);
	}

	/** Goals that were reached since the last call, oldest first. */
	public List<Resource> pollReached() {
		List<Resource> out = List.copyOf(reached);
		reached.clear();
		return out;
	}

	/** The goals that are set, in display order. */
	public List<Resource> set() {
		return List.copyOf(target.keySet());
	}

	/** Whether anything changed since the last {@link #saved()}. */
	public boolean dirty() {
		return dirty;
	}

	public void saved() {
		dirty = false;
	}

	/** Loads one goal as saved, without marking it changed or announcing it. */
	void restore(Resource r, long amount, long done) {
		if (amount <= 0) return;
		target.put(r, Math.min(amount, MAX));
		progress.put(r, Math.max(0, Math.min(done, MAX)));
	}

	void clearAll() {
		target.clear();
		progress.clear();
		reached.clear();
	}

	// ---- text ---------------------------------------------------------------------------------

	/**
	 * "100000", "100,000", "100k", "1.5m", "2b". Returns 0 for empty text (no goal), -1 for
	 * anything that isn't an amount.
	 */
	public static long parse(String text) {
		if (text == null) return 0;
		String s = text.trim().toLowerCase(Locale.ROOT).replace(",", "").replace("_", "").replace(" ", "");
		if (s.isEmpty()) return 0;
		double mult = 1;
		char last = s.charAt(s.length() - 1);
		if (last == 'k' || last == 'm' || last == 'b') {
			mult = last == 'k' ? 1e3 : last == 'm' ? 1e6 : 1e9;
			s = s.substring(0, s.length() - 1);
		}
		if (!s.matches("\\d+(\\.\\d+)?|\\.\\d+")) return -1;
		double v = Double.parseDouble(s) * mult;
		if (v > MAX) return -1;
		return Math.round(v);
	}

	/** An amount with commas, as typed back into the settings box. */
	public static String plain(long n) {
		return String.format(Locale.ROOT, "%,d", n);
	}

	/** "3m", "1h 12m", "2d 5h", or "<1m". */
	public static String eta(long ms) {
		if (ms < 60_000) return "<1m";
		long m = ms / 60_000;
		if (m < 60) return m + "m";
		long h = m / 60;
		if (h < 24) return h + "h " + (m % 60) + "m";
		return (h / 24) + "d " + (h % 24) + "h";
	}

	/** Matches "mithril", "mithril_powder", "Mithril Powder", "gemstone-powder" and so on. */
	public static Resource resource(String name) {
		if (name == null) return null;
		String n = name.trim().toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
		for (Resource r : Resource.values()) {
			if (r.name().toLowerCase(Locale.ROOT).equals(n) || r.label.toLowerCase(Locale.ROOT).replace(' ', '_').equals(n)) return r;
		}
		return null;
	}

	/** What to type for it in "/ofa goal". */
	public static String commandName(Resource r) {
		return r == Resource.SNOW ? "snowball" : r.name().toLowerCase(Locale.ROOT);
	}

	public static List<String> names() {
		List<String> out = new ArrayList<>();
		for (Resource r : Resource.values()) out.add(commandName(r));
		return out;
	}
}

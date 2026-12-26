package settingshub.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * One setting of one mod, as the hub shows it. Adapters build these with lambdas that read and
 * write the real setting inside the other mod, so the hub never holds a copy of the value: what
 * you see is read live from the mod every frame.
 */
public final class Setting {
	public enum Kind {
		/** On/off. */
		TOGGLE,
		/** A fixed list of choices, stepped through with clicks. */
		CYCLE,
		/** A number in a range. */
		SLIDER,
		/** Free text, or a number without a known range. */
		TEXT,
		/** A button that runs something in the mod. */
		ACTION,
		/** Something the hub can't edit (colours, keybinds, lists, position editors): opens the mod's own menu. */
		LINK
	}

	public final ModEntry mod;
	public final Kind kind;
	public final String name;
	public final String description;
	/** Where it sits inside the mod's own menu, like "Dungeons > Croesus". Can be empty. */
	public final String path;
	final String searchText;

	private BooleanSupplier boolGet;
	private Consumer<Boolean> boolSet;
	private Supplier<String> label;
	private IntConsumer cycler;
	private DoubleSupplier numberGet;
	private DoubleConsumer numberSet;
	private Supplier<String> textGet;
	private Predicate<String> textSet;
	private Runnable action;

	public double min;
	public double max;
	public double step;
	public boolean integer;
	public String actionLabel = "Run";

	/**
	 * The part of {@link #path} that is the mod's own menu structure (categories, pages), like
	 * ["Mining", "HotM"]. Features are sorted into the hub's topics partly from this.
	 */
	public List<String> category = List.of();
	/**
	 * The part of {@link #path} that groups one feature's options (SkyHanni accordions, YACL groups,
	 * Odin modules), like ["Powder Tracker"]. Empty for a setting that stands on its own.
	 */
	public List<String> group = List.of();
	/** The mod says this is a feature's main on/off switch (SkyHanni's @FeatureToggle, an Odin module). */
	public boolean primary;
	/** The setting this one is an option of, when the mod says so (SBO's requirements). */
	public Setting parent;

	/** Set when the mod itself has this setting locked (unavailable in YACL, blocked in SkyHanni). */
	public boolean readOnly;
	/** The description is a stand-in because the mod has none, so searching shouldn't look at it. */
	public boolean placeholder;
	/** The last thing that went wrong on this row, shown in its tooltip. */
	public String error;

	private Setting(ModEntry mod, Kind kind, String name, String description, String path) {
		this.mod = mod;
		this.kind = kind;
		this.name = clean(name);
		this.description = clean(description);
		this.path = clean(path);
		this.searchText = (this.name + "\n" + this.path + "\n" + mod.name + "\n" + this.description).toLowerCase(Locale.ROOT);
		// Until an adapter says otherwise, the whole path is menu structure
		this.category = clean(Arrays.asList(this.path.split(" > ")));
	}

	/** Says which part of the path is menu structure and which is a feature's group of options. */
	public Setting place(List<String> category, List<String> group) {
		this.category = clean(category);
		this.group = clean(group);
		return this;
	}

	private static List<String> clean(List<String> parts) {
		List<String> out = new ArrayList<>();
		if (parts != null) {
			for (String part : parts) {
				String text = clean(part);
				if (!text.isEmpty()) out.add(text);
			}
		}
		return List.copyOf(out);
	}

	/** Strips Minecraft colour codes, which some mods put in names and descriptions. */
	public static String clean(String text) {
		if (text == null) return "";
		return text.replaceAll("§.", "").trim();
	}

	public static Setting toggle(ModEntry mod, String name, String description, String path,
								 BooleanSupplier get, Consumer<Boolean> set) {
		Setting setting = new Setting(mod, Kind.TOGGLE, name, description, path);
		setting.boolGet = get;
		setting.boolSet = set;
		return setting;
	}

	/** @param cycle called with +1 for the next choice and -1 for the previous one */
	public static Setting cycle(ModEntry mod, String name, String description, String path,
								Supplier<String> label, IntConsumer cycle) {
		Setting setting = new Setting(mod, Kind.CYCLE, name, description, path);
		setting.label = label;
		setting.cycler = cycle;
		return setting;
	}

	public static Setting slider(ModEntry mod, String name, String description, String path,
								 double min, double max, double step, boolean integer,
								 DoubleSupplier get, DoubleConsumer set) {
		Setting setting = new Setting(mod, Kind.SLIDER, name, description, path);
		setting.min = min;
		setting.max = max;
		setting.step = step > 0 ? step : (integer ? 1 : (max - min) / 100.0);
		setting.integer = integer;
		setting.numberGet = get;
		setting.numberSet = set;
		return setting;
	}

	/** @param set returns false when the mod refuses the text (out of range, not a number...) */
	public static Setting text(ModEntry mod, String name, String description, String path,
							   Supplier<String> get, Predicate<String> set) {
		Setting setting = new Setting(mod, Kind.TEXT, name, description, path);
		setting.textGet = get;
		setting.textSet = set;
		return setting;
	}

	public static Setting action(ModEntry mod, String name, String description, String path,
								 String buttonLabel, Runnable run) {
		Setting setting = new Setting(mod, Kind.ACTION, name, description, path);
		if (buttonLabel != null && !buttonLabel.isBlank()) setting.actionLabel = clean(buttonLabel);
		setting.action = run;
		return setting;
	}

	/** @param value what to show as the current value, can return "" */
	public static Setting link(ModEntry mod, String name, String description, String path, Supplier<String> value) {
		Setting setting = new Setting(mod, Kind.LINK, name, description, path);
		setting.label = value;
		return setting;
	}

	// ---- reading -------------------------------------------------------------------------

	public boolean getBoolean() {
		return read(() -> boolGet.getAsBoolean(), false);
	}

	public double getNumber() {
		return read(() -> numberGet.getAsDouble(), Double.NaN);
	}

	public String getText() {
		return read(() -> {
			String value = textGet.get();
			return value == null ? "" : value;
		}, "");
	}

	/** The current value as text, for every kind. */
	public String display() {
		return switch (kind) {
			case TOGGLE -> getBoolean() ? "ON" : "OFF";
			case CYCLE, LINK -> clean(read(() -> {
				String value = label == null ? "" : label.get();
				return value == null ? "" : value;
			}, "?"));
			case SLIDER -> formatNumber(getNumber());
			case TEXT -> getText();
			case ACTION -> actionLabel;
		};
	}

	public String formatNumber(double value) {
		if (Double.isNaN(value)) return "?";
		if (integer || value == Math.rint(value) && Math.abs(value) < 1e9) return Long.toString(Math.round(value));
		String text = String.format(Locale.ROOT, "%.2f", value);
		return text.replaceAll("0+$", "").replaceAll("\\.$", "");
	}

	// ---- writing -------------------------------------------------------------------------

	public void setBoolean(boolean value) {
		boolean before = getBoolean();
		if (write(() -> boolSet.accept(value)) && before != value) {
			History.record(this, before, value, before ? "ON" : "OFF", value ? "ON" : "OFF", 0);
		}
	}

	public void toggle() {
		setBoolean(!getBoolean());
	}

	public void cycle(int direction) {
		String before = display();
		if (write(() -> cycler.accept(direction))) History.record(this, null, null, before, display(), direction);
	}

	public void setNumber(double value) {
		double clamped = Math.max(min, Math.min(max, value));
		if (step > 0) clamped = min + Math.round((clamped - min) / step) * step;
		if (integer) clamped = Math.round(clamped);
		double finalValue = Math.max(min, Math.min(max, clamped));
		double before = getNumber();
		if (write(() -> numberSet.accept(finalValue)) && before != finalValue) {
			History.record(this, before, finalValue, formatNumber(before), formatNumber(finalValue), 0);
		}
	}

	/** Undo: writes a value the setting had before as it was, without snapping it to the slider's steps. */
	void restoreNumber(double value) {
		write(() -> numberSet.accept(value));
	}

	/** @return false when the mod refused the text */
	public boolean setText(String value) {
		boolean[] accepted = {false};
		String before = getText();
		write(() -> accepted[0] = textSet.test(value));
		if (accepted[0] && !before.equals(value)) History.record(this, before, value, before, value, 0);
		if (!accepted[0] && error == null) error = "Not accepted: \"" + value + "\"";
		return accepted[0];
	}

	public void runAction() {
		write(action);
	}

	String searchableDescription() {
		return placeholder ? "" : description;
	}

	public boolean matches(String[] terms) {
		for (String term : terms) {
			if (!searchText.contains(term)) return false;
		}
		return true;
	}

	/** Lower is a better match: name hits first, then path, then description. */
	public int rank(String query, String[] terms) {
		String lowerName = name.toLowerCase(Locale.ROOT);
		if (query.isEmpty()) return 3;
		if (lowerName.equals(query)) return 0;
		if (lowerName.startsWith(query)) return 1;
		boolean allInName = true;
		for (String term : terms) {
			if (!lowerName.contains(term)) {
				allInName = false;
				break;
			}
		}
		if (allInName) return 2;
		if (path.toLowerCase(Locale.ROOT).contains(terms[0])) return 3;
		return 4;
	}

	private <T> T read(Supplier<T> reader, T fallback) {
		try {
			return reader.get();
		} catch (Throwable t) {
			if (error == null) {
				error = "Couldn't read: " + describe(t);
				Hub.LOG.warn("[One For All] couldn't read {} / {}", mod.name, name, t);
			}
			return fallback;
		}
	}

	/** @return whether the mod took the change */
	private boolean write(Runnable writer) {
		if (readOnly) return false;
		try {
			writer.run();
			error = null;
			mod.markDirty();
			return true;
		} catch (Throwable t) {
			error = "Couldn't change: " + describe(t);
			Hub.LOG.warn("[One For All] couldn't change {} / {}", mod.name, name, t);
			return false;
		}
	}

	/** Names this setting the same way after the mods are read again. */
	String key() {
		return mod.id + "|" + String.join(">", category) + "|" + String.join(">", group) + "|" + name + "|" + kind;
	}

	static String describe(Throwable t) {
		String message = t.getMessage();
		return t.getClass().getSimpleName() + (message == null ? "" : ": " + message);
	}
}

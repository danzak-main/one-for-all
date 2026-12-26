package settingshub.core;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * One mod's version of a feature: its main switch if it has one, and the options that belong to
 * it. The hub shows a {@link Feature}, which holds one of these per mod that has the feature.
 */
public final class Impl {
	public final ModEntry mod;
	public final String title;
	/** The feature's on/off switch, null when it has none (a group of options, or a lone setting). */
	public final Setting toggle;
	/** A lone setting shown with its own control on the row, when there is no switch. */
	public final Setting single;
	/** Everything else that belongs to the feature, in the mod's order. */
	public final List<Setting> options = new ArrayList<>();
	/** For options inside a sub-section of the feature, that section's name ("Tracker Settings"). */
	public final Map<Setting, String> sections = new IdentityHashMap<>();
	public final List<String> category;
	public final List<String> group;
	public String description;
	public Topics.Place place;

	public Impl(ModEntry mod, String title, Setting toggle, Setting single, List<String> category, List<String> group) {
		this.mod = mod;
		this.title = title;
		this.toggle = toggle;
		this.single = single;
		this.category = List.copyOf(category);
		this.group = List.copyOf(group);
		Setting main = toggle != null ? toggle : single;
		this.description = main == null ? "" : main.description;
	}

	public boolean isOn() {
		return toggle != null && toggle.getBoolean();
	}

	/** Where it is in the mod's own menu, like "Mining > Powder Tracker". */
	public String where() {
		List<String> parts = new ArrayList<>(category);
		parts.addAll(group);
		return String.join(" > ", parts);
	}

	/** Every setting it has, main one first. */
	public List<Setting> settings() {
		List<Setting> all = new ArrayList<>();
		if (toggle != null) all.add(toggle);
		if (single != null) all.add(single);
		all.addAll(options);
		return all;
	}

	String searchText() {
		StringBuilder text = new StringBuilder(title).append('\n').append(searchableDescription()).append('\n').append(where())
				.append('\n').append(mod.name);
		for (Setting option : options) text.append('\n').append(option.name).append('\n').append(option.searchableDescription());
		return text.toString().toLowerCase(Locale.ROOT);
	}

	/** Its description, or nothing when that's a stand-in One For All wrote itself. */
	String searchableDescription() {
		for (Setting s : settings()) if (s.placeholder && s.description.equals(description)) return "";
		return description;
	}

	@Override
	public String toString() {
		return mod.name + ": " + title;
	}
}

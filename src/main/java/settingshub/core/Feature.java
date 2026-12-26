package settingshub.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One row in the hub: a feature with one button. When several mods have the same feature it holds
 * each mod's version, and turning it on asks which mod should run it.
 */
public final class Feature {
	public final String title;
	public final List<Impl> impls;
	/** Where the hub shows it: where it was sorted to, or where you moved it. */
	public Topics.Place place;
	/** Where it was sorted to automatically. */
	public final Topics.Place autoPlace;
	private final String searchText;

	public Feature(String title, List<Impl> impls, Topics.Place place) {
		this.title = title;
		this.impls = List.copyOf(impls);
		this.place = place;
		this.autoPlace = place;
		StringBuilder text = new StringBuilder(title.toLowerCase(Locale.ROOT));
		for (Impl impl : impls) text.append('\n').append(impl.searchText());
		this.searchText = text.toString();
	}

	public boolean merged() {
		return impls.size() > 1;
	}

	/** Whether the row has an on/off switch. Merged features always do. */
	public boolean hasToggle() {
		return impls.get(0).toggle != null;
	}

	/** A lone setting with its own control, for rows without a switch. */
	public Setting single() {
		return impls.get(0).single;
	}

	public boolean hasOptions() {
		for (Impl impl : impls) {
			if (!impl.options.isEmpty()) return true;
		}
		return merged();
	}

	public boolean isOn() {
		for (Impl impl : impls) {
			if (impl.isOn()) return true;
		}
		return false;
	}

	/** The mods that have it switched on right now. Normally one; more if they were on before the hub. */
	public List<Impl> active() {
		List<Impl> out = new ArrayList<>();
		for (Impl impl : impls) {
			if (impl.isOn()) out.add(impl);
		}
		return out;
	}

	/** Runs the feature with this mod's version and switches the others off. */
	public void use(Impl chosen) {
		History.begin();
		try {
			for (Impl impl : impls) {
				if (impl != chosen && impl.toggle != null && impl.isOn()) impl.toggle.setBoolean(false);
			}
			if (chosen.toggle != null && !chosen.isOn()) chosen.toggle.setBoolean(true);
		} finally {
			History.end();
		}
	}

	public void turnOff() {
		History.begin();
		try {
			for (Impl impl : impls) {
				if (impl.toggle != null && impl.isOn()) impl.toggle.setBoolean(false);
			}
		} finally {
			History.end();
		}
	}

	/** Switched on in more than one mod at the same time. */
	public boolean conflicting() {
		return merged() && active().size() > 1;
	}

	/** Single-mod features: flips the switch. */
	public void toggle() {
		Impl impl = impls.get(0);
		if (impl.toggle != null) impl.toggle.toggle();
	}

	/** The version to show first: the one that's on, else the first. */
	public Impl main() {
		for (Impl impl : impls) {
			if (impl.isOn()) return impl;
		}
		return impls.get(0);
	}

	public String description() {
		Impl main = main();
		if (!main.description.isEmpty()) return main.description;
		for (Impl impl : impls) {
			if (!impl.description.isEmpty()) return impl.description;
		}
		return "";
	}

	public String icon() {
		return place.sub().icon;
	}

	public boolean hasMod(ModEntry mod) {
		for (Impl impl : impls) {
			if (impl.mod == mod) return true;
		}
		return false;
	}

	public boolean matches(String[] terms) {
		for (String term : terms) {
			if (!searchText.contains(term)) return false;
		}
		return true;
	}

	@Override
	public String toString() {
		return title + " " + impls;
	}
}

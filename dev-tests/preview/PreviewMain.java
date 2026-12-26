import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import settingshub.core.Feature;
import settingshub.core.Impl;
import settingshub.core.Library;
import settingshub.core.ModEntry;
import settingshub.core.Setting;
import settingshub.core.Topic;
import settingshub.core.Topics;
import settingshub.ui.HubView;

/** Renders the hub with real setting lists (from the mods' source) to PNGs. */
public final class PreviewMain {
	static final Map<Setting, boolean[]> bools = new HashMap<>();

	public static void main(String[] args) throws Exception {
		ZipFile jar = new ZipFile(args[0]);
		Path tsv = Path.of(args[1]);
		File outDir = new File(args[2]);
		outDir.mkdirs();

		ModEntry skyhanni = new ModEntry("skyhanni", "SkyHanni");
		ModEntry odin = new ModEntry("odin", "Odin");
		ModEntry skyblocker = new ModEntry("skyblocker", "Skyblocker");
		ModEntry sbo = new ModEntry("sbo", "SBO");
		ModEntry butcher = new ModEntry("butcher", "Butcher");
		Map<String, ModEntry> byId = Map.of("skyhanni", skyhanni, "odin", odin);

		int n = 0;
		for (String line : Files.readAllLines(tsv)) {
			String[] f = line.split("\t", -1);
			ModEntry mod = byId.get(f[0]);
			List<String> cat = f[1].isEmpty() ? List.of() : Arrays.asList(f[1].split("\\|"));
			List<String> grp = f[2].isEmpty() ? List.of() : Arrays.asList(f[2].split("\\|"));
			String path = String.join(" > ", concat(cat, grp));
			Setting s = make(mod, f[3], f[4], path, f[5], n++);
			s.place(cat, grp);
			s.primary = f[6].equals("1");
			mod.settings.add(s);
		}

		// Skyblocker: a hand-picked part of its real menu (names from its language file)
		sb(skyblocker, "Mining", "Crystal Hollows", "Powder Mining Tracker", "Tracks the treasure chest rewards you get from powder mining.", false);
		sb(skyblocker, "Mining", "Crystal Hollows", "Metal Detector Helper", "Helper for the metal detector puzzle in the Mines of Divan.", false);
		sb(skyblocker, "Mining", "Crystal Hollows", "Treasure Chest Highlighter", "Highlight found treasure chests and lock pick locations.", true);
		sb(skyblocker, "Mining", "Crystal Hollows", "Nucleus Waypoints", "Show waypoints to the Nucleus in the Crystal Hollows.", true);
		Setting mode = Setting.cycle(skyblocker, "Enable Commission Waypoints", "Off, Dwarven, Glacite or Both.", "Mining > Commission Waypoints",
				cycler(new String[] {"Off", "Dwarven", "Glacite", "Both"}, 3), d -> {});
		mode.place(List.of("Mining"), List.of("Commission Waypoints"));
		skyblocker.settings.add(mode);
		sb(skyblocker, "Mining", "Commission Waypoints", "Hide on Pigeon", "If you have Royal Pigeon in your inventory, emissary locations are hidden.", true);
		sb(skyblocker, "Mining", "Commission Waypoints", "Show Emissary", "When a commission in the dwarven mines is finished show emissary waypoints.", true);
		sb(skyblocker, "Mining", "Dwarven Mines", "Solve Fetchur", "", true);
		sb(skyblocker, "Mining", "Dwarven Mines", "Solve Puzzler Puzzle", "", true);
		sb(skyblocker, "Mining", "", "Highlights Completed Commissions", "", true);
		sb(skyblocker, "Dungeons", "", "Croesus Helper", "Gray out chests that have already been opened.", true);
		sb(skyblocker, "Dungeons", "", "Door Highlight", "Highlights wither and blood doors.", false);
		sb(skyblocker, "Dungeons", "", "Spirit Leap Overlay", "A bigger, clearer Spirit Leap menu.", true);
		sb(skyblocker, "Dungeons", "", "Terminal Solvers (F7/M7)", "Solves the Floor 7 terminals.", false);
		sb(skyblocker, "Dungeons", "", "Blood Camp Helper", "", false);
		sb(skyblocker, "Dungeons", "", "Fancy Party Finder", "", true);
		sb(skyblocker, "Dungeons", "", "Starred Mob Glow", "", true);

		// SBO: Burrows > Guesses, with its real dependencies
		Setting arrow = sbo(sbo, "Arrow Guess", "Guesses the burrow location from the arrow direction after digging a burrow.", null, true);
		sboLink(sbo, "Closest Color", "Pick a color for closest guess.", arrow);
		Setting sub = sbo(sbo, "Arrow Sub Guesses", "Shows the other blocks the arrow guess could point at as grey waypoints.", arrow, false);
		sbo(sbo, "Text", "Shows text on the sub guesses.", sub, false);
		Setting spade = sbo(sbo, "Spade Guess", "Guesses the burrow from the Ancestral Spade's particles.", null, true);
		sbo(sbo, "Find Max Chains", "Looks for the longest burrow chains.", spade, true);
		sbo(sbo, "Burrow Detection", "Detects burrows near you.", null, true);
		sbo(sbo, "Highlight Rare Mobs", "Highlights Inquisitors, Manticores, King Minos and Sphinxes.", null, true);
		sbo(sbo, "Share Mobs", "Sends rare mob locations to your party.", null, true);

		// Butcher: one group per cutscene, named as its own menu names them
		butcher(butcher, "Scatha - The Cleaver", "Every Scatha kill: a pet, gemstones or Dwarven O's", true);
		butcher(butcher, "Vanguard Corpses - The Thaw", "Every Vanguard corpse you open, then its profit", true);
		butcher(butcher, "Crystal Nucleus - The Vault", "Every loot bundle; Alloy, Jade Dye and Quick Claw get their own", true);
		butcher(butcher, "Diana - The Chopping Block", "All twelve creatures, each with its own animation", true);
		butcher(butcher, "Floor VII - Necron's Chest", "The Handle, the scrolls, the Dark Claymore, the Necron Dye", true);

		Library lib = Library.build(List.of(butcher, odin, sbo, skyblocker, skyhanni, settingshub.tracker.OwnSettings.entry("oneforall")));
		System.out.println(lib.features.size() + " features");
		for (Topic t : Topics.ALL) System.out.println("  " + t.name + ": " + lib.count(t, null, null));
		long merged = lib.features.stream().filter(Feature::merged).count();
		System.out.println("merged: " + merged);
		lib.features.stream().filter(Feature::merged).forEach(f -> System.out.println("   " + f));

		HubView view = new HubView(new HubView.Host() {
			public Library library() { return lib; }
			public void openInMod(Impl impl) {}
			public String version() { return args.length > 3 ? args[3] : "1.1.0"; }
		});

		int w = 640, h = 360;
		Feature powder = find(lib, "Powder Tracker");
		Feature metal = find(lib, "Metal Detector Solver");
		Feature chests = find(lib, "Powder Chest Timer");
		Feature damage = find(lib, "Damage Indicator");

		// ---- the pictures in the README ----
		view.select(Topics.MINING, null);
		shot(jar, view, w, h, -50, -50, new File(outDir, "1-mining.png"));

		view.open(chests);
		shot(jar, view, w, h, 520, 150, new File(outDir, "2-island.png"));
		view.closeIslands();

		view.open(powder);
		shot(jar, view, w, h, -50, -50, new File(outDir, "3-pick-a-mod.png"));
		view.closeIslands();

		view.select(Topics.COMBAT, null);
		view.open(damage);
		shot(jar, view, w, h, -50, -50, new File(outDir, "check-one-of-two.png"));
		view.open(find(lib, "Cold Overlay"));
		shot(jar, view, w, h, -50, -50, new File(outDir, "4-two-islands.png"));
		view.closeIslands();

		view.setSearch("waypoint");
		shot(jar, view, w, h, -50, -50, new File(outDir, "5-search.png"));
		for (String q : new String[] {"lobby", "rat", "coins"}) {
			view.setSearch(q);
			if (q.equals("coins")) view.open(find(lib, "Money per Hour"));
			shot(jar, view, w, h, -50, -50, new File(outDir, "check-search-" + q + ".png"));
			view.closeIslands();
		}
		view.setSearch("");

		// ---- everything else, at the sizes people really have ----
		Path cfg = Files.createTempDirectory("ofa-cfg");
		Files.createDirectories(cfg.resolve("skyhanni"));
		Files.writeString(cfg.resolve("skyhanni/config.json"), "{}");
		Files.writeString(cfg.resolve("odin.json"), "{}");
		settingshub.core.Backups.init(cfg);
		settingshub.core.Backups.create(List.of("skyhanni", "odin"), true);
		settingshub.core.Backups.create(List.of("skyhanni", "odin"), false);
		settingshub.core.Prefs.setFavourite(powder, true);
		settingshub.core.Prefs.setFavourite(find(lib, "Scatha - The Cleaver"), true);
		for (Impl impl : metal.impls) if (impl.toggle != null) impl.toggle.setBoolean(true);
		powder.toggle();
		for (Feature f : lib.features) if (f.single() != null && f.single().kind == Setting.Kind.SLIDER) { f.single().setNumber(f.single().max); break; }

		int[][] sizes = {{640, 360}, {480, 270}, {427, 240}, {960, 540}, {320, 240}};
		for (int[] size : sizes) {
			int sw = size[0], sh = size[1];
			String at = "-" + sw + "x" + sh + ".png";
			view.select(Topics.MINING, null);
			shot(jar, view, sw, sh, sw / 2 + 40, sh / 2, new File(outDir, "check-window" + at));
			view.open(chests);
			shot(jar, view, sw, sh, -50, -50, new File(outDir, "check-island" + at));
			view.open(metal);
			shot(jar, view, sw, sh, -50, -50, new File(outDir, "check-islands" + at));
			view.closeIslands();
			view.select(HubView.Special.FAVOURITES);
			view.show(HubView.Popup.MORE);
			shot(jar, view, sw, sh, -50, -50, new File(outDir, "check-more" + at));
			view.escape();
			for (HubView.Popup popup : new HubView.Popup[] {HubView.Popup.MODS, HubView.Popup.CHANGES, HubView.Popup.BACKUPS}) {
				view.show(popup);
				shot(jar, view, sw, sh, -50, -50, new File(outDir, "check-" + popup.name().toLowerCase() + at));
				view.escape();
			}
			view.move(metal);
			shot(jar, view, sw, sh, -50, -50, new File(outDir, "check-move" + at));
			view.escape();
		}
		view.select(HubView.Special.CONFLICTS);
		view.menu(metal, 300, 130);
		shot(jar, view, w, h, 320, 160, new File(outDir, "check-right-click.png"));
		view.escape();
		view.select(Topics.INTERFACE, null);
		shot(jar, view, w, h, -50, -50, new File(outDir, "check-interface.png"));
		view.select(Topics.WORLD, null);
		view.filter(odin);
		shot(jar, view, w, h, -50, -50, new File(outDir, "check-one-mod.png"));
		view.filter(null);
		view.select(Topics.DUNGEONS, null);
		shot(jar, view, w, h, -50, -50, new File(outDir, "check-dungeons.png"));
	}

	static Feature find(Library lib, String title) {
		for (Feature f : lib.features) if (f.title.equals(title)) return f;
		throw new IllegalStateException("no feature " + title);
	}

	static void shot(ZipFile jar, HubView view, int w, int h, int mx, int my, File out) throws Exception {
		for (int i = 0; i < 3; i++) {
			PreviewDraw d = new PreviewDraw(jar, w, h, 2);
			backdrop(d, w, h);
			view.render(d, w, h, mx, my);
			d.finish();
			if (i == 2) ImageIO.write(d.image, "png", out);
		}
		System.out.println("wrote " + out);
	}

	/** Something world-ish behind the menu, as the game would show. */
	static void backdrop(PreviewDraw d, int w, int h) {
		d.gradient(0, 0, w, h, 0xFF4E6A86, 0xFF2E3B2A);
		java.util.Random r = new java.util.Random(7);
		for (int i = 0; i < 400; i++) {
			int x = r.nextInt(w), y = h / 2 + r.nextInt(h / 2), s = 4 + r.nextInt(10);
			int c = r.nextBoolean() ? 0xFF3F5E2C : 0xFF5A4630;
			d.fill(x, y, x + s, y + s, c);
		}
	}

	static List<String> concat(List<String> a, List<String> b) {
		List<String> out = new ArrayList<>(a);
		out.addAll(b);
		return out;
	}

	static Setting make(ModEntry mod, String name, String desc, String path, String editor, int seed) {
		switch (editor) {
			case "ConfigEditorBoolean", "Module", "BooleanSetting" -> {
				boolean[] v = {Math.floorMod((name + path).hashCode(), 3) == 0};
				Setting s = Setting.toggle(mod, name, desc, path, () -> v[0], b -> v[0] = b);
				return s;
			}
			case "ConfigEditorSlider", "NumberSetting" -> {
				double[] v = {50};
				return Setting.slider(mod, name, desc, path, 0, 100, 1, true, () -> v[0], x -> v[0] = x);
			}
			case "ConfigEditorDropdown", "SelectorSetting" -> {
				return Setting.cycle(mod, name, desc, path, cycler(new String[] {"Default", "Compact", "Off"}, seed % 3), dir -> {});
			}
			case "ConfigEditorText", "StringSetting" -> {
				String[] v = {"text"};
				return Setting.text(mod, name, desc, path, () -> v[0], t -> { v[0] = t; return true; });
			}
			case "ConfigEditorButton", "ActionSetting" -> {
				return Setting.action(mod, name, desc, path, "Run", () -> {});
			}
			default -> {
				return Setting.link(mod, name, desc, path, () -> "");
			}
		}
	}

	static java.util.function.Supplier<String> cycler(String[] values, int index) {
		return () -> values[index];
	}

	static void sb(ModEntry mod, String cat, String group, String name, String desc, boolean on) {
		boolean[] v = {on};
		Setting s = Setting.toggle(mod, name, desc, cat + (group.isEmpty() ? "" : " > " + group), () -> v[0], b -> v[0] = b);
		s.place(List.of(cat), group.isEmpty() ? List.of() : List.of(group));
		mod.settings.add(s);
	}

	static Setting sbo(ModEntry mod, String name, String desc, Setting parent, boolean on) {
		boolean[] v = {on};
		Setting s = Setting.toggle(mod, name, desc, "Diana > Burrows > Guesses", () -> v[0], b -> v[0] = b);
		s.place(List.of("Diana", "Burrows", "Guesses"), List.of());
		s.parent = parent;
		mod.settings.add(s);
		return s;
	}

	static void sboLink(ModEntry mod, String name, String desc, Setting parent) {
		Setting s = Setting.link(mod, name, desc, "Diana > Burrows > Guesses", () -> "#9933CC");
		s.place(List.of("Diana", "Burrows", "Guesses"), List.of());
		s.parent = parent;
		mod.settings.add(s);
	}

	static void butcher(ModEntry mod, String group, String desc, boolean on) {
		boolean[] v = {on};
		Setting main = Setting.toggle(mod, "Enabled", desc, group, () -> v[0], b -> v[0] = b);
		main.place(List.of(), List.of(group));
		main.primary = true;
		mod.settings.add(main);
		double[] vol = {100}, speed = {100};
		Setting volume = Setting.slider(mod, "Volume", "How loud the cutscene plays.", group, 0, 200, 5, true, () -> vol[0], x -> vol[0] = x);
		volume.place(List.of(), List.of(group));
		mod.settings.add(volume);
		Setting sp = Setting.slider(mod, "Speed", "How fast the cutscene plays.", group, 50, 200, 5, true, () -> speed[0], x -> speed[0] = x);
		sp.place(List.of(), List.of(group));
		mod.settings.add(sp);
		boolean[] price = {true};
		Setting pr = Setting.toggle(mod, "Show Price", "Shows what the drop is worth.", group, () -> price[0], b -> price[0] = b);
		pr.place(List.of(), List.of(group));
		mod.settings.add(pr);
	}
}

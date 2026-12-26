package settingshub.tracker;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Counts what you mine this session: ores (by their base item, so an Enchanted Diamond counts as
 * 160 Diamonds), other blocks like Obsidian and Red Sand, gemstones (in Rough ones, so a Flawed
 * counts as 80) and powder.
 *
 * Where the numbers come from:
 * <ul>
 * <li>Hypixel's "[Sacks]" chat message, whose hovers list what went into your sacks and what came
 * out. Compactors work inside the sacks, so enchanted items that appear while base items disappear
 * were already counted when they were mined.</li>
 * <li>Your inventory, for items that didn't go into a sack. Only gains count, only while no
 * menu is open, and totals are compared in base-item terms so a compactor squashing 160 Diamonds
 * into an Enchanted Diamond isn't counted twice.</li>
 * <li>Powder totals from the scoreboard (or the tab list's Powders widget when the scoreboard
 * doesn't show them); the tracker counts how much they go up.</li>
 * <li>Some chat messages, to know which items weren't mined (corpse and Nucleus loot, the Metal
 * Detector, the Bazaar) and which Flawed gemstones came from Pristine rather than from crafting.</li>
 * </ul>
 * No Minecraft in here, so it can be tested on its own.
 */
public final class MiningTracker {
	public static final MiningTracker INSTANCE = new MiningTracker();

	public enum Resource {
		MITHRIL("Mithril", "prismarine_crystals", 0xFF6FD3C1, false),
		TITANIUM("Titanium", "iron_nugget", 0xFFE6E6E6, false),
		DIAMOND("Diamond", "diamond", 0xFF5DE3E0, false),
		GOLD("Gold", "gold_ingot", 0xFFF4C542, false),
		IRON("Iron", "iron_ingot", 0xFFD8D8D8, false),
		COAL("Coal", "coal", 0xFF8A8A8A, false),
		LAPIS("Lapis", "lapis_lazuli", 0xFF4A6FE0, false),
		REDSTONE("Redstone", "redstone", 0xFFE0453A, false),
		EMERALD("Emerald", "emerald", 0xFF3FD46A, false),
		COPPER("Copper", "copper_ingot", 0xFFE08A5B, false),
		QUARTZ("Quartz", "quartz", 0xFFEDE6DE, false),
		UMBER("Umber", "brown_terracotta", 0xFFC27A4A, false),
		TUNGSTEN("Tungsten", "clay", 0xFFA9B4C4, false),
		GLACITE("Glacite", "packed_ice", 0xFF9CC8FF, false),
		SULPHUR("Sulphur", "glowstone_dust", 0xFFE6E04A, false),
		OBSIDIAN("Obsidian", "obsidian", Kind.BLOCK, 0xFF9A7BC8),
		GLOWSTONE("Glowstone", "glowstone", Kind.BLOCK, 0xFFF5C76A),
		RED_SAND("Red Sand", "red_sand", Kind.BLOCK, 0xFFD9793A),
		SAND("Sand", "sand", Kind.BLOCK, 0xFFE5D9A5),
		MYCELIUM("Mycelium", "mycelium", Kind.BLOCK, 0xFFA892A8),
		NETHERRACK("Netherrack", "netherrack", Kind.BLOCK, 0xFFC05A5A),
		END_STONE("End Stone", "end_stone", Kind.BLOCK, 0xFFE6E8AC),
		GRAVEL("Gravel", "gravel", Kind.BLOCK, 0xFFA8A09C),
		FLINT("Flint", "flint", Kind.BLOCK, 0xFF8E8E8E),
		ICE("Ice", "ice", Kind.BLOCK, 0xFFA6C8FA),
		SNOW("Snowball", "snowball", Kind.BLOCK, 0xFFF4FAFA),
		HARD_STONE("Hard Stone", "stone", Kind.BLOCK, 0xFFB0B0B0),
		COBBLESTONE("Cobblestone", "cobblestone", Kind.BLOCK, 0xFF9C9C9C),
		STONE("Stone", "smooth_stone", Kind.BLOCK, 0xFFBDBDBD),
		RUBY("Ruby", "red_stained_glass", 0xFFE8465A),
		AMETHYST("Amethyst", "purple_stained_glass", 0xFFB26BE8),
		JADE("Jade", "lime_stained_glass", 0xFF6FDB4F),
		SAPPHIRE("Sapphire", "light_blue_stained_glass", 0xFF5FB4F0),
		AMBER("Amber", "orange_stained_glass", 0xFFF09A3C),
		TOPAZ("Topaz", "yellow_stained_glass", 0xFFF2DC4A),
		JASPER("Jasper", "magenta_stained_glass", 0xFFE667C8),
		OPAL("Opal", "white_stained_glass", 0xFFF2F2F2),
		AQUAMARINE("Aquamarine", "blue_stained_glass", 0xFF5C86F5),
		CITRINE("Citrine", "brown_stained_glass", 0xFFB98252),
		ONYX("Onyx", "black_stained_glass", 0xFF8B8798),
		PERIDOT("Peridot", "green_stained_glass", 0xFF7FA83A),
		MITHRIL_POWDER("Mithril Powder", "lime_dye", 0xFF4FBF3A, true),
		GEMSTONE_POWDER("Gemstone Powder", "magenta_dye", 0xFFE070E0, true),
		GLACITE_POWDER("Glacite Powder", "light_blue_dye", 0xFF7FD0F0, true);

		public final String label, icon;
		public final int color;
		public final boolean powder, gemstone, block;

		Resource(String label, String icon, int color, boolean powder) {
			this(label, icon, powder ? Kind.POWDER : Kind.ORE, color);
		}

		/** A gemstone, with the glass its blocks are made of as the icon. */
		Resource(String label, String icon, int color) {
			this(label, icon, Kind.GEMSTONE, color);
		}

		Resource(String label, String icon, Kind kind, int color) {
			this.label = label;
			this.icon = icon;
			this.color = color;
			this.powder = kind == Kind.POWDER;
			this.gemstone = kind == Kind.GEMSTONE;
			this.block = kind == Kind.BLOCK;
		}
	}

	private enum Kind { ORE, BLOCK, GEMSTONE, POWDER }

	/** One item that is (part of) a resource, and how many base items it's worth. */
	record Unit(Resource resource, long weight) {}

	private static final Map<String, Unit> BY_ID = new HashMap<>();
	private static final Map<String, Unit> BY_NAME = new HashMap<>();

	private static void ore(Resource r, String baseId, String baseName, String enchId, String enchName, String blockId, String blockName) {
		put(r, 1, baseId, baseName);
		put(r, 160, enchId, enchName);
		if (blockId != null) put(r, 160 * 160, blockId, blockName);
	}

	private static void put(Resource r, long weight, String id, String name) {
		BY_ID.put(id, new Unit(r, weight));
		for (String n : name.split("\\|")) BY_NAME.put(n.toLowerCase(Locale.ROOT), new Unit(r, weight));
	}

	static {
		// Ids and recipes from the NEU item repository: every "Enchanted" step is 160 of the one before
		ore(Resource.MITHRIL, "MITHRIL_ORE", "Mithril", "ENCHANTED_MITHRIL", "Enchanted Mithril", null, null);
		ore(Resource.TITANIUM, "TITANIUM_ORE", "Titanium", "ENCHANTED_TITANIUM", "Enchanted Titanium", null, null);
		ore(Resource.DIAMOND, "DIAMOND", "Diamond", "ENCHANTED_DIAMOND", "Enchanted Diamond", "ENCHANTED_DIAMOND_BLOCK", "Enchanted Diamond Block");
		ore(Resource.GOLD, "GOLD_INGOT", "Gold Ingot", "ENCHANTED_GOLD", "Enchanted Gold Ingot|Enchanted Gold", "ENCHANTED_GOLD_BLOCK", "Enchanted Gold Block");
		ore(Resource.IRON, "IRON_INGOT", "Iron Ingot", "ENCHANTED_IRON", "Enchanted Iron Ingot|Enchanted Iron", "ENCHANTED_IRON_BLOCK", "Enchanted Iron Block");
		ore(Resource.COAL, "COAL", "Coal", "ENCHANTED_COAL", "Enchanted Coal", "ENCHANTED_COAL_BLOCK", "Enchanted Coal Block");
		ore(Resource.LAPIS, "INK_SACK:4", "Lapis Lazuli", "ENCHANTED_LAPIS_LAZULI", "Enchanted Lapis Lazuli", "ENCHANTED_LAPIS_LAZULI_BLOCK", "Enchanted Lapis Lazuli Block|Enchanted Lapis Block");
		put(Resource.LAPIS, 1, "INK_SACK-4", "Lapis Lazuli");
		ore(Resource.REDSTONE, "REDSTONE", "Redstone|Redstone Dust", "ENCHANTED_REDSTONE", "Enchanted Redstone|Enchanted Redstone Dust", "ENCHANTED_REDSTONE_BLOCK", "Enchanted Redstone Block");
		ore(Resource.EMERALD, "EMERALD", "Emerald", "ENCHANTED_EMERALD", "Enchanted Emerald", "ENCHANTED_EMERALD_BLOCK", "Enchanted Emerald Block");
		ore(Resource.COPPER, "COPPER_INGOT", "Copper Ingot", "ENCHANTED_COPPER_INGOT", "Enchanted Copper Ingot", "ENCHANTED_COPPER_BLOCK", "Enchanted Copper Block");
		// What these ores drop without a Smelting Talisman, or with Silk Touch
		for (Resource r : List.of(Resource.IRON, Resource.GOLD, Resource.COPPER)) {
			put(r, 1, "RAW_" + r.name(), "Raw " + r.label);
			put(r, 1, r.name() + "_ORE", r.label + " Ore");
		}
		ore(Resource.QUARTZ, "QUARTZ", "Nether Quartz", "ENCHANTED_QUARTZ", "Enchanted Nether Quartz|Enchanted Quartz", "ENCHANTED_QUARTZ_BLOCK", "Enchanted Quartz Block");
		ore(Resource.UMBER, "UMBER", "Umber", "ENCHANTED_UMBER", "Enchanted Umber", null, null);
		ore(Resource.TUNGSTEN, "TUNGSTEN", "Tungsten", "ENCHANTED_TUNGSTEN", "Enchanted Tungsten", null, null);
		ore(Resource.GLACITE, "GLACITE", "Glacite", "ENCHANTED_GLACITE", "Enchanted Glacite", null, null);
		ore(Resource.SULPHUR, "SULPHUR_ORE", "Sulphur", "ENCHANTED_SULPHUR", "Enchanted Sulphur", "ENCHANTED_SULPHUR_CUBE", "Enchanted Sulphur Cube");
		ore(Resource.OBSIDIAN, "OBSIDIAN", "Obsidian", "ENCHANTED_OBSIDIAN", "Enchanted Obsidian", null, null);
		ore(Resource.GLOWSTONE, "GLOWSTONE_DUST", "Glowstone Dust", "ENCHANTED_GLOWSTONE_DUST", "Enchanted Glowstone Dust", "ENCHANTED_GLOWSTONE", "Enchanted Glowstone");
		put(Resource.GLOWSTONE, 4, "GLOWSTONE", "Glowstone");
		ore(Resource.RED_SAND, "SAND:1", "Red Sand", "ENCHANTED_RED_SAND", "Enchanted Red Sand", "ENCHANTED_RED_SAND_CUBE", "Enchanted Red Sand Cube");
		put(Resource.RED_SAND, 1, "SAND-1", "Red Sand");
		ore(Resource.SAND, "SAND", "Sand", "ENCHANTED_SAND", "Enchanted Sand", null, null);
		ore(Resource.MYCELIUM, "MYCEL", "Mycelium", "ENCHANTED_MYCELIUM", "Enchanted Mycelium", "ENCHANTED_MYCELIUM_CUBE", "Enchanted Mycelium Cube");
		ore(Resource.NETHERRACK, "NETHERRACK", "Netherrack", "ENCHANTED_NETHERRACK", "Enchanted Netherrack", null, null);
		ore(Resource.END_STONE, "ENDER_STONE", "End Stone", "ENCHANTED_ENDSTONE", "Enchanted End Stone", null, null);
		put(Resource.GRAVEL, 1, "GRAVEL", "Gravel");
		ore(Resource.FLINT, "FLINT", "Flint", "ENCHANTED_FLINT", "Enchanted Flint", null, null);
		ore(Resource.ICE, "ICE", "Ice", "ENCHANTED_ICE", "Enchanted Ice", "ENCHANTED_PACKED_ICE", "Enchanted Packed Ice");
		put(Resource.ICE, 9, "PACKED_ICE", "Packed Ice");
		put(Resource.SNOW, 1, "SNOW_BALL", "Snowball");
		put(Resource.SNOW, 4, "SNOW_BLOCK", "Snow Block");
		put(Resource.SNOW, 640, "ENCHANTED_SNOW_BLOCK", "Enchanted Snow Block");
		// The odd one out: 576 of each instead of 160
		put(Resource.HARD_STONE, 1, "HARD_STONE", "Hard Stone");
		put(Resource.HARD_STONE, 576, "ENCHANTED_HARD_STONE", "Enchanted Hard Stone");
		put(Resource.HARD_STONE, 576 * 576, "CONCENTRATED_STONE", "Concentrated Stone");
		ore(Resource.COBBLESTONE, "COBBLESTONE", "Cobblestone", "ENCHANTED_COBBLESTONE", "Enchanted Cobblestone", null, null);
		put(Resource.STONE, 1, "STONE", "Stone");
	}

	/** 80 Rough make a Flawed, 80 Flawed a Fine, 80 Fine a Flawless. Perfect ones only come from the Forge. */
	static final long GEM_STEP = 80;

	static {
		String[] tiers = {"Rough", "Flawed", "Fine", "Flawless"};
		for (Resource r : Resource.values()) {
			if (!r.gemstone) continue;
			long weight = 1;
			for (String tier : tiers) {
				put(r, weight, tier.toUpperCase(Locale.ROOT) + "_" + r.name() + "_GEM", tier + " " + r.label + " Gemstone");
				weight *= GEM_STEP;
			}
		}
	}

	/** Hypixel puts a symbol in front of gemstone names, and has changed which ones, so skip to the first letter. */
	private static String plainName(String name) {
		int i = 0;
		while (i < name.length() && !Character.isLetter(name.charAt(i))) i++;
		return name.substring(i).trim().toLowerCase(Locale.ROOT);
	}

	private static Unit byName(String name) {
		return BY_NAME.get(plainName(name));
	}

	/** Whether the inventory scan needs to look at an item with this SkyBlock id. */
	public static boolean tracks(String skyblockId) {
		return skyblockId != null && BY_ID.containsKey(skyblockId);
	}

	/** Stop counting time this long after the last gain. */
	static final long IDLE_MS = 60_000;
	static final long RECENT_MS = 600_000;
	/** Withdrawn-from-sacks amounts wait this long to be matched by an inventory gain. */
	static final long WITHDRAW_MS = 5_000;
	/** Items taken out of the inventory in a sack menu wait this long for the sack message. */
	static final long DEPOSIT_MS = 90_000;
	/** A powder jump bigger than this is a profile switch or a fresh read, not mining. */
	static final long POWDER_JUMP = 200_000;
	static final long SCOREBOARD_FRESH_MS = 10_000;
	/** A sack message can come up to 30 seconds after the items went in. */
	static final long SACK_DELAY_MS = 35_000;
	/** After joining a server the inventory starts empty and fills in; don't count that. */
	static final long SETTLE_MS = 5_000;
	/** Items from a menu (Bazaar, trades, a sack) can land a moment after it closes. */
	static final long MENU_GRACE_MS = 2_000;
	/** Items that left the inventory outside a menu and come back this soon aren't new. */
	static final long LOST_MS = 60_000;

	private static final Pattern SACK_LINE = Pattern.compile("^\\s*([+-][\\d,]+) (.+?) \\((.+)\\)\\s*$");
	private static final Pattern WITHDRAW = Pattern.compile("Moved ([\\d,]+) (.+?) from your Sacks to your inventory\\.?");

	/** Bought, claimed, or handed back from a cancelled sell offer. */
	private static final Pattern BAZAAR = Pattern.compile("^\\[Bazaar] (?:Claimed|Bought|Cancelled! Refunded) ([\\d,]+)x (.+?) (?:worth|for|from) .*");
	private static final Pattern PRISTINE = Pattern.compile("^PRISTINE! You found (.+?)(?: x([\\d,]+))?!\\s*$");
	private static final Pattern METAL_DETECTOR = Pattern.compile("^You found (.+?)(?: x([\\d,]+))? with your Metal Detector!\\s*$");
	/** Loot that's handed to you rather than mined. Treasure chests aren't here: they're part of mining. */
	private static final Pattern LOOT_START = Pattern.compile("^\\s*(?:\\S+ CORPSE LOOT!|CRYSTAL NUCLEUS LOOT BUNDLE).*");
	private static final Pattern LOOT_ITEM = Pattern.compile("^\\s{2,}(.+?)(?: x([\\d,]+))?\\s*$");
	/** The lines of one loot message arrive together. */
	static final long LOOT_MS = 2_000;

	public enum PowderSource { SCOREBOARD, TAB }

	private final EnumMap<Resource, Long> totals = new EnumMap<>(Resource.class);
	private EnumMap<Resource, Long> inventoryBase;
	private final EnumMap<Resource, Long> withdrawn = new EnumMap<>(Resource.class);
	private final EnumMap<Resource, Long> deposited = new EnumMap<>(Resource.class);
	private long withdrawnUntil, depositedUntil;
	private final EnumMap<Resource, Long> powderLast = new EnumMap<>(Resource.class);
	private long scoreboardPowderAt = Long.MIN_VALUE / 2;

	private long supercraftAt = Long.MIN_VALUE / 2, stashAt = Long.MIN_VALUE / 2, lootUntil = Long.MIN_VALUE / 2;
	private String supercraftText = "";
	/** Items chat told us about, until they show up in a sack message or the inventory. */
	private static final class Expected {
		final Unit unit;
		final long until;
		long count;

		Expected(Unit unit, long count, long until) {
			this.unit = unit;
			this.count = count;
			this.until = until;
		}
	}
	/** Bought or looted, so not to be counted. */
	private final List<Expected> notMined = new ArrayList<>();
	/** Flawed gemstones from Pristine: mined, whatever else the sack message looks like. */
	private final List<Expected> pristine = new ArrayList<>();
	private Map<String, Integer> inventoryCounts = Map.of();
	/** Enchanted items that landed in the inventory, until a sack message can say what they were made of. */
	private record Pending(Resource resource, long amount, long until) {}
	private final List<Pending> pending = new ArrayList<>();
	private EnumMap<Resource, Long> enchantedBase = new EnumMap<>(Resource.class);
	private long settleUntil = Long.MIN_VALUE / 2, lastMenuAt = Long.MIN_VALUE / 2;
	/** Dropped, or gone from the inventory some other way outside a menu. */
	private final EnumMap<Resource, Long> lost = new EnumMap<>(Resource.class);
	private long lostUntil;
	private Consumer<String> debug;

	private long activeMs, lastGainAt, lastTickAt;
	/** The last time you were breaking a block in this world, 0 if you haven't yet. */
	private long dugAt;
	private BiConsumer<Resource, Long> onGain;

	/** Told what was counted and why, one line each, for "/ofa tracker debug". Null turns it off. */
	public void debug(Consumer<String> listener) {
		debug = listener;
	}

	public boolean debugging() {
		return debug != null;
	}

	/** Told about everything counted, for goals. */
	public void onGain(BiConsumer<Resource, Long> listener) {
		onGain = listener;
	}

	// ---- input --------------------------------------------------------------------------------

	/**
	 * One "[Sacks]" message. {@code added} and {@code removed} are the plain hover texts of its
	 * "+N items" and "-N items" parts ("Added items:" then lines like "  +12 Mithril (Mining Sack)"),
	 * null when the message has no such part. Call this once per message, with one hover each:
	 * Hypixel puts the same hover on several pieces of the text.
	 */
	public void onSackMessage(String added, String removed, long now) {
		// Moving a stash into your sacks isn't mining
		boolean stash = now - stashAt < SACK_DELAY_MS;
		EnumMap<Resource, Long> found = new EnumMap<>(Resource.class);
		EnumMap<Resource, TreeMap<Long, Long>> plus = sackLines(added, '+', now, found), minus = sackLines(removed, '-', now, found);
		// A long list ends in "and 12 other items", so what an enchanted item was made of may be missing
		boolean cutOff = removed != null && removed.contains("other items");
		for (Resource r : Resource.values()) {
			TreeMap<Long, Long> in = plus.getOrDefault(r, new TreeMap<>()), out = minus.getOrDefault(r, new TreeMap<>());
			if (in.isEmpty() && out.isEmpty()) continue;
			// Compactors and supercrafting turn items in the sacks into a bigger one. Going up from the
			// smallest, whatever was taken out pays for the bigger ones that came in; only the rest is new.
			TreeMap<Long, Long> sizes = new TreeMap<>(in);
			sizes.putAll(out);
			long taken = 0, amount = 0, compacted = 0;
			for (long size : sizes.keySet()) {
				long came = in.getOrDefault(size, 0L);
				if (size > 1) {
					// Pristine drops look just like crafted ones here, but chat said how many there were
					long crafted = size == GEM_STEP ? came - Math.min(came, found.getOrDefault(r, 0L)) : came;
					long made = cutOff ? crafted : Math.min(taken, crafted);
					taken = Math.max(0, taken - made);
					came -= made;
					compacted += made;
				}
				amount += came;
				taken += out.getOrDefault(size, 0L);
			}
			// Without an enchanted sack the compactor puts its result in the inventory instead
			if (taken > 0) compacted += dropPending(r, taken);
			if (compacted > 0) say("not counted: " + number(compacted) + " " + r.label + " compacted or crafted from your sacks");
			if (stash) continue;
			// Items you put in by hand from your inventory already counted when you picked them up
			if (amount > 0 && now <= depositedUntil) amount -= consume(deposited, r, amount);
			// Same for items that left the inventory outside a menu: if they went into a sack, they
			// were counted on the way in already
			if (amount > 0 && now <= lostUntil) amount -= consume(lost, r, amount);
			gain(r, amount, now, "sack");
		}
	}

	/**
	 * Every hover text found in one "[Sacks]" message, in order. Hypixel puts the same hover on
	 * several pieces of the "+N items" text, so only the first "Added" and the first "Removed"
	 * hover are read; counting each piece counted everything two to four times.
	 */
	public void onSackHovers(List<String> hovers, long now) {
		String added = null, removed = null;
		for (String h : hovers) {
			if (h == null) continue;
			if (added == null && h.startsWith("Added")) added = h;
			else if (removed == null && h.startsWith("Removed")) removed = h;
		}
		onSackMessage(added, removed, now);
	}

	/** The added part of a sack message on its own. */
	public void onSackAdded(String hover, long now) {
		onSackMessage(hover, null, now);
	}

	/**
	 * What one sack hover lists, by resource and then by item size (1 for Iron, 160 for Enchanted
	 * Iron), in base items. Skips loot and what came from the Bazaar or a supercraft. Adds what
	 * Pristine gave to {@code found}, also in base items.
	 */
	private EnumMap<Resource, TreeMap<Long, Long>> sackLines(String hover, char sign, long now, EnumMap<Resource, Long> found) {
		EnumMap<Resource, TreeMap<Long, Long>> out = new EnumMap<>(Resource.class);
		if (hover == null) return out;
		boolean crafted = sign == '+' && now - supercraftAt < SACK_DELAY_MS;
		for (String line : hover.split("\n")) {
			Matcher m = SACK_LINE.matcher(line);
			if (!m.matches() || m.group(1).charAt(0) != sign) continue;
			long delta = parse(m.group(1).substring(1));
			if (delta <= 0) continue;
			String name = plainName(m.group(2));
			Unit unit = BY_NAME.get(name);
			if (unit == null) continue;
			if (sign == '+') {
				// "[Bazaar] Claimed 640x Enchanted Iron ..." lands in your sacks too, and so does loot
				long skip = take(notMined, unit, delta, now);
				if (skip > 0) say("not counted: " + number(skip * unit.weight()) + " " + unit.resource().label + " bought or looted");
				delta -= skip;
				long proc = take(pristine, unit, delta, now);
				if (proc > 0) found.merge(unit.resource(), proc * unit.weight(), Long::sum);
				// Supercrafting can take from the inventory, which the "removed" part doesn't show
				if (crafted && unit.weight() > 1 && supercraftText.contains(name)) delta = proc;
				if (delta <= 0) continue;
			}
			out.computeIfAbsent(unit.resource(), k -> new TreeMap<>()).merge(unit.weight(), delta * unit.weight(), Long::sum);
		}
		return out;
	}

	/** Takes up to {@code wanted} of one exact item off the list. Returns how many it took. */
	private static long take(List<Expected> list, Unit unit, long wanted, long now) {
		list.removeIf(e -> now > e.until || e.count <= 0);
		long left = wanted;
		for (Expected e : list) {
			if (left <= 0) break;
			if (!e.unit.equals(unit)) continue;
			long used = Math.min(left, e.count);
			e.count -= used;
			left -= used;
		}
		return wanted - left;
	}

	/** Chat named something that isn't mined, so it's skipped when it arrives. */
	private void skip(String name, String count, long now) {
		Unit unit = byName(name);
		if (unit == null) return;
		long n = count == null ? 1 : parse(count);
		// It may have reached the inventory just before the message did, and be waiting there
		if (unit.weight() > 1) n -= dropPending(unit.resource(), n * unit.weight()) / unit.weight();
		if (n > 0) notMined.add(new Expected(unit, n, now + SACK_DELAY_MS));
	}

	/** Loot messages, Pristine and the Bazaar. */
	private void onItemChat(String plain, long now) {
		if (LOOT_START.matcher(plain).matches()) {
			lootUntil = now + LOOT_MS;
			return;
		}
		if (now <= lootUntil) {
			Matcher item = LOOT_ITEM.matcher(plain);
			if (plain.contains("\u25ac\u25ac")) lootUntil = Long.MIN_VALUE / 2;
			else if (item.matches()) skip(item.group(1), item.group(2), now);
		}
		Matcher m = BAZAAR.matcher(plain);
		if (m.matches()) {
			skip(m.group(2), m.group(1), now);
			return;
		}
		m = METAL_DETECTOR.matcher(plain);
		if (m.matches()) {
			skip(m.group(1), m.group(2), now);
			return;
		}
		m = PRISTINE.matcher(plain);
		if (m.matches()) {
			Unit unit = byName(m.group(1));
			if (unit != null) pristine.add(new Expected(unit, m.group(2) == null ? 1 : parse(m.group(2)), now + SACK_DELAY_MS));
		}
	}

	/** Any chat line: catches "Moved 64 Mithril from your Sacks to your inventory." */
	public void onChat(String plain, long now) {
		if (plain == null) return;
		for (String line : plain.split("\n")) onItemChat(line, now);
		if (plain.startsWith("You Supercrafted ")) {
			supercraftAt = now;
			supercraftText = plain.toLowerCase(Locale.ROOT);
		} else if (plain.startsWith("You have successfully transferred your items from this stash to your sacks")) stashAt = now;
		else if (plain.toLowerCase(Locale.ROOT).contains("stash")) settle(now);
		Matcher m = WITHDRAW.matcher(plain);
		if (!m.find()) return;
		Unit unit = byName(m.group(2));
		if (unit == null) return;
		if (now > withdrawnUntil) withdrawn.clear();
		withdrawn.merge(unit.resource(), parse(m.group(1)) * unit.weight(), Long::sum);
		withdrawnUntil = now + WITHDRAW_MS;
	}

	/**
	 * Inventory totals by SkyBlock id. {@code menuOpen}: a chest-like menu is open, so changes are
	 * trading, storage, selling and so on, not mining. {@code sackMenu}: that menu is a sack, where
	 * items leaving the inventory go into a sack and will show up in the next sack message.
	 */
	public void onInventory(Map<String, Integer> countsById, boolean menuOpen, boolean sackMenu, long now) {
		EnumMap<Resource, Long> now_ = new EnumMap<>(Resource.class), enchanted = new EnumMap<>(Resource.class);
		// Bought or looted items that just arrived, and bigger items chat already explained, in base items
		EnumMap<Resource, Long> skipped = new EnumMap<>(Resource.class), known = new EnumMap<>(Resource.class);
		Map<String, Integer> countsBefore = inventoryCounts;
		inventoryCounts = Map.copyOf(countsById);
		for (Map.Entry<String, Integer> e : countsById.entrySet()) {
			Unit unit = BY_ID.get(e.getKey());
			if (unit == null) continue;
			now_.merge(unit.resource(), unit.weight() * e.getValue(), Long::sum);
			if (unit.weight() > 1) enchanted.merge(unit.resource(), unit.weight() * e.getValue(), Long::sum);
			long more = e.getValue() - countsBefore.getOrDefault(e.getKey(), 0);
			if (more <= 0 || notMined.isEmpty() && pristine.isEmpty() || inventoryBase == null || now < settleUntil) continue;
			long skip = take(notMined, unit, more, now), proc = take(pristine, unit, more - skip, now);
			skipped.merge(unit.resource(), skip * unit.weight(), Long::sum);
			// Pristine drops are known to be mined, so they don't have to wait for a sack message either
			if (unit.weight() > 1) known.merge(unit.resource(), (skip + proc) * unit.weight(), Long::sum);
		}
		EnumMap<Resource, Long> enchantedBefore = enchantedBase;
		enchantedBase = enchanted;
		EnumMap<Resource, Long> base = inventoryBase;
		inventoryBase = now_;
		if (menuOpen) lastMenuAt = now;
		if (base == null || now < settleUntil) return;
		boolean menu = menuOpen || now - lastMenuAt < MENU_GRACE_MS;
		for (Resource r : Resource.values()) {
			if (r.powder) continue;
			long diff = now_.getOrDefault(r, 0L) - base.getOrDefault(r, 0L);
			if (diff == 0) continue;
			if (menu) {
				if (diff < 0 && sackMenu) {
					if (now > depositedUntil) deposited.clear();
					deposited.merge(r, -diff, Long::sum);
					depositedUntil = now + DEPOSIT_MS;
				}
				continue;
			}
			if (diff < 0) {
				// Dropped, or taken some way we can't see. If it comes back it isn't new.
				if (now > lostUntil) lost.clear();
				lost.merge(r, -diff, Long::sum);
				lostUntil = now + LOST_MS;
				continue;
			}
			diff -= Math.min(diff, skipped.getOrDefault(r, 0L));
			if (now <= withdrawnUntil) diff -= consume(withdrawn, r, diff);
			if (diff > 0 && now <= lostUntil) diff -= consume(lost, r, diff);
			long bigger = enchanted.getOrDefault(r, 0L) - enchantedBefore.getOrDefault(r, 0L) - known.getOrDefault(r, 0L);
			long hold = Math.clamp(bigger, 0, Math.max(0, diff));
			if (hold > 0) pending.add(new Pending(r, hold, now + SACK_DELAY_MS));
			gain(r, diff - hold, now, "inventory");
		}
	}

	/** A powder total as shown on the scoreboard or in the tab list. */
	public void onPowder(String type, long amount, PowderSource source, long now) {
		Resource r = switch (type.toLowerCase(Locale.ROOT)) {
			case "mithril" -> Resource.MITHRIL_POWDER;
			case "gemstone" -> Resource.GEMSTONE_POWDER;
			case "glacite" -> Resource.GLACITE_POWDER;
			default -> null;
		};
		if (r == null || amount < 0) return;
		// One source at a time, or the scoreboard and the tab list updating a moment apart count twice
		if (source == PowderSource.SCOREBOARD) scoreboardPowderAt = now;
		else if (now - scoreboardPowderAt < SCOREBOARD_FRESH_MS) return;
		Long last = powderLast.put(r, amount);
		if (last == null) return;
		// Resetting the Heart of the Mountain refunds powder from a menu; that isn't mining
		if (now - lastMenuAt < MENU_GRACE_MS) return;
		long diff = amount - last;
		if (diff > 0 && diff < POWDER_JUMP) gain(r, diff, now, source == PowderSource.SCOREBOARD ? "scoreboard" : "tab list");
	}

	/**
	 * New world or server: forget what the inventory and powder looked like, keep the counts, and
	 * give the inventory a few seconds to load before counting anything from it.
	 */
	public void resetBaselines(long now) {
		inventoryBase = null;
		powderLast.clear();
		withdrawn.clear();
		lost.clear();
		dugAt = 0;
		settle(now);
	}

	/** You're breaking a block right now. */
	public void onDig(long now) {
		dugAt = now;
	}

	/** Both broke blocks in this world and got something from it in the last ten minutes. */
	public boolean minedHere(long now) {
		return recent(now) && dugAt != 0 && now - dugAt < RECENT_MS;
	}

	/** Watch the inventory without counting it for a few seconds. */
	private void settle(long now) {
		settleUntil = Math.max(settleUntil, now + SETTLE_MS);
	}

	/** A command the player sent, without the slash. */
	public void onCommand(String command, long now) {
		if (command == null) return;
		String c = command.trim().toLowerCase(Locale.ROOT);
		if (c.startsWith("pickupstash")) settle(now);
	}

	public void reset() {
		totals.clear();
		activeMs = 0;
		lastGainAt = 0;
		deposited.clear();
		pending.clear();
	}

	/** Takes up to {@code amount} off the held-back enchanted items. Returns how much it took. */
	private long dropPending(Resource r, long amount) {
		long left = amount;
		for (int i = 0; i < pending.size() && left > 0; i++) {
			Pending p = pending.get(i);
			if (p.resource() != r) continue;
			long used = Math.min(left, p.amount());
			left -= used;
			pending.set(i, new Pending(r, p.amount() - used, p.until()));
		}
		pending.removeIf(p -> p.amount() == 0);
		return amount - left;
	}

	public void tick(long now) {
		if (!pending.isEmpty()) {
			// No sack message explained these, so they're new
			List<Pending> due = pending.stream().filter(p -> now >= p.until()).toList();
			pending.removeAll(due);
			for (Pending p : due) gain(p.resource(), p.amount(), now, "inventory");
		}
		if (lastTickAt != 0 && lastGainAt != 0 && now - lastGainAt < IDLE_MS) {
			activeMs += Math.min(now - lastTickAt, 2_000);
		}
		lastTickAt = now;
	}

	// ---- output -------------------------------------------------------------------------------

	public long total(Resource r) {
		return totals.getOrDefault(r, 0L);
	}

	/** Per hour of time spent mining, or -1 until there's enough time to say. */
	public double perHour(Resource r) {
		if (activeMs < 20_000) return -1;
		return total(r) * 3_600_000.0 / activeMs;
	}

	public long activeMs() {
		return activeMs;
	}

	/** Mining right now: something came in within the last minute. */
	public boolean active(long now) {
		return lastGainAt != 0 && now - lastGainAt < IDLE_MS;
	}

	/** Something came in within the last ten minutes. */
	public boolean recent(long now) {
		return lastGainAt != 0 && now - lastGainAt < RECENT_MS;
	}

	/** What has a count, in display order. */
	public List<Resource> mined() {
		List<Resource> out = new ArrayList<>();
		for (Resource r : Resource.values()) if (total(r) > 0) out.add(r);
		return out;
	}

	// ---- helpers ------------------------------------------------------------------------------

	private void gain(Resource r, long amount, long now, String source) {
		if (amount <= 0) return;
		say("+" + number(amount) + " " + r.label + " from " + source);
		totals.merge(r, amount, Long::sum);
		if (lastGainAt == 0 || now - lastGainAt >= IDLE_MS) lastTickAt = now;
		lastGainAt = now;
		if (onGain != null) onGain.accept(r, amount);
	}

	private void say(String line) {
		if (debug != null) debug.accept(line);
	}

	private static String number(long n) {
		return String.format(Locale.ROOT, "%,d", n);
	}

	private static long consume(EnumMap<Resource, Long> pool, Resource r, long wanted) {
		long have = pool.getOrDefault(r, 0L);
		long used = Math.min(have, wanted);
		if (used > 0) pool.put(r, have - used);
		return used;
	}

	private static long parse(String number) {
		try {
			return Long.parseLong(number.replace(",", "").replace("+", ""));
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	public static String format(long n) {
		if (n >= 10_000_000) return String.format(Locale.ROOT, "%.1fM", n / 1_000_000.0);
		if (n >= 100_000) return String.format(Locale.ROOT, "%.0fk", n / 1_000.0);
		return String.format(Locale.ROOT, "%,d", n);
	}

	public static String duration(long ms) {
		long m = ms / 60_000;
		return m >= 60 ? (m / 60) + "h " + (m % 60) + "m" : m + "m";
	}
}

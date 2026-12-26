package harness;

import java.util.List;
import java.util.Map;
import settingshub.core.Feature;
import settingshub.core.Library;
import settingshub.core.ModEntry;
import settingshub.core.Topics;
import java.nio.file.Files;
import java.nio.file.Path;
import settingshub.tracker.GoalCommand;
import settingshub.tracker.Goals;
import settingshub.tracker.MiningTracker;
import settingshub.tracker.MiningTracker.PowderSource;
import settingshub.tracker.MiningTracker.Resource;
import settingshub.tracker.OwnSettings;
import settingshub.tracker.TrackerConfig;
import settingshub.tracker.TrackerHud;

/** The mining tracker's counting, without Minecraft. */
public final class TrackerTest {
	static int failures = 0;

	static void check(boolean ok, String what) {
		System.out.println((ok ? "  ok   " : "  FAIL ") + what);
		if (!ok) failures++;
	}

	public static void main(String[] args) {
		long t0 = 1_000_000;

		System.out.println("Sacks:");
		MiningTracker t = new MiningTrackerAccess().make();
		t.onSackAdded("Added items:\n  +120 Mithril (Mining Sack)\n  +7 Titanium (Mining Sack)\n  +2 Enchanted Diamond (Mining Sack)\n"
				+ "  +3 Rough Ruby Gemstone (Gemstone Sack)\n  +1,024 Gold Ingot (Mining Sack, Large Mining Sack)\n\nThis message can be disabled.", t0);
		check(t.total(Resource.MITHRIL) == 120 && t.total(Resource.TITANIUM) == 7, "mithril and titanium from the sack message");
		check(t.total(Resource.DIAMOND) == 320, "an Enchanted Diamond counts as 160 Diamonds: " + t.total(Resource.DIAMOND));
		check(t.total(Resource.GOLD) == 1024, "numbers with commas and items in two sacks");
		check(t.total(Resource.RUBY) == 3, "gemstones from the same message");
		check(t.mined().equals(List.of(Resource.MITHRIL, Resource.TITANIUM, Resource.DIAMOND, Resource.GOLD, Resource.RUBY)), "display order kept");
		t.onSackAdded("Added items:\n  -50 Mithril (Mining Sack)", t0);
		check(t.total(Resource.MITHRIL) == 120, "removals don't count");

		System.out.println("Sack messages, counted once:");
		t = new MiningTrackerAccess().make();
		String ironHover = "Added items:\n  +1,000 Iron Ingot (Mining Sack)\n\nThis message can be disabled in the settings.";
		// Hypixel puts the same hover on several pieces of "+1,000 items"
		t.onSackHovers(java.util.Arrays.asList(null, ironHover, ironHover, ironHover, ironHover), t0);
		check(t.total(Resource.IRON) == 1_000, "the same hover on four pieces of the message counts once: " + t.total(Resource.IRON));
		t.onSackHovers(List.of("Removed items:\n  -64 Iron Ingot (Mining Sack)", ironHover, "Removed items:\n  -64 Iron Ingot (Mining Sack)"), t0 + 1_000);
		check(t.total(Resource.IRON) == 2_000, "a removed part doesn't take anything away: " + t.total(Resource.IRON));

		t = new MiningTrackerAccess().make();
		t.onChat("You Supercrafted Enchanted Iron x100!", t0);
		t.onSackHovers(List.of("Added items:\n  +100 Enchanted Iron (Mining Sack)\n  +300 Iron Ingot (Mining Sack)",
				"Removed items:\n  -16,000 Iron Ingot (Mining Sack)"), t0 + 20_000);
		check(t.total(Resource.IRON) == 300, "supercrafting Enchanted Iron isn't 16,000 iron mined, but the 300 mined alongside still count: " + t.total(Resource.IRON));
		t.onSackHovers(List.of("Added items:\n  +100 Enchanted Iron (Mining Sack)", "Removed items:\n  -16,000 Iron Ingot (Mining Sack)"), t0 + 60_000);
		check(t.total(Resource.IRON) == 300, "and without the supercraft message, iron turning into Enchanted Iron still isn't mined: " + t.total(Resource.IRON));

		t = new MiningTrackerAccess().make();
		t.onChat("You Supercrafted Enchanted Iron x10!", t0);
		t.onSackHovers(List.of("Added items:\n  +10 Enchanted Iron (Mining Sack)"), t0 + 20_000);
		check(t.total(Resource.IRON) == 0, "supercrafting from iron in the inventory into the sack isn't mined: " + t.total(Resource.IRON));

		// Since October 2026 Personal Compactors work inside the sacks
		System.out.println("Compactors working inside the sacks:");
		t = new MiningTrackerAccess().make();
		long mined = 0;
		for (int i = 0; i < 20; i++) {
			// 1,300 mined and 8 x 160 of it compacted, every 30 seconds
			t.onSackHovers(List.of("Added items:\n  +1,300 Emerald (Mining Sack)\n  +8 Enchanted Emerald (Large Enchanted Mining Sack)",
					"Removed items:\n  -1,280 Emerald (Mining Sack)"), t0 + i * 30_000L);
			mined += 1_300;
		}
		check(t.total(Resource.EMERALD) == mined, "26,000 mined and compacted is 26,000, not about 50,000: " + t.total(Resource.EMERALD));

		t = new MiningTrackerAccess().make();
		t.onSackHovers(List.of("Added items:\n  +500 Iron Ingot (Mining Sack)\n  +200 Enchanted Iron (Mining Sack)\n  +1 Enchanted Iron Block (Mining Sack)",
				"Removed items:\n  -32,000 Iron Ingot (Mining Sack)\n  -160 Enchanted Iron (Mining Sack)"), t0);
		check(t.total(Resource.IRON) == 500, "iron to enchanted to a block in one message counts what was mined: " + t.total(Resource.IRON));
		t.onSackHovers(List.of("Added items:\n  +1 Enchanted Iron Block (Mining Sack)", "Removed items:\n  -25,600 Iron Ingot (Mining Sack)"), t0 + 1_000);
		check(t.total(Resource.IRON) == 500, "also when the step in between isn't listed: " + t.total(Resource.IRON));
		t.onSackHovers(List.of("Added items:\n  +30 Enchanted Iron (Mining Sack)", "Removed items:\n  -4,600 Iron Ingot (Mining Sack)"), t0 + 2_000);
		check(t.total(Resource.IRON) == 700, "or when 200 mined was taken off the removed amount: " + t.total(Resource.IRON));
		t.onSackHovers(List.of("Added items:\n  +3 Enchanted Iron (Mining Sack)", "Removed items:\n  -64 Mithril (Mining Sack)\n  and 3 other items"), t0 + 3_000);
		check(t.total(Resource.IRON) == 700, "a cut-off list can't hide it: " + t.total(Resource.IRON));

		// No enchanted sack: the result lands in the inventory, the sack message follows later
		t = new MiningTrackerAccess().make();
		t.onInventory(Map.of(), false, false, t0);
		t.onInventory(Map.of("ENCHANTED_GOLD", 4), false, false, t0 + 100);
		t.tick(t0 + 10_000);
		t.onSackHovers(List.of("Added items:\n  +700 Gold Ingot (Mining Sack)", "Removed items:\n  -640 Gold Ingot (Mining Sack)"), t0 + 20_000);
		t.tick(t0 + 60_000);
		check(t.total(Resource.GOLD) == 700, "compacted into the inventory isn't counted on top: " + t.total(Resource.GOLD));
		t.onInventory(Map.of("ENCHANTED_GOLD", 5), false, false, t0 + 100_000);
		t.tick(t0 + 101_000);
		check(t.total(Resource.GOLD) == 700, "an enchanted item in the inventory waits for the next sack message");
		t.tick(t0 + 140_000);
		check(t.total(Resource.GOLD) == 860, "and counts when no sack message explains it: " + t.total(Resource.GOLD));

		t = new MiningTrackerAccess().make();
		t.onChat("[Bazaar] Claimed 640x Enchanted Iron worth 1,200,000 coins bought for 1,875 each!", t0);
		t.onSackHovers(List.of("Added items:\n  +640 Enchanted Iron (Mining Sack)\n  +50 Mithril (Mining Sack)"), t0 + 5_000);
		check(t.total(Resource.IRON) == 0 && t.total(Resource.MITHRIL) == 50, "items claimed from the Bazaar don't count, other items in the same message do");

		t = new MiningTrackerAccess().make();
		t.onChat("You have successfully transferred your items from this stash to your sacks!", t0);
		t.onSackHovers(List.of("Added items:\n  +2,000 Iron Ingot (Mining Sack)"), t0 + 5_000);
		check(t.total(Resource.IRON) == 0, "moving your stash into your sacks doesn't count");
		t.onSackHovers(List.of(ironHover), t0 + 40_000);
		check(t.total(Resource.IRON) == 1_000, "and mining afterwards does");

		System.out.println("Gemstones:");
		String ruby = "\u2764 ", jade = "\u2618 ", newSymbol = "\ue010 ";
		for (Resource gem : Resource.values()) {
			if (!gem.gemstone) continue;
			t = new MiningTrackerAccess().make();
			t.onSackAdded("Added items:\n  +1 " + newSymbol + "Rough " + gem.label + " Gemstone (Gemstone Sack)\n  +1 Flawed " + gem.label + " Gemstone (Gemstone Sack)\n  +1 "
					+ ruby + "Fine " + gem.label + " Gemstone (Gemstone Sack)", t0);
			t.onInventory(Map.of(), false, false, t0);
			t.onInventory(Map.of("ROUGH_" + gem.name() + "_GEM", 2, "FLAWLESS_" + gem.name() + "_GEM", 1), false, false, t0 + 100);
			t.tick(t0 + 60_000);
			check(t.total(gem) == 1 + 80 + 6_400 + 2 + 512_000 && t.mined().size() == 1, gem.label + ", every size, with any symbol in front: " + t.total(gem));
		}
		check(java.util.Arrays.stream(Resource.values()).filter(x -> x.gemstone).count() == 12, "all 12 of them");

		System.out.println("Blocks and other ores:");
		Object[][] kinds = {
				{Resource.COPPER, "Copper Ingot", 1, "Raw Copper", 1, "Enchanted Copper Ingot", 160, "Enchanted Copper Block", 25_600},
				{Resource.IRON, "Raw Iron", 1, "Iron Ore", 1}, {Resource.GOLD, "Raw Gold", 1, "Gold Ore", 1},
				{Resource.QUARTZ, "Nether Quartz", 1, "Enchanted Nether Quartz", 160, "Enchanted Quartz Block", 25_600},
				{Resource.UMBER, "Umber", 1, "Enchanted Umber", 160}, {Resource.TUNGSTEN, "Tungsten", 1, "Enchanted Tungsten", 160},
				{Resource.GLACITE, "Glacite", 1, "Enchanted Glacite", 160}, {Resource.SULPHUR, "Sulphur", 1, "Enchanted Sulphur", 160, "Enchanted Sulphur Cube", 25_600},
				{Resource.OBSIDIAN, "Obsidian", 1, "Enchanted Obsidian", 160},
				{Resource.GLOWSTONE, "Glowstone Dust", 1, "Glowstone", 4, "Enchanted Glowstone Dust", 160, "Enchanted Glowstone", 25_600},
				{Resource.RED_SAND, "Red Sand", 1, "Enchanted Red Sand", 160, "Enchanted Red Sand Cube", 25_600}, {Resource.SAND, "Sand", 1, "Enchanted Sand", 160},
				{Resource.MYCELIUM, "Mycelium", 1, "Enchanted Mycelium", 160, "Enchanted Mycelium Cube", 25_600},
				{Resource.NETHERRACK, "Netherrack", 1, "Enchanted Netherrack", 160}, {Resource.END_STONE, "End Stone", 1, "Enchanted End Stone", 160},
				{Resource.GRAVEL, "Gravel", 1}, {Resource.FLINT, "Flint", 1, "Enchanted Flint", 160},
				{Resource.ICE, "Ice", 1, "Packed Ice", 9, "Enchanted Ice", 160, "Enchanted Packed Ice", 25_600},
				{Resource.SNOW, "Snowball", 1, "Snow Block", 4, "Enchanted Snow Block", 640},
				{Resource.HARD_STONE, "Hard Stone", 1, "Enchanted Hard Stone", 576, "Concentrated Stone", 331_776},
				{Resource.COBBLESTONE, "Cobblestone", 1, "Enchanted Cobblestone", 160}, {Resource.STONE, "Stone", 1}};
		java.util.Set<Resource> tested = java.util.EnumSet.noneOf(Resource.class);
		for (Object[] k : kinds) {
			t = new MiningTrackerAccess().make();
			StringBuilder hover = new StringBuilder("Added items:");
			long want = 0;
			for (int i = 1; i < k.length; i += 2) {
				hover.append("\n  +3 ").append(k[i]).append(" (Mining Sack)");
				want += 3L * (Integer) k[i + 1];
			}
			t.onSackAdded(hover.toString(), t0);
			check(t.total((Resource) k[0]) == want && t.mined().size() == 1, k[0] + ", every size: " + t.total((Resource) k[0]) + " of " + want);
			tested.add((Resource) k[0]);
		}
		check(java.util.Arrays.stream(Resource.values()).filter(x -> x.block).allMatch(tested::contains), "no block left out of this test");

		t = new MiningTrackerAccess().make();
		t.onSackHovers(List.of("Added items:\n  +1,000 Hard Stone (Mining Sack)\n  +2 Enchanted Hard Stone (Mining Sack)", "Removed items:\n  -1,152 Hard Stone (Mining Sack)"), t0);
		check(t.total(Resource.HARD_STONE) == 1_000, "compacted Hard Stone, 576 at a time, isn't counted again: " + t.total(Resource.HARD_STONE));
		t.onSackHovers(List.of("Added items:\n  +40 Obsidian (Mining Sack)\n  +5 Sand (Mining Sack)\n  +7 Red Sand (Mining Sack)\n  +1 Enchanted Obsidian (Mining Sack)", "Removed items:\n  -160 Obsidian (Mining Sack)"), t0 + 1_000);
		check(t.total(Resource.OBSIDIAN) == 40 && t.total(Resource.SAND) == 5 && t.total(Resource.RED_SAND) == 7, "Sand and Red Sand stay apart, compacted Obsidian isn't counted again");
		t.onChat("[Bazaar] Bought 640x Obsidian for 12,000 coins!", t0 + 40_000);
		t.onSackAdded("Added items:\n  +650 Obsidian (Mining Sack)", t0 + 41_000);
		check(t.total(Resource.OBSIDIAN) == 50, "bought Obsidian isn't mined: " + t.total(Resource.OBSIDIAN));

		t = new MiningTrackerAccess().make();
		t.onInventory(Map.of("OBSIDIAN", 10), false, false, t0);
		t.onInventory(Map.of("OBSIDIAN", 14, "SAND:1", 3, "RAW_IRON", 6), false, false, t0 + 1_000);
		check(t.total(Resource.OBSIDIAN) == 4 && t.total(Resource.RED_SAND) == 3 && t.total(Resource.IRON) == 6, "blocks and raw ore landing in the inventory: " + t.mined());
		t.onInventory(Map.of("OBSIDIAN", 4, "SAND:1", 3, "RAW_IRON", 6), false, false, t0 + 2_000);
		t.onInventory(Map.of("OBSIDIAN", 14, "SAND:1", 3, "RAW_IRON", 6), false, false, t0 + 20_000);
		check(t.total(Resource.OBSIDIAN) == 4, "placing blocks and breaking them again isn't mining: " + t.total(Resource.OBSIDIAN));
		t.onInventory(Map.of("OBSIDIAN", 14, "SAND:1", 3, "RAW_IRON", 6), true, false, t0 + 21_000);
		t.onInventory(Map.of("OBSIDIAN", 14, "SAND:1", 3, "IRON_INGOT", 6), true, false, t0 + 22_000);
		check(t.total(Resource.IRON) == 6, "smelting raw iron doesn't count it twice: " + t.total(Resource.IRON));

		System.out.println("Where the box shows:");
		t = new MiningTrackerAccess().make();
		t.onSackAdded("Added items:\n  +5 Glowstone Dust (Nether Sack)", t0);
		check(!t.minedHere(t0 + 1_000), "drops without breaking a block don't bring up the box");
		t.onDig(t0 + 2_000);
		check(t.minedHere(t0 + 3_000) && !t.minedHere(t0 + 700_000), "breaking blocks does, for ten minutes");
		t.resetBaselines(t0 + 4_000);
		check(!t.minedHere(t0 + 5_000), "and not after you leave");

		System.out.println("Pristine:");
		t = new MiningTrackerAccess().make();
		t.onChat("PRISTINE! You found " + ruby + "Flawed Ruby Gemstone x20!", t0);
		check(t.total(Resource.RUBY) == 0, "the chat message alone doesn't count, the sack message will");
		t.onSackHovers(List.of("Added items:\n  +900 " + ruby + "Rough Ruby Gemstone (Gemstone Sack)\n  +20 " + ruby + "Flawed Ruby Gemstone (Gemstone Sack)"), t0 + 20_000);
		check(t.total(Resource.RUBY) == 2_500, "900 Rough and 20 Flawed from Pristine is 2,500: " + t.total(Resource.RUBY));

		// 960 Rough crafted into 12 Flawed in the sack, on top of the 20 from Pristine
		String mixed = "Added items:\n  +900 " + ruby + "Rough Ruby Gemstone (Gemstone Sack)\n  +32 " + ruby + "Flawed Ruby Gemstone (Gemstone Sack)";
		t = new MiningTrackerAccess().make();
		t.onChat("PRISTINE! You found " + ruby + "Flawed Ruby Gemstone x20!", t0);
		t.onSackHovers(List.of(mixed, "Removed items:\n  -960 " + ruby + "Rough Ruby Gemstone (Gemstone Sack)"), t0 + 20_000);
		check(t.total(Resource.RUBY) == 2_500, "gems compacted in the same message aren't counted, Pristine ones are: " + t.total(Resource.RUBY));

		t = new MiningTrackerAccess().make();
		t.onChat("PRISTINE! You found " + ruby + "Flawed Ruby Gemstone x20!", t0);
		t.onSackHovers(List.of("Added items:\n  +20 " + ruby + "Flawed Ruby Gemstone (Gemstone Sack)", "Removed items:\n  -5,000 " + ruby + "Rough Ruby Gemstone (Gemstone Sack)"), t0 + 20_000);
		check(t.total(Resource.RUBY) == 1_600, "selling Rough ones out of your sacks doesn't eat Pristine drops: " + t.total(Resource.RUBY));

		t = new MiningTrackerAccess().make();
		t.onChat("PRISTINE! You found " + ruby + "Flawed Ruby Gemstone x20!", t0);
		t.onSackHovers(List.of(mixed, "Removed items:\n  -64 Mithril (Mining Sack)\n  and 3 other items"), t0 + 20_000);
		check(t.total(Resource.RUBY) == 2_500, "also when the removed list is cut off: " + t.total(Resource.RUBY));
		t.onSackHovers(List.of("Added items:\n  +5 " + ruby + "Flawed Ruby Gemstone (Gemstone Sack)", "Removed items:\n  and 3 other items"), t0 + 25_000);
		check(t.total(Resource.RUBY) == 2_500, "and one Pristine message is only used once: " + t.total(Resource.RUBY));

		t = new MiningTrackerAccess().make();
		t.onChat("PRISTINE! You found " + ruby + "Flawed Ruby Gemstone x20!", t0);
		t.onChat("You Supercrafted " + ruby + "Flawed Ruby Gemstone x12!", t0 + 1_000);
		t.onSackHovers(List.of(mixed), t0 + 20_000);
		check(t.total(Resource.RUBY) == 2_500, "supercrafting Flawed ones while mining: " + t.total(Resource.RUBY));

		t = new MiningTrackerAccess().make();
		t.onInventory(Map.of(), false, false, t0);
		t.onChat("PRISTINE! You found " + jade + "Flawed Jade Gemstone x2!", t0 + 50);
		t.onInventory(Map.of("FLAWED_JADE_GEM", 2), false, false, t0 + 100);
		check(t.total(Resource.JADE) == 160, "without a sack, a Pristine drop in the inventory counts right away: " + t.total(Resource.JADE));
		t.tick(t0 + 60_000);
		check(t.total(Resource.JADE) == 160, "and only once: " + t.total(Resource.JADE));

		System.out.println("Gemstones that weren't mined:");
		String line = "\u25ac".repeat(64);
		t = new MiningTrackerAccess().make();
		for (String l : List.of(line, "  LAPIS CORPSE LOOT!", "", "  REWARDS", "    \u2620 Fine Onyx Gemstone x2", "    Glacite Powder x500", line)) t.onChat(l, t0);
		t.onSackAdded("Added items:\n  +2 \u2620 Fine Onyx Gemstone (Gemstone Sack)\n  +300 \u2620 Rough Onyx Gemstone (Gemstone Sack)", t0 + 20_000);
		check(t.total(Resource.ONYX) == 300, "2 Fine Onyx from a corpse aren't 12,800 mined, the 300 Rough are: " + t.total(Resource.ONYX));
		t.onSackAdded("Added items:\n  +1 \u2620 Fine Onyx Gemstone (Gemstone Sack)", t0 + 25_000);
		check(t.total(Resource.ONYX) == 6_700, "only what the corpse gave is left out: " + t.total(Resource.ONYX));

		t = new MiningTrackerAccess().make();
		t.onInventory(Map.of(), false, false, t0);
		t.onInventory(Map.of("FLAWLESS_RUBY_GEM", 1), false, false, t0 + 50);
		for (String l : List.of(line, "  CRYSTAL NUCLEUS LOOT BUNDLE", "    " + ruby + "Flawless Ruby Gemstone", "    " + jade + "Fine Jade Gemstone x3", line)) t.onChat(l, t0 + 100);
		t.onInventory(Map.of("FLAWLESS_RUBY_GEM", 1, "FINE_JADE_GEM", 3), false, false, t0 + 150);
		t.tick(t0 + 60_000);
		check(t.mined().isEmpty(), "a Nucleus bundle doesn't count, whether the items or the message come first: " + t.mined());

		t = new MiningTrackerAccess().make();
		t.onChat("You found " + jade + "Flawed Jade Gemstone x4 with your Metal Detector!", t0);
		t.onSackAdded("Added items:\n  +4 " + jade + "Flawed Jade Gemstone (Gemstone Sack)\n  +10 " + jade + "Rough Jade Gemstone (Gemstone Sack)", t0 + 10_000);
		check(t.total(Resource.JADE) == 10, "Metal Detector finds don't count: " + t.total(Resource.JADE));

		t = new MiningTrackerAccess().make();
		for (String l : List.of(line, "  CHEST LOCKPICKED", "", "  REWARDS", "    " + ruby + "Rough Ruby Gemstone x24", line)) t.onChat(l, t0);
		t.onSackAdded("Added items:\n  +24 " + ruby + "Rough Ruby Gemstone (Gemstone Sack)", t0 + 10_000);
		check(t.total(Resource.RUBY) == 24, "treasure chests you find while mining do: " + t.total(Resource.RUBY));

		t = new MiningTrackerAccess().make();
		t.onChat("[Bazaar] Bought 64x " + ruby + "Fine Ruby Gemstone for 1,200,000 coins!", t0);
		t.onChat("[Bazaar] Claimed 1,000x " + jade + "Rough Jade Gemstone worth 4,000 coins bought for 4 each!", t0 + 1_000);
		t.onChat("[Bazaar] Cancelled! Refunded 500x Mithril from cancelling Sell Offer!", t0 + 2_000);
		t.onSackAdded("Added items:\n  +64 " + ruby + "Fine Ruby Gemstone (Gemstone Sack)\n  +1,250 " + jade + "Rough Jade Gemstone (Gemstone Sack)\n  +530 Mithril (Mining Sack)", t0 + 20_000);
		check(t.total(Resource.RUBY) == 0 && t.total(Resource.JADE) == 250 && t.total(Resource.MITHRIL) == 30,
				"bought, claimed and refunded from the Bazaar in a row, only what was mined on top counts: " + t.mined());

		t = new MiningTrackerAccess().make();
		t.onInventory(Map.of(), false, false, t0);
		t.onChat("Moved 64 " + ruby + "Fine Ruby Gemstone from your Sacks to your inventory.", t0);
		t.onInventory(Map.of("FINE_RUBY_GEM", 64), false, false, t0 + 100);
		t.tick(t0 + 60_000);
		check(t.total(Resource.RUBY) == 0, "taking gems out of your sacks isn't mining");

		System.out.println("Things that aren't mining:");
		t = new MiningTrackerAccess().make();
		t.onInventory(Map.of("ENCHANTED_EMERALD", 64), false, false, t0);
		t.resetBaselines(t0 + 1_000);
		// A new server: the inventory is empty for a moment, then Hypixel fills it back in
		t.onInventory(Map.of(), false, false, t0 + 1_050);
		t.onInventory(Map.of("ENCHANTED_EMERALD", 64), false, false, t0 + 2_500);
		check(t.total(Resource.EMERALD) == 0, "changing servers doesn't count your whole inventory again: " + t.total(Resource.EMERALD));
		t.onInventory(Map.of("ENCHANTED_EMERALD", 64, "EMERALD", 30), false, false, t0 + 7_000);
		check(t.total(Resource.EMERALD) == 30, "mining after the inventory has loaded counts");

		t = new MiningTrackerAccess().make();
		t.onInventory(Map.of("EMERALD", 64), false, false, t0);
		t.onInventory(Map.of("EMERALD", 0), false, false, t0 + 1_000);
		t.onInventory(Map.of("EMERALD", 64), false, false, t0 + 5_000);
		check(t.total(Resource.EMERALD) == 0, "dropping items and picking them back up isn't mining");
		t.onInventory(Map.of("EMERALD", 100), false, false, t0 + 6_000);
		check(t.total(Resource.EMERALD) == 36, "picking up more than you dropped counts the extra");

		t = new MiningTrackerAccess().make();
		t.onInventory(Map.of("IRON_INGOT", 160), false, false, t0);
		// The compactor's two changes can arrive a tick apart
		t.onInventory(Map.of("IRON_INGOT", 0), false, false, t0 + 50);
		t.onInventory(Map.of("ENCHANTED_IRON", 1), false, false, t0 + 100);
		check(t.total(Resource.IRON) == 0, "a compactor whose two changes land in different ticks doesn't count 160 iron: " + t.total(Resource.IRON));

		t = new MiningTrackerAccess().make();
		t.onInventory(Map.of(), false, false, t0);
		t.onInventory(Map.of(), true, false, t0 + 50);
		// Bought from the Bazaar, menu closed, the items land a moment later
		t.onInventory(Map.of("ENCHANTED_GOLD", 10), false, false, t0 + 600);
		check(t.total(Resource.GOLD) == 0, "items arriving just after a menu closes don't count: " + t.total(Resource.GOLD));
		t.onInventory(Map.of("ENCHANTED_GOLD", 10, "GOLD_INGOT", 5), false, false, t0 + 3_000);
		check(t.total(Resource.GOLD) == 5, "but a few seconds later things count again");

		t = new MiningTrackerAccess().make();
		t.onInventory(Map.of(), false, false, t0);
		t.onCommand("pickupstash", t0 + 100);
		t.onInventory(Map.of("COAL", 640), false, false, t0 + 600);
		check(t.total(Resource.COAL) == 0, "picking up your stash doesn't count");
		t = new MiningTrackerAccess().make();
		t.onInventory(Map.of(), false, false, t0);
		t.onChat("You picked up 640 items from your material stash!", t0 + 100);
		t.onInventory(Map.of("COAL", 640), false, false, t0 + 600);
		check(t.total(Resource.COAL) == 0, "also when it's picked up by clicking the chat message");

		t = new MiningTrackerAccess().make();
		t.onInventory(Map.of(), false, false, t0);
		t.onInventory(Map.of("EMERALD", 20), false, false, t0 + 100);
		// If an item passes through the inventory on its way into a sack, it was counted on the way in
		t.onInventory(Map.of(), false, false, t0 + 200);
		t.onSackAdded("Added items:\n  +20 Emerald (Mining Sack)", t0 + 20_000);
		check(t.total(Resource.EMERALD) == 20, "an item that goes from the inventory into a sack counts once: " + t.total(Resource.EMERALD));

		t = new MiningTrackerAccess().make();
		t.onPowder("Mithril", 1_000, PowderSource.SCOREBOARD, t0);
		t.onInventory(Map.of(), true, false, t0 + 400);
		t.onPowder("Mithril", 150_000, PowderSource.SCOREBOARD, t0 + 500);
		check(t.total(Resource.MITHRIL_POWDER) == 0, "powder refunded from the Heart of the Mountain menu isn't mined");
		t.onPowder("Mithril", 150_300, PowderSource.SCOREBOARD, t0 + 5_000);
		check(t.total(Resource.MITHRIL_POWDER) == 300, "powder after the menu closes counts");

		t = new MiningTrackerAccess().make();
		List<String> said = new java.util.ArrayList<>();
		t.debug(said::add);
		t.onSackAdded("Added items:\n  +1,200 Mithril (Mining Sack)", t0);
		t.onInventory(Map.of(), false, false, t0);
		t.onInventory(Map.of("TITANIUM_ORE", 2), false, false, t0 + 100);
		check(said.equals(List.of("+1,200 Mithril from sack", "+2 Titanium from inventory")), "debug says what was counted and where from: " + said);

		System.out.println("Inventory:");
		t = new MiningTrackerAccess().make();
		t.onInventory(Map.of("IRON_INGOT", 10), false, false, t0);
		check(t.total(Resource.IRON) == 0, "first look is only a starting point");
		t.onInventory(Map.of("IRON_INGOT", 40), false, false, t0 + 50);
		check(t.total(Resource.IRON) == 30, "picking up 30 iron");
		t.onInventory(Map.of("IRON_INGOT", 30, "ENCHANTED_IRON", 1), false, false, t0 + 100);
		t.tick(t0 + 100);
		t.tick(t0 + 40_000);
		check(t.total(Resource.IRON) == 180, "a compactor turning 160 iron into 1 Enchanted Iron while picking up 150 more adds 150, not 160 twice: " + t.total(Resource.IRON));
		t.onInventory(Map.of("IRON_INGOT", 0, "ENCHANTED_IRON", 1), false, false, t0 + 40_150);
		check(t.total(Resource.IRON) == 180, "dropping or selling items doesn't subtract");
		t.onInventory(Map.of("IRON_INGOT", 500, "ENCHANTED_IRON", 1), true, false, t0 + 40_200);
		check(t.total(Resource.IRON) == 180, "items from a chest or trade (menu open) don't count");
		t.onInventory(Map.of("IRON_INGOT", 500, "ENCHANTED_IRON", 1), false, false, t0 + 40_250);
		check(t.total(Resource.IRON) == 180, "and closing the menu doesn't count them either");

		System.out.println("Sack withdrawals and deposits:");
		t = new MiningTrackerAccess().make();
		t.onInventory(Map.of(), false, false, t0);
		t.onChat("Moved 64 Mithril from your Sacks to your inventory.", t0);
		t.onInventory(Map.of("MITHRIL_ORE", 64), false, false, t0 + 100);
		check(t.total(Resource.MITHRIL) == 0, "taking 64 Mithril out of your sacks isn't mining");
		t.onInventory(Map.of("MITHRIL_ORE", 74), false, false, t0 + 200);
		check(t.total(Resource.MITHRIL) == 10, "but mining 10 more right after is");
		t.onInventory(Map.of("MITHRIL_ORE", 74), false, false, t0 + 10_000);
		t.onInventory(Map.of("MITHRIL_ORE", 0), true, true, t0 + 11_000);
		t.onSackAdded("Added items:\n  +74 Mithril (Mining Sack)\n  +5 Mithril (Mining Sack)", t0 + 20_000);
		check(t.total(Resource.MITHRIL) == 15, "putting mined Mithril into a sack by hand isn't counted twice: " + t.total(Resource.MITHRIL));
		t.onSackAdded("Added items:\n  +20 Mithril (Mining Sack)", t0 + 200_000);
		check(t.total(Resource.MITHRIL) == 35, "the hand-deposit allowance runs out");

		System.out.println("Powder:");
		t = new MiningTrackerAccess().make();
		t.onPowder("Mithril", 35_000, PowderSource.SCOREBOARD, t0);
		check(t.total(Resource.MITHRIL_POWDER) == 0, "first powder reading is a starting point");
		t.onPowder("Mithril", 35_120, PowderSource.SCOREBOARD, t0 + 500);
		check(t.total(Resource.MITHRIL_POWDER) == 120, "powder gained");
		t.onPowder("Mithril", 35_000, PowderSource.TAB, t0 + 600);
		t.onPowder("Mithril", 35_120, PowderSource.TAB, t0 + 700);
		check(t.total(Resource.MITHRIL_POWDER) == 120, "the tab list is ignored while the scoreboard shows powder (no double count)");
		t.onPowder("Mithril", 5_000, PowderSource.SCOREBOARD, t0 + 1000);
		t.onPowder("Mithril", 5_050, PowderSource.SCOREBOARD, t0 + 1500);
		check(t.total(Resource.MITHRIL_POWDER) == 170, "spending powder on HotM resets the starting point");
		t.onPowder("Glacite", 1_000, PowderSource.TAB, t0 + 20_000);
		t.onPowder("Glacite", 1_300, PowderSource.TAB, t0 + 20_500);
		check(t.total(Resource.GLACITE_POWDER) == 300, "tab list is used when the scoreboard has no powder");
		t.onPowder("Gemstone", 10, PowderSource.SCOREBOARD, t0 + 30_000);
		t.onPowder("Gemstone", 9_000_000, PowderSource.SCOREBOARD, t0 + 30_500);
		check(t.total(Resource.GEMSTONE_POWDER) == 0, "a huge jump (profile switch) isn't counted");
		t.onPowder("Mithril", -1, PowderSource.SCOREBOARD, t0 + 31_000);
		t.onPowder("Mithril", 5_060, PowderSource.SCOREBOARD, t0 + 31_500);
		check(t.total(Resource.MITHRIL_POWDER) == 180, "unreadable numbers are skipped: " + t.total(Resource.MITHRIL_POWDER));

		System.out.println("Time and rates:");
		t = new MiningTrackerAccess().make();
		long now = t0;
		t.tick(now);
		for (int i = 0; i < 60; i++) {
			now += 1000;
			t.onSackAdded("Added items:\n  +10 Mithril (Mining Sack)", now);
			t.tick(now);
		}
		check(Math.abs(t.activeMs() - 59_000) <= 1000, "a minute of mining is about a minute: " + t.activeMs());
		double ph = t.perHour(Resource.MITHRIL);
		check(ph > 34_000 && ph < 38_000, "600 a minute is about 36,000 an hour: " + Math.round(ph));
		for (int i = 0; i < 300; i++) {
			now += 1000;
			t.tick(now);
		}
		check(t.activeMs() < 125_000 && !t.active(now), "the timer stops a minute after the last gain: " + t.activeMs());
		t.reset();
		check(t.mined().isEmpty() && t.activeMs() == 0, "reset");

		System.out.println("Goals:");
		check(Goals.parse("100k") == 100_000 && Goals.parse("1.5m") == 1_500_000 && Goals.parse("25,000") == 25_000
				&& Goals.parse("2B") == 2_000_000_000L && Goals.parse(" 750 ") == 750, "amounts: 100k, 1.5m, 25,000, 2B, 750");
		check(Goals.resource("red_sand") == Resource.RED_SAND && Goals.resource("Obsidian") == Resource.OBSIDIAN && Goals.resource("snowball") == Resource.SNOW
				&& Goals.resource("hard stone") == Resource.HARD_STONE, "goal names for blocks");
		check(Goals.parse("") == 0 && Goals.parse(null) == 0, "empty means no goal");
		check(Goals.parse("abc") == -1 && Goals.parse("-5") == -1 && Goals.parse("1.2.3k") == -1 && Goals.parse("k") == -1, "nonsense is refused");
		check(Goals.resource("mithril_powder") == Resource.MITHRIL_POWDER && Goals.resource("Gemstone Powder") == Resource.GEMSTONE_POWDER
				&& Goals.resource("gold") == Resource.GOLD && Goals.resource("ruby") == Resource.RUBY && Goals.resource("wheat") == null, "item names");
		TrackerConfig cfg = new TrackerConfig();
		t = new MiningTrackerAccess().make();
		t.onGain(cfg.goals::add);
		t.onSackAdded("Added items:\n  +500 Mithril (Mining Sack)", t0);
		cfg.goals.set(Resource.MITHRIL, 1_000);
		check(cfg.goals.progress(Resource.MITHRIL) == 0 && cfg.goals.left(Resource.MITHRIL) == 1_000, "a new goal counts from when it's set, not what was mined before");
		t.onSackAdded("Added items:\n  +300 Mithril (Mining Sack)\n  +50 Titanium (Mining Sack)", t0 + 1_000);
		check(cfg.goals.progress(Resource.MITHRIL) == 300 && cfg.goals.left(Resource.MITHRIL) == 700, "mining counts towards it");
		check(!cfg.goals.has(Resource.TITANIUM) && cfg.goals.progress(Resource.TITANIUM) == 0, "items without a goal are left alone");
		t.reset();
		check(cfg.goals.progress(Resource.MITHRIL) == 300, "resetting the tracker keeps goal progress");
		cfg.goals.set(Resource.MITHRIL, 2_000);
		check(cfg.goals.progress(Resource.MITHRIL) == 300 && cfg.goals.left(Resource.MITHRIL) == 1_700, "changing the amount keeps the progress");
		check(cfg.goals.pollReached().isEmpty(), "not reached yet");
		t.onSackAdded("Added items:\n  +5,000 Mithril (Mining Sack)", t0 + 2_000);
		check(cfg.goals.done(Resource.MITHRIL) && cfg.goals.left(Resource.MITHRIL) == 0, "reached");
		check(cfg.goals.pollReached().equals(List.of(Resource.MITHRIL)) && cfg.goals.pollReached().isEmpty(), "announced once");
		t.onSackAdded("Added items:\n  +5 Mithril (Mining Sack)", t0 + 3_000);
		check(cfg.goals.pollReached().isEmpty(), "and not again for more mining");
		cfg.goals.set(Resource.MITHRIL, 10_000);
		check(!cfg.goals.done(Resource.MITHRIL) && cfg.goals.progress(Resource.MITHRIL) == 5_305, "raising a finished goal carries on from everything mined since it was set: " + cfg.goals.progress(Resource.MITHRIL));
		cfg.goals.set(Resource.MITHRIL, 0);
		check(!cfg.goals.has(Resource.MITHRIL), "0 or empty clears it");

		check(Goals.eta(1_000, 2_000) == 1_800_000, "1,000 left at 2,000/h is 30 minutes");
		check(Goals.eta(1_000, -1) == -1 && Goals.eta(1_000, 0) == -1, "no rate, no time");
		check(Goals.eta(0, -1) == 0, "nothing left takes no time");
		check(Goals.eta(30_000).equals("<1m") && Goals.eta(4_320_000).equals("1h 12m") && Goals.eta(2L * 86_400_000 + 5 * 3_600_000).equals("2d 5h"), "time text");

		t = new MiningTrackerAccess().make();
		cfg = new TrackerConfig();
		t.onGain(cfg.goals::add);
		cfg.goals.set(Resource.GOLD, 10_000);
		check(TrackerHud.goalLine(t, cfg.goals, Resource.GOLD).equals("0% \u00b7 10,000 left"), "box line before there's a rate: " + TrackerHud.goalLine(t, cfg.goals, Resource.GOLD));
		t.onSackAdded("Added items:\n  +1,000 Gold Ingot (Mining Sack)", t0);
		for (long tm = t0; tm <= t0 + 36_000; tm += 50) t.tick(tm);
		// 1,000 in 36 s is 100k/h, so the 9,000 left take 5.4 minutes
		check(TrackerHud.goalLine(t, cfg.goals, Resource.GOLD).equals("10% \u00b7 9,000 left \u00b7 5m"), "with a rate: " + TrackerHud.goalLine(t, cfg.goals, Resource.GOLD));
		t.onSackAdded("Added items:\n  +9,000 Gold Ingot (Mining Sack)", t0 + 37_000);
		check(TrackerHud.goalLine(t, cfg.goals, Resource.GOLD).equals("Goal done: 10,000"), "done: " + TrackerHud.goalLine(t, cfg.goals, Resource.GOLD));

		System.out.println("Goals are saved:");
		try {
			Path dir = Files.createTempDirectory("ofa-goals");
			cfg = new TrackerConfig();
			cfg.load(dir);
			cfg.goals.set(Resource.MITHRIL_POWDER, 250_000);
			cfg.goals.add(Resource.MITHRIL_POWDER, 12_345);
			check(cfg.goals.dirty(), "changes are marked for saving");
			cfg.save();
			check(!cfg.goals.dirty(), "and unmarked once saved");
			TrackerConfig again = new TrackerConfig();
			again.load(dir);
			check(again.goals.target(Resource.MITHRIL_POWDER) == 250_000 && again.goals.progress(Resource.MITHRIL_POWDER) == 12_345,
					"goal and progress come back after a restart");
			check(again.goals.pollReached().isEmpty() && !again.goals.dirty(), "loading doesn't announce or re-save anything");
			again.goals.clear(Resource.MITHRIL_POWDER);
			again.save();
			TrackerConfig third = new TrackerConfig();
			third.load(dir);
			check(third.goals.set().isEmpty(), "a cleared goal stays cleared");
		} catch (java.io.IOException e) {
			check(false, "temp dir: " + e);
		}

		System.out.println("Goal command:");
		try {
			cfg = new TrackerConfig();
			cfg.load(Files.createTempDirectory("ofa-cmd"));
		} catch (java.io.IOException e) {
			throw new IllegalStateException(e);
		}
		t = new MiningTrackerAccess().make();
		check(GoalCommand.list(cfg, t).contains("No goals set"), "/ofa goal with none set");
		check(GoalCommand.run(cfg, t, "titanium", "5k").contains("Counting from now") && cfg.goals.target(Resource.TITANIUM) == 5_000, "/ofa goal titanium 5k");
		cfg.goals.add(Resource.TITANIUM, 100);
		check(GoalCommand.run(cfg, t, "titanium", "6k").contains("kept your progress: 100"), "changing it says the progress was kept");
		check(GoalCommand.list(cfg, t).contains("Titanium: 100 / 6,000"), "/ofa goal lists it: " + GoalCommand.list(cfg, t));
		check(GoalCommand.run(cfg, t, "titanium", "restart").contains("from zero") && cfg.goals.progress(Resource.TITANIUM) == 0, "restart");
		check(GoalCommand.run(cfg, t, "titanium", "lots").contains("isn't an amount") && cfg.goals.target(Resource.TITANIUM) == 6_000, "a bad amount changes nothing");
		check(GoalCommand.run(cfg, t, "wheat", "5k").contains("No item called"), "an unknown item");
		check(GoalCommand.run(cfg, t, "titanium", "clear").contains("Cleared") && !cfg.goals.has(Resource.TITANIUM), "clear");

		System.out.println("In the hub:");
		TrackerConfig.INSTANCE.enabled = true;
		ModEntry own = OwnSettings.entry("oneforall");
		Library lib = Library.build(List.of(own));
		Feature tracker = lib.features.stream().filter(f -> f.title.equals("Mining Tracker")).findFirst().orElse(null);
		check(lib.features.size() == 1 && tracker != null, "the tracker is one card: " + lib.features);
		if (tracker != null) {
			check(tracker.place.topic() == Topics.MINING, "in Mining: " + tracker.place.topic().name);
			check(tracker.hasToggle() && tracker.isOn(), "its switch is the Enabled setting");
			tracker.toggle();
			check(!TrackerConfig.INSTANCE.enabled, "and switching it changes the tracker");
			check(tracker.main().options.size() >= 18, "with its options inside: " + tracker.main().options.size());
		}

		System.out.println(failures == 0 ? "ALL PASSED" : failures + " FAILED");
		System.exit(failures == 0 ? 0 : 1);
	}

	/** Fresh trackers for each test, rather than the shared one. */
	static final class MiningTrackerAccess {
		MiningTracker make() {
			try {
				var c = MiningTracker.class.getDeclaredConstructor();
				c.setAccessible(true);
				return c.newInstance();
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}
	}
}

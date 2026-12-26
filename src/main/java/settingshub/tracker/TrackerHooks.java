package settingshub.tracker;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import settingshub.core.Hub;
import settingshub.ui.GuiDraw;

/** Feeds the game's chat, inventory, tab list and scoreboard to {@link MiningTracker}, and draws its box. */
public final class TrackerHooks {
	private static final Pattern SCOREBOARD_POWDER = Pattern.compile("᠅ (Gemstone|Mithril|Glacite)(?: Powder)?: ([\\d,.]+)");
	private static final Pattern TAB_POWDER = Pattern.compile("^\\s*(Mithril|Gemstone|Glacite): ([\\d,.]+)\\s*$");
	private static final Pattern AREA = Pattern.compile("^\\s*Area: (.+?)\\s*$");

	private static ClientLevel lastLevel;
	private static int ticks;
	/** The tab list's "Area:" line, null when there isn't one. */
	private static String area;
	private static GuiDraw draw;
	private static long lastGoalSave;

	private TrackerHooks() {}

	public static void register() {
		TrackerConfig config = TrackerConfig.INSTANCE;
		MiningTracker.INSTANCE.onGain(config.goals::add);
		ClientSendMessageEvents.COMMAND.register(command -> MiningTracker.INSTANCE.onCommand(command, System.currentTimeMillis()));
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
			if (config.goals.dirty()) config.save();
		});
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) return;
			try {
				onChat(message);
			} catch (RuntimeException e) {
				Hub.LOG.debug("[One For All] tracker couldn't read a chat message", e);
			}
		});
		// SkyHanni's "Hide Sacks Change" and chat filters cancel the sack message; it still counts
		ClientReceiveMessageEvents.GAME_CANCELED.register((message, overlay) -> {
			if (overlay) return;
			try {
				onChat(message);
			} catch (RuntimeException e) {
				Hub.LOG.debug("[One For All] tracker couldn't read a hidden chat message", e);
			}
		});
		// Blocks that break in one hit never count as "being broken"
		ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) -> MiningTracker.INSTANCE.onDig(System.currentTimeMillis()));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			try {
				tick(mc);
			} catch (RuntimeException e) {
				Hub.LOG.debug("[One For All] tracker tick failed", e);
			}
		});
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
				Identifier.fromNamespaceAndPath(Hub.MOD_ID, "mining_tracker"), (g, delta) -> render(g));
	}

	/** "/ofa tracker debug": every counted gain is said in chat. Returns whether it's now on. */
	public static boolean toggleDebug() {
		MiningTracker t = MiningTracker.INSTANCE;
		if (t.debugging()) {
			t.debug(null);
			return false;
		}
		t.debug(line -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null) mc.player.sendSystemMessage(Component.literal("§8[OFA debug]§7 " + line));
			Hub.LOG.info("[One For All] tracker: {}", line);
		});
		return true;
	}

	// ---- chat ---------------------------------------------------------------------------------

	private static void onChat(Component message) {
		long now = System.currentTimeMillis();
		String plain = strip(message.getString());
		MiningTracker t = MiningTracker.INSTANCE;
		if (plain.startsWith("[Sacks]")) {
			// The items are listed in the hover text of the "+N items" and "-N items" parts. Several
			// pieces of the text carry the same hover; the tracker reads one of each kind.
			List<Component> parts = new ArrayList<>();
			collect(message, parts, 0);
			List<String> hovers = new ArrayList<>();
			for (Component part : parts) {
				if (part.getStyle().getHoverEvent() instanceof HoverEvent.ShowText show) hovers.add(strip(show.value().getString()));
			}
			t.onSackHovers(hovers, now);
			return;
		}
		t.onChat(plain, now);
	}

	private static void collect(Component c, List<Component> out, int depth) {
		if (depth > 8) return;
		out.add(c);
		for (Component sibling : c.getSiblings()) collect(sibling, out, depth + 1);
	}

	// ---- every tick ---------------------------------------------------------------------------

	private static void tick(Minecraft mc) {
		MiningTracker t = MiningTracker.INSTANCE;
		long now = System.currentTimeMillis();
		if (mc.level != lastLevel) {
			lastLevel = mc.level;
			t.resetBaselines(now);
			area = null;
		}
		if (mc.player == null || mc.level == null) return;

		Screen screen = mc.gui.screen();
		boolean menu = screen instanceof AbstractContainerScreen<?>;
		boolean sackMenu = menu && strip(screen.getTitle().getString()).toLowerCase(Locale.ROOT).contains("sack");
		t.onInventory(inventory(mc.player.getInventory()), menu, sackMenu, now);

		if (mc.gameMode != null && mc.gameMode.isDestroying()) t.onDig(now);

		if (++ticks % 10 == 0) {
			readScoreboard(mc.level.getScoreboard(), now);
			readTab(mc.getConnection(), now);
		}
		t.tick(now);
		goals(mc, now);
	}

	private static void goals(Minecraft mc, long now) {
		TrackerConfig c = TrackerConfig.INSTANCE;
		for (MiningTracker.Resource r : c.goals.pollReached()) {
			mc.player.sendSystemMessage(Component.literal("§6[One For All]§r Goal reached: §a"
					+ Goals.plain(c.goals.target(r)) + " " + r.label + "§r!"));
			c.save();
		}
		// Progress is saved once a minute, so a crash loses at most a minute of it
		if (c.goals.dirty() && now - lastGoalSave > 60_000) {
			lastGoalSave = now;
			c.save();
		}
	}

	private static Map<String, Integer> inventory(Inventory inv) {
		Map<String, Integer> counts = new HashMap<>();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (stack.isEmpty()) continue;
			CustomData data = stack.get(DataComponents.CUSTOM_DATA);
			if (data == null) continue;
			String id = data.copyTag().getStringOr("id", "");
			if (MiningTracker.tracks(id)) counts.merge(id, stack.getCount(), Integer::sum);
		}
		return counts;
	}

	private static void readScoreboard(Scoreboard board, long now) {
		Objective sidebar = board.getDisplayObjective(DisplaySlot.SIDEBAR);
		if (sidebar == null) return;
		for (PlayerScoreEntry entry : board.listPlayerScores(sidebar)) {
			if (entry.isHidden()) continue;
			PlayerTeam team = board.getPlayersTeam(entry.owner());
			String line = strip(PlayerTeam.formatNameForTeam(team, entry.ownerName()).getString());
			Matcher m = SCOREBOARD_POWDER.matcher(line);
			if (m.find()) MiningTracker.INSTANCE.onPowder(m.group(1), number(m.group(2)), MiningTracker.PowderSource.SCOREBOARD, now);
		}
	}

	private static void readTab(ClientPacketListener connection, long now) {
		if (connection == null) return;
		Collection<PlayerInfo> infos = connection.getListedOnlinePlayers();
		// Hypixel orders the tab list by the hidden entry names
		List<PlayerInfo> sorted = new ArrayList<>(infos);
		sorted.sort(Comparator.comparing(p -> p.getProfile().name()));
		String foundArea = null;
		boolean inPowders = false;
		for (PlayerInfo info : sorted) {
			Component name = info.getTabListDisplayName();
			if (name == null) {
				inPowders = false;
				continue;
			}
			String line = strip(name.getString());
			Matcher a = AREA.matcher(line);
			if (a.matches()) foundArea = a.group(1);
			if (line.trim().startsWith("Powders")) {
				inPowders = true;
				continue;
			}
			if (inPowders) {
				Matcher m = TAB_POWDER.matcher(line);
				if (m.matches()) MiningTracker.INSTANCE.onPowder(m.group(1), number(m.group(2)), MiningTracker.PowderSource.TAB, now);
				else inPowders = false;
			}
		}
		area = foundArea;
	}

	static boolean miningArea(String area) {
		if (area == null) return false;
		String a = area.toLowerCase(Locale.ROOT);
		return a.contains("dwarven") || a.contains("crystal hollows") || a.contains("mineshaft") || a.contains("golemforge")
				|| a.contains("gold mine") || a.contains("deep caverns") || a.contains("glacite");
	}

	// ---- drawing ------------------------------------------------------------------------------

	private static void render(GuiGraphicsExtractor g) {
		TrackerConfig c = TrackerConfig.INSTANCE;
		MiningTracker t = MiningTracker.INSTANCE;
		if (!c.enabled) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		long now = System.currentTimeMillis();
		boolean show = miningArea(area) || t.minedHere(now) || (area == null || !c.onlyInMiningAreas) && t.recent(now);
		if (!show) return;
		if (draw == null) draw = new GuiDraw(mc.font);
		GuiDraw d = draw.frame(g);
		int[] size = TrackerHud.size(d, t, c, now);
		float s = (float) c.scale;
		int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
		float x = (float) (c.x / 100.0 * Math.max(0, sw - size[0] * s));
		float y = (float) (c.y / 100.0 * Math.max(0, sh - size[1] * s));
		g.pose().pushMatrix();
		g.pose().translate(Math.round(x), Math.round(y));
		g.pose().scale(s, s);
		TrackerHud.draw(d, t, c, now);
		g.pose().popMatrix();
	}

	// ---- helpers ------------------------------------------------------------------------------

	private static String strip(String s) {
		return s == null ? "" : s.replaceAll("§.", "");
	}

	private static long number(String s) {
		try {
			return Long.parseLong(s.replace(",", "").replace(".", ""));
		} catch (NumberFormatException e) {
			return -1;
		}
	}
}

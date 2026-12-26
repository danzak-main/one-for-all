package settingshub.ui;

import static settingshub.ui.Pixels.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import settingshub.core.Backups;
import settingshub.core.Feature;
import settingshub.core.History;
import settingshub.core.Hub;
import settingshub.core.Impl;
import settingshub.core.Library;
import settingshub.core.ModEntry;
import settingshub.core.Prefs;
import settingshub.core.Search;
import settingshub.core.Setting;
import settingshub.core.Topic;
import settingshub.core.Topics;

/**
 * The whole hub screen, drawn through {@link Draw} so it has no Minecraft in it.
 *
 * Layout: a window with the categories on the left, and on the right a banner in the category's
 * colours, a tab per subcategory and the features as cards with one switch each. A feature with
 * more to set, or that several mods have, pops out as its own floating island beside the window.
 * Islands can be dragged around, several can be open, and they stay open while you look elsewhere.
 *
 * Drawing is immediate: every frame lays out and draws everything and records where each
 * clickable thing ended up, and clicks are matched against what was drawn last frame.
 */
public final class HubView {

	public interface Host {
		Library library();

		/** Opens the mod's own menu at this feature. */
		void openInMod(Impl impl);

		String version();

		/** Opens a web page, after the game's usual "open this link?" prompt. */
		default void openLink(String url) {}

		/** Opens the game's key bind settings. */
		default void openKeyBinds() {}
	}

	/** The lists at the top of the sidebar that aren't one of the {@link Topics}. */
	public enum Special { OWN, FAVOURITES, CONFLICTS }

	/** What can be open on top of everything. */
	public enum Popup { MORE, MENU, MOVE, CHANGES, BACKUPS, MODS }

	// ---- colours ---------------------------------------------------------------------------
	static final int GOLD = 0xFFF0B03C, GOLD_BRIGHT = 0xFFFFE09A;
	static final int TEXT = 0xFFE6E6EE, DIM = 0xFFB4B4C4, FAINT = 0xFF7C7A8C, RED = 0xFFE05A50;
	private static final int WINDOW = 0xFF16161D, SIDEBAR = 0xFF101016, CARD = 0xFF20202A, INSET = 0xFF15151D, ISLAND = 0xFF1D1D27;
	private static final int BUTTON = 0xFF2F2F3B, GLASS = 0xD20C0C12;
	private static final int[] RAINBOW = {0xFFFF6B6B, 0xFFFF9A4D, 0xFFFFD24D, 0xFFC9EE55, 0xFF6FE07A, 0xFF4FE0C0,
			0xFF55C8FF, 0xFF7F9CFF, 0xFFB283FF, 0xFFE878F0, 0xFFFF78B4};

	// ---- sizes -----------------------------------------------------------------------------
	private static final int ISLAND_W = 208, ISLAND_HEAD = 32, SIDE_ROW = 21, PAD = 8, GAP = 6;
	private static final int OFF = -10000;

	private final Host host;

	// ---- state -----------------------------------------------------------------------------
	private ModEntry modFilter;
	private Topic topic;
	private Topic.Sub sub;
	private Special special;
	private final List<Island> islands = new ArrayList<>();
	private Island grabbed;
	private double grabX, grabY;
	private Popup popup;
	private Feature menuFor;
	private int menuX, menuY;
	private Feature moving;
	private Topic moveTopic;
	private double moveScroll, moveSubScroll;
	private int moveSplitX, moveViewH;
	private boolean confirmUndoAll;
	private String confirmRestore;
	private double popupScroll;
	private int popupContentH, popupViewH;
	private List<Backups.Backup> backupList;
	private List<String> coveredCache = List.of();
	private String pendingCache;
	private String notice;
	private long noticeUntil;
	private final TextField search = new TextField(48);
	private boolean searchFocused;
	private Setting editing;
	private final TextField editField = new TextField(256);
	private Setting dragging;
	private int dragX0, dragW;
	private double scroll, sideScroll, tabScroll;
	private boolean revealTopic, revealTab;
	private Feature reveal;
	private int lastCols, lastStep = 1;
	private final Map<String, Float> anim = new HashMap<>();

	// ---- per-frame layout --------------------------------------------------------------------
	private int sw, sh, wx, wy, ww, wh;
	private boolean compact;
	private int sideW, sideTop, sideH, contX, contW, tabsY, tabsH, listY, listH, contentHeight;
	/** The mouse as the part being drawn sees it: far away while something else is on top. */
	private int mx, my;
	private final List<Hit> hits = new ArrayList<>();
	private final List<Hit> lastHits = new ArrayList<>();
	private int clipX0 = Integer.MIN_VALUE, clipY0 = Integer.MIN_VALUE, clipX1 = Integer.MAX_VALUE, clipY1 = Integer.MAX_VALUE;
	private int layer;
	private Island owner;
	private List<String> tooltip;

	public HubView(Host host) {
		this.host = host;
	}

	/** A feature's options, floating beside the window. */
	private static final class Island {
		Feature feature;
		int x, y;
		/** Height without the rocks under it, as last drawn. */
		int h;
		double scroll;
		int listY, listH, contentH;
		/** Rises into place when it opens. */
		float drop = 14;
		/** The option last under the mouse, explained at the bottom. */
		Setting hot;
		/** An option to scroll to once it's drawn. */
		Setting goTo;

		Island(Feature feature) {
			this.feature = feature;
		}

		boolean placed;

		boolean contains(double px, double py) {
			return px >= x && px < x + ISLAND_W && py >= y && py < y + h;
		}
	}

	// ==========================================================================================
	// State helpers
	// ==========================================================================================

	private Library lib() {
		return host.library();
	}

	/** Shows a topic (and optionally one of its subcategories), as clicking it in the sidebar does. */
	public void select(Topic topic, Topic.Sub sub) {
		if (this.topic != topic || special != null) {
			revealTopic = true;
			tabScroll = 0;
		}
		this.topic = topic;
		this.sub = sub;
		special = null;
		revealTab = true;
		leaveSearch();
	}

	public void select(Special which) {
		special = which;
		sub = null;
		revealTopic = true;
		tabScroll = 0;
		leaveSearch();
	}

	private void leaveSearch() {
		scroll = 0;
		search.clear();
		searchFocused = false;
	}

	/** Shows only this mod's features, or every mod's with null. */
	public void filter(ModEntry mod) {
		modFilter = mod;
		sub = null;
		scroll = 0;
	}

	/** Pops the feature out as an island, or brings its island to the front. */
	public void open(Feature feature) {
		for (Island island : islands) {
			if (island.feature != feature) continue;
			raise(island);
			return;
		}
		Island opened = new Island(feature);
		// Opened from a search result: go straight to the option that matched
		if (searching()) lib().search(search.text(), modFilter);
		Search.Match match = searching() ? lib().match(feature) : null;
		if (match != null) opened.hot = opened.goTo = match.option();
		islands.add(opened);
		reveal = feature;
	}

	public boolean isOpen(Feature feature) {
		for (Island island : islands) if (island.feature == feature) return true;
		return false;
	}

	public void close(Feature feature) {
		islands.removeIf(island -> island.feature == feature);
		dropEdit();
	}

	public void closeIslands() {
		islands.clear();
		dropEdit();
	}

	private void dropEdit() {
		commitEdit();
		grabbed = null;
	}

	private void raise(Island island) {
		if (islands.isEmpty() || islands.get(islands.size() - 1) == island) return;
		if (islands.remove(island)) islands.add(island);
	}

	public void setSearch(String text) {
		search.set(text);
		scroll = 0;
	}

	/** Opens one of the popups that don't belong to a feature. */
	public void show(Popup which) {
		closePopups();
		popup = which;
		popupScroll = 0;
		if (which == Popup.BACKUPS) refreshBackups();
	}

	/** The right-click menu of a feature. */
	public void menu(Feature feature, int x, int y) {
		closePopups();
		popup = Popup.MENU;
		menuFor = feature;
		menuX = x;
		menuY = y;
	}

	/** The picker for which category a feature belongs in. */
	public void move(Feature feature) {
		closePopups();
		popup = Popup.MOVE;
		moving = feature;
		moveTopic = feature.place.topic();
		moveScroll = 0;
		moveSubScroll = 0;
	}

	private void closePopups() {
		popup = null;
		menuFor = null;
		moving = null;
		confirmRestore = null;
		confirmUndoAll = false;
	}

	/**
	 * Call after the library was rebuilt (coming back from a mod's own menu): finds the same mod
	 * filter and open islands again in the new one, so the view stays where it was.
	 */
	public void libraryChanged() {
		closePopups();
		editing = null;
		dragging = null;
		grabbed = null;
		reveal = null;
		if (modFilter != null) {
			String id = modFilter.id;
			modFilter = null;
			for (ModEntry mod : lib().mods) if (mod.id.equals(id)) modFilter = mod;
		}
		islands.removeIf(island -> {
			island.hot = null;
			Feature old = island.feature;
			for (Feature f : lib().features) {
				if (!f.title.equals(old.title) || !shares(f, old)) continue;
				island.feature = f;
				return false;
			}
			return true;
		});
	}

	/** Whether two features from different libraries hold the same mod's version of something. */
	private static boolean shares(Feature a, Feature b) {
		for (Impl x : a.impls) for (Impl y : b.impls) if (Prefs.key(x).equals(Prefs.key(y))) return true;
		return false;
	}

	/** A short message at the bottom of the window for a few seconds. */
	private void say(String text) {
		notice = text;
		noticeUntil = System.currentTimeMillis() + 4000;
	}

	private boolean searching() {
		return !search.text().isBlank();
	}

	private void ensureTopic() {
		if (special == Special.CONFLICTS && lib().conflicts(modFilter).isEmpty()) special = null;
		if (special == Special.OWN && own().isEmpty()) special = null;
		if (topic != null && lib().count(topic, null, modFilter) > 0) return;
		sub = null;
		for (Topic t : Theme.ORDER) {
			if (lib().count(t, null, modFilter) == 0) continue;
			topic = t;
			return;
		}
		topic = Theme.ORDER.get(0);
	}

	/** One For All's own features. */
	private List<Feature> own() {
		List<Feature> out = new ArrayList<>();
		for (Feature f : lib().features) {
			if (isOwn(f) && (modFilter == null || f.hasMod(modFilter))) out.add(f);
		}
		return out;
	}

	private static boolean isOwn(Feature f) {
		for (Impl impl : f.impls) if (impl.mod.id.equals(Hub.MOD_ID)) return true;
		return false;
	}

	/** The features the list shows right now, in order. */
	private List<Feature> listed() {
		if (searching()) return lib().search(search.text(), modFilter);
		if (special != null) {
			return switch (special) {
				case OWN -> own();
				case FAVOURITES -> lib().favourites(modFilter);
				case CONFLICTS -> lib().conflicts(modFilter);
			};
		}
		if (sub != null) return lib().in(topic, sub, modFilter);
		List<Feature> out = new ArrayList<>();
		for (Topic.Sub s : topic.allSubs()) out.addAll(lib().in(topic, s, modFilter));
		return out;
	}

	private Theme theme() {
		return searching() ? Theme.SEARCH : special != null ? theme(special) : Theme.of(topic);
	}

	private static Theme theme(Special which) {
		return switch (which) {
			case OWN -> Theme.OWN;
			case FAVOURITES -> Theme.FAVOURITES;
			case CONFLICTS -> Theme.CONFLICTS;
		};
	}

	private static Theme theme(Feature f) {
		return isOwn(f) ? Theme.OWN : Theme.of(f.place.topic());
	}

	// ==========================================================================================
	// Rendering
	// ==========================================================================================

	public void render(Draw d, int width, int height, int mouseX, int mouseY) {
		hits.clear();
		tooltip = null;
		layer = 0;
		owner = null;
		if (width != sw || height != sh) for (Island island : islands) island.placed = false;
		sw = width;
		sh = height;
		ensureTopic();
		islands.removeIf(island -> !lib().features.contains(island.feature));
		layout();

		// Only the topmost thing under the mouse lights up
		Island over = popup != null ? null : grabbed != null ? grabbed : islandAt(mouseX, mouseY);
		boolean free = popup == null && over == null;
		point(free, mouseX, mouseY);
		d.fill(0, 0, sw, sh, 0x88000000);
		drawWindow(d);
		if (islands.size() > 1) {
			int w = d.width("Close all", false) + 14;
			button(d, sw - 6 - w, 3, w, 14, "Close all", GLASS, 0xFFFFFFFF, this::closeIslands, null);
		}
		for (Island island : new ArrayList<>(islands)) {
			point(over == island, mouseX, mouseY);
			owner = island;
			drawIsland(d, island);
			owner = null;
		}
		if (popup != null) {
			layer = 1;
			point(true, mouseX, mouseY);
			switch (popup) {
				case MORE -> drawMore(d);
				case MENU -> drawMenu(d);
				case MOVE -> drawMove(d);
				case CHANGES -> drawChanges(d);
				case BACKUPS -> drawBackups(d);
				case MODS -> drawMods(d);
			}
		}
		if (tooltip != null && grabbed == null && dragging == null) d.tooltip(tooltip, mouseX, mouseY);

		lastHits.clear();
		lastHits.addAll(hits);
	}

	private void point(boolean here, int mouseX, int mouseY) {
		mx = here ? mouseX : OFF;
		my = here ? mouseY : OFF;
	}

	private Island islandAt(double x, double y) {
		for (int i = islands.size() - 1; i >= 0; i--) if (islands.get(i).contains(x, y)) return islands.get(i);
		return null;
	}

	/**
	 * Sizes the window. With an island open it moves to the left and gets narrower if it has to, so
	 * the island floats beside it. A screen too small for both keeps the window as it is and the
	 * island goes on top.
	 */
	private void layout() {
		boolean wide = sw >= 600;
		compact = sh < 300;
		int full = Math.min(sw - (wide ? 72 : 16), 720);
		wh = Math.min(sh - (compact ? 16 : 32), 440);
		wy = (sh - wh) / 2;
		ww = full;
		wx = (sw - ww) / 2;
		if (!islands.isEmpty()) {
			int edge = wide ? 12 : 6, gap = islandGap();
			int room = sw - 2 * edge - gap - ISLAND_W;
			if (room >= 170) {
				ww = Math.min(full, room);
				wx = Math.max(edge, (sw - ww - gap - ISLAND_W) / 2);
			}
		}
		sideW = ww >= 500 ? 118 : ww >= 330 ? 96 : 26;
		contX = wx + sideW + 1;
		contW = wx + ww - contX;
	}

	private int islandGap() {
		return sw >= 600 ? 12 : 8;
	}

	// ---- the window ---------------------------------------------------------------------------

	private void drawWindow(Draw d) {
		Theme t = theme();
		d.fill(wx + 6, wy + 6, wx + ww + 8, wy + wh + 8, 0x73000000);
		outline(d, wx - 3, wy - 3, ww + 6, wh + 6, t.mid());
		d.fill(wx - 2, wy - 2, wx + ww + 2, wy + wh + 2, BLACK);
		d.fill(wx, wy, wx + ww, wy + wh, WINDOW);
		// The window swallows clicks that hit nothing in it
		hit(wx - 3, wy - 3, wx + ww + 3, wy + wh + 3, c -> {}, null);

		drawSidebar(d);
		int headH = compact ? 44 : 72;
		drawBanner(d, t, headH);
		tabsY = wy + headH;
		tabsH = drawTabs(d, t);
		listY = tabsY + tabsH;
		listH = wy + wh - listY;
		drawList(d, t);
		drawNotice(d);
	}

	private void drawSidebar(Draw d) {
		d.fill(wx, wy, wx + sideW, wy + wh, SIDEBAR);
		d.fill(wx + sideW, wy, wx + sideW + 1, wy + wh, BLACK);
		boolean icons = sideW < 60;
		int headH = compact ? 24 : 30;
		String name = "One For All";
		int tw = icons ? 0 : d.width(name, false) + 5;
		int lx = wx + (sideW - 16 - tw) / 2;
		d.logo(lx, wy + (headH - 16) / 2, 16);
		if (!icons) {
			int x = lx + 21;
			for (int i = 0; i < name.length(); i++) {
				String c = name.substring(i, i + 1);
				d.text(c, x, wy + (headH - 8) / 2, RAINBOW[i], false, true);
				x += d.width(c, false);
			}
		}
		d.fill(wx, wy + headH - 1, wx + sideW, wy + headH, 0xFF2A2A35);

		sideTop = wy + headH;
		sideH = wh - headH;
		List<Topic> topics = new ArrayList<>();
		for (Topic t : Theme.ORDER) if (lib().count(t, null, modFilter) > 0) topics.add(t);
		List<Special> tops = new ArrayList<>();
		if (!own().isEmpty()) tops.add(Special.OWN);
		tops.add(Special.FAVOURITES);
		int conflicts = lib().conflicts(modFilter).size();
		if (conflicts > 0) tops.add(Special.CONFLICTS);

		int total = (tops.size() + topics.size()) * SIDE_ROW + 8;
		if (revealTopic) {
			revealTopic = false;
			int row = special != null ? tops.indexOf(special) : tops.size() + topics.indexOf(topic);
			int at = 4 + row * SIDE_ROW;
			if (at < sideScroll || at + SIDE_ROW > sideScroll + sideH) sideScroll = at - sideH / 2.0;
		}
		sideScroll = clamp(sideScroll, 0, Math.max(0, total - sideH));
		clip(d, wx, sideTop, wx + sideW, sideTop + sideH);
		int y = sideTop + 4 - (int) sideScroll;
		for (Special s : tops) {
			Theme t = theme(s);
			String icon = s == Special.OWN ? null : s == Special.FAVOURITES ? "nether_star" : "barrier";
			List<String> tip = switch (s) {
				case OWN -> List.of("One For All", "What One For All adds itself, like the Mining Tracker.");
				case FAVOURITES -> List.of("Favourites", "Features you starred. Click the star on a card.");
				case CONFLICTS -> List.of("Conflicts: " + conflicts, "On in more than one mod at once, so they run twice.");
			};
			y = sideRow(d, t, icon, y, !searching() && special == s, icons, () -> select(s), tip);
		}
		for (Topic t : topics) {
			y = sideRow(d, Theme.of(t), t.icon, y, !searching() && special == null && topic == t, icons,
					() -> select(t, null), List.of(t.name, t.description));
		}
		endClip(d);
		if (total > sideH) scrollbar(d, wx + sideW - 3, sideTop, sideH, sideScroll, total, 0xFF4A4A58);
	}

	private int sideRow(Draw d, Theme t, String icon, int y, boolean current, boolean icons, Runnable go, List<String> tip) {
		int x = wx, h = SIDE_ROW;
		boolean hover = over(x, y, x + sideW, y + h);
		if (current) {
			fadeRight(d, x, y, x + sideW, y + h, t.dark(), SIDEBAR);
			d.fill(x, y, x + 3, y + h, t.mid());
		} else if (hover) {
			d.fill(x, y, x + sideW, y + h, 0x18FFFFFF);
		}
		int ix = x + (icons ? 5 : 7);
		if (icon == null) d.logo(ix, y + 2, 16);
		else d.item(icon, ix, y + 2);
		if (!icons) {
			int ink = current || hover ? 0xFFFFFFFF : t == Theme.CONFLICTS ? t.light() : 0xFFB9B9C6;
			d.text(fit(d, t.name(), sideW - 34), x + 29, y + 7, ink, false, current);
		}
		hit(x, y, x + sideW, y + h, c -> go.run(), tip);
		return y + h;
	}

	/** The strip on top: hills in the category's colours, its icon and name, and the search box. */
	private void drawBanner(Draw d, Theme t, int h) {
		int x1 = contX + contW, base = wy + h - 2;
		clip(d, contX, wy, x1, wy + h);
		d.gradient(contX, wy, x1, wy + h, t.dark(), t.mid());
		int n = Math.floorMod(t.name().hashCode(), 20);
		float k = h / 72f;
		int far = withAlpha(t.dark(), 0x73), farTop = withAlpha(t.light(), 0x73);
		for (int i = 0; contX + i * 16 < x1; i++) {
			int bh = hill(i, 72, 24, 0.55, n, k);
			int x = contX + i * 16;
			d.fill(x, base - bh, x + 16, base - bh + 4, farTop);
			d.fill(x, base - bh + 4, x + 16, base, far);
		}
		for (int i = 0; contX + i * 8 < x1; i++) {
			int bh = hill(i, 24, 12, 0.35, n, k);
			int x = contX + i * 8;
			d.fill(x, base - bh, x + 8, base - bh + 2, t.mid());
			d.fill(x, base - bh + 2, x + 8, base, WINDOW);
		}
		d.fill(contX, base, x1, wy + h, BLACK);
		endClip(d);

		int size = compact ? 32 : 48;
		int ix = contX + (compact ? 5 : 12), iy = wy + (compact ? 6 : 9);
		if (searching()) d.item("spyglass", ix, iy, size);
		else if (special == Special.OWN) d.logo(ix, iy, size);
		else d.item(special == Special.FAVOURITES ? "nether_star" : special == Special.CONFLICTS ? "barrier" : topic.icon, ix, iy, size);

		// Right to left: More, Undo, and the search box with whatever room is left
		int by = wy + (compact ? 5 : 7), bh = compact ? 15 : 20;
		int right = x1 - 8, left = ix + size + 6;
		int mw = d.width("More", false) + 12;
		button(d, right - mw, by, mw, bh, "More", popup == Popup.MORE ? t.mid() : GLASS, broken() > 0 ? 0xFFFFB3A8 : 0xFFFFFFFF, () -> show(Popup.MORE), null);
		menuAnchorX = right;
		menuAnchorY = by + bh + 3;
		right -= mw + 4;
		int uw = d.width("Undo", false) + 12;
		if (History.size() > 0 && right - uw - 4 - left >= 60) {
			button(d, right - uw, by, uw, bh, "Undo", GLASS, 0xFFFFFFFF, this::undoLast,
					List.of("Undoes your last change. Ctrl+Z does too.", "More > Changes has the whole list."));
			right -= uw + 4;
		}
		int boxW = Math.min(contW >= 400 ? 110 : 90, right - left);
		if (boxW >= 30) drawSearchBox(d, right - boxW, by, boxW, bh, t);

		String heading = t.name();
		int hx = contX + (compact ? 42 : 70);
		int hw = 2 * d.width(heading, false);
		boolean low = compact || hx + hw + 6 > right - boxW;
		d.title(fit(d, heading, (x1 - 6 - hx) / 2), hx, wy + (compact ? 23 : low ? 38 : 26), 0xFFFFFFFF);
	}

	private int menuAnchorX, menuAnchorY;

	/** How many mods it couldn't read. */
	private int broken() {
		int n = 0;
		for (ModEntry mod : lib().mods) if (mod.problem != null) n++;
		return n;
	}

	private static int hill(int i, int base, int amp, double k, int n, float scale) {
		double v = base + amp * (Math.sin(i * k + n) + Math.sin(i * k * 2.3 + n * 2) * 0.6);
		return Math.max(2, (int) (Math.round(v / 8) * 4 * scale));
	}

	private void drawSearchBox(Draw d, int x, int y, int w, int h, Theme t) {
		outline(d, x, y, w, h, BLACK);
		d.fill(x + 1, y + 1, x + w - 1, y + h - 1, GLASS);
		if (searchFocused || over(x, y, x + w, y + h)) outline(d, x + 1, y + 1, w - 2, h - 2, withAlpha(t.light(), searchFocused ? 0xC0 : 0x50));
		int tx = x + 6, ty = y + (h - 8) / 2;
		String shown = search.text();
		if (shown.isEmpty() && !searchFocused) {
			d.text(w >= 60 ? "Search..." : "Find", tx, ty, 0xFFA3A1B0, false, false);
		} else {
			String visible = tail(d, shown, w - 14);
			d.text(visible, tx, ty, 0xFFFFFFFF, false, false);
			if (searchFocused && caretOn()) {
				int cx = tx + d.width(visible, false) + 1;
				d.fill(cx, ty - 1, cx + 1, ty + 9, 0xFFFFFFFF);
			}
		}
		hit(x, y, x + w, y + h, c -> {
			commitEdit();
			searchFocused = true;
			if (c.button == 1) search.clear();
		}, null);
	}

	// ---- subcategory tabs ----------------------------------------------------------------------

	private record Tab(String name, Topic.Sub sub, int width) {}

	/** The tabs, in up to two rows if they fit, else one row that scrolls. Returns the height used. */
	private int drawTabs(Draw d, Theme t) {
		List<Tab> tabs = new ArrayList<>();
		if (special == null && !searching()) {
			for (Topic.Sub s : topic.allSubs()) {
				if (lib().count(topic, s, modFilter) > 0) tabs.add(new Tab(s.name, s, d.width(s.name, false) + 10));
			}
			if (tabs.size() > 1) tabs.add(0, new Tab("All", null, d.width("All", false) + 10));
			else tabs.clear();
		}
		int x0 = contX + PAD, avail = contW - 2 * PAD, top = tabsY + 5;
		int used = 0;
		if (modFilter != null) {
			// Which mod you're looking at, and a click to see them all again
			String label = "Only " + modFilter.name;
			int w = Math.min(avail, d.width(label, false) + 22);
			block(d, x0, top, w, 14, over(x0, top, x0 + w, top + 14) ? lerp(t.dark(), 0xFFFFFFFF, 0.15f) : t.dark());
			d.text(fit(d, label, w - 20), x0 + 5, top + 3, 0xFFFFFFFF, false, false);
			cross(d, x0 + w - 12, top + 4, t.light());
			hit(x0, top, x0 + w, top + 14, c -> filter(null), List.of("Show every mod again"));
			used = 17;
			top += 17;
		}
		if (tabs.isEmpty()) return used == 0 ? 3 : used + 6;

		List<Integer> rowOf = new ArrayList<>();
		int row = 0, x = 0;
		for (Tab tab : tabs) {
			if (x > 0 && x + tab.width > avail) {
				row++;
				x = 0;
			}
			rowOf.add(row);
			x += tab.width + 2;
		}
		if (row == 0 || (row == 1 && !compact)) {
			int h = row == 0 && !compact ? 18 : 15;
			int cx = x0;
			for (int i = 0; i < tabs.size(); i++) {
				if (i > 0 && !rowOf.get(i).equals(rowOf.get(i - 1))) cx = x0;
				tab(d, t, tabs.get(i), cx, top + rowOf.get(i) * (h + 1), h);
				cx += tabs.get(i).width + 2;
			}
			return used + 5 + (row + 1) * (h + 1) + 1;
		}

		int h = 15, inner = avail - 24, total = -2, at = 0, atW = 0;
		for (Tab tab : tabs) {
			if (tab.sub == sub) {
				at = total + 2;
				atW = tab.width;
			}
			total += tab.width + 2;
		}
		int max = Math.max(0, total - inner);
		if (revealTab) {
			if (at < tabScroll) tabScroll = at;
			else if (at + atW > tabScroll + inner) tabScroll = at + atW - inner;
		}
		revealTab = false;
		tabScroll = clamp(tabScroll, 0, max);
		int step = inner * 2 / 3;
		arrow(d, x0, top, h, true, tabScroll > 0, () -> tabScroll -= step);
		arrow(d, x0 + avail - 10, top, h, false, tabScroll < max, () -> tabScroll += step);
		clip(d, x0 + 12, top, x0 + 12 + inner, top + h);
		int cx = x0 + 12 - (int) tabScroll;
		for (Tab tab : tabs) {
			tab(d, t, tab, cx, top, h);
			cx += tab.width + 2;
		}
		endClip(d);
		return used + 5 + h + 2;
	}

	private void tab(Draw d, Theme t, Tab tab, int x, int y, int h) {
		boolean current = tab.sub == sub, hover = over(x, y, x + tab.width, y + h);
		if (current || hover) d.fill(x, y, x + tab.width, y + h, current ? 0xFF262631 : 0x14FFFFFF);
		if (current) d.fill(x, y + h - 2, x + tab.width, y + h, t.mid());
		d.text(tab.name, x + 5, y + (h - 9) / 2, current || hover ? 0xFFFFFFFF : 0xFFA9A9B8, false, false);
		hit(x, y, x + tab.width, y + h, c -> select(topic, tab.sub), null);
	}

	private void arrow(Draw d, int x, int y, int h, boolean left, boolean live, Runnable go) {
		int color = !live ? 0xFF3A3A48 : over(x, y, x + 10, y + h) ? 0xFFFFFFFF : 0xFFA9A9B8;
		if (left) chevronLeft(d, x + 3, y + h / 2, color);
		else chevronRight(d, x + 4, y + h / 2, color);
		if (live) hit(x, y, x + 10, y + h, c -> go.run(), null);
	}

	// ---- cards ----------------------------------------------------------------------------------

	private void drawList(Draw d, Theme t) {
		List<Feature> features = listed();
		int cols = contW >= 350 ? 2 : 1;
		int x0 = contX + PAD, w = (contW - 2 * PAD - 2 - (cols - 1) * GAP) / cols;
		int cardH = compact ? 42 : 50, step = cardH + GAP;
		int rows = (features.size() + cols - 1) / cols;
		contentHeight = rows * step + 8;

		// Opening or closing an island can change the columns: stay at the same features
		if (lastCols != 0 && lastCols != cols) scroll = Math.floor(scroll / lastStep) * lastCols / cols * step;
		lastCols = cols;
		lastStep = step;
		if (reveal != null) {
			int i = features.indexOf(reveal);
			if (i >= 0) {
				int at = i / cols * step;
				if (at < scroll || at + step > scroll + listH) scroll = at - Math.max(0, (listH - step) / 2.0);
			}
			reveal = null;
		}
		scroll = clamp(scroll, 0, Math.max(0, contentHeight - listH));

		if (features.isEmpty()) {
			String text = searching() ? "Nothing found. Try a shorter word, or the mod's own name for it."
					: special == Special.FAVOURITES ? "No favourites yet. Click the star on any card to keep it here."
					: "Nothing here.";
			int y = listY + 10;
			for (String line : wrap(d, text, contW - 24)) {
				d.text(line, contX + 12, y, DIM, false, false);
				y += 10;
			}
			return;
		}
		clip(d, contX, listY, contX + contW, listY + listH);
		int top = listY + 4 - (int) scroll;
		for (int i = 0; i < features.size(); i++) {
			int y = top + i / cols * step;
			if (y + cardH < listY - 2) continue;
			if (y > listY + listH) break;
			card(d, features.get(i), x0 + i % cols * (w + GAP), y, w, cardH);
		}
		endClip(d);
		if (contentHeight > listH) scrollbar(d, contX + contW - 4, listY, listH, scroll, contentHeight, 0xFF4A4A58);
	}

	/** One feature: its name, star and switch, what it does, and the button that pops out its island. */
	private void card(Draw d, Feature f, int x, int y, int w, int h) {
		Theme t = theme(f);
		boolean on = f.isOn(), clash = f.conflicting(), open = isOpen(f), more = hasIsland(f);
		boolean hover = over(x, y, x + w, y + h);

		if (open) outline(d, x - 1, y - 1, w + 2, h + 2, t.light());
		outline(d, x, y, w, h, clash ? RED : on ? t.mid() : BLACK);
		if (on) fadeRight(d, x + 1, y + 1, x + w - 1, y + h - 1, t.dark(), CARD);
		else d.fill(x + 1, y + 1, x + w - 1, y + h - 1, CARD);
		if (hover) d.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x0CFFFFFF);
		bevel(d, x + 1, y + 1, w - 2, h - 2, 0x1AFFFFFF, 0x59000000);

		int pad = 6, right = x + w - pad;
		int titleY = y + (compact ? 6 : 8);
		String text = clash ? "On in " + names(f.active()) + " at once. Open it to pick one." : blurb(f);

		List<String> tip = new ArrayList<>();
		hit(x, y, x + w, y + h, c -> {
			if (c.button == 1) menu(f, (int) c.x, (int) c.y);
			else if (more) toggleIsland(f);
			else if (f.hasToggle()) f.toggle();
		}, tip);

		// Top row: name, star, switch
		int edge = right;
		if (f.hasToggle()) {
			edge -= SWITCH_W;
			flipSwitch(d, f, edge, titleY - 2);
			edge -= 5;
		}
		boolean fav = Prefs.isFavourite(f);
		edge -= 9;
		int starX = edge, starY = titleY;
		boolean overStar = over(starX - 2, starY - 3, starX + 10, starY + 10);
		star(d, starX, starY, fav ? 0xFFFFC94D : overStar ? 0xFFB9B9C6 : 0xFF5D5A6B);
		hit(starX - 2, starY - 3, starX + 10, starY + 10, c -> {
			Prefs.setFavourite(f, !fav);
			say(fav ? "Took " + f.title + " out of favourites." : "Added " + f.title + " to favourites.");
		}, List.of(fav ? "Remove from favourites" : "Add to favourites"));
		int nameW = edge - 4 - (x + pad);
		String name = fit(d, f.title, nameW);
		d.text(name, x + pad, titleY, f.hasToggle() && !on ? 0xFFE2E2EA : 0xFFFFFFFF, false, true);
		markFound(d, name, x + pad, titleY, true);

		// Bottom right: the island button, or the setting's own control when it has nothing else
		int descRight = right;
		int by = y + h - (compact ? 20 : 23);
		if (more) {
			int bx = right - 18;
			boolean overIt = over(bx, by, bx + 18, by + 16);
			block(d, bx, by, 18, 16, open ? t.mid() : overIt ? 0xFF43434F : BUTTON);
			islandMark(d, bx + 4, by + 4, open ? SIDEBAR : t.light());
			hit(bx, by, bx + 18, by + 16, c -> toggleIsland(f), List.of(open ? "Close its island" : "Open its settings"));
			descRight = bx - 5;
		} else if (!f.hasToggle() && f.single() != null) {
			descRight = control(d, f.single(), right, by + 8, Math.min(100, w / 2), t) - 5;
		}
		int descY = titleY + (compact ? 12 : 14);
		Search.Match match = searching() && !clash ? lib().match(f) : null;
		List<String> lines = match != null && match.text() != null ? found(d, match, descRight - (x + pad))
				: lines(d, text, descRight - (x + pad), 2);
		for (String line : lines) {
			d.text(line, x + pad, descY, clash ? 0xFFFFB3A8 : 0xFFC4C4D0, false, false);
			markFound(d, line, x + pad, descY, false);
			descY += 10;
		}

		// Hovering tells the rest: anything cut short, and where it comes from
		tip.add(f.title);
		String full = describe(f);
		if (!full.isEmpty() && (lines.isEmpty() || !String.join(" ", lines).equals(full.trim()))) tip.add(full);
		if (match != null && match.option() != null) tip.add(match.text());
		for (Impl impl : f.impls) tip.add(impl.mod.name + (impl.where().isEmpty() ? "" : ": " + impl.where()));
		if (Prefs.isMoved(f)) tip.add("You moved this here.");
		tip.add("Right-click to move it or open it in its mod.");
	}

	/** The text a search result matched on, cut so the match itself is in view. */
	private List<String> found(Draw d, Search.Match match, int room) {
		String[] terms = Search.terms(search.text());
		String text = match.text().replace('\n', ' ');
		List<String> uncut = lines(d, text, room, 2), lines = uncut;
		if (hasTerm(String.join("\n", lines), terms) || !hasTerm(text, terms)) return lines;
		// It's past the end of the card: skip words from the front, but keep the option's name
		String front = match.option() != null && text.startsWith(match.option().name + ": ") ? match.option().name + ": " : "";
		String rest = text.substring(front.length());
		while (true) {
			int space = rest.indexOf(' ');
			if (space < 0) return uncut;
			rest = rest.substring(space + 1);
			lines = lines(d, front + "..." + rest, room, 2);
			if (hasTerm(String.join("\n", lines), terms)) return lines;
		}
	}

	private static boolean hasTerm(String text, String[] terms) {
		String lower = text.toLowerCase(java.util.Locale.ROOT);
		for (String term : terms) if (lower.contains(term)) return true;
		return false;
	}

	/** Picks out the words you searched for in a line that was just drawn. */
	private void markFound(Draw d, String line, int x, int y, boolean shadow) {
		if (!searching()) return;
		for (String term : Search.terms(search.text())) {
			if (term.length() < 2) continue;
			for (int i = 0; i + term.length() <= line.length(); i++) {
				if (!line.regionMatches(true, i, term, 0, term.length())) continue;
				d.text(line.substring(i, i + term.length()), x + d.width(line.substring(0, i), false), y, GOLD_BRIGHT, false, shadow);
				i += term.length() - 1;
			}
		}
	}

	private static String blurb(Feature f) {
		String desc = describe(f);
		return desc.isEmpty() ? f.main().where() : firstSentence(desc);
	}

	/** Its description, unless that only says "Enable the feature." */
	private static String describe(Feature f) {
		String desc = f.description();
		return desc.toLowerCase(java.util.Locale.ROOT).matches("(enables?|toggles?) (the|this) feature\\.?") ? "" : desc;
	}

	private static boolean hasIsland(Feature f) {
		return f.hasOptions();
	}

	private void toggleIsland(Feature f) {
		if (isOpen(f)) close(f);
		else open(f);
	}

	/** A feature's main switch. One that several mods have asks in its island which mod should run it. */
	private void flipSwitch(Draw d, Feature f, int x, int y) {
		boolean on = f.isOn();
		boolean hover = over(x - 3, y - 3, x + SWITCH_W + 3, y + SWITCH_H + 3);
		toggle(d, x, y, approach("f" + System.identityHashCode(f), on ? 1 : 0), hover);
		hit(x - 3, y - 3, x + SWITCH_W + 3, y + SWITCH_H + 3, c -> {
			if (!f.merged()) f.toggle();
			else if (on && !f.conflicting()) f.turnOff();
			else open(f);
		}, !f.merged() ? null : List.of(!on ? "Switch it on: pick which mod runs it" : f.conflicting() ? "Pick which mod keeps it" : "Switch it off"));
	}

	private void drawNotice(Draw d) {
		String text = editing != null ? "Enter keeps it, Esc cancels."
				: notice != null && System.currentTimeMillis() < noticeUntil ? notice : null;
		if (text == null) return;
		String shown = fit(d, text, contW - 30);
		int w = d.width(shown, false) + 14;
		int x = contX + (contW - w) / 2, y = wy + wh - 20;
		block(d, x, y, w, 15, ISLAND);
		d.text(shown, x + 7, y + 4, GOLD_BRIGHT, false, false);
	}

	// ==========================================================================================
	// Islands
	// ==========================================================================================

	private enum RowKind { HEADING, OPTION, OPEN_IN_MOD }

	private record Row(RowKind kind, String text, Setting setting, Impl impl, List<String> lines, int h) {}

	/** What an island lists: the running mod's options, or every mod's while none is picked. */
	private List<Row> rows(Draw d, Feature f) {
		List<Impl> shown = f.active().size() == 1 ? f.active() : f.impls;
		List<Row> rows = new ArrayList<>();
		for (Impl impl : shown) {
			if (shown.size() > 1 && !impl.options.isEmpty()) rows.add(heading(impl.mod.name, impl));
			if (impl.single != null) rows.add(option(d, impl.single, impl));
			String section = null;
			for (Setting s : impl.options) {
				String in = impl.sections.get(s);
				if (in != null && !in.equals(section)) rows.add(heading(in, impl));
				section = in;
				rows.add(option(d, s, impl));
			}
		}
		for (Impl impl : shown) {
			if (!impl.mod.id.equals(Hub.MOD_ID)) rows.add(new Row(RowKind.OPEN_IN_MOD, "In " + impl.mod.name + "'s menu", null, impl, List.of(), 20));
		}
		return rows;
	}

	private static Row heading(String text, Impl impl) {
		return new Row(RowKind.HEADING, text, null, impl, List.of(), 18);
	}

	private Row option(Draw d, Setting s, Impl impl) {
		int room = ISLAND_W - 7 - 8 - 6 - controlWidth(d, s, 88);
		List<String> lines = lines(d, s.name, room, 2);
		return new Row(RowKind.OPTION, s.name, s, impl, lines, lines.size() > 1 ? 28 : 20);
	}

	private void drawIsland(Draw d, Island island) {
		Feature f = island.feature;
		Theme t = theme(f);
		int rocks = compact ? 24 : 34;

		// Which mod runs it, for features several mods have
		List<String> ask = List.of();
		int askH = 0;
		boolean clash = f.conflicting(), on = f.isOn();
		if (f.merged() && f.hasToggle()) {
			String text = clash ? "It's on in " + names(f.active()) + " at once. Pick the one to keep:"
					: on ? "Run by:" : count(f.impls.size()) + " mods have this. Pick one to turn it on:";
			ask = wrap(d, text, ISLAND_W - 16);
			askH = 6 + ask.size() * 10 + 4 + (f.impls.size() + 1) / 2 * 22 + 2;
		}

		String hint = island.hot != null && !island.hot.description.isEmpty() ? island.hot.description : blurb(f);
		if (island.hot != null && island.hot.error != null) hint = island.hot.error;
		else if (island.hot != null && island.hot.readOnly) hint = "The mod has this locked right now.";
		List<String> hintLines = lines(d, hint.replace('\n', ' '), ISLAND_W - 16, 2);
		int hintH = hint.isEmpty() ? 0 : 30;

		List<Row> rows = rows(d, f);
		int content = 4;
		for (Row row : rows) content += row.h;
		int room = sh - (compact ? 20 : 26) - ISLAND_HEAD - askH - hintH - rocks;
		int viewH = Math.min(content, Math.max(24, Math.min(compact ? 160 : 172, room)));
		island.h = ISLAND_HEAD + askH + viewH + hintH;
		if (!island.placed) place(island, rocks);
		island.x = (int) clamp(island.x, 0, Math.max(0, sw - ISLAND_W));
		island.y = (int) clamp(island.y, 10, Math.max(10, sh - ISLAND_HEAD));
		island.drop = island.drop < 0.6f ? 0 : island.drop * 0.72f;
		int x = island.x, y = island.y + Math.round(island.drop), w = ISLAND_W;

		d.fill(x + 7, y + 11, x + w + 7, y + island.h + 7, 0x80000000);
		drawRocks(d, t, x, y + island.h, rocks, Math.floorMod(f.title.hashCode(), 97));
		outline(d, x - 2, y - 2, w + 4, island.h + 3, t.mid());
		outline(d, x - 1, y - 1, w + 2, island.h + 1, BLACK);
		d.fill(x, y, x + w, y + island.h, ISLAND);
		// Nothing under an island gets its clicks
		hit(x - 2, y - 2, x + w + 2, y + island.h, c -> {}, null);

		// The top: grass with drips, the category's icon standing on it, name, switch and X
		d.fill(x, y, x + w, y + ISLAND_HEAD, t.dark());
		d.fill(x, y, x + w, y + 4, t.light());
		int seed = Math.floorMod(f.title.hashCode(), 7);
		for (int i = 0; i < w / 8; i++) d.fill(x + i * 8, y + 4, x + i * 8 + 8, y + 4 + DRIPS[(i * 3 + seed) % 7], t.mid());
		d.fill(x, y + ISLAND_HEAD - 1, x + w, y + ISLAND_HEAD, BLACK);
		hit(x, y - 10, x + w, y + ISLAND_HEAD, c -> {
			if (c.button == 1) {
				menu(f, (int) c.x, (int) c.y);
				return;
			}
			commitEdit();
			grabbed = island;
			grabX = c.x - island.x;
			grabY = c.y - island.y;
		}, null);
		if (isOwn(f)) d.logo(x + 6, y - 10, 32);
		else d.item(f.place.topic().icon, x + 6, y - 10, 32);
		int cx = x + w - 20, cy = y + 11;
		boolean overX = over(cx, cy, cx + 16, cy + 16);
		block(d, cx, cy, 16, 16, overX ? 0xFFB8404C : 0xFF8F2B35);
		cross(d, cx + 4, cy + 4, 0xFFFFFFFF);
		hit(cx - 1, cy - 1, cx + 17, cy + 17, c -> close(f), null);
		int nameR = cx - 5;
		if (f.hasToggle()) {
			nameR -= SWITCH_W;
			flipSwitch(d, f, nameR, y + 13);
			nameR -= 5;
		}
		List<String> name = lines(d, f.title, nameR - (x + 42), 2);
		int ny = name.size() > 1 ? y + 11 : y + 15;
		for (String line : name) {
			d.text(line, x + 42, ny, 0xFFFFFFFF, false, true);
			ny += 10;
		}

		int top = y + ISLAND_HEAD;
		if (askH > 0) {
			d.fill(x, top, x + w, top + askH - 1, INSET);
			d.fill(x, top + askH - 1, x + w, top + askH, BLACK);
			int ay = top + 6;
			for (String line : ask) {
				d.text(line, x + 7, ay, clash ? 0xFFFFB3A8 : t.light(), false, false);
				ay += 10;
			}
			ay += 4;
			int bw = (w - 14 - 4) / 2;
			for (int i = 0; i < f.impls.size(); i++) {
				Impl impl = f.impls.get(i);
				boolean running = impl.isOn() && !clash;
				button(d, x + 7 + i % 2 * (bw + 4), ay + i / 2 * 22, bw, 18, impl.mod.name, running ? 0xFF2F7D3A : 0xFF2B2B37,
						0xFFFFFFFF, () -> f.use(impl), List.of(impl.mod.name + (running ? " runs it now" : ""), impl.description.isEmpty() ? impl.where() : impl.description));
			}
			top += askH;
		}

		island.listY = top;
		island.listH = viewH;
		island.contentH = content;
		if (island.goTo != null) {
			int at = 4;
			for (Row row : rows) {
				if (row.setting == island.goTo) island.scroll = at - Math.max(0, (viewH - row.h) / 2.0);
				at += row.h;
			}
			island.goTo = null;
		}
		island.scroll = clamp(island.scroll, 0, Math.max(0, content - viewH));
		boolean scrolls = content > viewH;
		clip(d, x, top, x + w, top + viewH);
		int ry = top + 2 - (int) island.scroll;
		for (Row row : rows) {
			if (ry + row.h > top && ry < top + viewH) row(d, island, row, x, ry, w, t);
			ry += row.h;
		}
		endClip(d);
		if (scrolls) scrollbar(d, x + w - 3, top, viewH, island.scroll, content, t.mid());

		if (hintH > 0) {
			int hy = top + viewH;
			d.fill(x, hy, x + w, hy + 1, BLACK);
			d.fill(x, hy + 1, x + w, hy + hintH, INSET);
			hy += 6;
			for (String line : hintLines) {
				d.text(line, x + 7, hy, DIM, false, false);
				hy += 10;
			}
			if (wrap(d, hint, ISLAND_W - 16).size() > 2) hit(x, top + viewH, x + w, y + island.h, c -> {}, List.of(island.hot != null ? island.hot.name : f.title, hint));
		}
	}

	private static final int[] DRIPS = {2, 4, 2, 6, 4, 2, 4};

	private void row(Draw d, Island island, Row row, int x, int y, int w, Theme t) {
		int right = x + w - 8, mid = y + row.h / 2;
		switch (row.kind) {
			case HEADING -> d.text(fit(d, row.text, w - 16), x + 7, y + 7, t.light(), false, false);
			case OPEN_IN_MOD -> {
				boolean hover = over(x, y, x + w, y + row.h);
				if (hover) d.fill(x, y, x + w, y + row.h, 0xFF2B2B38);
				int bw = d.width("Open", false) + 12;
				d.text(fit(d, row.text, w - bw - 22), x + 7, mid - 4, FAINT, false, false);
				button(d, right - bw, mid - 7, bw, 14, "Open", 0xFF33333F, 0xFFFFFFFF, () -> host.openInMod(row.impl),
						List.of("Opens " + row.impl.mod.name + "'s own menu here.", "You come back when you close it."));
			}
			case OPTION -> {
				Setting s = row.setting;
				if (over(x, y, x + w, y + row.h)) {
					d.fill(x, y, x + w, y + row.h, 0xFF2B2B38);
					island.hot = s;
				}
				int ty = mid - 4 - (row.lines.size() - 1) * 5;
				for (String line : row.lines) {
					d.text(line, x + 7, ty, s.readOnly ? FAINT : TEXT, false, false);
					markFound(d, line, x + 7, ty, false);
					ty += 10;
				}
				control(d, s, right, mid, 88, t);
			}
		}
	}

	/** The rock hanging under an island: deepest in the middle, in steps, with dirt on top. */
	private static void drawRocks(Draw d, Theme t, int x, int y, int deepest, int seed) {
		int[] h = new int[13];
		for (int i = 0; i < 13; i++) {
			double m = 1 - Math.abs(i - 6 - seed % 2) / 7.2;
			double v = m * 58 + 9 * Math.sin(i * 2.1 + seed) + 5 * Math.sin(i * 0.9 + seed * 2);
			h[i] = Math.max(4, (int) Math.round(v / 8 * deepest / 34) * 4);
		}
		for (int i = 0; i < 26; i++) {
			int cx = x + i * 8, ch = h[i / 2];
			int dirt = Math.min(ch, 4 + (i * 7 + seed) % 3 * 2);
			d.fill(cx, y, cx + 8, y + ch, (i * 5 + seed) % 4 == 0 ? 0xFF4A4A59 : 0xFF3D3D4A);
			d.fill(cx, y, cx + 8, y + dirt, t.dark());
			d.fill(cx, y + ch - 2, cx + 8, y + ch, BLACK);
			if (i == 0 || h[(i - 1) / 2] < ch) d.fill(cx, y, cx + 1, y + ch, BLACK);
			if (i == 25 || h[(i + 1) / 2] < ch) d.fill(cx + 7, y, cx + 8, y + ch, BLACK);
		}
		block(d, x + 30, y + deepest - 4, 8, 6, 0xFF3D3D4A);
		block(d, x + ISLAND_W - 48, y + deepest - 2, 6, 6, t.dark());
	}

	/** Where a new island goes: beside the window, under the last one if it fits, else overlapping it. */
	private void place(Island island, int rocks) {
		int home = wx + ww + islandGap(), top = compact ? 22 : wy + 20;
		int lowest = Math.max(top, sh - island.h - rocks + 6);
		if (home + ISLAND_W > sw) home = sw - ISLAND_W - 8;
		island.placed = true;
		int at = islands.indexOf(island);
		if (at <= 0) {
			island.x = home;
			island.y = Math.min(top, lowest);
			return;
		}
		Island last = islands.get(at - 1);
		int below = last.y + last.h + rocks + 6;
		if (below + island.h + rocks / 2 <= sh) {
			island.x = last.x;
			island.y = below;
			return;
		}
		// No room under it: to the right if there's space, else a step down so the last one's top still shows
		if (last.x + 2 * ISLAND_W + 12 <= sw) {
			island.x = last.x + ISLAND_W + 12;
			island.y = Math.min(top, lowest);
			return;
		}
		island.x = last.x + 14 + ISLAND_W <= sw ? last.x + 14 : last.x;
		island.y = last.y + 38 <= sh - ISLAND_HEAD - 40 ? last.y + 38 : top;
	}

	// ==========================================================================================
	// Controls
	// ==========================================================================================

	private static final int TRACK_W = 52;

	/** The room {@link #control} takes for this setting, at most {@code max}. */
	private int controlWidth(Draw d, Setting s, int max) {
		return switch (s.kind) {
			case TOGGLE -> SWITCH_W;
			case CYCLE, ACTION -> Math.min(max, d.width(s.display(), false) + 12);
			case SLIDER -> Math.min(max, TRACK_W + 5 + sliderText(d, s));
			case TEXT -> Math.min(max, 72);
			case LINK -> d.width("Edit", false) + 12;
		};
	}

	private static int sliderText(Draw d, Setting s) {
		return Math.max(18, d.width(s.display(), false));
	}

	/** Draws a setting's control ending at {@code right}, centred on {@code cy}, and makes it clickable. Returns its left edge. */
	private int control(Draw d, Setting s, int right, int cy, int max, Theme t) {
		int w = controlWidth(d, s, max), x = right - w;
		boolean locked = s.readOnly;
		switch (s.kind) {
			case TOGGLE -> {
				boolean hover = !locked && over(x - 3, cy - 9, right + 3, cy + 9);
				toggle(d, x, cy - 6, approach("s" + System.identityHashCode(s), s.getBoolean() ? 1 : 0), hover);
				if (locked) d.fill(x - 1, cy - 7, right + 1, cy + 7, 0x80202028);
				else hit(x - 3, cy - 9, right + 3, cy + 9, c -> s.toggle(), null);
			}
			case CYCLE -> {
				String label = fit(d, s.display(), w - 10);
				choice(d, x, cy, w, label, locked ? FAINT : t.light(), locked, c -> s.cycle(c.button == 1 ? -1 : 1),
						List.of(s.display(), "Click for the next one, right-click for the one before."));
			}
			case ACTION -> choice(d, x, cy, w, fit(d, s.display(), w - 10), locked ? FAINT : 0xFFFFFFFF, locked, c -> s.runAction(), null);
			case LINK -> {
				String value = s.display();
				choice(d, x, cy, w, "Edit", 0xFFFFFFFF, false, c -> {
					Impl impl = implOf(s);
					if (impl != null) host.openInMod(impl);
				}, List.of(value.isEmpty() ? "Edited in " + s.mod.name + "'s own menu" : "Now: " + value,
						"Colours, keys, lists and positions open in " + s.mod.name + "'s own menu. You come back after."));
			}
			case SLIDER -> {
				int tw = sliderText(d, s), x0 = right - TRACK_W, x1 = right;
				double v = s.getNumber();
				double frac = s.max > s.min && !Double.isNaN(v) ? clamp((v - s.min) / (s.max - s.min), 0, 1) : 0;
				boolean hover = !locked && over(x0 - 2, cy - 7, x1 + 2, cy + 7) || dragging == s;
				outline(d, x0, cy - 3, TRACK_W, 6, BLACK);
				d.fill(x0 + 1, cy - 2, x1 - 1, cy + 2, 0xFF33333F);
				int knob = x0 + (int) Math.round(frac * (TRACK_W - 6));
				d.fill(x0 + 1, cy - 2, Math.max(x0 + 1, knob), cy + 2, locked ? FAINT : t.mid());
				d.fill(knob, cy - 5, knob + 6, cy + 5, BLACK);
				d.fill(knob + 1, cy - 4, knob + 5, cy + 4, locked ? FAINT : hover ? t.light() : 0xFFFFFFFF);
				String value = fit(d, s.display(), Math.max(tw, w - TRACK_W - 5));
				d.text(value, x0 - 5 - d.width(value, false), cy - 4, locked ? FAINT : t.light(), false, false);
				if (!locked) {
					hit(x0 - 3, cy - 7, x1 + 3, cy + 7, c -> {
						dragging = s;
						dragX0 = x0 + 3;
						dragW = TRACK_W - 6;
						slide(c.x);
					}, List.of(s.formatNumber(s.min) + " to " + s.formatNumber(s.max)));
				}
			}
			case TEXT -> {
				int y = cy - 7;
				boolean edit = editing == s, hover = !locked && over(x, y, right, y + 14);
				outline(d, x, y, w, 14, edit ? t.mid() : hover ? 0xFF5D5A6B : BLACK);
				d.fill(x + 1, y + 1, right - 1, y + 13, 0xFF0C0C12);
				String value = edit ? tail(d, editField.text(), w - 10) : fit(d, s.display(), w - 8);
				d.text(value, x + 4, y + 3, locked ? FAINT : edit ? 0xFFFFFFFF : TEXT, false, false);
				if (edit && caretOn()) {
					int caret = x + 4 + d.width(value, false) + 1;
					d.fill(caret, y + 2, caret + 1, y + 12, 0xFFFFFFFF);
				}
				if (!locked) hit(x, y, right, y + 14, c -> startEdit(s), List.of("Click to type. Enter keeps it, Esc cancels."));
			}
		}
		return x;
	}

	private void choice(Draw d, int x, int cy, int w, String label, int ink, boolean locked, Consumer<Click> action, List<String> tip) {
		int y = cy - 7;
		block(d, x, y, w, 14, !locked && over(x, y, x + w, y + 14) ? 0xFF484856 : 0xFF33333F);
		d.text(label, x + (w - d.width(label, false) + 1) / 2, y + 3, ink, false, false);
		if (!locked) hit(x, y, x + w, y + 14, action, tip);
	}

	private Impl implOf(Setting s) {
		for (Feature feature : lib().features) {
			for (Impl impl : feature.impls) {
				if (impl.toggle == s || impl.single == s || impl.options.contains(s)) return impl;
			}
		}
		return null;
	}

	/** A raised button with a centred label. */
	private void button(Draw d, int x, int y, int w, int h, String label, int color, int ink, Runnable action, List<String> tip) {
		boolean hover = over(x, y, x + w, y + h);
		block(d, x, y, w, h, hover ? lerp(color, 0xFFFFFFFF, 0.18f) : color);
		String shown = fit(d, label, w - 6);
		d.text(shown, x + (w - d.width(shown, false) + 1) / 2, y + (h - 8) / 2, ink, false, true);
		hit(x, y, x + w, y + h, c -> action.run(), tip);
	}

	/** A small button in a popup, with its right edge at {@code right}. Returns its left edge. */
	private int button(Draw d, int right, int y, String label, int color, Runnable action, List<String> tip) {
		int w = d.width(label, false) + 14;
		button(d, right - w, y, w, 14, label, BUTTON, color, action, tip);
		return right - w;
	}

	// ==========================================================================================
	// Popups: More, right-click menu, mods, move picker, changes, backups
	// ==========================================================================================

	private record Choice(String label, int color, Runnable action) {}

	private void drawMore(Draw d) {
		List<Choice> items = new ArrayList<>();
		int broken = broken();
		String mods = broken == 0 ? "Mods" : broken == 1 ? "Mods (1 has a problem)" : "Mods (" + broken + " have problems)";
		items.add(new Choice(mods, broken > 0 ? RED : TEXT, () -> show(Popup.MODS)));
		int changes = History.size();
		items.add(new Choice(changes == 0 ? "Changes" : "Changes (" + changes + ")", TEXT, () -> show(Popup.CHANGES)));
		items.add(new Choice("Backups", TEXT, () -> show(Popup.BACKUPS)));
		items.add(new Choice("Change key", TEXT, host::openKeyBinds));
		items.add(new Choice("Donate", TEXT, () -> host.openLink(Hub.DONATE_URL)));
		drawChoices(d, "v" + host.version(), FAINT, items, menuAnchorX, menuAnchorY, true, theme());
	}

	private void drawMenu(Draw d) {
		Feature f = menuFor;
		List<Choice> items = new ArrayList<>();
		boolean fav = Prefs.isFavourite(f);
		items.add(new Choice(fav ? "Remove from favourites" : "Add to favourites", TEXT, () -> {
			Prefs.setFavourite(f, !fav);
			say(fav ? "Took " + f.title + " out of favourites." : "Added " + f.title + " to favourites.");
		}));
		if (hasIsland(f)) {
			boolean open = isOpen(f);
			items.add(new Choice(open ? "Close its island" : "Open its island", TEXT, () -> toggleIsland(f)));
		}
		items.add(new Choice("Move to another category...", TEXT, () -> move(f)));
		if (Prefs.isMoved(f)) {
			String home = f.autoPlace.topic().name + " > " + f.autoPlace.sub().name;
			items.add(new Choice("Put back in " + home, TEXT, () -> {
				Prefs.move(f, null);
				say("Put " + f.title + " back in " + home + ".");
			}));
		}
		for (Impl impl : f.impls) {
			if (!impl.mod.id.equals(Hub.MOD_ID)) items.add(new Choice("Open in " + impl.mod.name + "'s menu", TEXT, () -> host.openInMod(impl)));
		}
		drawChoices(d, f.title, 0xFFFFFFFF, items, menuX, menuY, false, theme(f));
	}

	/** A small list at a point (or with its right edge there), closed by clicking anywhere else. */
	private void drawChoices(Draw d, String title, int titleColor, List<Choice> items, int atX, int atY, boolean toLeft, Theme t) {
		int rowH = 14, w = d.width(title, false) + 16;
		for (Choice item : items) w = Math.max(w, d.width(item.label, false) + 16);
		w = Math.min(w, sw - 16);
		int h = 15 + items.size() * rowH + 3;
		int x = Math.max(6, Math.min(toLeft ? atX - w : atX, sw - 6 - w)), y = Math.max(6, Math.min(atY, sh - 6 - h));
		hit(0, 0, sw, sh, c -> closePopups(), null);
		frame(d, x, y, w, h, t.mid());
		hit(x, y, x + w, y + h, c -> {}, null);
		d.text(fit(d, title, w - 12), x + 6, y + 4, titleColor, false, false);
		d.fill(x + 4, y + 14, x + w - 4, y + 15, 0x30FFFFFF);
		int ry = y + 16;
		for (Choice item : items) {
			boolean hover = over(x, ry, x + w, ry + rowH);
			if (hover) fadeRight(d, x, ry, x + w, ry + rowH, t.dark(), WINDOW);
			d.text(fit(d, item.label, w - 12), x + 6, ry + 3, hover ? 0xFFFFFFFF : item.color, false, false);
			hit(x, ry, x + w, ry + rowH, c -> {
				closePopups();
				item.action.run();
			}, null);
			ry += rowH;
		}
	}

	private static void frame(Draw d, int x, int y, int w, int h, int accent) {
		d.fill(x + 4, y + 4, x + w + 6, y + h + 6, 0x73000000);
		outline(d, x - 2, y - 2, w + 4, h + 4, accent);
		outline(d, x - 1, y - 1, w + 2, h + 2, BLACK);
		d.fill(x, y, x + w, y + h, WINDOW);
	}

	/** The dark backdrop and frame every centred popup shares. Clicking outside it closes it. */
	private void popupFrame(Draw d, int px, int py, int pw, int ph, int accent) {
		d.fill(0, 0, sw, sh, 0x90000000);
		frame(d, px, py, pw, ph, accent);
		d.fill(px, py, px + pw, py + 2, accent);
		hit(0, 0, sw, sh, c -> closePopups(), null);
		hit(px, py, px + pw, py + ph, c -> {}, null);
	}

	private static void panel(Draw d, int x, int y, int w, int h) {
		outline(d, x, y, w, h, BLACK);
		d.fill(x + 1, y + 1, x + w - 1, y + h - 1, INSET);
	}

	/** Every mod it reads, any trouble reading one, and a click to see only that mod's features. */
	private void drawMods(Draw d) {
		int rowH = 24;
		int pw = Math.min(300, sw - 40);
		int ph = Math.min(sh - 30, 60 + (lib().mods.size() + 1) * rowH);
		int px = (sw - pw) / 2, py = (sh - ph) / 2;
		popupFrame(d, px, py, pw, ph, GOLD);
		d.text("Mods", px + 10, py + 8, 0xFFFFFFFF, false, true);
		d.text(fit(d, "Click one to see only its features.", pw - 20), px + 10, py + 19, DIM, false, false);
		int top = py + 32, bottom = py + ph - 24;
		panel(d, px + 8, top, pw - 16, bottom - top);
		popupViewH = bottom - top;
		popupContentH = (lib().mods.size() + 1) * rowH + 4;
		popupScroll = clamp(popupScroll, 0, Math.max(0, popupContentH - popupViewH));
		clip(d, px + 9, top + 1, px + pw - 9, bottom - 1);
		int y = top + 2 - (int) popupScroll;
		List<ModEntry> mods = new ArrayList<>();
		mods.add(null);
		mods.addAll(lib().mods);
		for (ModEntry mod : mods) {
			boolean current = mod == modFilter, hover = over(px + 9, y, px + pw - 9, y + rowH);
			if (current || hover) d.fill(px + 9, y, px + pw - 9, y + rowH, current ? 0x30F0B03C : 0x14FFFFFF);
			int x = px + 14;
			if (mod != null) d.fill(x, y + 5, x + 3, y + rowH - 5, mod.problem != null ? RED : mod.color);
			d.text(fit(d, mod == null ? "Every mod" : mod.name, pw - 40), x + 8, y + 3, current ? GOLD_BRIGHT : 0xFFFFFFFF, false, false);
			String info = mod == null ? features(lib().features.size()) : mod.problem != null ? "Problem: " + mod.problem
					: features(lib().count(mod)) + (mod.source.isEmpty() || mod.id.equals(Hub.MOD_ID) ? "" : ", read through " + mod.source);
			d.text(fit(d, info, pw - 40), x + 8, y + 13, mod != null && mod.problem != null ? 0xFFFFB3A8 : FAINT, false, false);
			hit(px + 9, y, px + pw - 9, y + rowH, c -> {
				closePopups();
				filter(mod);
			}, mod != null && mod.problem != null ? List.of(mod.name, mod.problem) : null);
			y += rowH;
		}
		endClip(d);
		if (popupContentH > popupViewH) scrollbar(d, px + pw - 12, top + 1, popupViewH - 2, popupScroll, popupContentH, GOLD);
		button(d, px + pw - 10, py + ph - 19, "Close", TEXT, this::closePopups, null);
	}

	private void drawMove(Draw d) {
		Feature f = moving;
		int rowH = 13;
		int pw = Math.min(380, sw - 40);
		int ph = Math.min(sh - 30, 62 + Theme.ORDER.size() * rowH);
		int px = (sw - pw) / 2, py = (sh - ph) / 2;
		popupFrame(d, px, py, pw, ph, GOLD);
		d.text(fit(d, "Move " + f.title, pw - 20), px + 10, py + 8, 0xFFFFFFFF, false, true);
		String now = "Now in " + f.place.topic().name + " > " + f.place.sub().name + ". Pick where it belongs.";
		d.text(fit(d, now, pw - 20), px + 10, py + 19, DIM, false, false);

		int top = py + 32, bottom = py + ph - 24;
		int leftX = px + 8, leftW = Math.min(140, pw / 2 - 12);
		int rightX = leftX + leftW + 8, rightW = px + pw - 8 - rightX;
		moveSplitX = rightX - 4;
		moveViewH = bottom - top;
		panel(d, leftX, top, leftW, bottom - top);
		panel(d, rightX, top, rightW, bottom - top);

		// Topics on the left
		moveScroll = clamp(moveScroll, 0, Math.max(0, Theme.ORDER.size() * rowH + 4 - moveViewH));
		clip(d, leftX + 1, top + 1, leftX + leftW - 1, bottom - 1);
		int y = top + 2 - (int) moveScroll;
		for (Topic t : Theme.ORDER) {
			boolean selected = t == moveTopic;
			boolean hover = over(leftX + 1, y, leftX + leftW - 1, y + rowH);
			if (selected) d.fill(leftX + 1, y, leftX + leftW - 1, y + rowH, Theme.of(t).dark());
			else if (hover) d.fill(leftX + 1, y, leftX + leftW - 1, y + rowH, 0x16FFFFFF);
			d.fill(leftX + 5, y + 4, leftX + 9, y + 8, Theme.of(t).mid());
			int col = selected ? 0xFFFFFFFF : hover ? TEXT : 0xFFC9CED6;
			d.text(fit(d, t.name, leftW - 18), leftX + 13, y + 3, col, false, selected);
			hit(leftX + 1, y, leftX + leftW - 1, y + rowH, c -> {
				moveTopic = t;
				moveSubScroll = 0;
			}, null);
			y += rowH;
		}
		endClip(d);
		int leftH = Theme.ORDER.size() * rowH + 4;
		if (leftH > moveViewH) scrollbar(d, leftX + leftW - 4, top + 1, moveViewH - 2, moveScroll, leftH, GOLD);

		// Its subcategories on the right
		List<Topic.Sub> subs = moveTopic.allSubs();
		moveSubScroll = clamp(moveSubScroll, 0, Math.max(0, subs.size() * rowH + 4 - moveViewH));
		clip(d, rightX + 1, top + 1, rightX + rightW - 1, bottom - 1);
		y = top + 2 - (int) moveSubScroll;
		for (Topic.Sub s : subs) {
			boolean current = f.place.topic() == moveTopic && f.place.sub() == s;
			boolean home = f.autoPlace.topic() == moveTopic && f.autoPlace.sub() == s;
			boolean hover = over(rightX + 1, y, rightX + rightW - 1, y + rowH);
			if (hover) d.fill(rightX + 1, y, rightX + rightW - 1, y + rowH, Theme.of(moveTopic).dark());
			String tag = current ? "here now" : home ? "where it started" : "";
			int tw = tag.isEmpty() ? 0 : d.width(tag, false) + 6;
			d.text(fit(d, s.name, rightW - 12 - tw), rightX + 6, y + 3, current ? GOLD_BRIGHT : hover ? 0xFFFFFFFF : TEXT, false, current);
			if (!tag.isEmpty()) d.text(tag, rightX + rightW - 4 - tw + 2, y + 3, current ? GOLD : FAINT, false, false);
			Topics.Place place = new Topics.Place(moveTopic, s);
			hit(rightX + 1, y, rightX + rightW - 1, y + rowH, c -> {
				closePopups();
				if (current) return;
				Prefs.move(f, home ? null : place);
				say("Moved " + f.title + " to " + place.topic().name + " > " + place.sub().name + ".");
			}, null);
			y += rowH;
		}
		endClip(d);
		int rightH = subs.size() * rowH + 4;
		if (rightH > moveViewH) scrollbar(d, rightX + rightW - 4, top + 1, moveViewH - 2, moveSubScroll, rightH, GOLD);

		int by = py + ph - 19;
		int left = button(d, px + pw - 10, by, "Cancel", TEXT, this::closePopups, null);
		if (Prefs.isMoved(f)) {
			button(d, left - 4, by, "Put it back", GOLD, () -> {
				closePopups();
				Prefs.move(f, null);
				say("Put " + f.title + " back where it started.");
			}, List.of("Back to " + f.autoPlace.topic().name + " > " + f.autoPlace.sub().name));
		}
		d.text("Your moves are kept in config/oneforall", px + 10, by + 3, FAINT, false, false);
	}

	private void drawChanges(Draw d) {
		int pw = Math.min(400, sw - 40);
		int ph = Math.min(sh - 30, 270);
		int px = (sw - pw) / 2, py = (sh - ph) / 2;
		popupFrame(d, px, py, pw, ph, GOLD);
		List<History.Change> changes = new ArrayList<>(History.all());
		java.util.Collections.reverse(changes);
		d.text("Changes this session", px + 10, py + 8, 0xFFFFFFFF, false, true);
		String count = changes.size() + (changes.size() == 1 ? " change" : " changes");
		d.text(count, px + pw - 10 - d.width(count, false), py + 8, FAINT, false, false);
		d.text(fit(d, "Undo puts a setting back how it was. Ctrl+Z undoes the last one.", pw - 20), px + 10, py + 19, DIM, false, false);

		int top = py + 32, bottom = py + ph - 24, rowH = 22;
		panel(d, px + 8, top, pw - 16, bottom - top);
		popupViewH = bottom - top;
		popupContentH = changes.size() * rowH + 4;
		popupScroll = clamp(popupScroll, 0, Math.max(0, popupContentH - popupViewH));
		if (changes.isEmpty()) {
			d.text("Nothing changed yet.", px + 16, top + 8, FAINT, false, false);
		}
		clip(d, px + 9, top + 1, px + pw - 9, bottom - 1);
		int y = top + 2 - (int) popupScroll;
		for (History.Change change : changes) {
			if (y + rowH >= top && y <= bottom) {
				Setting s = change.setting;
				int x = px + 12;
				boolean hover = over(px + 9, y, px + pw - 9, y + rowH);
				if (hover) d.fill(px + 9, y, px + pw - 9, y + rowH, 0x12FFFFFF);
				d.fill(x, y + 3, x + 2, y + rowH - 3, s.mod.color);
				int right = px + pw - 14;
				int bl = button(d, right, y + 4, "Undo", GOLD, () -> {
					boolean ok = History.undo(change, lib().mods);
					say(ok ? "Put " + settingLabel(s) + " back to " + change.beforeText + "." : "Couldn't undo " + settingLabel(s) + ".");
				}, null);
				String name = settingLabel(s);
				String mod = "  " + s.mod.name;
				int nameMax = bl - 8 - (x + 6) - d.width(mod, false);
				String shown = fit(d, name, nameMax);
				d.text(shown, x + 6, y + 3, TEXT, false, false);
				d.text(mod, x + 6 + d.width(shown, false), y + 3, lerp(s.mod.color, DIM, 0.4f), false, false);
				String what = change.beforeText + "  ->  " + change.afterText;
				d.text(fit(d, what, bl - 8 - (x + 6)), x + 6, y + 12, FAINT, false, false);
			}
			y += rowH;
		}
		endClip(d);
		if (popupContentH > popupViewH) scrollbar(d, px + pw - 12, top + 1, popupViewH - 2, popupScroll, popupContentH, GOLD);

		int by = py + ph - 19;
		int left = button(d, px + pw - 10, by, "Close", TEXT, this::closePopups, null);
		if (!changes.isEmpty()) {
			left = button(d, left - 4, by, confirmUndoAll ? "Sure? Undo all" : "Undo all", RED, () -> {
				if (!confirmUndoAll) {
					confirmUndoAll = true;
					return;
				}
				confirmUndoAll = false;
				int n = History.size();
				History.undoAll(lib().mods);
				say("Undid " + n + (n == 1 ? " change." : " changes."));
			}, List.of("Puts every setting above back how it was."));
			button(d, left - 4, by, "Undo last", GOLD, this::undoLast, List.of("Ctrl+Z does this too."));
		}
	}

	private void drawBackups(Draw d) {
		if (backupList == null) refreshBackups();
		int pw = Math.min(400, sw - 40);
		int ph = Math.min(sh - 30, 280);
		int px = (sw - pw) / 2, py = (sh - ph) / 2;
		popupFrame(d, px, py, pw, ph, GOLD);
		d.text("Config backups", px + 10, py + 8, 0xFFFFFFFF, false, true);
		int y = py + 21;
		if (!Backups.available()) {
			d.text("Backups aren't available here.", px + 10, y, DIM, false, false);
			button(d, px + pw - 10, py + ph - 19, "Close", TEXT, this::closePopups, null);
			return;
		}
		String intro = "Zips of your Skyblock mods' config files, in " + Backups.folderText()
				+ ". One is made by itself each game when you first open this. "
				+ "A restore happens on the next start, before the mods load, and backs up your current files first.";
		for (String line : wrap(d, intro, pw - 20)) {
			d.text(line, px + 10, y, DIM, false, false);
			y += 10;
		}
		String covers = coveredCache.isEmpty() ? "No config files found for these mods." : "Covers: " + String.join(", ", coveredCache);
		d.text(fit(d, covers, pw - 20), px + 10, y + 1, FAINT, false, false);
		List<String> coversTip = new ArrayList<>();
		coversTip.add("Files and folders in config/:");
		coversTip.addAll(coveredCache);
		hit(px + 10, y, px + pw - 10, y + 10, c -> {}, coversTip);
		y += 13;
		if (pendingCache != null) {
			d.fill(px + 8, y, px + pw - 8, y + 16, withAlpha(GOLD, 0x28));
			String text = "Restoring " + pretty(pendingCache) + " next time Minecraft starts.";
			int cl = button(d, px + pw - 10, y + 1, "Cancel", DIM, () -> {
				try {
					Backups.cancelRestore();
					say("Restore cancelled.");
				} catch (Exception e) {
					say("Couldn't cancel: " + e.getMessage());
				}
				refreshBackups();
			}, null);
			d.text(fit(d, text, cl - 6 - (px + 12)), px + 12, y + 4, GOLD_BRIGHT, false, false);
			y += 19;
		}

		int top = y + 1, bottom = py + ph - 24, rowH = 18;
		panel(d, px + 8, top, pw - 16, bottom - top);
		popupViewH = bottom - top;
		popupContentH = backupList.size() * rowH + 4;
		popupScroll = clamp(popupScroll, 0, Math.max(0, popupContentH - popupViewH));
		if (backupList.isEmpty()) d.text("No backups yet.", px + 16, top + 6, FAINT, false, false);
		clip(d, px + 9, top + 1, px + pw - 9, bottom - 1);
		int ry = top + 2 - (int) popupScroll;
		for (Backups.Backup b : backupList) {
			if (ry + rowH >= top && ry <= bottom) {
				boolean hover = over(px + 9, ry, px + pw - 9, ry + rowH);
				if (hover) d.fill(px + 9, ry, px + pw - 9, ry + rowH, 0x12FFFFFF);
				boolean confirming = b.name().equals(confirmRestore);
				int bl = button(d, px + pw - 14, ry + 2, confirming ? "Sure? Click again" : "Restore", confirming ? RED : GOLD, () -> {
					if (!b.name().equals(confirmRestore)) {
						confirmRestore = b.name();
						return;
					}
					confirmRestore = null;
					try {
						Backups.restoreOnNextLaunch(b.name());
						say("Restart Minecraft to restore " + pretty(b.name()) + ".");
					} catch (Exception e) {
						say("Couldn't set up the restore: " + e.getMessage());
					}
					refreshBackups();
				}, List.of("Puts these config files back the next time Minecraft starts.", "Settings changed after this backup are lost."));
				String when = pretty(b.name());
				d.text(when, px + 14, ry + 5, TEXT, false, false);
				String info = (b.size() < 1024 ? b.size() + " B" : (b.size() + 1023) / 1024 + " KB") + (b.auto() ? "  automatic" : "");
				int ix = px + 14 + d.width(when, false) + 8;
				d.text(fit(d, info, bl - 6 - ix), ix, ry + 5, FAINT, false, false);
			}
			ry += rowH;
		}
		endClip(d);
		if (popupContentH > popupViewH) scrollbar(d, px + pw - 12, top + 1, popupViewH - 2, popupScroll, popupContentH, GOLD);

		int by = py + ph - 19;
		int left = button(d, px + pw - 10, by, "Close", TEXT, this::closePopups, null);
		button(d, left - 4, by, "Back up now", GOLD, () -> {
			try {
				String name = Backups.create(modIds(), false);
				say("Backed up to " + Backups.folderText() + "/" + name);
			} catch (Exception e) {
				say("Backup failed: " + e.getMessage());
			}
			refreshBackups();
		}, null);
	}

	private void refreshBackups() {
		backupList = Backups.list();
		pendingCache = Backups.pendingRestore();
		coveredCache = Backups.covered(modIds());
	}

	/** "2026-12-17_14-03-22-auto.zip" as "2026-12-17 14:03:22". */
	private static String pretty(String backupName) {
		String s = backupName.replace(".zip", "").replace("-before-restore", "").replace("-auto", "");
		int us = s.indexOf('_');
		if (us < 0) return s;
		String time = s.substring(us + 1);
		String[] t = time.split("-");
		if (t.length >= 3) time = t[0] + ":" + t[1] + ":" + t[2] + (t.length > 3 ? " (" + t[3] + ")" : "");
		String tag = backupName.contains("-before-restore") ? " (before a restore)" : "";
		return s.substring(0, us) + " " + time + tag;
	}

	private List<String> modIds() {
		List<String> ids = new ArrayList<>();
		for (ModEntry mod : lib().mods) ids.add(mod.id);
		return ids;
	}

	/** What a changed setting is called in the list: its group's name when the setting is just "Enabled". */
	static String settingLabel(Setting s) {
		String n = s.name;
		boolean generic = n.equalsIgnoreCase("enabled") || n.equalsIgnoreCase("enable") || n.equalsIgnoreCase("toggle") || n.equalsIgnoreCase("on");
		if (generic && !s.group.isEmpty()) return s.group.get(s.group.size() - 1);
		if (generic && !s.category.isEmpty()) return s.category.get(s.category.size() - 1);
		return n;
	}

	private void undoLast() {
		List<History.Change> all = History.all();
		if (all.isEmpty()) {
			say("Nothing to undo.");
			return;
		}
		History.Change last = all.get(all.size() - 1);
		int before = all.size();
		boolean ok = History.undoLast(lib().mods);
		int undone = before - History.size();
		String what = settingLabel(last.setting) + (undone > 1 ? " and " + (undone - 1) + " more" : "");
		say(ok ? "Undid " + what + "." : "Couldn't undo " + what + ".");
	}

	private static String features(int n) {
		return n + (n == 1 ? " feature" : " features");
	}

	private static String count(int n) {
		return n == 2 ? "Two" : n == 3 ? "Three" : n == 4 ? "Four" : Integer.toString(n);
	}

	private static String names(List<Impl> impls) {
		List<String> names = new ArrayList<>();
		for (Impl impl : impls) names.add(impl.mod.name);
		if (names.size() <= 1) return String.join("", names);
		return String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.get(names.size() - 1);
	}

	// ==========================================================================================
	// Input
	// ==========================================================================================

	public boolean mouseClicked(double x, double y, int button) {
		int activeLayer = popup != null ? 1 : 0;
		searchFocused = false;
		Setting wasEditing = editing;
		for (int i = lastHits.size() - 1; i >= 0; i--) {
			Hit hit = lastHits.get(i);
			if (hit.layer != activeLayer || !hit.contains(x, y)) continue;
			if (hit.owner != null) raise(hit.owner);
			if (editing != null && editing == wasEditing) commitEdit();
			hit.action.accept(new Click(x, y, button));
			return true;
		}
		commitEdit();
		return popup != null;
	}

	public boolean mouseDragged(double x, double y, int button) {
		if (grabbed != null) {
			grabbed.x = (int) Math.round(clamp(x - grabX, 0, Math.max(0, sw - ISLAND_W)));
			grabbed.y = (int) Math.round(clamp(y - grabY, 10, Math.max(10, sh - ISLAND_HEAD)));
			return true;
		}
		if (dragging == null) return false;
		slide(x);
		return true;
	}

	public boolean mouseReleased(double x, double y, int button) {
		boolean was = dragging != null || grabbed != null;
		dragging = null;
		grabbed = null;
		return was;
	}

	public boolean mouseScrolled(double x, double y, double amount) {
		if (popup == Popup.MOVE) {
			if (x < moveSplitX) moveScroll -= amount * 20;
			else moveSubScroll -= amount * 20;
			return true;
		}
		if (popup != null) {
			popupScroll -= amount * 20;
			return true;
		}
		Island island = islandAt(x, y);
		if (island != null) island.scroll -= amount * 20;
		else if (within(x, y, wx, wy, wx + sideW, wy + wh)) sideScroll -= amount * SIDE_ROW;
		else if (within(x, y, contX, tabsY, contX + contW, tabsY + tabsH)) tabScroll -= amount * 30;
		else scroll -= amount * 28;
		return true;
	}

	/** GLFW key codes. Returns true if the view used the key. */
	public boolean keyPressed(int key, boolean ctrl) {
		TextField field = editing != null ? editField : searchFocused ? search : null;
		if (field != null) {
			switch (key) {
				case 259 -> { // backspace
					if (ctrl) field.deleteWord();
					else field.backspace();
					if (field == search) scroll = 0;
				}
				case 257, 335 -> { // enter
					if (field == editField) commitEdit();
					else searchFocused = false;
				}
				case 256 -> escape();
				default -> {}
			}
			return true;
		}
		if (ctrl && key == 90) { // Ctrl+Z
			undoLast();
			return true;
		}
		if (ctrl && key == 70) { // Ctrl+F
			searchFocused = true;
			return true;
		}
		if (key == 266) { // page up
			scroll -= listH - 20;
			return true;
		}
		if (key == 267) {
			scroll += listH - 20;
			return true;
		}
		return false;
	}

	/** Typing anywhere goes into the search box unless a text setting is being edited. */
	public boolean charTyped(int codePoint) {
		if (codePoint < 32 || codePoint == 127) return false;
		if (editing != null) {
			editField.insert(codePoint);
			return true;
		}
		if (popup != null) return false;
		searchFocused = true;
		search.insert(codePoint);
		scroll = 0;
		return true;
	}

	/** Esc: steps back one level. False when there is nothing left to back out of (close the screen). */
	public boolean escape() {
		if (editing != null) {
			editing = null;
			return true;
		}
		if (popup != null) {
			closePopups();
			return true;
		}
		if (searching() || searchFocused) {
			leaveSearch();
			return true;
		}
		if (!islands.isEmpty()) {
			close(islands.get(islands.size() - 1).feature);
			return true;
		}
		return false;
	}

	private void slide(double x) {
		if (dragging == null || dragW <= 0) return;
		double frac = Math.max(0, Math.min(1, (x - dragX0) / dragW));
		dragging.setNumber(dragging.min + frac * (dragging.max - dragging.min));
	}

	private void startEdit(Setting s) {
		commitEdit();
		editing = s;
		editField.set(s.getText());
		searchFocused = false;
	}

	private void commitEdit() {
		if (editing == null) return;
		Setting s = editing;
		editing = null;
		if (!editField.text().equals(s.getText())) s.setText(editField.text());
	}

	// ==========================================================================================
	// Drawing helpers
	// ==========================================================================================

	private void hit(int x0, int y0, int x1, int y1, Consumer<Click> action, List<String> tip) {
		int cx0 = Math.max(x0, clipX0), cy0 = Math.max(y0, clipY0), cx1 = Math.min(x1, clipX1), cy1 = Math.min(y1, clipY1);
		if (cx0 >= cx1 || cy0 >= cy1) return;
		Hit hit = new Hit(cx0, cy0, cx1, cy1, layer, owner, action);
		hits.add(hit);
		// Whatever is drawn last under the mouse decides the tooltip, even if that's none
		if (hit.contains(mx, my)) tooltip = tip;
	}

	/** Whether the mouse is in this box, as far as the part being drawn can tell. */
	private boolean over(int x0, int y0, int x1, int y1) {
		return within(mx, my, x0, y0, x1, y1) && within(mx, my, clipX0, clipY0, clipX1, clipY1);
	}

	private void clip(Draw d, int x0, int y0, int x1, int y1) {
		clipX0 = x0;
		clipY0 = y0;
		clipX1 = x1;
		clipY1 = y1;
		d.clip(x0, y0, x1, y1);
	}

	private void endClip(Draw d) {
		clipX0 = Integer.MIN_VALUE;
		clipY0 = Integer.MIN_VALUE;
		clipX1 = Integer.MAX_VALUE;
		clipY1 = Integer.MAX_VALUE;
		d.endClip();
	}

	private float approach(String key, float target) {
		float now = anim.getOrDefault(key, target);
		now += (target - now) * 0.35f;
		if (Math.abs(target - now) < 0.01f) now = target;
		anim.put(key, now);
		return now;
	}

	private static boolean caretOn() {
		return (System.currentTimeMillis() / 500) % 2 == 0;
	}

	private static double clamp(double v, double lo, double hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	static boolean within(double x, double y, int x0, int y0, int x1, int y1) {
		return x >= x0 && x < x1 && y >= y0 && y < y1;
	}

	private record Click(double x, double y, int button) {}

	private record Hit(int x0, int y0, int x1, int y1, int layer, Island owner, Consumer<Click> action) {
		boolean contains(double x, double y) {
			return x >= x0 && x < x1 && y >= y0 && y < y1;
		}
	}

	/** A one-line text box's contents. The caret is always at the end. */
	static final class TextField {
		private final StringBuilder text = new StringBuilder();
		private final int max;

		TextField(int max) {
			this.max = max;
		}

		String text() {
			return text.toString();
		}

		void set(String value) {
			text.setLength(0);
			if (value != null) text.append(value, 0, Math.min(value.length(), max));
		}

		void clear() {
			text.setLength(0);
		}

		void insert(int codePoint) {
			if (text.length() < max) text.appendCodePoint(codePoint);
		}

		void backspace() {
			if (text.length() > 0) text.setLength(text.offsetByCodePoints(text.length(), -1));
		}

		void deleteWord() {
			int end = text.length();
			while (end > 0 && text.charAt(end - 1) == ' ') end--;
			while (end > 0 && text.charAt(end - 1) != ' ') end--;
			text.setLength(end);
		}
	}
}

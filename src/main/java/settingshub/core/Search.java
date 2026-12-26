package settingshub.core;

import java.util.Locale;

/**
 * How well a feature fits what was typed, and which bit of text made it fit. Looks at names and
 * descriptions, of the feature and of every option inside it. Whole words go before the start of
 * a word, and those before the middle of one, so "rat" finds rats before "rate" and "duration".
 */
public final class Search {
	/** How much of a word has to match. */
	enum How { WHOLE, START, ANYWHERE }

	private Search() {}

	/**
	 * @param rank lower is better
	 * @param text the name or sentence that matched, null when the title or its place did
	 * @param option the option inside the feature that matched, null when it was the feature itself
	 */
	public record Match(int rank, String text, Setting option) {}

	public static String[] terms(String query) {
		return query.trim().toLowerCase(Locale.ROOT).split("\\s+");
	}

	/** Null when it doesn't match. Every word has to be somewhere in the feature. */
	static Match match(Feature f, String query, String[] terms) {
		if (!f.matches(terms)) return null;
		String title = f.title.toLowerCase(Locale.ROOT);
		if (title.equals(query)) return new Match(0, null, null);
		if (title.startsWith(query)) return new Match(1, null, null);
		if (find(title, query, How.START) >= 0) return new Match(2, null, null);
		StringBuilder place = new StringBuilder();
		for (Impl impl : f.impls) place.append(impl.where()).append('\n').append(impl.mod.name).append('\n');
		String where = place.toString().toLowerCase(Locale.ROOT);
		Match whole = match(f, terms, where, How.WHOLE), start = match(f, terms, where, How.START);
		if (whole != null && (start == null || whole.rank < start.rank)) return whole;
		return start != null ? start : match(f, terms, where, How.ANYWHERE);
	}

	private static Match match(Feature f, String[] terms, String place, How words) {
		int base = words == How.WHOLE ? 3 : words == How.START ? 4 : 20, step = 2;
		if (fits(f.title, terms, place, words)) return new Match(base, null, null);
		for (Impl impl : f.impls) {
			String text = impl.searchableDescription();
			if (fits(f.title + "\n" + text, terms, place, words)) return new Match(base + step, sentence(text, terms, words), null);
		}
		for (Impl impl : f.impls) {
			for (Setting s : impl.options) if (fits(s.name, terms, place, words)) {
				String text = s.searchableDescription();
				return new Match(base + 2 * step, text.isEmpty() ? "Option: " + s.name : s.name + ": " + sentence(text, terms, words), s);
			}
		}
		for (Impl impl : f.impls) {
			for (Setting s : impl.options) {
				String text = s.searchableDescription();
				if (!text.isEmpty() && fits(f.title + "\n" + s.name + "\n" + text, terms, place, words)) {
					return new Match(base + 3 * step, s.name + ": " + sentence(text, terms, words), s);
				}
			}
		}
		// Only its place in the mod's menu, or words spread over several options
		return words != How.ANYWHERE && !covers(place, terms, "", words) ? null : new Match(base + 4 * step, null, null);
	}

	/** Every word is in the text or in the feature's place, and at least one is in the text itself. */
	private static boolean fits(String text, String[] terms, String place, How words) {
		String lower = text.toLowerCase(Locale.ROOT);
		boolean any = false;
		for (String term : terms) any |= find(lower, term, words) >= 0;
		return any && covers(lower, terms, place, words);
	}

	private static boolean covers(String text, String[] terms, String place, How words) {
		for (String term : terms) if (find(text, term, words) < 0 && find(place, term, words) < 0) return false;
		return true;
	}

	/** Where {@code term} is in lower-case text, or -1. A plural still counts as the whole word. */
	static int find(String text, String term, How words) {
		if (term.isEmpty()) return -1;
		for (int i = text.indexOf(term); i >= 0; i = text.indexOf(term, i + 1)) {
			if (words == How.ANYWHERE) return i;
			if (i > 0 && Character.isLetterOrDigit(text.charAt(i - 1))) continue;
			int end = i + term.length();
			if (words == How.START || !letter(text, end) || text.charAt(end) == 's' && !letter(text, end + 1)) return i;
		}
		return -1;
	}

	private static boolean letter(String text, int i) {
		return i < text.length() && Character.isLetterOrDigit(text.charAt(i));
	}

	/** The sentence or line of a description with the most of the words in it. */
	private static String sentence(String text, String[] terms, How words) {
		String best = "";
		int most = -1;
		for (String part : text.split("\\n+|(?<=[.!?])\\s+")) {
			String lower = part.toLowerCase(Locale.ROOT);
			int hits = 0;
			for (String term : terms) if (find(lower, term, words) >= 0) hits++;
			if (hits > most && !part.isBlank()) {
				most = hits;
				best = part.trim();
			}
		}
		return best;
	}
}

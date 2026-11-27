package dev.skyodyssey;

/** Registry-id + count; persistent representation of a plain item stack. */
public record ItemEntry(String id, int count) {
	public String serialize() {
		return id + "|" + count;
	}

	public static ItemEntry parse(String s) {
		int i = s.lastIndexOf('|');
		if (i <= 0) return null;
		try {
			return new ItemEntry(s.substring(0, i), Integer.parseInt(s.substring(i + 1)));
		} catch (NumberFormatException e) {
			return null;
		}
	}
}

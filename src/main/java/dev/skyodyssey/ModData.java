package dev.skyodyssey;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;

/**
 * All persistent mod state of a world. Stored as skyodyssey_data.properties in the world folder.
 * Saved every 30s, on important events and on server stop.
 */
public final class ModData {
	public static final int SLOTS = 27;

	// --- world ---
	public boolean fresh;                 // true if no data file existed
	public boolean enabled = true;        // skyblock logic active in this world
	public boolean startGenerated;
	public boolean endGenerated;
	public long mysteryPos = Long.MIN_VALUE;
	public final Set<Long> cells = new HashSet<>();
	public final Set<String> welcomed = new HashSet<>();

	// --- mystery chest ---
	public long chestDurationTicks = 1200L * Config.defaultChestMinutes;
	public boolean chestStarted = false;   // countdown only runs after the timer was started once with /start
	public boolean chestReady = false;
	public long chestRemaining = chestDurationTicks;
	public final ItemEntry[] chestLoot = new ItemEntry[SLOTS];

	// --- exploration chests ---
	public final Set<Long> openedChests = new HashSet<>();
	public final Map<Long, Integer> chestMeta = new HashMap<>();       // pos -> type*10+tier
	public final Map<Long, ItemEntry[]> pending = new HashMap<>();     // loot of opened-but-not-yet-claimed chests
	public final Map<Long, String> animating = new HashMap<>();        // pos -> "mystery" | "explore"

	// --- timer / hud ---
	public long timerTicks = 0;
	public boolean timerRunning = false;
	public boolean hudEnabled = true;

	private Path file;
	private boolean dirty;

	public static ModData load(MinecraftServer server) {
		ModData d = new ModData();
		d.file = server.getWorldPath(LevelResource.ROOT).resolve("skyodyssey_data.properties");
		if (!Files.exists(d.file)) {
			d.fresh = true;
			d.dirty = true;
			return d;
		}
		Properties p = new Properties();
		try (Reader r = Files.newBufferedReader(d.file)) {
			p.load(r);
		} catch (IOException e) {
			SkyOdyssey.LOGGER.error("Could not read world data, starting fresh: {}", e.toString());
			d.fresh = true;
			return d;
		}
		d.enabled = bool(p, "enabled", true);
		d.startGenerated = bool(p, "startGenerated", false);
		d.endGenerated = bool(p, "endGenerated", false);
		d.mysteryPos = lng(p, "mysteryPos", Long.MIN_VALUE);
		d.chestDurationTicks = Math.max(1200L, lng(p, "chestDurationTicks", d.chestDurationTicks));
		d.chestReady = bool(p, "chestReady", false);
		d.chestStarted = bool(p, "chestStarted", false);
		d.chestRemaining = lng(p, "chestRemaining", d.chestDurationTicks);
		d.timerTicks = Math.max(0, lng(p, "timerTicks", 0));
		d.timerRunning = bool(p, "timerRunning", false);
		d.hudEnabled = bool(p, "hudEnabled", true);
		readLongSet(p.getProperty("cells", ""), d.cells);
		readLongSet(p.getProperty("opened", ""), d.openedChests);
		String w = p.getProperty("welcomed", "");
		if (!w.isEmpty()) d.welcomed.addAll(Arrays.asList(w.split(",")));
		for (int i = 0; i < SLOTS; i++) {
			String s = p.getProperty("loot." + i);
			if (s != null) d.chestLoot[i] = ItemEntry.parse(s);
		}
		for (String key : p.stringPropertyNames()) {
			try {
				if (key.startsWith("meta.")) {
					d.chestMeta.put(Long.parseLong(key.substring(5)), Integer.parseInt(p.getProperty(key)));
				} else if (key.startsWith("anim.")) {
					d.animating.put(Long.parseLong(key.substring(5)), p.getProperty(key));
				} else if (key.startsWith("pending.")) {
					String[] parts = key.split("\\.");
					long pos = Long.parseLong(parts[1]);
					int slot = Integer.parseInt(parts[2]);
					ItemEntry e = ItemEntry.parse(p.getProperty(key));
					if (e != null && slot >= 0 && slot < SLOTS) {
						d.pending.computeIfAbsent(pos, k -> new ItemEntry[SLOTS])[slot] = e;
					}
				}
			} catch (RuntimeException ignored) {
			}
		}
		return d;
	}

	public void markDirty() {
		dirty = true;
	}

	public boolean isDirty() {
		return dirty;
	}

	public synchronized void save() {
		if (file == null) return;
		Properties p = new Properties();
		p.setProperty("enabled", Boolean.toString(enabled));
		p.setProperty("startGenerated", Boolean.toString(startGenerated));
		p.setProperty("endGenerated", Boolean.toString(endGenerated));
		p.setProperty("mysteryPos", Long.toString(mysteryPos));
		p.setProperty("chestDurationTicks", Long.toString(chestDurationTicks));
		p.setProperty("chestReady", Boolean.toString(chestReady));
		p.setProperty("chestStarted", Boolean.toString(chestStarted));
		p.setProperty("chestRemaining", Long.toString(chestRemaining));
		p.setProperty("timerTicks", Long.toString(timerTicks));
		p.setProperty("timerRunning", Boolean.toString(timerRunning));
		p.setProperty("hudEnabled", Boolean.toString(hudEnabled));
		p.setProperty("cells", joinLongs(cells));
		p.setProperty("opened", joinLongs(openedChests));
		p.setProperty("welcomed", String.join(",", welcomed));
		for (int i = 0; i < SLOTS; i++) {
			if (chestLoot[i] != null) p.setProperty("loot." + i, chestLoot[i].serialize());
		}
		for (Map.Entry<Long, Integer> e : chestMeta.entrySet()) p.setProperty("meta." + e.getKey(), Integer.toString(e.getValue()));
		for (Map.Entry<Long, String> e : animating.entrySet()) p.setProperty("anim." + e.getKey(), e.getValue());
		for (Map.Entry<Long, ItemEntry[]> e : pending.entrySet()) {
			ItemEntry[] arr = e.getValue();
			for (int i = 0; i < SLOTS; i++) {
				if (arr[i] != null) {
					p.setProperty("pending." + e.getKey() + "." + i, arr[i].serialize());
				}
			}
		}
		Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
		try (Writer w = Files.newBufferedWriter(tmp)) {
			p.store(w, "Skyblock Odyssey world data - do not edit while the world is running");
		} catch (IOException e) {
			SkyOdyssey.LOGGER.error("Could not save world data: {}", e.toString());
			return;
		}
		try {
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			try {
				Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException e2) {
				SkyOdyssey.LOGGER.error("Could not move world data file: {}", e2.toString());
				return;
			}
		}
		dirty = false;
	}

	private static String joinLongs(Collection<Long> c) {
		StringBuilder sb = new StringBuilder();
		for (long l : c) {
			if (sb.length() > 0) sb.append(',');
			sb.append(l);
		}
		return sb.toString();
	}

	private static void readLongSet(String s, Set<Long> out) {
		if (s == null || s.isEmpty()) return;
		for (String part : s.split(",")) {
			try {
				out.add(Long.parseLong(part.trim()));
			} catch (NumberFormatException ignored) {
			}
		}
	}

	private static boolean bool(Properties p, String k, boolean def) {
		String v = p.getProperty(k);
		return v == null ? def : Boolean.parseBoolean(v);
	}

	private static long lng(Properties p, String k, long def) {
		String v = p.getProperty(k);
		if (v == null) return def;
		try {
			return Long.parseLong(v.trim());
		} catch (NumberFormatException e) {
			return def;
		}
	}
}

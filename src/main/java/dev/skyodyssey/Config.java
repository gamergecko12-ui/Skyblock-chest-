package dev.skyodyssey;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Small properties based config: config/skyodyssey.properties */
public final class Config {
	/** Use item_display entities for smooth lid/lock animation (falls back to block-state animation when false/failing). */
	public static boolean displayAnimations = true;
	/**
	 * Vanilla renders item displays rotated by 180 degrees around Y. We compensate for that by default.
	 * If lids/locks appear turned around in game, set this to false.
	 */
	public static boolean displayModelFlip = true;
	/** Default Mystery Chest cooldown for new worlds (minutes). */
	public static int defaultChestMinutes = 2;

	private Config() {}

	public static void load() {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("skyodyssey.properties");
		Properties p = new Properties();
		if (Files.exists(file)) {
			try (Reader r = Files.newBufferedReader(file)) {
				p.load(r);
			} catch (IOException e) {
				SkyOdyssey.LOGGER.warn("Could not read config: {}", e.toString());
			}
		}
		displayAnimations = Boolean.parseBoolean(p.getProperty("display_animations", "true"));
		displayModelFlip = Boolean.parseBoolean(p.getProperty("display_model_flip", "true"));
		try {
			defaultChestMinutes = Math.max(1, Integer.parseInt(p.getProperty("default_chest_minutes", "2").trim()));
		} catch (NumberFormatException e) {
			defaultChestMinutes = 2;
		}
		p.setProperty("display_animations", Boolean.toString(displayAnimations));
		p.setProperty("display_model_flip", Boolean.toString(displayModelFlip));
		p.setProperty("default_chest_minutes", Integer.toString(defaultChestMinutes));
		try {
			Files.createDirectories(file.getParent());
			try (Writer w = Files.newBufferedWriter(file)) {
				p.store(w, "Skyblock Odyssey config");
			}
		} catch (IOException ignored) {
		}
	}
}

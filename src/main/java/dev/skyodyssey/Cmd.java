package dev.skyodyssey;

import net.minecraft.server.MinecraftServer;

import java.util.Locale;

/**
 * Runs vanilla commands with full permissions and suppressed output.
 * Used for sounds, particles, display entities and HUD text so that the mod relies on as few
 * version-specific Java APIs as possible. Returns the command result (0 on failure).
 */
public final class Cmd {
	private Cmd() {}

	public static int run(MinecraftServer server, String command) {
		try {
			return server.getCommands().getDispatcher().execute(command, server.createCommandSourceStack().withSuppressedOutput());
		} catch (Exception e) {
			SkyOdyssey.debug("Command failed: " + command + " -> " + e.getMessage());
			return 0;
		}
	}

	public static String f(double d) {
		return String.format(Locale.ROOT, "%.3f", d);
	}

	/** Plays a sound at a position (dimension aware) to everybody in range. */
	public static void sound(MinecraftServer s, String dim, String sound, double x, double y, double z, float vol, float pitch) {
		run(s, "execute in " + dim + " positioned " + f(x) + " " + f(y) + " " + f(z) + " run playsound " + sound
				+ " block @a[distance=..48] ~ ~ ~ " + f(vol) + " " + f(pitch));
	}

	/** Plays a sound only to a single player (by name). */
	public static void soundTo(MinecraftServer s, String playerName, String sound, float vol, float pitch) {
		run(s, "execute at " + playerName + " run playsound " + sound + " player " + playerName + " ~ ~ ~ " + f(vol) + " " + f(pitch));
	}

	public static void particle(MinecraftServer s, String dim, String particle, double x, double y, double z,
								double dx, double dy, double dz, double speed, int count) {
		run(s, "execute in " + dim + " run particle " + particle + " " + f(x) + " " + f(y) + " " + f(z) + " "
				+ f(dx) + " " + f(dy) + " " + f(dz) + " " + f(speed) + " " + count + " normal");
	}
}

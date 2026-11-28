package dev.skyodyssey;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** One-time client tweak: higher render distance (the void is cheap to render) and low simulation distance. */
public class SkyOdysseyClient implements ClientModInitializer {
	private static boolean done = false;

	@Override
	public void onInitializeClient() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (done || mc.options == null) return;
			done = true;
			Path flag = FabricLoader.getInstance().getConfigDir().resolve("skyodyssey_client_applied.txt");
			if (Files.exists(flag)) return;
			try {
				mc.options.renderDistance().set(24);
				mc.options.simulationDistance().set(6);
				mc.options.save();
				Files.writeString(flag, "Render distance 24 / simulation distance 6 were applied once. Delete this file to apply again.");
			} catch (Exception e) {
				SkyOdyssey.LOGGER.warn("Could not apply client options: {}", e.toString());
			}
		});
	}
}

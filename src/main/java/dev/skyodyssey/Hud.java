package dev.skyodyssey;

import net.minecraft.network.protocol.game.ClientboundSetExperiencePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Premium playtime HUD. Rendered by vanilla through the action bar using the custom bitmap font
 * "skyodyssey:hud" (panel textures with shimmer frames + gradient digits), so no client code is needed.
 */
public final class Hud {
	private Hud() {}

	private static final char PANEL_RUN = '\uE000';   // 12 shimmer frames
	private static final char PANEL_PAUSE = '\uE00C';
	private static final char PANEL_TRANS = '\uE00D'; // 4 frames paused -> running
	private static final char DIGITS_RUN = '\uE020';  // 0-9, ':' = +10
	private static final char DIGITS_PAUSE = '\uE040';
	private static final char BACK8 = '\uE100', FWD8 = '\uE101', BACK9 = '\uE102', FWD9 = '\uE103';

	private static final class State {
		boolean running;
		int trans = 0;
		boolean toRunning;
		int frame = 0;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	/** Called every 2 ticks. */
	/** The vanilla XP bar shows the Mystery Chest countdown: full bar = chest is ready. */
	private static void xpBar(MinecraftServer server, ModData data) {
		if (!data.startGenerated) return;
		float progress = data.chestReady ? 1.0f : !data.chestStarted ? 0.0f : (float) Math.max(0.0, Math.min(1.0, 1.0 - (double) data.chestRemaining / (double) data.chestDurationTicks));
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			p.connection.send(new ClientboundSetExperiencePacket(progress, 0, 0));
		}
	}

	public static void tick(MinecraftServer server, ModData data) {
		xpBar(server, data);
		if (!data.hudEnabled) return;
		long totalSec = data.timerTicks / 20;
		long h = Math.min(999, totalSec / 3600);
		long m = (totalSec / 60) % 60;
		long s = totalSec % 60;
		String time = h < 100 ? String.format("%02d:%02d:%02d", h, m, s) : String.format("%d:%02d:%02d", h, m, s);
		boolean nine = time.length() > 8;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			State st = STATES.computeIfAbsent(p.getUUID(), k -> {
				State n = new State();
				n.running = data.timerRunning;
				return n;
			});
			if (st.running != data.timerRunning) {
				st.running = data.timerRunning;
				st.toRunning = data.timerRunning;
				st.trans = 4;
			}
			char panel;
			boolean digitsRun;
			if (st.trans > 0) {
				int idx = st.toRunning ? 4 - st.trans : st.trans - 1;
				panel = (char) (PANEL_TRANS + idx);
				digitsRun = st.toRunning ? st.trans <= 2 : st.trans > 2;
				st.trans--;
			} else {
				panel = st.running ? (char) (PANEL_RUN + (st.frame++ % 12)) : PANEL_PAUSE;
				digitsRun = st.running;
			}
			char base = digitsRun ? DIGITS_RUN : DIGITS_PAUSE;
			StringBuilder sb = new StringBuilder();
			sb.append(panel).append(nine ? BACK9 : BACK8);
			for (char c : time.toCharArray()) sb.append((char) (base + (c == ':' ? 10 : c - '0')));
			sb.append(nine ? FWD9 : FWD8);
			Cmd.run(server, "title " + p.getScoreboardName() + " actionbar {\"text\":\"" + sb + "\",\"font\":\"skyodyssey:hud\",\"color\":\"white\"}");
		}
	}

	public static void forget(UUID id) {
		STATES.remove(id);
	}
}

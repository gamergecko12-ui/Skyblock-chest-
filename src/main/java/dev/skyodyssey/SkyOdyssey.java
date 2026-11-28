package dev.skyodyssey;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

public class SkyOdyssey implements ModInitializer {
	public static final String MOD_ID = "skyodyssey";
	public static final Logger LOGGER = LoggerFactory.getLogger("SkyblockOdyssey");

	private static MinecraftServer server;
	private static ModData data;
	private static long tickCount = 0;
	private static final Map<UUID, Boolean> IN_NETHER = new HashMap<>();

	public static ModData data() { return data; }
	public static MinecraftServer server() { return server; }
	public static void debug(String s) { LOGGER.debug(s); }

	@Override
	public void onInitialize() {
		Config.load();
		ModBlocks.init();
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> SkyCommands.register(dispatcher));
		ServerLifecycleEvents.SERVER_STARTED.register(SkyOdyssey::onStarted);
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			if (data != null) data.save();
			Scheduler.clear();
		});
		ServerTickEvents.END_SERVER_TICK.register(SkyOdyssey::onTick);
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			BlockPos pos = hit.getBlockPos();
			BlockState st = world.getBlockState(pos);
			boolean mystery = st.is(ModBlocks.MYSTERY_CHEST);
			boolean explore = st.is(ModBlocks.EXPLORATION_CHEST);
			if (!mystery && !explore) return InteractionResult.PASS;
			if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp && world instanceof ServerLevel sl && data != null) {
				if (mystery) Chests.interactMystery(sp, sl, pos);
				else Chests.interactExplore(sp, sl, pos, st);
			}
			return InteractionResult.SUCCESS;
		});
	}

	private static void onStarted(MinecraftServer s) {
		server = s;
		tickCount = 0;
		IN_NETHER.clear();
		data = ModData.load(s);
		ServerLevel overworld = s.overworld();
		if (data.fresh && overworld.getGameTime() > 400) {
			data.enabled = false;
			LOGGER.warn("Skyblock Odyssey: this world already existed before the mod was installed - Skyblock logic is disabled for it.");
		}
		if (!data.enabled) return;
		Cmd.run(s, "gamerule spawn_radius 0");
		Cmd.run(s, "gamerule spawnRadius 0");
		if (!data.startGenerated) {
			IslandGenerator.generateStart(overworld, data);
		}
		if (!data.endGenerated) {
			ServerLevel end = s.getLevel(Level.END);
			if (end != null) IslandGenerator.generateEnd(end, data);
		}
		Cmd.run(s, "execute in minecraft:overworld run setworldspawn 0 65 0");
		Chests.repair(s);
		data.markDirty();
		data.save();
		LOGGER.info("Skyblock Odyssey ready (seed {}).", overworld.getSeed());
	}

	private static void onTick(MinecraftServer s) {
		if (data == null || !data.enabled) return;
		tickCount++;
		Scheduler.tick();
		List<ServerPlayer> players = s.getPlayerList().getPlayers();
		if (data.timerRunning && !players.isEmpty()) data.timerTicks++;
		Chests.tick(s);
		for (RevealMenu m : new ArrayList<>(RevealMenu.ACTIVE)) m.tickReveal();
		if (tickCount % 2 == 0) Hud.tick(s, data);
		if (tickCount % 5 == 0) playerChecks(s, players);
		if (tickCount % 10 == 0) scanIslands(s, players);
		if (tickCount % 600 == 0 && data.isDirty()) data.save();
	}

	private static void playerChecks(MinecraftServer s, List<ServerPlayer> players) {
		ServerLevel nether = s.getLevel(Level.NETHER);
		for (ServerPlayer p : players) {
			UUID id = p.getUUID();
			if (data.startGenerated && !data.welcomed.contains(id.toString()) && p.level() == s.overworld()) {
				data.welcomed.add(id.toString());
				data.markDirty();
				Cmd.run(s, "execute in minecraft:overworld run tp " + p.getScoreboardName() + " 0.5 65 0.5");
				p.sendSystemMessage(Component.literal("[Skyblock] ").withStyle(ChatFormatting.AQUA)
						.append(Component.literal("Welcome! Use /start to start the timer - your first Mystery Chest countdown begins then. Use /chest <minutes> to change the respawn time.").withStyle(ChatFormatting.YELLOW)));
			}
			boolean inNether = nether != null && p.level() == nether;
			boolean was = IN_NETHER.getOrDefault(id, false);
			IN_NETHER.put(id, inNether);
			if (inNether && !was && nether != null) {
				for (int delay : new int[]{4, 24}) {
					Scheduler.after(delay, () -> {
						ServerPlayer sp = s.getPlayerList().getPlayer(id);
						if (sp != null && sp.level() == nether) NetherVoid.cleanup(nether, sp.blockPosition());
					});
				}
			}
		}
		IN_NETHER.keySet().removeIf(k -> s.getPlayerList().getPlayer(k) == null);
	}

	private static void scanIslands(MinecraftServer s, List<ServerPlayer> players) {
		if (!data.startGenerated) return;
		ServerLevel overworld = s.overworld();
		long seed = overworld.getSeed();
		IslandGenerator.Plan best = null;
		double bestDist = Double.MAX_VALUE;
		for (ServerPlayer p : players) {
			if (p.level() != overworld) continue;
			int pcx = IslandGenerator.cellOf((int) p.getX());
			int pcz = IslandGenerator.cellOf((int) p.getZ());
			for (int cx = pcx - 2; cx <= pcx + 2; cx++) {
				for (int cz = pcz - 2; cz <= pcz + 2; cz++) {
					if (data.cells.contains(IslandGenerator.key(cx, cz))) continue;
					IslandGenerator.Plan plan = IslandGenerator.planFor(seed, cx, cz);
					if (plan == null) {
						data.cells.add(IslandGenerator.key(cx, cz));
						data.markDirty();
						continue;
					}
					double dx = plan.x() - p.getX(), dz = plan.z() - p.getZ();
					double dist = Math.sqrt(dx * dx + dz * dz);
					if (dist <= 150 + plan.radius() && dist < bestDist) {
						best = plan;
						bestDist = dist;
					}
				}
			}
		}
		if (best != null) IslandGenerator.generate(overworld, data, best);
	}
}

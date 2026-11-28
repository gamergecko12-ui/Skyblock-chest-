package dev.skyodyssey;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/** Behaviour of the Mystery Chest (respawning) and the Exploration Chests (one-time), including animations. */
public final class Chests {
	private Chests() {}

	private static final String DIM = "minecraft:overworld";
	private static final Pose.Vec LID_HINGE = new Pose.Vec(0, 2 / 16.0, 7 / 16.0);
	private static final Pose.Vec SHACKLE_PIVOT = new Pose.Vec(-0.725 / 16.0, 0, -7.725 / 16.0);
	private static final double SHACKLE_LIFT = 2 / 16.0;

	private static boolean mysteryInUse = false;
	private static boolean mysteryAnimLock = false;
	private static final Set<Long> exploreInUse = new HashSet<>();

	private static ModData data() { return SkyOdyssey.data(); }

	// ------------------------------------------------------------------ display helpers

	private static String tag(BlockPos pos, String part) {
		return "sk_" + Long.toHexString(pos.asLong()) + "_" + part;
	}

	private static int yaw(Direction d) {
		return switch (d) {
			case EAST -> 90;
			case SOUTH -> 180;
			case WEST -> 270;
			default -> 0;
		};
	}

	private static boolean spawnPart(MinecraftServer s, String dim, BlockPos pos, String part, String model, String transformation) {
		String cmd = "execute in " + dim + " run summon minecraft:item_display " + Cmd.f(pos.getX() + 0.5) + " " + Cmd.f(pos.getY() + 0.5) + " " + Cmd.f(pos.getZ() + 0.5)
				+ " {Tags:[\"skyod\",\"" + tag(pos, part) + "\"],item:{id:\"minecraft:stick\",count:1,components:{\"minecraft:item_model\":\"skyodyssey:" + model
				+ "\"}},item_display:\"none\",interpolation_duration:0,transformation:" + transformation + "}";
		return Cmd.run(s, cmd) > 0;
	}

	private static void movePart(MinecraftServer s, String dim, BlockPos pos, String part, int ticks, String transformation) {
		Cmd.run(s, "execute in " + dim + " run data merge entity @e[type=minecraft:item_display,tag=" + tag(pos, part) + ",limit=1] {start_interpolation:0,interpolation_duration:"
				+ ticks + ",transformation:" + transformation + "}");
	}

	private static void killParts(MinecraftServer s, String dim, BlockPos pos) {
		for (String part : new String[]{"lid", "shackle"}) {
			Cmd.run(s, "execute in " + dim + " run kill @e[type=minecraft:item_display,tag=" + tag(pos, part) + "]");
		}
	}

	private record Step(double angle, int dur) {}

	/** Plays consecutive interpolated poses (poor man's easing). Returns the total duration in ticks. */
	private static int play(MinecraftServer s, String dim, BlockPos pos, String part, int yaw, int startDelay, Step... steps) {
		int t = startDelay;
		for (Step st : steps) {
			final int at = t;
			Scheduler.after(at, () -> movePart(s, dim, pos, part, st.dur(), part.equals("lid") ? lid(yaw, st.angle()) : shackle(yaw, st.angle())));
			t += st.dur();
		}
		return t;
	}

	private static String lid(int yaw, double angle) {
		return Pose.transformation(yaw, 'x', angle, LID_HINGE, new Pose.Vec(0, 0, 0));
	}

	private static String shackle(int yaw, double angle) {
		return Pose.transformation(yaw, 'y', angle, SHACKLE_PIVOT, new Pose.Vec(0, SHACKLE_LIFT * Math.max(0.0, Math.min(1.4, angle / 45.0)), 0));
	}

	private static void fx(MinecraftServer s, String dim, BlockPos pos, String particle, int count, double spread, double speed) {
		Cmd.particle(s, dim, particle, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, spread, 0.3, spread, speed, count);
	}

	private static void snd(MinecraftServer s, String dim, BlockPos pos, String sound, float vol, float pitch) {
		Cmd.sound(s, dim, sound, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, vol, pitch);
	}

	private static void msg(ServerPlayer p, String text, ChatFormatting color) {
		p.sendSystemMessage(Component.literal("[Skyblock] ").withStyle(ChatFormatting.AQUA).append(Component.literal(text).withStyle(color)));
	}

	private static boolean playersNear(MinecraftServer server, BlockPos pos, double dist) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (p.level() == server.overworld() && p.distanceToSqr(pos.getX(), pos.getY(), pos.getZ()) < dist * dist) return true;
		}
		return false;
	}

	// ------------------------------------------------------------------ mystery chest

	public static BlockPos mysteryPos() {
		return data().mysteryPos == Long.MIN_VALUE ? null : BlockPos.of(data().mysteryPos);
	}

	private static void setMystery(ServerLevel level, BlockPos pos, MysteryState st) {
		BlockState bs = level.getBlockState(pos);
		if (bs.is(ModBlocks.MYSTERY_CHEST)) level.setBlock(pos, bs.setValue(MysteryChestBlock.STATE, st), 3);
	}

	private static Direction mysteryFacing(ServerLevel level, BlockPos pos) {
		BlockState bs = level.getBlockState(pos);
		return bs.is(ModBlocks.MYSTERY_CHEST) ? bs.getValue(MysteryChestBlock.FACING) : Direction.NORTH;
	}

	public static void tick(MinecraftServer server) {
		ModData d = data();
		if (!d.startGenerated || mysteryPos() == null) return;
		if (d.chestStarted && !d.chestReady && !mysteryInUse && !mysteryAnimLock) {
			if (--d.chestRemaining <= 0) becomeReady(server);
		}
	}

	private static void becomeReady(MinecraftServer server) {
		ModData d = data();
		ServerLevel level = server.overworld();
		BlockPos pos = mysteryPos();
		Arrays.fill(d.chestLoot, null);
		ItemEntry[] loot = LootRoller.rollMystery(new Random());
		System.arraycopy(loot, 0, d.chestLoot, 0, loot.length);
		d.chestReady = true;
		d.chestRemaining = 0;
		d.markDirty();
		d.save();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			msg(p, "Your Mystery Chest is ready to open!", ChatFormatting.GOLD);
			Cmd.soundTo(server, p.getScoreboardName(), "minecraft:entity.player.levelup", 0.7f, 1.3f);
		}
		boolean near = Config.displayAnimations && playersNear(server, pos, 64);
		int yaw = yaw(mysteryFacing(level, pos));
		if (near) {
			mysteryAnimLock = true;
			d.animating.put(pos.asLong(), "mystery");
			setMystery(level, pos, MysteryState.ANIM);
			boolean ok = spawnPart(server, DIM, pos, "lid", "mystery_lid", lid(yaw, 0)) & spawnPart(server, DIM, pos, "shackle", "mystery_shackle", shackle(yaw, 0));
			if (ok) {
				// 1) the lock rattles, 2) the shackle pops out and swings aside, 3) it settles
				Scheduler.after(8, () -> snd(server, DIM, pos, "minecraft:block.chain.hit", 0.8f, 1.5f));
				int end = play(server, DIM, pos, "shackle", yaw, 8, new Step(-6, 2), new Step(6, 3), new Step(-4, 3), new Step(3, 2), new Step(0, 2));
				Scheduler.after(end, () -> {
					snd(server, DIM, pos, "minecraft:block.iron_trapdoor.open", 1f, 1.5f);
					fx(server, DIM, pos, "minecraft:end_rod", 14, 0.3, 0.06);
				});
				int done = play(server, DIM, pos, "shackle", yaw, end, new Step(84, 4), new Step(52, 3), new Step(45, 3));
				Scheduler.after(end + 4, () -> snd(server, DIM, pos, "minecraft:block.amethyst_block.chime", 1f, 1.3f));
				Scheduler.after(done + 2, () -> {
					fx(server, DIM, pos, "minecraft:happy_villager", 10, 0.4, 0.0);
					finishMystery(server, pos, MysteryState.READY);
				});
				return;
			}
			finishMystery(server, pos, MysteryState.READY);
			return;
		}
		setMystery(level, pos, MysteryState.READY);
	}

	private static void finishMystery(MinecraftServer server, BlockPos pos, MysteryState finalState) {
		ServerLevel level = server.overworld();
		killParts(server, DIM, pos);
		setMystery(level, pos, finalState);
		data().animating.remove(pos.asLong());
		data().markDirty();
		mysteryAnimLock = false;
		mysteryInUse = false;
		data().save();
	}

	public static void interactMystery(ServerPlayer p, ServerLevel level, BlockPos pos) {
		MinecraftServer server = level.getServer();
		ModData d = data();
		if (mysteryAnimLock || mysteryInUse) {
			msg(p, "The chest is busy right now.", ChatFormatting.GRAY);
			return;
		}
		if (!d.chestReady && !d.chestStarted) {
			msg(p, "The chest is locked. Use /start to start the timer - the countdown begins then.", ChatFormatting.RED);
			snd(server, DIM, pos, "minecraft:block.chest.locked", 1f, 1f);
			return;
		}
		if (!d.chestReady) {
			long secs = Math.max(1, d.chestRemaining / 20);
			msg(p, String.format("The chest is locked. It opens in %02d:%02d.", secs / 60, secs % 60), ChatFormatting.RED);
			snd(server, DIM, pos, "minecraft:block.chest.locked", 1f, 1f);
			return;
		}
		mysteryInUse = true;
		Direction facing = mysteryFacing(level, pos);
		int yaw = yaw(facing);
		LootContainer container = new LootContainer(d.chestLoot, d::markDirty);
		d.animating.put(pos.asLong(), "mystery");
		d.save();
		boolean disp = Config.displayAnimations
				&& spawnPart(server, DIM, pos, "lid", "mystery_lid", lid(yaw, 0))
				& spawnPart(server, DIM, pos, "shackle", "mystery_shackle", shackle(yaw, 45));
		setMystery(level, pos, disp ? MysteryState.ANIM : MysteryState.OPEN);
		int openDelay = 2;
		if (!disp) snd(server, DIM, pos, "minecraft:block.chest.open", 1f, 0.95f);
		if (disp) {
			int total = play(server, DIM, pos, "lid", yaw, 1, new Step(-2.5, 3), new Step(30, 4), new Step(52, 4), new Step(64, 3), new Step(60, 3), new Step(58, 3));
			Scheduler.after(3, () -> snd(server, DIM, pos, "minecraft:block.chest.open", 1f, 0.95f));
			Scheduler.after(10, () -> fx(server, DIM, pos, "minecraft:end_rod", 14, 0.35, 0.04));
			openDelay = total + 1;
		}
		Scheduler.after(disp ? openDelay : 2, () -> {
			ServerPlayer sp = server.getPlayerList().getPlayer(p.getUUID());
			if (sp == null || sp.isRemoved() || sp.level() != level) {
				closeMystery(server, pos, container, disp, yaw);
				return;
			}
			var opened = sp.openMenu(new SimpleMenuProvider(
					(id, inv, pl) -> new RevealMenu(id, inv, container, sp, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
							m -> closeMystery(server, pos, container, disp, yaw)),
					Component.literal("\u2726 Mystery Chest").withStyle(ChatFormatting.GOLD)));
			if (opened.isEmpty()) closeMystery(server, pos, container, disp, yaw);
		});
	}

	private static void closeMystery(MinecraftServer server, BlockPos pos, LootContainer container, boolean disp, int yaw) {
		ModData d = data();
		container.sync();
		boolean empty = container.isCompletelyEmpty();
		if (empty) {
			d.chestReady = false;
			d.chestRemaining = d.chestDurationTicks;
			Arrays.fill(d.chestLoot, null);
		}
		d.markDirty();
		d.save();
		MysteryState fin = empty ? MysteryState.LOCKED : MysteryState.READY;
		if (!disp) {
			snd(server, DIM, pos, "minecraft:block.chest.close", 1f, 0.9f);
			finishMystery(server, pos, fin);
			return;
		}
		mysteryAnimLock = true;
		// lid: small lift, ease down, slam with a tiny bounce
		int lidEnd = play(server, DIM, pos, "lid", yaw, 0, new Step(66, 2), new Step(34, 4), new Step(10, 4), new Step(0, 2), new Step(5, 1), new Step(0, 2));
		Scheduler.after(12, () -> {
			snd(server, DIM, pos, "minecraft:block.chest.close", 1f, 0.9f);
			fx(server, DIM, pos, "minecraft:poof", 4, 0.3, 0.01);
		});
		int end = lidEnd;
		if (empty) {
			end = play(server, DIM, pos, "shackle", yaw, lidEnd + 2, new Step(70, 2), new Step(14, 3), new Step(-2, 2), new Step(0, 2));
			Scheduler.after(lidEnd + 6, () -> snd(server, DIM, pos, "minecraft:block.iron_trapdoor.close", 1f, 1.3f));
			Scheduler.after(lidEnd + 9, () -> snd(server, DIM, pos, "minecraft:block.chain.place", 0.8f, 1.4f));
		}
		Scheduler.after(end + 2, () -> finishMystery(server, pos, fin));
	}

	private static String dimOf(MinecraftServer s, ServerLevel l) {
		if (l == s.getLevel(Level.END)) return "minecraft:the_end";
		if (l == s.getLevel(Level.NETHER)) return "minecraft:the_nether";
		return DIM;
	}

	// ------------------------------------------------------------------ exploration chests

	private static void setExplore(ServerLevel level, BlockPos pos, ExploreState st) {
		BlockState bs = level.getBlockState(pos);
		if (bs.is(ModBlocks.EXPLORATION_CHEST)) level.setBlock(pos, bs.setValue(ExplorationChestBlock.STATE, st), 3);
	}

	private static boolean hasItems(ItemEntry[] arr) {
		if (arr == null) return false;
		for (ItemEntry e : arr) if (e != null && e.count() > 0) return true;
		return false;
	}

	public static void interactExplore(ServerPlayer p, ServerLevel level, BlockPos pos, BlockState state) {
		MinecraftServer server = level.getServer();
		String dim = dimOf(server, level);
		ModData d = data();
		long key = pos.asLong();
		ExploreState es = state.getValue(ExplorationChestBlock.STATE);
		if (es == ExploreState.ANIM || exploreInUse.contains(key)) {
			return;
		}
		if (es == ExploreState.OPENED || d.openedChests.contains(key)) {
			ItemEntry[] pend = d.pending.get(key);
			if (hasItems(pend)) {
				openExploreMenu(server, level, p, pos, key, pend);
			} else {
				msg(p, "This chest has already been looted.", ChatFormatting.GRAY);
				snd(server, dim, pos, "minecraft:block.chest.locked", 0.6f, 1.2f);
			}
			return;
		}
		// first and only opening
		int meta = d.chestMeta.getOrDefault(key, 1);
		IslandType[] types = IslandType.values();
		IslandType type = types[Math.max(0, Math.min(types.length - 1, meta / 10))];
		int tier = Math.max(1, meta % 10);
		ItemEntry[] loot = LootRoller.rollExploration(new Random(), type, tier);
		d.openedChests.add(key);
		d.pending.put(key, loot);
		d.animating.put(key, "explore");
		d.markDirty();
		d.save();
		exploreInUse.add(key);
		int yaw = yaw(state.getValue(ExplorationChestBlock.FACING));
		boolean disp = Config.displayAnimations && spawnPart(server, dim, pos, "lid", "explore_lid", lid(yaw, 0));
		int menuDelay = 2;
		if (disp) {
			setExplore(level, pos, ExploreState.ANIM);
			// anticipation, fast swing, overshoot and settle exactly on the static 45 degree opened model
			int total = play(server, dim, pos, "lid", yaw, 1, new Step(-2.5, 3), new Step(30, 4), new Step(58, 4), new Step(72, 3), new Step(60, 3), new Step(49, 3), new Step(45, 3));
			Scheduler.after(3, () -> snd(server, dim, pos, "minecraft:block.chest.open", 1f, 0.85f));
			Scheduler.after(9, () -> fx(server, dim, pos, "minecraft:enchant", 30, 0.5, 0.6));
			Scheduler.after(total + 1, () -> {
				killParts(server, dim, pos);
				setExplore(level, pos, ExploreState.OPENED);
				d.animating.remove(key);
				d.markDirty();
				fx(server, dim, pos, "minecraft:happy_villager", 8, 0.4, 0.0);
			});
			menuDelay = 14;
		} else {
			setExplore(level, pos, ExploreState.OPENED);
			d.animating.remove(key);
		}
		Scheduler.after(menuDelay, () -> {
			exploreInUse.remove(key);
			ServerPlayer sp = server.getPlayerList().getPlayer(p.getUUID());
			if (sp != null && !sp.isRemoved() && sp.level() == level) {
				openExploreMenu(server, level, sp, pos, key, d.pending.get(key));
			}
		});
	}

	private static void openExploreMenu(MinecraftServer server, ServerLevel level, ServerPlayer p, BlockPos pos, long key, ItemEntry[] pend) {
		ModData d = data();
		if (pend == null) return;
		exploreInUse.add(key);
		LootContainer container = new LootContainer(pend, d::markDirty);
		var opened = p.openMenu(new SimpleMenuProvider(
				(id, inv, pl) -> new RevealMenu(id, inv, container, p, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, m -> {
					container.sync();
					for (int i = 0; i < ModData.SLOTS; i++) {
						ItemStack st = container.getItem(i).copy();
						if (st.isEmpty()) continue;
						container.setItem(i, ItemStack.EMPTY);
						// /give puts the items into the inventory or drops them at the player's feet
						Cmd.run(server, "give " + p.getScoreboardName() + " " + LootRoller.idOf(st.getItem()) + " " + st.getCount());
					}
					d.pending.remove(key);
					exploreInUse.remove(key);
					d.markDirty();
					d.save();
				}),
				Component.literal("\u2726 Treasure").withStyle(ChatFormatting.AQUA)));
		if (opened.isEmpty()) exploreInUse.remove(key);
	}

	// ------------------------------------------------------------------ startup repair

	/** Called on server start: finishes animations that were interrupted by a shutdown. */
	public static void repair(MinecraftServer server) {
		ModData d = data();
		ServerLevel level = server.overworld();
		for (Map.Entry<Long, String> e : new ArrayList<>(d.animating.entrySet())) {
			BlockPos pos = BlockPos.of(e.getKey());
			for (String dd : new String[]{"minecraft:overworld", "minecraft:the_nether", "minecraft:the_end"}) killParts(server, dd, pos);
			if ("mystery".equals(e.getValue())) {
				setMystery(level, pos, d.chestReady ? MysteryState.READY : MysteryState.LOCKED);
			} else {
				setExplore(level, pos, ExploreState.OPENED);
				ServerLevel endLevel = server.getLevel(Level.END);
				if (endLevel != null) setExplore(endLevel, pos, ExploreState.OPENED);
			}
		}
		d.animating.clear();
		BlockPos mp = mysteryPos();
		if (mp != null) {
			BlockState bs = level.getBlockState(mp);
			if (bs.is(ModBlocks.MYSTERY_CHEST)) {
				MysteryState want = d.chestReady ? MysteryState.READY : MysteryState.LOCKED;
				if (bs.getValue(MysteryChestBlock.STATE) != want) setMystery(level, mp, want);
			}
		}
		mysteryInUse = false;
		mysteryAnimLock = false;
		d.markDirty();
	}
}

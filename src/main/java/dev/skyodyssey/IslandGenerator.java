package dev.skyodyssey;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Deterministic floating island generation. The world is split into 128x128 cells; every cell may hold one island
 * whose position, size, shape, type and chest are derived purely from the world seed. Islands are generated lazily
 * (once) when a player gets close and are remembered in {@link ModData#cells}.
 */
public final class IslandGenerator {
	public static final int CELL = 128;
	public static final int FLAGS = 2 | 16; // send to clients, skip neighbour shape updates

	public static final BlockPos START_CENTER = new BlockPos(0, 64, 0);
	public static final BlockPos START_CHEST = new BlockPos(0, 65, 4);

	private IslandGenerator() {}

	public record Plan(int cx, int cz, long seed, IslandType type, int x, int topY, int z, int radius, int depth, boolean chest, int tier) {
		public long key() {
			return IslandGenerator.key(cx, cz);
		}
	}

	public static long key(int cx, int cz) {
		return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
	}

	public static int cellOf(int v) {
		return Math.floorDiv(v + CELL / 2, CELL);
	}

	private static long mix(long seed, int a, int b) {
		long h = seed ^ (a * 0x9E3779B97F4A7C15L) ^ (b * 0xC2B2AE3D27D4EB4FL);
		h ^= (h >>> 33);
		h *= 0xff51afd7ed558ccdL;
		h ^= (h >>> 33);
		h *= 0xc4ceb9fe1a85ec53L;
		h ^= (h >>> 33);
		return h;
	}

	/** Returns the island plan for a cell or null if the cell is empty. Cell (0,0) is the starting island. */
	public static Plan planFor(long worldSeed, int cx, int cz) {
		if (cx == 0 && cz == 0) return null;
		long h = mix(worldSeed, cx, cz);
		Random r = new Random(h);
		if (r.nextDouble() > 0.74) return null;
		int x = cx * CELL + r.nextInt(73) - 36;
		int z = cz * CELL + r.nextInt(73) - 36;
		int total = 0;
		for (IslandType t : IslandType.values()) total += t.weight;
		int roll = r.nextInt(total);
		IslandType type = IslandType.FOREST;
		for (IslandType t : IslandType.values()) {
			roll -= t.weight;
			if (roll < 0) {
				type = t;
				break;
			}
		}
		int radius = 7 + r.nextInt(14);
		int topY = 36 + r.nextInt(80);
		int depth = (int) (radius * 0.7) + 3;
		boolean chest = r.nextDouble() < type.chestChance;
		int tier = type.baseTier + (r.nextDouble() < 0.25 ? 1 : 0) + (radius >= 17 && r.nextDouble() < 0.4 ? 1 : 0);
		tier = Math.max(1, Math.min(4, tier));
		return new Plan(cx, cz, h, type, x, topY, z, radius, depth, chest, tier);
	}

	// ------------------------------------------------------------------ helpers

	private static void set(ServerLevel l, int x, int y, int z, BlockState s) {
		l.setBlock(new BlockPos(x, y, z), s, FLAGS);
	}

	private static void set(ServerLevel l, int x, int y, int z, Block b) {
		set(l, x, y, z, b.defaultBlockState());
	}

	private static boolean isAir(ServerLevel l, int x, int y, int z) {
		return l.getBlockState(new BlockPos(x, y, z)).isAir();
	}

	private static void preload(ServerLevel l, int minX, int minZ, int maxX, int maxZ) {
		for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
			for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
				l.getChunk(cx, cz);
			}
		}
	}

	// ------------------------------------------------------------------ exploration islands

	public static void generate(ServerLevel level, ModData data, Plan p) {
		Random r = new Random(p.seed());
		int R = p.radius();
		preload(level, p.x() - R - 6, p.z() - R - 6, p.x() + R + 6, p.z() + R + 6);
		double a = r.nextDouble() * Math.PI * 2, b = r.nextDouble() * Math.PI * 2, c = r.nextDouble() * Math.PI * 2;
		List<int[]> surface = new ArrayList<>();
		for (int dx = -R; dx <= R; dx++) {
			for (int dz = -R; dz <= R; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				double th = Math.atan2(dz, dx);
				double rr = R * (0.72 + 0.28 * (0.5 * Math.sin(2 * th + a) + 0.3 * Math.sin(3 * th + b) + 0.2 * Math.sin(5 * th + c)));
				if (d > rr) continue;
				double t = d / rr;
				int depth = (int) Math.round(p.depth() * Math.sqrt(Math.max(0, 1 - t * t))) + 1;
				depth += r.nextInt(3) - 1;
				depth = Math.max(1, depth);
				for (int k = 0; k <= depth; k++) {
					BlockState s = pick(p.type(), k, depth, r);
					set(level, p.x() + dx, p.topY() - k, p.z() + dz, s);
				}
				if (t < 0.88) surface.add(new int[]{p.x() + dx, p.z() + dz, (int) (t * 100)});
			}
		}
		// glow clusters under rare / nether islands
		if (p.type() == IslandType.NETHER || p.type() == IslandType.RARE) {
			Block glow = p.type() == IslandType.NETHER ? Blocks.GLOWSTONE : Blocks.SEA_LANTERN;
			int bottom = p.topY() - p.depth() - 1;
			for (int i = 0; i < 3; i++) set(level, p.x() + r.nextInt(3) - 1, bottom + r.nextInt(2), p.z() + r.nextInt(3) - 1, glow);
		}
		// chest first so trees avoid it
		int chestX = Integer.MIN_VALUE, chestZ = 0;
		if (p.chest() && !surface.isEmpty()) {
			List<int[]> inner = new ArrayList<>();
			for (int[] s : surface) if (s[2] < 55) inner.add(s);
			int[] s = inner.isEmpty() ? surface.get(r.nextInt(surface.size())) : inner.get(r.nextInt(inner.size()));
			chestX = s[0];
			chestZ = s[1];
		}
		decorate(level, p, r, surface, chestX, chestZ);
		if (p.chest() && chestX != Integer.MIN_VALUE) {
			Direction[] dirs = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
			Direction facing = dirs[r.nextInt(4)];
			BlockPos cp = new BlockPos(chestX, p.topY() + 1, chestZ);
			level.setBlock(cp, ModBlocks.EXPLORATION_CHEST.defaultBlockState().setValue(ExplorationChestBlock.FACING, facing), FLAGS);
			data.chestMeta.put(cp.asLong(), p.type().ordinal() * 10 + p.tier());
		}
		data.cells.add(p.key());
		data.markDirty();
	}

	private static BlockState pick(IslandType type, int k, int depth, Random r) {
		boolean core = k > 3;
		boolean deep = k > depth * 0.6;
		double x = r.nextDouble();
		switch (type) {
			case FOREST, JUNGLE:
				if (k == 0) return Blocks.GRASS_BLOCK.defaultBlockState();
				if (k <= 3) return (type == IslandType.JUNGLE && x < 0.25 ? Blocks.MOSS_BLOCK : Blocks.DIRT).defaultBlockState();
				return (x < 0.06 ? Blocks.COAL_ORE : x < 0.1 ? Blocks.IRON_ORE : x < 0.25 ? Blocks.COBBLESTONE : Blocks.STONE).defaultBlockState();
			case MINING:
				if (k == 0) return (x < 0.1 ? Blocks.GRAVEL : Blocks.STONE).defaultBlockState();
				Block base = deep ? Blocks.DEEPSLATE : Blocks.STONE;
				if (x < 0.07) return Blocks.COAL_ORE.defaultBlockState();
				if (x < 0.115) return Blocks.IRON_ORE.defaultBlockState();
				if (x < 0.15) return Blocks.COPPER_ORE.defaultBlockState();
				if (x < 0.17) return Blocks.GOLD_ORE.defaultBlockState();
				if (x < 0.195) return Blocks.REDSTONE_ORE.defaultBlockState();
				if (x < 0.215) return Blocks.LAPIS_ORE.defaultBlockState();
				if (deep && x < 0.228) return Blocks.DIAMOND_ORE.defaultBlockState();
				if (deep && x < 0.232) return Blocks.EMERALD_ORE.defaultBlockState();
				return base.defaultBlockState();
			case DESERT:
				if (k <= 3) return Blocks.SAND.defaultBlockState();
				return (x < 0.04 ? Blocks.GOLD_ORE : Blocks.SANDSTONE).defaultBlockState();
			case SNOW:
				if (k == 0) return Blocks.SNOW_BLOCK.defaultBlockState();
				if (k <= 2) return (x < 0.5 ? Blocks.SNOW_BLOCK : Blocks.DIRT).defaultBlockState();
				return (x < 0.2 ? Blocks.PACKED_ICE : x < 0.3 ? Blocks.ICE : x < 0.34 ? Blocks.IRON_ORE : Blocks.STONE).defaultBlockState();
			case NETHER:
				if (k == 0) return (x < 0.15 ? Blocks.SOUL_SAND : Blocks.NETHERRACK).defaultBlockState();
				if (x < 0.06) return Blocks.NETHER_QUARTZ_ORE.defaultBlockState();
				if (x < 0.1) return Blocks.NETHER_GOLD_ORE.defaultBlockState();
				if (x < 0.14) return Blocks.MAGMA_BLOCK.defaultBlockState();
				if (deep && x < 0.145) return Blocks.ANCIENT_DEBRIS.defaultBlockState();
				if (x < 0.3) return (deep ? Blocks.BLACKSTONE : Blocks.BASALT).defaultBlockState();
				return Blocks.NETHERRACK.defaultBlockState();
			case RARE:
				if (k == 0) return (x < 0.18 ? Blocks.BUDDING_AMETHYST : Blocks.AMETHYST_BLOCK).defaultBlockState();
				if (k <= 2) return Blocks.CALCITE.defaultBlockState();
				if (x < 0.06) return Blocks.DIAMOND_ORE.defaultBlockState();
				if (x < 0.1) return Blocks.EMERALD_ORE.defaultBlockState();
				if (x < 0.15) return Blocks.GOLD_ORE.defaultBlockState();
				if (x < 0.19) return Blocks.LAPIS_ORE.defaultBlockState();
				if (deep && x < 0.2) return Blocks.ANCIENT_DEBRIS.defaultBlockState();
				return Blocks.DEEPSLATE.defaultBlockState();
			case MUSHROOM:
				if (k == 0) return Blocks.MYCELIUM.defaultBlockState();
				if (k <= 3) return Blocks.DIRT.defaultBlockState();
				return (x < 0.05 ? Blocks.COAL_ORE : Blocks.STONE).defaultBlockState();
			case BADLANDS: {
				Block[] bands = {Blocks.TERRACOTTA, Blocks.SANDSTONE, Blocks.TERRACOTTA, Blocks.TERRACOTTA, Blocks.SANDSTONE, Blocks.TERRACOTTA};
				if (k == 0) return Blocks.RED_SAND.defaultBlockState();
				if (x < 0.025) return Blocks.GOLD_ORE.defaultBlockState();
				return bands[k % bands.length].defaultBlockState();
			}
			default:
				return Blocks.STONE.defaultBlockState();
		}
	}

	private static void decorate(ServerLevel l, Plan p, Random r, List<int[]> surface, int chestX, int chestZ) {
		if (surface.isEmpty()) return;
		int y = p.topY() + 1;
		List<int[]> trees = new ArrayList<>();
		int attempts = Math.max(3, p.radius() / 2 + r.nextInt(4));
		for (int i = 0; i < surface.size() * 2 && attempts > 0; i++) {
			int[] s = surface.get(r.nextInt(surface.size()));
			if (s[2] > 75) continue;
			if (Math.abs(s[0] - chestX) <= 2 && Math.abs(s[1] - chestZ) <= 2) continue;
			boolean near = false;
			for (int[] t : trees) if (Math.abs(t[0] - s[0]) < 5 && Math.abs(t[1] - s[1]) < 5) near = true;
			if (near) continue;
			boolean placed = false;
			switch (p.type()) {
				case FOREST, JUNGLE, SNOW -> {
					naturalTree(l, p.type(), s[0], y, s[1], r);
					placed = true;
				}
				case MUSHROOM -> {
					if (!feature(l, r.nextBoolean() ? "minecraft:huge_red_mushroom" : "minecraft:huge_brown_mushroom", s[0], y, s[1])) giantMushroom(l, s[0], y, s[1], r);
					placed = true;
				}
				case DESERT, BADLANDS -> {
					cactus(l, s[0], y, s[1], 1 + r.nextInt(3));
					placed = true;
				}
				default -> {
				}
			}
			if (placed) {
				trees.add(s);
				attempts--;
			}
		}
		// ground cover
		for (int[] s : surface) {
			if (!isAir(l, s[0], y, s[1])) continue;
			if (Math.abs(s[0] - chestX) <= 0 && Math.abs(s[1] - chestZ) <= 0) continue;
			double x = r.nextDouble();
			switch (p.type()) {
				case FOREST, JUNGLE -> {
					if (x < 0.10) set(l, s[0], y, s[1], Blocks.SHORT_GRASS);
					else if (x < 0.115) set(l, s[0], y, s[1], Blocks.FERN);
					else if (x < 0.125) set(l, s[0], y, s[1], Blocks.DANDELION);
					else if (x < 0.135) set(l, s[0], y, s[1], Blocks.POPPY);
				}
				case DESERT, BADLANDS -> {
					if (x < 0.03) set(l, s[0], y, s[1], Blocks.DEAD_BUSH);
				}
				case SNOW -> {
					if (x < 0.5) set(l, s[0], y, s[1], Blocks.SNOW);
				}
				case MUSHROOM -> {
					if (x < 0.05) set(l, s[0], y, s[1], Blocks.RED_MUSHROOM);
					else if (x < 0.09) set(l, s[0], y, s[1], Blocks.BROWN_MUSHROOM);
				}
				default -> {
				}
			}
		}
	}

	/** Places a natural vanilla tree/mushroom feature at the given position; falls back to the simple builder. */
	private static boolean feature(ServerLevel l, String id, int x, int y, int z) {
		return Cmd.run(l.getServer(), "execute in minecraft:overworld run place feature " + id + " " + x + " " + y + " " + z) > 0;
	}

	private static void naturalTree(ServerLevel l, IslandType type, int x, int y, int z, Random r) {
		String f;
		switch (type) {
			case JUNGLE -> f = r.nextInt(3) == 0 ? "minecraft:fancy_oak" : "minecraft:jungle_tree";
			case SNOW -> f = r.nextBoolean() ? "minecraft:spruce" : "minecraft:pine";
			default -> {
				int k = r.nextInt(10);
				f = k < 6 ? "minecraft:oak" : k < 9 ? "minecraft:birch" : "minecraft:fancy_oak";
			}
		}
		if (feature(l, f, x, y, z)) return;
		switch (type) {
			case JUNGLE -> tree(l, x, y, z, Blocks.JUNGLE_LOG, Blocks.JUNGLE_LEAVES, 7 + r.nextInt(4), 3, false);
			case SNOW -> tree(l, x, y, z, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES, 6 + r.nextInt(3), 2, true);
			default -> tree(l, x, y, z, Blocks.OAK_LOG, Blocks.OAK_LEAVES, 5 + r.nextInt(2), 2, false);
		}
	}

	private static void tree(ServerLevel l, int x, int y, int z, Block log, Block leaves, int h, int leafR, boolean conifer) {
		BlockState leaf = leaves.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
		for (int i = 0; i < h; i++) set(l, x, y + i, z, log);
		if (conifer) {
			for (int ly = y + 2; ly <= y + h + 1; ly++) {
				int rad = Math.min(leafR, (y + h + 1 - ly + 1) / 2);
				for (int dx = -rad; dx <= rad; dx++) {
					for (int dz = -rad; dz <= rad; dz++) {
						if (Math.abs(dx) == rad && Math.abs(dz) == rad && rad > 1) continue;
						if ((dx != 0 || dz != 0 || ly > y + h - 1) && isAir(l, x + dx, ly, z + dz)) set(l, x + dx, ly, z + dz, leaf);
					}
				}
			}
			return;
		}
		for (int ly = y + h - 3; ly <= y + h + 1; ly++) {
			int rad = ly >= y + h ? Math.max(1, leafR - 1 - (ly - (y + h))) : leafR;
			if (ly == y + h + 1) rad = 1;
			for (int dx = -rad; dx <= rad; dx++) {
				for (int dz = -rad; dz <= rad; dz++) {
					if (Math.abs(dx) == rad && Math.abs(dz) == rad && rad >= 2 && ((dx + dz + ly) & 1) == 0) continue;
					if (isAir(l, x + dx, ly, z + dz)) set(l, x + dx, ly, z + dz, leaf);
				}
			}
		}
	}

	private static void giantMushroom(ServerLevel l, int x, int y, int z, Random r) {
		int h = 3 + r.nextInt(3);
		Block cap = r.nextBoolean() ? Blocks.RED_MUSHROOM_BLOCK : Blocks.BROWN_MUSHROOM_BLOCK;
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				for (int dy = 0; dy <= 2; dy++) {
					double v = (dx * dx + dz * dz) / 9.0 + (dy * dy) / 4.0;
					if (v <= 1.0 && isAir(l, x + dx, y + h - 1 + dy, z + dz)) set(l, x + dx, y + h - 1 + dy, z + dz, cap);
				}
			}
		}
		for (int i = 0; i < h; i++) set(l, x, y + i, z, Blocks.MUSHROOM_STEM);
	}

	private static void cactus(ServerLevel l, int x, int y, int z, int h) {
		for (int dy = 0; dy < h; dy++) {
			if (!isAir(l, x + 1, y + dy, z) || !isAir(l, x - 1, y + dy, z) || !isAir(l, x, y + dy, z + 1) || !isAir(l, x, y + dy, z - 1)) return;
			set(l, x, y + dy, z, Blocks.CACTUS);
		}
	}

	// ------------------------------------------------------------------ starting island

	private static double startRadius(int R, double a, double b, double th) {
		return R * (0.78 + 0.22 * (0.6 * Math.sin(2 * th + a) + 0.4 * Math.sin(3 * th + b)));
	}

	private static boolean startInside(int x, int z, int R, double a, double b) {
		double d = Math.sqrt(x * x + z * z);
		return d <= startRadius(R, a, b, Math.atan2(z, x)) - 1.2;
	}

	/** Start island: shape, tree and chest position are derived from the world seed, so every seed looks different. */
	public static void generateStart(ServerLevel level, ModData data) {
		preload(level, -32, -32, 32, 32);
		Random r = new Random(level.getSeed() ^ 0x5DEECE66DL);
		int R = 9 + r.nextInt(3);
		double a = r.nextDouble() * Math.PI * 2, b = r.nextDouble() * Math.PI * 2;
		int top = START_CENTER.getY();
		for (int dx = -R; dx <= R; dx++) {
			for (int dz = -R; dz <= R; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				double rr = startRadius(R, a, b, Math.atan2(dz, dx));
				if (d > rr) continue;
				double t = d / rr;
				int depth = (int) Math.round(6 * Math.sqrt(Math.max(0, 1 - t * t))) + 1;
				for (int k = 0; k <= depth; k++) {
					Block blk = k == 0 ? Blocks.GRASS_BLOCK : (k <= 3 ? Blocks.DIRT : (r.nextInt(6) == 0 ? Blocks.COBBLESTONE : Blocks.STONE));
					set(level, dx, top - k, dz, blk);
				}
			}
		}
		set(level, 0, top - 7, 0, Blocks.BEDROCK);
		// tree
		double ta = r.nextDouble() * Math.PI * 2;
		double td = 3.5 + r.nextDouble() * 1.5;
		int tx = 0, tz = 0;
		for (; td >= 3; td -= 0.5) {
			tx = (int) Math.round(Math.cos(ta) * td);
			tz = (int) Math.round(Math.sin(ta) * td);
			if (startInside(tx, tz, R, a, b)) break;
		}
		naturalTree(level, IslandType.FOREST, tx, top + 1, tz, r);
		// chest on the other side of the island, facing the centre
		int cx = 0, cz = 0;
		for (int attempt = 0; attempt < 12; attempt++) {
			double ca = ta + Math.PI / 2 + r.nextDouble() * Math.PI;
			double cd = 3 + r.nextDouble() * 1.5;
			cx = (int) Math.round(Math.cos(ca) * cd);
			cz = (int) Math.round(Math.sin(ca) * cd);
			if (startInside(cx, cz, R, a, b) && Math.abs(cx - tx) + Math.abs(cz - tz) >= 5) break;
		}
		Direction facing = Math.abs(cx) >= Math.abs(cz) ? (cx > 0 ? Direction.WEST : Direction.EAST) : (cz > 0 ? Direction.NORTH : Direction.SOUTH);
		// a few flowers / grass
		for (int i = 0; i < 6; i++) {
			int fx = r.nextInt(2 * R + 1) - R, fz = r.nextInt(2 * R + 1) - R;
			if (!startInside(fx, fz, R, a, b)) continue;
			if (Math.abs(fx - tx) <= 2 && Math.abs(fz - tz) <= 2) continue;
			if (fx == cx && fz == cz) continue;
			if (fx == 0 && fz == 0) continue;
			set(level, fx, top + 1, fz, i % 3 == 0 ? Blocks.DANDELION : i % 3 == 1 ? Blocks.POPPY : Blocks.SHORT_GRASS);
		}
		BlockPos chestPos = new BlockPos(cx, top + 1, cz);
		level.setBlock(chestPos, ModBlocks.MYSTERY_CHEST.defaultBlockState()
				.setValue(MysteryChestBlock.FACING, facing)
				.setValue(MysteryChestBlock.STATE, MysteryState.LOCKED), FLAGS);
		data.mysteryPos = chestPos.asLong();
		data.startGenerated = true;
		data.markDirty();
	}

	// ------------------------------------------------------------------ the End (skyblock style)

	private static void endDisc(ServerLevel l, int cx, int top, int cz, int R, int maxDepth, Random r) {
		double a = r.nextDouble() * Math.PI * 2, b = r.nextDouble() * Math.PI * 2;
		for (int dx = -R; dx <= R; dx++) {
			for (int dz = -R; dz <= R; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				double rr = R * (0.8 + 0.2 * (0.6 * Math.sin(2 * Math.atan2(dz, dx) + a) + 0.4 * Math.sin(3 * Math.atan2(dz, dx) + b)));
				if (d > rr) continue;
				double t = d / rr;
				int depth = (int) Math.round(maxDepth * Math.sqrt(Math.max(0, 1 - t * t))) + 1;
				for (int k = 0; k <= depth; k++) set(l, cx + dx, top - k, cz + dz, Blocks.END_STONE);
			}
		}
	}

	/**
	 * End: void with a small central island (dragon + 4 obsidian pillars with crystals), stepping stone islands towards
	 * the arrival platform at x=100 and two treasure islands. The dragon fight is therefore doable without huge builds.
	 */
	public static void generateEnd(ServerLevel end, ModData data) {
		preload(end, -48, -64, 120, 64);
		Random r = new Random(end.getSeed() ^ 0xE4DL);
		endDisc(end, 0, 58, 0, 13, 7, r);
		int[][] pillars = {{9, 0, 9}, {-9, 0, 11}, {0, 9, 10}, {0, -9, 12}};
		for (int[] p : pillars) {
			int px = p[0], pz = p[1], h = p[2];
			for (int y = 1; y <= h; y++) set(end, px, 58 + y, pz, Blocks.OBSIDIAN);
			Cmd.run(end.getServer(), "execute in minecraft:the_end run summon minecraft:end_crystal " + (px + 0.5) + " " + (58 + h + 1) + " " + (pz + 0.5) + " {ShowBottom:0b}");
		}
		endDisc(end, 28, 55, 4, 4, 3, r);
		endDisc(end, 52, 53, -4, 4, 3, r);
		endDisc(end, 76, 51, 3, 5, 3, r);
		int[][] treasure = {{60, 66, 42}, {-34, 62, 32}};
		for (int[] t : treasure) {
			endDisc(end, t[0], t[1], t[2], 6, 4, r);
			BlockPos cp = new BlockPos(t[0], t[1] + 1, t[2]);
			end.setBlock(cp, ModBlocks.EXPLORATION_CHEST.defaultBlockState().setValue(ExplorationChestBlock.FACING, Direction.SOUTH), FLAGS);
			data.chestMeta.put(cp.asLong(), IslandType.END.ordinal() * 10 + 3);
		}
		data.endGenerated = true;
		data.markDirty();
	}
}

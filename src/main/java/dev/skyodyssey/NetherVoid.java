package dev.skyodyssey;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * The Nether is a flat void dimension (see world preset). Vanilla portal creation adds an obsidian platform;
 * after arrival we remove everything except the portal frame so only the portal floats in the void.
 */
public final class NetherVoid {
	private NetherVoid() {}

	public static void cleanup(ServerLevel nether, BlockPos center) {
		final int R = 8;
		List<BlockPos> portals = new ArrayList<>();
		Direction.Axis axis = null;
		for (int x = -R; x <= R; x++) {
			for (int y = -R; y <= R; y++) {
				for (int z = -R; z <= R; z++) {
					BlockPos p = center.offset(x, y, z);
					BlockState s = nether.getBlockState(p);
					if (s.is(Blocks.NETHER_PORTAL)) {
						portals.add(p);
						if (axis == null) axis = s.getValue(BlockStateProperties.HORIZONTAL_AXIS);
					}
				}
			}
		}
		if (portals.isEmpty() || axis == null) return;
		boolean alongX = axis == Direction.Axis.X;
		int minH = Integer.MAX_VALUE, maxH = Integer.MIN_VALUE, minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
		int depth = alongX ? portals.get(0).getZ() : portals.get(0).getX();
		for (BlockPos p : portals) {
			int h = alongX ? p.getX() : p.getZ();
			minH = Math.min(minH, h);
			maxH = Math.max(maxH, h);
			minY = Math.min(minY, p.getY());
			maxY = Math.max(maxY, p.getY());
		}
		for (int x = -R; x <= R; x++) {
			for (int y = -R; y <= R; y++) {
				for (int z = -R; z <= R; z++) {
					BlockPos p = center.offset(x, y, z);
					if (!nether.getBlockState(p).is(Blocks.OBSIDIAN)) continue;
					int h = alongX ? p.getX() : p.getZ();
					int d = alongX ? p.getZ() : p.getX();
					boolean inFrame = d == depth && h >= minH - 1 && h <= maxH + 1 && p.getY() >= minY - 1 && p.getY() <= maxY + 1;
					boolean step = p.getY() == minY - 1 && h >= minH && h <= maxH && Math.abs(d - depth) == 1;
					if (!inFrame && !step) nether.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}
		for (int h = minH; h <= maxH; h++) {
			for (int dd = -1; dd <= 1; dd += 2) {
				BlockPos sp = alongX ? new BlockPos(h, minY - 1, depth + dd) : new BlockPos(depth + dd, minY - 1, h);
				nether.setBlock(sp, Blocks.OBSIDIAN.defaultBlockState(), 2);
			}
		}
	}
}

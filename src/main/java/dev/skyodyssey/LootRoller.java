package dev.skyodyssey;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.*;

public final class LootRoller {
	private LootRoller() {}

	private static List<Item> allItems;
	private static Map<String, Item> byId;

	private static void ensure() {
		if (allItems != null) return;
		allItems = new ArrayList<>();
		byId = new HashMap<>();
		for (Item item : BuiltInRegistries.ITEM) {
			String id = BuiltInRegistries.ITEM.getKey(item).toString();
			byId.put(id, item);
			if (item != Items.AIR) allItems.add(item);
		}
	}

	public static String idOf(Item item) {
		return BuiltInRegistries.ITEM.getKey(item).toString();
	}

	public static int maxStack(Item item) {
		try {
			return Math.max(1, new ItemStack(item).getMaxStackSize());
		} catch (Throwable t) {
			return 1;
		}
	}

	/** Rebuilds a stack from persisted data. Returns EMPTY for unknown ids. */
	public static ItemStack stack(ItemEntry e) {
		if (e == null || e.count() <= 0) return ItemStack.EMPTY;
		ensure();
		Item item = byId.get(e.id());
		if (item == null || item == Items.AIR) return ItemStack.EMPTY;
		return new ItemStack(item, Math.min(e.count(), maxStack(item)));
	}

	public static ItemEntry entry(Item item, int count) {
		return new ItemEntry(idOf(item), count);
	}

	// ------------------------------------------------------------------ Mystery chest

	/** Each of the 27 slots independently has a 1/4 chance to hold any registry item with a valid random stack size. */
	public static ItemEntry[] rollMystery(Random r) {
		ensure();
		ItemEntry[] out = new ItemEntry[ModData.SLOTS];
		for (int i = 0; i < out.length; i++) {
			if (r.nextInt(4) != 0) continue;
			Item item = allItems.get(r.nextInt(allItems.size()));
			int max = maxStack(item);
			out[i] = entry(item, 1 + r.nextInt(max));
		}
		return out;
	}

	// ------------------------------------------------------------------ Exploration chests

	private record E(Item item, int min, int max, int weight) {}

	private static E e(Item i, int min, int max, int w) {
		return new E(i, min, max, w);
	}

	private static final List<E> COMMON = List.of(
			e(Items.OAK_LOG, 4, 16, 10), e(Items.COBBLESTONE, 8, 32, 10), e(Items.DIRT, 8, 24, 8), e(Items.COAL, 3, 12, 9),
			e(Items.STICK, 4, 16, 8), e(Items.BREAD, 3, 8, 8), e(Items.APPLE, 2, 6, 6), e(Items.WHEAT_SEEDS, 4, 12, 6),
			e(Items.BONE_MEAL, 3, 10, 6), e(Items.TORCH, 8, 24, 7), e(Items.IRON_INGOT, 2, 6, 7), e(Items.GRAVEL, 8, 24, 4),
			e(Items.SAND, 8, 24, 5), e(Items.CARROT, 2, 6, 4), e(Items.POTATO, 2, 6, 4), e(Items.SUGAR_CANE, 2, 6, 4));
	private static final List<E> UNCOMMON = List.of(
			e(Items.IRON_PICKAXE, 1, 1, 6), e(Items.IRON_AXE, 1, 1, 5), e(Items.IRON_SWORD, 1, 1, 5), e(Items.SHEARS, 1, 1, 4),
			e(Items.BUCKET, 1, 1, 5), e(Items.WATER_BUCKET, 1, 1, 5), e(Items.GOLD_INGOT, 2, 8, 7), e(Items.REDSTONE, 4, 16, 7),
			e(Items.LAPIS_LAZULI, 4, 12, 6), e(Items.COOKED_BEEF, 4, 10, 7), e(Items.COOKED_PORKCHOP, 4, 10, 6),
			e(Items.COPPER_INGOT, 4, 12, 6), e(Items.FLINT_AND_STEEL, 1, 1, 4), e(Items.SADDLE, 1, 1, 2), e(Items.NAME_TAG, 1, 2, 3),
			e(Items.MELON_SEEDS, 2, 6, 3), e(Items.PUMPKIN_SEEDS, 2, 6, 3), e(Items.OBSIDIAN, 2, 6, 3));
	private static final List<E> RARE = List.of(
			e(Items.DIAMOND, 1, 4, 8), e(Items.EMERALD, 2, 8, 7), e(Items.ENDER_PEARL, 1, 4, 6), e(Items.GOLDEN_APPLE, 1, 2, 5),
			e(Items.DIAMOND_PICKAXE, 1, 1, 3), e(Items.DIAMOND_SWORD, 1, 1, 3), e(Items.DIAMOND_AXE, 1, 1, 3),
			e(Items.DIAMOND_SHOVEL, 1, 1, 3), e(Items.LAVA_BUCKET, 1, 1, 4), e(Items.EXPERIENCE_BOTTLE, 3, 10, 5),
			e(Items.BLAZE_ROD, 2, 5, 4), e(Items.AMETHYST_SHARD, 4, 12, 4), e(Items.SPONGE, 1, 3, 3), e(Items.TNT, 2, 6, 4),
			e(Items.MUSIC_DISC_CAT, 1, 1, 1));
	private static final List<E> EPIC = List.of(
			e(Items.TOTEM_OF_UNDYING, 1, 1, 4), e(Items.ENCHANTED_GOLDEN_APPLE, 1, 1, 3), e(Items.NETHERITE_SCRAP, 1, 3, 4),
			e(Items.ANCIENT_DEBRIS, 1, 2, 3), e(Items.ELYTRA, 1, 1, 1), e(Items.DIAMOND_BLOCK, 1, 2, 3), e(Items.EMERALD_BLOCK, 1, 2, 3),
			e(Items.SHULKER_SHELL, 1, 2, 2), e(Items.HEART_OF_THE_SEA, 1, 1, 1), e(Items.TRIDENT, 1, 1, 1), e(Items.BEACON, 1, 1, 1),
			e(Items.NETHERITE_INGOT, 1, 1, 1), e(Items.ECHO_SHARD, 1, 2, 2));

	private static List<E> flavor(IslandType t) {
		return switch (t) {
			case FOREST -> List.of(e(Items.OAK_SAPLING, 2, 6, 8), e(Items.BIRCH_SAPLING, 2, 4, 5), e(Items.DARK_OAK_SAPLING, 1, 3, 4), e(Items.APPLE, 3, 8, 6), e(Items.OAK_LOG, 8, 24, 8));
			case MINING -> List.of(e(Items.IRON_INGOT, 4, 12, 8), e(Items.COAL, 8, 20, 8), e(Items.GOLD_INGOT, 2, 6, 5), e(Items.STONE_PICKAXE, 1, 1, 4), e(Items.REDSTONE, 6, 16, 6));
			case DESERT -> List.of(e(Items.SAND, 16, 48, 8), e(Items.CACTUS, 3, 8, 7), e(Items.GOLD_INGOT, 2, 6, 5), e(Items.TNT, 2, 5, 4), e(Items.BONE_MEAL, 4, 12, 5));
			case SNOW -> List.of(e(Items.SNOWBALL, 8, 16, 7), e(Items.SNOW_BLOCK, 8, 24, 7), e(Items.ICE, 4, 12, 6), e(Items.SPRUCE_SAPLING, 2, 6, 6), e(Items.COOKED_SALMON, 3, 8, 5));
			case JUNGLE -> List.of(e(Items.JUNGLE_SAPLING, 2, 6, 8), e(Items.COCOA_BEANS, 3, 10, 7), e(Items.MELON_SLICE, 4, 12, 6), e(Items.BAMBOO, 4, 12, 6), e(Items.MELON_SEEDS, 2, 6, 5));
			case NETHER -> List.of(e(Items.BLAZE_ROD, 1, 4, 6), e(Items.QUARTZ, 4, 12, 7), e(Items.SOUL_SAND, 4, 12, 7), e(Items.GLOWSTONE, 3, 10, 6), e(Items.NETHER_WART, 2, 8, 6), e(Items.MAGMA_CREAM, 2, 6, 4));
			case RARE -> List.of(e(Items.DIAMOND, 1, 3, 6), e(Items.EMERALD, 2, 6, 6), e(Items.AMETHYST_SHARD, 4, 12, 5), e(Items.ENDER_PEARL, 1, 3, 5), e(Items.PRISMARINE_SHARD, 2, 6, 3));
			case MUSHROOM -> List.of(e(Items.RED_MUSHROOM, 3, 8, 7), e(Items.BROWN_MUSHROOM, 3, 8, 7), e(Items.MUSHROOM_STEW, 1, 3, 5), e(Items.BOWL, 2, 6, 4), e(Items.BONE_MEAL, 4, 10, 5));
			case BADLANDS -> List.of(e(Items.TERRACOTTA, 8, 24, 7), e(Items.GOLD_INGOT, 3, 8, 6), e(Items.RAIL, 8, 24, 5), e(Items.POWERED_RAIL, 2, 8, 4), e(Items.TNT, 2, 6, 4));
			case END -> List.of(e(Items.ENDER_PEARL, 2, 6, 8), e(Items.CHORUS_FRUIT, 4, 12, 7), e(Items.END_STONE, 8, 24, 6), e(Items.PURPUR_BLOCK, 4, 16, 5), e(Items.SHULKER_SHELL, 1, 2, 3));
			default -> COMMON;
		};
	}

	private static E pick(List<E> pool, Random r) {
		int total = 0;
		for (E x : pool) total += x.weight;
		int roll = r.nextInt(Math.max(1, total));
		for (E x : pool) {
			roll -= x.weight;
			if (roll < 0) return x;
		}
		return pool.get(0);
	}

	/** Loot depends on island type and rarity tier (1-4). */
	public static ItemEntry[] rollExploration(Random r, IslandType type, int tier) {
		tier = Math.max(1, Math.min(4, tier));
		ItemEntry[] out = new ItemEntry[ModData.SLOTS];
		List<Integer> slots = new ArrayList<>();
		for (int i = 0; i < ModData.SLOTS; i++) slots.add(i);
		Collections.shuffle(slots, r);
		int count = Math.min(22, 4 + tier * 2 + r.nextInt(3 + tier));
		int[][] chances = {
				{80, 20, 0, 0},
				{55, 33, 12, 0},
				{35, 35, 25, 5},
				{20, 30, 35, 15}
		};
		List<E> fl = flavor(type);
		for (int i = 0; i < count; i++) {
			int roll = r.nextInt(100);
			int acc = 0, level = 0;
			for (int k = 0; k < 4; k++) {
				acc += chances[tier - 1][k];
				if (roll < acc) {
					level = k;
					break;
				}
			}
			List<E> pool = switch (level) {
				case 0 -> (r.nextInt(100) < 45 ? fl : COMMON);
				case 1 -> UNCOMMON;
				case 2 -> RARE;
				default -> EPIC;
			};
			E x = pick(pool, r);
			int amount = x.min + r.nextInt(x.max - x.min + 1);
			amount = Math.max(1, Math.min(amount, maxStack(x.item)));
			out[slots.get(i)] = entry(x.item, amount);
		}
		return out;
	}
}

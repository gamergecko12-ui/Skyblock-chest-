package dev.skyodyssey;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.function.Function;

public final class ModBlocks {
	private ModBlocks() {}

	public static final Block MYSTERY_CHEST = register("mystery_chest", MysteryChestBlock::new,
			BlockBehaviour.Properties.of()
					.strength(-1.0F, 3600000.0F)
					.sound(SoundType.WOOD)
					.noOcclusion()
					.lightLevel(state -> state.getValue(MysteryChestBlock.STATE) == MysteryState.READY ? 9 : 0));

	public static final Block EXPLORATION_CHEST = register("exploration_chest", ExplorationChestBlock::new,
			BlockBehaviour.Properties.of()
					.strength(-1.0F, 3600000.0F)
					.sound(SoundType.WOOD)
					.noOcclusion()
					.lightLevel(state -> state.getValue(ExplorationChestBlock.STATE) == ExploreState.CLOSED ? 4 : 0));

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(SkyOdyssey.MOD_ID, name));
		Block block = factory.apply(properties.setId(key));
		// Intentionally no BlockItem: the chests are world-generated only, so there can never be a second Mystery Chest.
		return Registry.register(BuiltInRegistries.BLOCK, key, block);
	}

	public static void init() {
		// static initialisation registers the blocks
	}
}

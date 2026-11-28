package dev.skyodyssey;

public enum IslandType {
	FOREST(20, 1, 0.75),
	MINING(15, 2, 0.85),
	DESERT(11, 1, 0.75),
	SNOW(11, 1, 0.75),
	JUNGLE(11, 1, 0.80),
	NETHER(9, 2, 0.90),
	RARE(6, 3, 1.00),
	MUSHROOM(7, 1, 0.75),
	BADLANDS(10, 1, 0.75),
	START(0, 1, 0.0),
	END(0, 3, 1.0);

	public final int weight;
	public final int baseTier;
	public final double chestChance;

	IslandType(int weight, int baseTier, double chestChance) {
		this.weight = weight;
		this.baseTier = baseTier;
		this.chestChance = chestChance;
	}

	public String display() {
		String n = name().toLowerCase(java.util.Locale.ROOT);
		return Character.toUpperCase(n.charAt(0)) + n.substring(1);
	}
}

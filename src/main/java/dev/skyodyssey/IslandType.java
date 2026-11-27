package dev.skyodyssey;

public enum IslandType {
	FOREST(20, 1, 0.40),
	MINING(15, 2, 0.55),
	DESERT(11, 1, 0.40),
	SNOW(11, 1, 0.40),
	JUNGLE(11, 1, 0.45),
	NETHER(9, 2, 0.60),
	RARE(6, 3, 0.95),
	MUSHROOM(7, 1, 0.40),
	BADLANDS(10, 1, 0.40),
	START(0, 1, 0.0);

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

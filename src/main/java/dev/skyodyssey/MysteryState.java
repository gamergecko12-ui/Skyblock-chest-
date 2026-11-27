package dev.skyodyssey;

import net.minecraft.util.StringRepresentable;

public enum MysteryState implements StringRepresentable {
	LOCKED("locked"),
	READY("ready"),
	ANIM("anim"),
	OPEN("open");

	private final String id;

	MysteryState(String id) {
		this.id = id;
	}

	@Override
	public String getSerializedName() {
		return id;
	}
}

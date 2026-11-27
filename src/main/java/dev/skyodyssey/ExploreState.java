package dev.skyodyssey;

import net.minecraft.util.StringRepresentable;

public enum ExploreState implements StringRepresentable {
	CLOSED("closed"),
	ANIM("anim"),
	OPENED("opened");

	private final String id;

	ExploreState(String id) {
		this.id = id;
	}

	@Override
	public String getSerializedName() {
		return id;
	}
}

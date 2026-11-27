package dev.skyodyssey;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

/** Container that mirrors its content into a persistent ItemEntry array on every change (prevents loss/duplication). */
public final class LootContainer extends SimpleContainer {
	private final ItemEntry[] backing;
	private final Runnable onChange;
	private boolean loading = true;

	public LootContainer(ItemEntry[] backing, Runnable onChange) {
		super(ModData.SLOTS);
		this.backing = backing;
		this.onChange = onChange;
		for (int i = 0; i < ModData.SLOTS; i++) {
			ItemStack st = LootRoller.stack(backing[i]);
			if (!st.isEmpty()) setItem(i, st);
		}
		loading = false;
	}

	@Override
	public void setChanged() {
		super.setChanged();
		if (loading) return;
		sync();
	}

	public void sync() {
		for (int i = 0; i < ModData.SLOTS; i++) {
			ItemStack s = getItem(i);
			backing[i] = s.isEmpty() ? null : new ItemEntry(LootRoller.idOf(s.getItem()), s.getCount());
		}
		onChange.run();
	}

	public boolean isCompletelyEmpty() {
		for (int i = 0; i < ModData.SLOTS; i++) {
			if (!getItem(i).isEmpty()) return false;
		}
		return true;
	}
}

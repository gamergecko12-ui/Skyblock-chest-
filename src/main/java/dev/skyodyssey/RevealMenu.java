package dev.skyodyssey;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 3x9 chest style menu whose slots are revealed one after another.
 * Hidden slots show a placeholder and cannot be touched; nothing can be inserted into the chest.
 */
public final class RevealMenu extends AbstractContainerMenu {
	public static final List<RevealMenu> ACTIVE = new ArrayList<>();

	private static final int CHEST_SLOTS = ModData.SLOTS;

	private final Container loot;
	private final ServerPlayer owner;
	private final Consumer<RevealMenu> onClosed;
	private final double cx, cy, cz;
	private final byte[] state = new byte[CHEST_SLOTS]; // 0 hidden, 1 flashing, 2 revealed
	private int cursor = 0;
	private int flashSlot = -1;
	private int cooldown = 6;
	private int revealedItems = 0;
	private boolean closed = false;

	private static ItemStack highlightStack;

	/** Translucent white square (custom item model) that marks the slot currently being revealed. */
	private static ItemStack highlight() {
		if (highlightStack == null) {
			highlightStack = new ItemStack(Items.STICK);
			highlightStack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(SkyOdyssey.MOD_ID, "slot_highlight"));
			highlightStack.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
		}
		return highlightStack;
	}

	private final class RevealSlot extends Slot {
		private final int idx;

		RevealSlot(Container c, int idx, int x, int y) {
			super(c, idx, x, y);
			this.idx = idx;
		}

		@Override
		public ItemStack getItem() {
			// unrevealed slots look completely empty until their item appears
			if (state[idx] == 1) return highlight();
			return state[idx] == 2 ? super.getItem() : ItemStack.EMPTY;
		}

		@Override
		public boolean mayPickup(Player player) {
			return state[idx] == 2;
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return false;
		}
	}

	public RevealMenu(int id, Inventory inv, Container loot, ServerPlayer owner, double cx, double cy, double cz, Consumer<RevealMenu> onClosed) {
		super(MenuType.GENERIC_9x3, id);
		this.loot = loot;
		this.owner = owner;
		this.cx = cx;
		this.cy = cy;
		this.cz = cz;
		this.onClosed = onClosed;
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new RevealSlot(loot, col + row * 9, 8 + col * 18, 18 + row * 18));
			}
		}
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 85 + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new Slot(inv, col, 8 + col * 18, 143));
		}
		ACTIVE.add(this);
	}

	/** Called every server tick while the menu is open: a highlight walks over the slots and reveals them one by one. */
	public void tickReveal() {
		if (closed) return;
		if (cooldown > 0) {
			cooldown--;
			return;
		}
		var server = owner.level().getServer();
		String name = owner.getScoreboardName();
		if (flashSlot >= 0) {
			state[flashSlot] = 2;
			ItemStack st = loot.getItem(flashSlot);
			if (!st.isEmpty()) {
				revealedItems++;
				float pitch = 0.7f + Math.min(1.3f, revealedItems * 0.07f);
				if (st.getMaxStackSize() == 1) {
					Cmd.soundTo(server, name, "minecraft:block.amethyst_block.chime", 0.9f, 1.1f);
				} else {
					Cmd.soundTo(server, name, "minecraft:entity.experience_orb.pickup", 0.55f, pitch);
				}
			}
			flashSlot = -1;
			return;
		}
		if (cursor >= CHEST_SLOTS) return;
		int slot = cursor++;
		state[slot] = 1;
		flashSlot = slot;
		boolean empty = loot.getItem(slot).isEmpty();
		if (!empty) Cmd.soundTo(server, name, "minecraft:block.chain.place", 0.35f, 1.6f);
		cooldown = empty ? 0 : 2;
	}

	public boolean isFullyRevealed() {
		return cursor >= CHEST_SLOTS && flashSlot < 0;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		if (index < 0 || index >= slots.size() || index >= CHEST_SLOTS) {
			return ItemStack.EMPTY; // nothing may be moved into the chest
		}
		if (state[index] != 2) return ItemStack.EMPTY;
		Slot slot = slots.get(index);
		ItemStack stack = loot.getItem(index);
		if (stack.isEmpty()) return ItemStack.EMPTY;
		ItemStack copy = stack.copy();
		if (!moveItemStackTo(stack, CHEST_SLOTS, slots.size(), true)) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			loot.setItem(index, ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return copy;
	}

	@Override
	public boolean stillValid(Player player) {
		return !closed && player.distanceToSqr(cx, cy, cz) <= 64.0;
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		if (closed) return;
		closed = true;
		ACTIVE.remove(this);
		onClosed.accept(this);
	}
}

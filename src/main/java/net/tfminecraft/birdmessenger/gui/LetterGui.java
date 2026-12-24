package net.tfminecraft.birdmessenger.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import net.tfminecraft.birdmessenger.Texts;
import net.tfminecraft.birdmessenger.session.SendSession;

public final class LetterGui implements InventoryHolder {

	public static final int LETTER_SLOT = 4;

	private final Inventory inventory;
	private final SendSession session;

	public SendSession session() { return session; }

	public LetterGui(SendSession session) {
		this.session = session;
		this.inventory = Bukkit.createInventory(this, 9, Texts.title("mailbox.title"));
		session.setLetterInventory(inventory);
		ItemStack pane = pane();
		for (int i = 0; i < 9; i++) {
			if (i != LETTER_SLOT) {
				inventory.setItem(i, pane);
			}
		}
	}

	private static ItemStack pane() {
		ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
		ItemMeta meta = pane.getItemMeta();
		if (meta != null) {
			meta.displayName(Texts.item("mailbox.pane"));
			pane.setItemMeta(meta);
		}
		return pane;
	}

	@Override
	public Inventory getInventory() {
		return inventory;
	}
}

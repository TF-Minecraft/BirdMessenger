package net.tfminecraft.birdmessenger.mail;

import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import net.tfminecraft.birdmessenger.BirdConfig;
import net.tfminecraft.birdmessenger.session.SendSession;
import net.tfminecraft.birdmessenger.util.ItemGive;
import net.tfminecraft.rpcharacters.RPCharacters;
import net.tfminecraft.rpcharacters.objects.RPCharacter;
import net.tfminecraft.tlibs.character.Characters;

public final class MailDelivery {
	private static final Logger LOGGER = Logger.getLogger("BirdMessenger");

	private final BirdConfig config;

	public MailDelivery(BirdConfig config) {
		this.config = config;
	}

	public static boolean isImprisoned(Player owner) {
		if (owner == null || !Bukkit.getPluginManager().isPluginEnabled("RPCharacters")) {
			return false;
		}
		RPCharacter active = RPCharacters.getActiveCharacter(owner);
		return active != null && active.isPrisonSwitch();
	}

	/** Whether {@code owner} can accept {@code letter} right now (not imprisoned, alive, and has room). */
	public static boolean canReceive(Player owner, ItemStack letter) {
		return !isImprisoned(owner) && hasRoom(owner, letter);
	}

	/** Checks storage slots without adding items or counting armour and offhand slots. */
	public static boolean hasRoom(Player owner, ItemStack letter) {
		// Respawning can discard anything given to the dead player's inventory.
		if (owner.isDead()) {
			return false;
		}
		var inventory = owner.getInventory();
		int remaining = letter.getAmount();
		int stackLimit = Math.min(letter.getMaxStackSize(), inventory.getMaxStackSize());
		for (ItemStack slot : inventory.getStorageContents()) {
			if (slot == null || slot.getType().isAir()) {
				remaining -= stackLimit;
			} else if (letter.isSimilar(slot)) {
				remaining -= Math.max(0, stackLimit - slot.getAmount());
			}
			if (remaining <= 0) {
				return true;
			}
		}
		return false;
	}

	public static boolean isActiveCharacter(Player owner, String characterId) {
		if (owner == null || characterId == null) {
			return false;
		}
		return Characters.currentSession(owner)
				.filter(session -> characterId.equalsIgnoreCase(session.ref().characterId().toString()))
				.filter(session -> SendSession.isCurrent(owner, session))
				.isPresent();
	}

	public void deliver(Player owner, ItemStack letter, UUID senderUuid, String addresseeDisplayTab) {
		if (owner == null || letter == null) {
			return;
		}
		ItemGive.giveOrDrop(owner, letter.clone());
		// Past this point the letter is handed over, so a failure must not make the caller restore it.
		notifyQuietly(() -> {
			String display = addresseeDisplayTab != null && !addresseeDisplayTab.isBlank()
					? addresseeDisplayTab
					: owner.getName();
			owner.sendMessage(config.msgDeliveredRecipient(display));
			owner.playSound(owner.getLocation(), Sound.ENTITY_PARROT_FLY, 1f, 1f);
			if (senderUuid != null) {
				Player sender = Bukkit.getPlayer(senderUuid);
				if (sender != null && sender.isOnline()) {
					sender.sendMessage(config.msgDeliveredSender());
					sender.playSound(sender.getLocation(), Sound.ENTITY_PARROT_FLY, 1f, 1f);
				}
			}
		});
	}

	/** Hands back an unsent letter that waited for its writer's character to be played again. */
	public void returnUnsent(Player owner, ItemStack letter) {
		if (owner == null || letter == null) {
			return;
		}
		ItemGive.giveOrDrop(owner, letter.clone());
		notifyQuietly(() -> {
			owner.sendMessage(config.msgUnsentReturned());
			owner.playSound(owner.getLocation(), Sound.ENTITY_PARROT_FLY, 1f, 1f);
		});
	}

	/**
	 * Hands back a sent letter that its recipient never received. {@code recipientDied} names the reason;
	 * letters returned to an account say only that they were returned.
	 */
	public void returnToSender(Player owner, ItemStack letter, boolean recipientDied) {
		if (owner == null || letter == null) {
			return;
		}
		ItemGive.giveOrDrop(owner, letter.clone());
		notifyQuietly(() -> {
			owner.sendMessage(recipientDied ? config.msgReturnedRecipientDied() : config.msgReturnedToSender());
			owner.playSound(owner.getLocation(), Sound.ENTITY_PARROT_FLY, 1f, 1f);
		});
	}

	private static void notifyQuietly(Runnable notification) {
		try {
			notification.run();
		} catch (RuntimeException failure) {
			LOGGER.log(Level.WARNING, "[BirdMessenger] Letter delivered, but the notice failed", failure);
		}
	}

	public void deliver(Player owner, StoredMail mail) {
		if (mail == null) {
			return;
		}
		deliver(owner, mail.getItem(), mail.getSenderUuid(), mail.getAddresseeDisplayTab());
	}
}

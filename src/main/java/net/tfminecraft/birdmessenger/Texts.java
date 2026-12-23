package net.tfminecraft.birdmessenger;

import java.util.List;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.tfminecraft.tlibs.feedback.Arg;
import net.tfminecraft.tlibs.feedback.Message;
import net.tfminecraft.tlibs.feedback.MessageType;
import net.tfminecraft.tlibs.feedback.PluginMessages;
import net.tfminecraft.tlibs.feedback.SharedText;

/**
 * Every text BirdMessenger shows, from {@code messages.yml}, which gives each one its type and place on screen.
 * {@code /tlibs messages reload} reads the server's file again. Until {@link #load} the copy in the jar is used.
 *
 * <p>Showing a text never throws: it must not stop mail from loading, or the letter it is about from being
 * saved, handed over or returned.
 */
public final class Texts {
	private static final Logger LOGGER = Logger.getLogger("BirdMessenger");
	private static final PluginMessages BUNDLED = bundled(BirdMessenger.class);
	private static PluginMessages messages = BUNDLED;

	private Texts() {}

	/** The texts in the jar, or null if they cannot be read: then nothing is shown, but mail still works. */
	static PluginMessages bundled(Class<?> owner) {
		try {
			return PluginMessages.bundled(owner);
		} catch (RuntimeException failed) {
			LOGGER.log(Level.SEVERE, "Could not read the shipped messages.yml", failed);
			return null;
		}
	}

	/** Throws a {@link LinkageError} when TLibs is too old to have these messages. */
	static void load(Plugin plugin) {
		try {
			messages = PluginMessages.load(plugin);
		} catch (RuntimeException failed) {
			LOGGER.log(Level.SEVERE, "Could not load messages.yml, using the shipped texts", failed);
		}
	}

	/** Reads the server's file again. A file that cannot be read keeps the texts it had. */
	public static void reload(Plugin plugin) {
		if (messages == BUNDLED) {
			load(plugin);
		} else {
			messages.reload();
		}
	}

	/** Everything wrong with the server's file, for staff. */
	public static List<String> problems() {
		return messages == BUNDLED ? List.of("messages.yml could not be loaded, see the server log")
				: messages.problems();
	}

	/** Sends a text, unless it is blank. */
	public static void send(CommandSender to, String key, Arg... args) {
		try {
			Message message = messages.get(key, MessageType.INFO, args);
			if (!message.plain().isBlank()) {
				message.send(to);
			}
		} catch (RuntimeException | LinkageError failed) {
			LOGGER.log(Level.WARNING, "Could not show message '" + key + "'", failed);
		}
	}

	/** The wording every plugin shares, without its sound: this command never had one. */
	public static void noPermission(CommandSender to) {
		List<Component> text = build("no-permission", List.of(),
				all -> visible(all.shared(SharedText.NO_PERMISSION).component()));
		text.forEach(to::sendMessage);
	}

	/** A menu title, in the dark colours that suit the light menu background. */
	public static Component title(String key) {
		return build(key, Component.empty(), all -> all.get(key, MessageType.INFO).onLightBackground().component());
	}

	/** An item name in a menu. */
	public static Component item(String key) {
		return build(key, Component.empty(), all -> all.get(key, MessageType.INFO).item());
	}

	/** The lore line of a menu item, or none when the text is blank. */
	public static List<Component> lore(String key) {
		return build(key, List.of(), all -> visible(all.get(key, MessageType.INFO).item()));
	}

	/** A menu button with the word every plugin shares. */
	public static Component button(String id) {
		return build(id, Component.empty(), all -> all.button(id).item());
	}

	/** A character name with the section colours it is stored with. Tags and clicks in it stay plain text. */
	public static Arg character(String name) {
		return Arg.component("character", LegacyComponentSerializer.legacySection().deserialize(name));
	}

	private static List<Component> visible(Component text) {
		return PlainTextComponentSerializer.plainText().serialize(text).isBlank() ? List.of() : List.of(text);
	}

	private static <T> T build(String key, T fallback, Function<PluginMessages, T> text) {
		try {
			return text.apply(messages);
		} catch (RuntimeException | LinkageError failed) {
			LOGGER.log(Level.WARNING, "Could not build text '" + key + "'", failed);
			return fallback;
		}
	}
}

package net.tfminecraft.birdmessenger.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import net.tfminecraft.birdmessenger.BirdMessenger;
import net.tfminecraft.birdmessenger.Texts;
import net.tfminecraft.tlibs.feedback.Arg;

public final class BirdMessengerCommand implements CommandExecutor, TabCompleter {

	private final BirdMessenger plugin;

	public BirdMessengerCommand(BirdMessenger plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		if (args.length == 0 || !args[0].equalsIgnoreCase("reload")) {
			Texts.send(sender, "command.usage");
			return true;
		}
		if (!sender.hasPermission("birdmessenger.reload")) {
			Texts.noPermission(sender);
			return true;
		}
		Texts.reload(plugin);
		plugin.config().reload();
		Texts.send(sender, "command.config-reloaded");
		if (plugin.reloadLettersConfig()) {
			Texts.send(sender, "command.letters-reloaded");
		} else {
			Texts.send(sender, "command.letters-failed");
		}
		List<String> problems = Texts.problems();
		if (problems.isEmpty()) {
			Texts.send(sender, "command.messages-reloaded");
		} else {
			Texts.send(sender, "command.problems", Arg.text("count", problems.size()));
			for (String problem : problems) {
				Texts.send(sender, "command.problem", Arg.text("problem", problem));
			}
		}
		if (plugin.config().discordEnabled()) {
			if (Bukkit.getPluginManager().isPluginEnabled("TFMCWeb")) {
				Texts.send(sender, "command.discord-on");
			} else {
				Texts.send(sender, "command.discord-unavailable");
			}
		} else {
			Texts.send(sender, "command.discord-off");
		}
		return true;
	}

	@Override
	public List<String> onTabComplete(
		CommandSender sender,
		Command command,
		String alias,
		String[] args
	) {
		if (args.length == 1 && sender.hasPermission("birdmessenger.reload")) {
			String prefix = args[0].toLowerCase();
			List<String> out = new ArrayList<>();
			if ("reload".startsWith(prefix)) {
				out.add("reload");
			}
			return out;
		}
		return Collections.emptyList();
	}
}

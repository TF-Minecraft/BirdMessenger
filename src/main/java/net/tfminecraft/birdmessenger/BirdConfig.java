package net.tfminecraft.birdmessenger;

import java.util.List;
import java.util.ArrayList;
import org.bukkit.configuration.file.FileConfiguration;


public final class BirdConfig {

	private static final List<String> MOVED_TEXTS = List.of("gui", "messages");

	private final BirdMessenger plugin;

	public BirdConfig(BirdMessenger plugin) {
		this.plugin = plugin;
	}

	public void reload() {
		plugin.reloadConfig();
		noteMovedTexts();
	}

	/** Old files may still hold the texts that are now in messages.yml. They are not read. */
	void noteMovedTexts() {
		List<String> moved = MOVED_TEXTS.stream().filter(yaml()::contains).toList();
		if (!moved.isEmpty()) {
			plugin.getLogger().info("config.yml: " + String.join(", ", moved)
					+ " can be removed; these texts are now in messages.yml.");
		}
	}

	private FileConfiguration yaml() {
		return plugin.getConfig();
	}

	public String coopPath() {
		return yaml().getString("coop", "iaf(tfmc:bird_coop)");
	}

	public String letterPath() {
		return yaml().getString("letter", "ia.iasurvival:letter");
	}

	public List<String> letterPaths() {
		if (yaml().isList("letters")) {
			return yaml().getStringList("letters");
		}
		String legacy = letterPath();
		if ("ia.iasurvival:letter".equalsIgnoreCase(legacy)) {
			List<String> defaults = new ArrayList<>(List.of(legacy, "ia.iasurvival:letter_written_letter",
					"ia.iasurvival:letter_open_letter"));
			defaults.addAll(plugin.letterItemPaths());
			return List.copyOf(defaults);
		}
		return List.of(legacy);
	}

	public double secondsPerBlock() {
		return yaml().getDouble("seconds-per-block", 0.25);
	}

	public int minSeconds() {
		return yaml().getInt("min-seconds", 30);
	}

	public int maxSeconds() {
		return yaml().getInt("max-seconds", 600);
	}

	public long deliveryDelayTicks() {
		return Math.max(1L, yaml().getLong("delivery-delay-ticks", 22000L));
	}

	public boolean allowOwnCharacters() {
		return yaml().getBoolean("allow-own-characters", false);
	}

	public boolean discordEnabled() {
		return yaml().getBoolean("discord.enabled", true);
	}

	public boolean discordIncludeSender() {
		return yaml().getBoolean("discord.include-sender", false);
	}

	public boolean discordIncludeContents() {
		return yaml().getBoolean("discord.include-contents", false);
	}
}

package net.tfminecraft.birdmessenger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class BirdConfigCoverageTest {
  private final YamlConfiguration yaml = new YamlConfiguration();
  private final BirdMessenger plugin = mock(BirdMessenger.class);
  private final BirdConfig config = new BirdConfig(plugin);

  BirdConfigCoverageTest() {
    when(plugin.getConfig()).thenReturn(yaml);
    when(plugin.letterItemPaths()).thenReturn(List.of("m.books.blank", "m.books.sealed"));
  }

  @Test
  void defaultsAndOverridesAreReadWithoutCaching() {
    assertEquals("iaf(tfmc:bird_coop)", config.coopPath());
    assertEquals("ia.iasurvival:letter", config.letterPath());
    assertEquals(
        List.of(
            "ia.iasurvival:letter",
            "ia.iasurvival:letter_written_letter",
            "ia.iasurvival:letter_open_letter",
            "m.books.blank",
            "m.books.sealed"),
        config.letterPaths());
    assertThrows(UnsupportedOperationException.class, () -> config.letterPaths().add("anything"));
    assertEquals(0.25, config.secondsPerBlock());
    assertEquals(30, config.minSeconds());
    assertEquals(600, config.maxSeconds());
    assertEquals(22000, config.deliveryDelayTicks());
    assertTrue(config.discordEnabled());
    assertFalse(config.discordIncludeSender());
    assertFalse(config.discordIncludeContents());
    yaml.set("coop", "minecraft:barrel");
    yaml.set("letter", "m.books.custom");
    yaml.set("seconds-per-block", 0.5);
    yaml.set("min-seconds", 2);
    yaml.set("max-seconds", 40);
    yaml.set("delivery-delay-ticks", 0);
    yaml.set("discord.enabled", false);
    yaml.set("discord.include-sender", true);
    yaml.set("discord.include-contents", true);
    assertEquals("minecraft:barrel", config.coopPath());
    assertEquals(List.of("m.books.custom"), config.letterPaths());
    assertEquals(0.5, config.secondsPerBlock());
    assertEquals(2, config.minSeconds());
    assertEquals(40, config.maxSeconds());
    assertEquals(1, config.deliveryDelayTicks());
    assertFalse(config.discordEnabled());
    assertTrue(config.discordIncludeSender());
    assertTrue(config.discordIncludeContents());
    config.reload();
    verify(plugin).reloadConfig();
  }

  @Test
  void textsInAnOldFileAreReportedAndNeverRead() {
    Logger logger = mock(Logger.class);
    when(plugin.getLogger()).thenReturn(logger);
    config.reload();
    verifyNoInteractions(logger);
    yaml.set("gui.letter-title", "&aMail");
    yaml.set("messages.only-letters", "&cOld");
    config.reload();
    verify(logger).info("config.yml: gui, messages can be removed; these texts are now in messages.yml.");
    verifyNoMoreInteractions(logger);
  }

  @Test
  void theShippedFilesHoldNoTexts() {
    for (String file : List.of("config.yml", "letters-config.yml")) {
      YamlConfiguration shipped = YamlConfiguration.loadConfiguration(new InputStreamReader(
          getClass().getResourceAsStream("/" + file), StandardCharsets.UTF_8));
      assertFalse(shipped.getKeys(false).isEmpty(), file);
      assertFalse(shipped.contains("messages") || shipped.contains("gui"), file);
    }
  }
}

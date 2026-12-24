package net.tfminecraft.birdmessenger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.io.TempDir;

import net.tfminecraft.birdmessenger.testsupport.Said;
import net.tfminecraft.tlibs.feedback.Arg;
import net.tfminecraft.tlibs.feedback.Channel;
import net.tfminecraft.tlibs.feedback.Message;
import net.tfminecraft.tlibs.feedback.MessageType;
import net.tfminecraft.tlibs.feedback.PluginMessages;

class TextsTest {
  private static final Pattern KEY =
      Pattern.compile("\"((?:mailbox|picker|send|delivery|letter|command)\\.[a-z-]+)\"");
  private static final Set<String> SETTINGS =
      Set.of("text", "subtitle", "type", "theme", "prefix", "channel", "sound");
  private static final Set<String> MENU =
      Set.of("mailbox.title", "mailbox.pane", "picker.title", "picker.selected");

  @RegisterExtension final Said said = new Said();
  @TempDir Path directory;
  private final Plugin plugin = mock(Plugin.class);
  private final Player player = mock(Player.class);

  @BeforeEach
  void setUp() throws IOException {
    when(plugin.getName()).thenReturn("BirdMessenger");
    when(plugin.getDataFolder()).thenReturn(directory.toFile());
    when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
    when(plugin.getResource(anyString()))
        .thenAnswer(call -> TextsTest.class.getResourceAsStream("/" + call.getArgument(0)));
    load("");
  }

  @AfterEach
  void shippedTexts() throws IOException {
    load("");
  }

  private void load(String live) throws IOException {
    Files.writeString(directory.resolve("messages.yml"), live);
    Texts.load(plugin);
  }

  private void reload(String live) throws IOException {
    Files.writeString(directory.resolve("messages.yml"), live);
    Texts.reload(plugin);
  }

  private static YamlConfiguration shipped() {
    return YamlConfiguration.loadConfiguration(new InputStreamReader(
        TextsTest.class.getResourceAsStream("/messages.yml"), StandardCharsets.UTF_8));
  }

  private static Set<String> keys() {
    YamlConfiguration yaml = shipped();
    Set<String> keys = new TreeSet<>();
    for (String group : yaml.getKeys(false))
      for (String key : yaml.getConfigurationSection(group).getKeys(false)) keys.add(group + "." + key);
    return keys;
  }

  private static String plain(Component text) {
    return PlainTextComponentSerializer.plainText().serialize(text);
  }

  @Test
  void everyKeyInCodeExistsAndEveryKeyInTheFileIsUsed() throws IOException {
    Set<String> used = new TreeSet<>();
    try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
      for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
        Matcher key = KEY.matcher(Files.readString(file));
        while (key.find()) used.add(key.group(1));
      }
    }
    assertFalse(used.isEmpty());
    assertEquals(keys(), used);
    assertEquals(List.of(), Texts.problems());
  }

  @Test
  void noTextIsNamedLikeASetting() {
    YamlConfiguration yaml = shipped();
    for (String key : yaml.getKeys(true)) {
      ConfigurationSection section = yaml.getConfigurationSection(key);
      if (section != null && !section.isSet("text"))
        assertTrue(Collections.disjoint(SETTINGS, section.getKeys(false)), key);
    }
  }

  @Test
  void typesChannelsAndSoundsFitTheMoment() {
    YamlConfiguration yaml = shipped();
    PluginMessages messages = PluginMessages.bundled(BirdMessenger.class);
    for (String key : keys()) {
      Message message = messages.get(key, MessageType.INFO);
      // Only the refusal at the mailbox comes without a menu open and without a letter involved.
      boolean bar = key.equals("mailbox.unavailable");
      assertTrue(yaml.isSet(key + ".type"), key);
      assertEquals(Set.of(bar ? Channel.ACTION_BAR : Channel.CHAT), message.channels(), key);
      assertEquals(bar, message.type() == MessageType.DENIED, key);
      // The plugin plays its own sounds, and these refusals never had one.
      if (message.type() == MessageType.ERROR) assertEquals("none", yaml.getString(key + ".sound"), key);
      // Errors are dropped when repeated within half a second. News about a letter must never be.
      if (key.startsWith("delivery.")) assertNotEquals(MessageType.ERROR, message.type(), key);
      assertEquals(key.startsWith("command.") && !key.equals("command.usage"),
          message.type() == MessageType.STAFF, key);
      if (!key.startsWith("command.")) assertFalse(message.plain().contains("BirdMessenger"), key);
      assertFalse(message.plain().contains("<") || message.plain().contains(">"), key);
    }
  }

  @Test
  void everyTextCanBeSilenced() throws IOException {
    for (String blank : List.of("", " ")) {
      YamlConfiguration live = new YamlConfiguration();
      for (String key : keys()) live.set(key, blank);
      load(live.saveToString());
      for (String key : keys()) Texts.send(player, key);
      assertEquals(List.of(), said.only(player));
      assertEquals(blank, plain(Texts.title("mailbox.title")));
      assertEquals(blank, plain(Texts.item("mailbox.pane")));
      assertEquals(List.of(), Texts.lore("picker.selected"));
    }
  }

  @Test
  void theServersWordingWinsAndABrokenFileKeepsIt() throws IOException {
    reload("send: {returned: 'Here it is.'}");
    Texts.send(player, "send.returned");
    assertEquals(List.of("Here it is."), said.only(player));
    reload("send: {returned: 'Here");
    assertEquals(1, Texts.problems().size());
    Texts.send(player, "send.returned");
    Texts.send(player, "send.cancelled");
    assertEquals(List.of("Here it is.", "Letter cancelled."), said.only(player));
  }

  @Test
  void theFlightTimeCanBeAdded() throws IOException {
    load("send: {bird-left: 'The bird is off. Back in {time}.'}");
    Texts.send(player, "send.bird-left", Arg.text("time", "2 minutes"));
    assertEquals(List.of("The bird is off. Back in 2 minutes."), said.only(player));
  }

  @Test
  void characterNamesKeepTheirColoursButNeverBecomeTagsOrClicks() {
    said.stopCatching();
    Texts.send(player, "delivery.arrived",
        Texts.character("§cAda <click:run_command:/op><red>&a{time}§x§1§2§3§4§5§6Hex"));
    var shown = org.mockito.ArgumentCaptor.forClass(Component.class);
    verify(player).sendMessage(shown.capture());
    assertEquals(
        "A bird lands at your feet with a letter for Ada <click:run_command:/op><red>&a{time}Hex.",
        plain(shown.getValue()));
    Set<TextColor> colours = new java.util.HashSet<>();
    walk(shown.getValue(), part -> {
      assertNull(part.clickEvent());
      assertNull(part.hoverEvent());
      if (part.color() != null) colours.add(part.color());
    });
    assertTrue(colours.contains(NamedTextColor.RED));
    assertTrue(colours.contains(TextColor.color(0x123456)));
    assertFalse(colours.contains(NamedTextColor.GREEN));
  }

  private static void walk(Component text, java.util.function.Consumer<Component> visitor) {
    visitor.accept(text);
    text.children().forEach(child -> walk(child, visitor));
  }

  @Test
  void menuTextsUseTheDarkTitleColourAndTheSharedButtonWords() {
    assertEquals("Bird Messenger", plain(Texts.title("mailbox.title")));
    assertEquals("Send letter", plain(Texts.title("picker.title")));
    assertEquals(TextColor.color(0x404040), Texts.title("picker.title").color());
    assertEquals(List.of("Selected"), Texts.lore("picker.selected").stream().map(TextsTest::plain).toList());
    for (String button : List.of("back", "next", "cancel", "confirm"))
      assertEquals(button, plain(Texts.button(button)).toLowerCase(java.util.Locale.ROOT));
    assertTrue(keys().containsAll(MENU));
  }

  @Test
  void aTextThatFailsIsNeverThrownAtTheLetter() {
    Arg broken = null;
    assertDoesNotThrow(() -> Texts.send(player, "delivery.arrived", broken));
    // The menu still opens, so a letter in it can still be taken out.
    assertEquals(Component.empty(), Texts.title(null));
    assertEquals(List.of(), Texts.lore(null));
    assertEquals(List.of(), said.only(player));
  }

  @Test
  void aReloadLoadsTheServersFileWhenTheStartCouldNot() throws Exception {
    var current = Texts.class.getDeclaredField("messages");
    var bundled = Texts.class.getDeclaredField("BUNDLED");
    current.setAccessible(true);
    bundled.setAccessible(true);
    current.set(null, bundled.get(null));
    assertEquals(List.of("messages.yml could not be loaded, see the server log"), Texts.problems());
    Texts.send(player, "send.returned");
    reload("send: {returned: 'Here it is.'}");
    assertEquals(List.of(), Texts.problems());
    Texts.send(player, "send.returned");
    assertEquals(List.of("Your letter has been returned to you.", "Here it is."), said.only(player));
  }

  @Test
  void unreadableShippedTextsLeaveMailRunningAndAreReported() {
    try (var broken = mockStatic(PluginMessages.class)) {
      broken.when(() -> PluginMessages.bundled(BirdMessenger.class))
          .thenThrow(new IllegalStateException("broken jar"));
      assertNull(Texts.bundled(BirdMessenger.class));
      broken.when(() -> PluginMessages.load(plugin)).thenThrow(new IllegalStateException("broken jar"));
      assertDoesNotThrow(() -> Texts.load(plugin));
    }
  }
}

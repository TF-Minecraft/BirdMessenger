package net.tfminecraft.birdmessenger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.extension.RegisterExtension;
import net.tfminecraft.birdmessenger.testsupport.Said;
import net.kyori.adventure.text.Component;
import java.util.Set;
import java.nio.file.Files;
import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.provider.classloader.ConfiguredPluginClassLoader;
import io.papermc.paper.plugin.provider.classloader.PluginClassLoaderGroup;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;
import net.tfminecraft.birdmessenger.command.BirdMessengerCommand;
import net.tfminecraft.birdmessenger.letters.LetterFeature;
import net.tfminecraft.birdmessenger.mail.MailService;
import net.tfminecraft.birdmessenger.mail.MailStore;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.PluginLoader;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.Test;
import net.tfminecraft.birdmessenger.estate.EstateProbe;
import net.tfminecraft.birdmessenger.estate.LetterEstate;
import org.junit.jupiter.api.io.TempDir;

class PluginLifecycleCoverageTest {
  @TempDir Path directory;
  @RegisterExtension final Said said = new Said();

  @Test
  void configuredPaperClassLoaderInitializesTheRealPluginConstructor() throws Exception {
    Server server = mock(Server.class);
    Logger logger = mock(Logger.class);
    var description =
        new PluginDescriptionFile("BirdMessenger", "test", BirdMessenger.class.getName());
    try (var bukkit = mockStatic(Bukkit.class);
        var services = mockStatic(net.kyori.adventure.util.Services.class, CALLS_REAL_METHODS)) {
      bukkit
          .when(Bukkit::getUnsafe)
          .thenReturn(mock(org.bukkit.UnsafeValues.class, RETURNS_DEEP_STUBS));
      services
          .when(() -> net.kyori.adventure.util.Services.service(PluginLoader.class))
          .thenReturn(Optional.of(mock(PluginLoader.class)));
      var loader = new TestPluginLoader(description, server, logger, directory);
      JavaPlugin plugin =
          (JavaPlugin)
              loader.loadClass(BirdMessenger.class.getName()).getConstructor().newInstance();
      assertSame(plugin, loader.getPlugin());
      assertEquals("BirdMessenger", plugin.getName());
      assertEquals(directory.resolve("data").toFile(), plugin.getDataFolder());
      assertSame(description, plugin.getPluginMeta());
      plugin.onDisable();
      verify(logger).info("BirdMessenger disabled.");
    }
  }

  @Test
  void lifecycleInitializesListenersMailAndOptionalIntegrationsAndClosesResources() {
    for (int scenario = 0; scenario < 3; scenario++) {
      BirdMessenger plugin = mock(BirdMessenger.class, CALLS_REAL_METHODS);
      Logger logger = mock(Logger.class);
      doReturn(logger).when(plugin).getLogger();
      doNothing().when(plugin).saveDefaultConfig();
      Path folder = directory.resolve("start" + scenario);
      doReturn("BirdMessenger").when(plugin).getName();
      doReturn(folder.toFile()).when(plugin).getDataFolder();
      doAnswer(call -> BirdMessenger.class.getResourceAsStream("/" + call.getArgument(0)))
          .when(plugin).getResource(any());
      YamlConfiguration yaml = new YamlConfiguration();
      yaml.set("discord.enabled", scenario != 2);
      doReturn(yaml).when(plugin).getConfig();
      PluginCommand command = mock(PluginCommand.class);
      doReturn(scenario == 1 ? null : command).when(plugin).getCommand("birdmessenger");
      PluginManager manager = mock(PluginManager.class);
      when(manager.isPluginEnabled("TFMCWeb")).thenReturn(scenario == 0);
      when(manager.getPlugin("ItemsAdder")).thenReturn(scenario == 0 ? mock(Plugin.class) : null);
      assertFalse(plugin.reloadLettersConfig());
      assertEquals(List.of(), plugin.letterItemPaths());
      plugin.onDisable();
      try (var bukkit = mockStatic(Bukkit.class);
          var characters = mockStatic(net.tfminecraft.tlibs.character.Characters.class);
          var probe = mockStatic(EstateProbe.class);
          var estates = mockStatic(LetterEstate.class);
          var features =
              mockConstruction(
                  LetterFeature.class,
                  (feature, context) -> {
                    when(feature.reload()).thenReturn(true);
                    when(feature.itemPaths()).thenReturn(List.of("letter", "sealed", "opened"));
                  });
          var stores = mockConstruction(MailStore.class);
          var services =
              mockConstruction(
                  MailService.class,
                  (service, context) ->
                      when(service.store()).thenReturn(stores.constructed().getFirst()))) {
        bukkit.when(Bukkit::getPluginManager).thenReturn(manager);
        // Scenario 0 runs on TLibs with the estate API, the others on an older TLibs.
        probe.when(() -> EstateProbe.available(any(String[].class))).thenReturn(scenario == 0);
        plugin.onEnable();
        if (scenario == 0) {
          estates.verify(() -> LetterEstate.start(plugin, stores.constructed().getFirst()));
        } else {
          estates.verifyNoInteractions();
          verify(logger).warning(contains("no estate API"));
        }
        // A first start writes the server's file without any texts in it, and the shipped texts beside it.
        assertEquals(
            Set.of(),
            YamlConfiguration.loadConfiguration(folder.resolve("messages.yml").toFile()).getKeys(true));
        assertTrue(
            YamlConfiguration.loadConfiguration(folder.resolve("messages-default.yml").toFile())
                .contains("send.bird-left"));
        assertNotNull(plugin.config());
        assertNotNull(plugin.sessions());
        assertSame(services.constructed().getFirst(), plugin.mail());
        verify(stores.constructed().getFirst()).load();
        verify(plugin.mail()).resume();
        verify(plugin.mail()).flushPendingForOnlinePlayers();
        verify(manager, times(scenario == 0 ? 4 : 3)).registerEvents(any(), eq(plugin));
        assertTrue(plugin.reloadLettersConfig());
        assertEquals(List.of("letter", "sealed", "opened"), plugin.letterItemPaths());
        if (scenario == 1) {
          verify(logger).warning("Command birdmessenger missing from plugin.yml");
          verify(logger).warning(contains("TFMCWeb is not loaded"));
        } else {
          verify(command).setExecutor(any(BirdMessengerCommand.class));
          verify(command).setTabCompleter(any(BirdMessengerCommand.class));
          verify(logger).info(contains(scenario == 0 ? "Discord notify on" : "Discord notify off"));
        }
        plugin.onDisable();
        verify(features.constructed().getFirst()).close();
        verify(stores.constructed().getFirst()).saveAll();
      }
    }
  }

  @Test
  void olderTLibsDisablesBeforeCreatingAnyResources() {
    BirdMessenger plugin = mock(BirdMessenger.class, CALLS_REAL_METHODS);
    Logger logger = mock(Logger.class);
    doReturn(logger).when(plugin).getLogger();
    PluginManager manager = mock(PluginManager.class);
    try (var bukkit = mockStatic(Bukkit.class);
         var characters = mockStatic(net.tfminecraft.tlibs.character.Characters.class)) {
      bukkit.when(Bukkit::getPluginManager).thenReturn(manager);
      characters.when(net.tfminecraft.tlibs.character.Characters::available)
          .thenThrow(new NoClassDefFoundError("old TLibs"));
      plugin.onEnable();
      verify(manager).disablePlugin(plugin);
      verify(logger).severe(contains("TLibs 2.9.0"));
      verify(plugin, never()).saveDefaultConfig();
      assertNull(plugin.sessions());
    }
  }

  @Test
  void missingMessageSystemDisablesBeforeMailIsLoadedSoTheMailFilesStayAsTheyAre() throws IOException {
    BirdMessenger plugin = mock(BirdMessenger.class, CALLS_REAL_METHODS);
    Logger logger = mock(Logger.class);
    doReturn(logger).when(plugin).getLogger();
    doReturn(directory.toFile()).when(plugin).getDataFolder();
    List<String> files =
        List.of("in_flight_mail.yml", "pending_mail.yml", "returned_mail.yml", "estates-journal.yml");
    for (String file : files) Files.writeString(directory.resolve(file), "letters: kept");
    PluginManager manager = mock(PluginManager.class);
    try (var bukkit = mockStatic(Bukkit.class);
         var characters = mockStatic(net.tfminecraft.tlibs.character.Characters.class);
         var texts = mockStatic(Texts.class)) {
      bukkit.when(Bukkit::getPluginManager).thenReturn(manager);
      texts.when(() -> Texts.load(plugin)).thenThrow(new NoClassDefFoundError("old TLibs"));
      plugin.onEnable();
      verify(manager).disablePlugin(plugin);
      assertNull(plugin.mail());
      plugin.onDisable();
    }
    for (String file : files) assertEquals("letters: kept", Files.readString(directory.resolve(file)), file);
    try (var left = Files.list(directory)) {
      assertEquals(files.size(), left.count());
    }
  }

  @Test
  void reloadCommandChecksPermissionAndReportsActualConfigAndIntegrationState() {
    BirdMessenger plugin = mock(BirdMessenger.class);
    BirdConfig config = mock(BirdConfig.class);
    when(plugin.config()).thenReturn(config);
    CommandSender sender = mock(CommandSender.class);
    BirdMessengerCommand command = new BirdMessengerCommand(plugin);
    assertTrue(command.onCommand(sender, null, "birdmessenger", new String[0]));
    assertTrue(command.onCommand(sender, null, "birdmessenger", new String[] {"invalid"}));
    assertEquals(
        List.of("Usage: /birdmessenger reload", "Usage: /birdmessenger reload"), said.only(sender));
    assertTrue(command.onCommand(sender, null, "birdmessenger", new String[] {"reload"}));
    verify(sender).sendMessage(any(Component.class));
    assertEquals(List.of(), said.only(sender));
    verifyNoInteractions(config);
    assertEquals(
        List.of(), command.onTabComplete(sender, null, "birdmessenger", new String[] {"r"}));
    when(sender.hasPermission("birdmessenger.reload")).thenReturn(true);
    assertEquals(
        List.of("reload"),
        command.onTabComplete(sender, null, "birdmessenger", new String[] {"RE"}));
    assertEquals(
        List.of(), command.onTabComplete(sender, null, "birdmessenger", new String[] {"x"}));
    assertEquals(List.of(), command.onTabComplete(sender, null, "birdmessenger", new String[0]));
    PluginManager manager = mock(PluginManager.class);
    try (var bukkit = mockStatic(Bukkit.class);
        var texts = mockStatic(Texts.class, CALLS_REAL_METHODS)) {
      bukkit.when(Bukkit::getPluginManager).thenReturn(manager);
      texts.when(() -> Texts.reload(plugin)).thenAnswer(call -> null);
      texts.when(Texts::problems).thenReturn(List.of());
      command.onCommand(sender, null, "birdmessenger", new String[] {"RELOAD"});
      assertEquals(
          List.of(
              "Reloaded config.yml.",
              "Letters configuration was not reloaded; see the server log.",
              "Reloaded messages.yml.",
              "Discord notify: disabled (set discord.enabled: true to enable)."),
          said.only(sender));
      when(plugin.reloadLettersConfig()).thenReturn(true);
      when(config.discordEnabled()).thenReturn(true);
      texts.when(Texts::problems).thenReturn(List.of("first <red>", "second"));
      command.onCommand(sender, null, "birdmessenger", new String[] {"reload"});
      assertEquals(
          List.of(
              "Reloaded config.yml.",
              "Reloaded letters-config.yml.",
              "messages.yml has 2 problem(s):",
              "first <red>",
              "second",
              "Discord notify: enabled in config but TFMCWeb is not loaded."),
          said.only(sender));
      when(manager.isPluginEnabled("TFMCWeb")).thenReturn(true);
      command.onCommand(sender, null, "birdmessenger", new String[] {"reload"});
      assertEquals("Discord notify: enabled (TFMCWeb loaded).", said.only(sender).getLast());
      verify(config, times(3)).reload();
      texts.verify(() -> Texts.reload(plugin), times(3));
    }
  }

  private static final class TestPluginLoader extends ClassLoader
      implements ConfiguredPluginClassLoader {
    private final PluginDescriptionFile description;
    private final Server server;
    private final Logger logger;
    private final Path directory;
    private JavaPlugin plugin;

    TestPluginLoader(
        PluginDescriptionFile description, Server server, Logger logger, Path directory) {
      super(BirdMessenger.class.getClassLoader());
      this.description = description;
      this.server = server;
      this.logger = logger;
      this.directory = directory;
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
      if (!name.equals(BirdMessenger.class.getName())) return super.loadClass(name, resolve);
      Class<?> loaded = findLoadedClass(name);
      if (loaded == null) {
        try (var input = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
          if (input == null) throw new ClassNotFoundException(name);
          byte[] bytes = input.readAllBytes();
          loaded =
              defineClass(name, bytes, 0, bytes.length, BirdMessenger.class.getProtectionDomain());
        } catch (IOException ex) {
          throw new ClassNotFoundException(name, ex);
        }
      }
      if (resolve) resolveClass(loaded);
      return loaded;
    }

    @Override
    public PluginMeta getConfiguration() {
      return description;
    }

    @Override
    public Class<?> loadClass(String name, boolean resolve, boolean global, boolean libraries)
        throws ClassNotFoundException {
      return loadClass(name, resolve);
    }

    @Override
    public void init(JavaPlugin value) {
      plugin = value;
      value.init(
          server,
          description,
          directory.resolve("data").toFile(),
          directory.resolve("plugin.jar").toFile(),
          this,
          description,
          logger);
    }

    @Override
    public JavaPlugin getPlugin() {
      return plugin;
    }

    @Override
    public PluginClassLoaderGroup getGroup() {
      return null;
    }

    @Override
    public void close() {}
  }
}

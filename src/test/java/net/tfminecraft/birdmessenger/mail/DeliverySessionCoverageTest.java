package net.tfminecraft.birdmessenger.mail;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import net.tfminecraft.birdmessenger.testsupport.Said;
import org.junit.jupiter.api.extension.RegisterExtension;
import net.kyori.adventure.text.Component;
import java.util.List;
import java.util.Arrays;
import java.util.HashMap;
import java.util.UUID;
import net.tfminecraft.birdmessenger.util.ItemGive;
import net.tfminecraft.birdmessenger.util.LetterContents;
import net.tfminecraft.rpcharacters.RPCharacters;
import net.tfminecraft.rpcharacters.objects.RPCharacter;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class DeliverySessionCoverageTest {
  @RegisterExtension final Said said = new Said();
  @Test
  void imprisonedCheckHandlesNullDisabledMissingAndMarkedCharacters() {
    Player player = mock(Player.class);
    PlayerInventory inventory = mock(PlayerInventory.class);
    when(player.getInventory()).thenReturn(inventory);
    when(inventory.getMaxStackSize()).thenReturn(64);
    when(inventory.getStorageContents()).thenReturn(new ItemStack[1]);
    ItemStack letter = mock(ItemStack.class);
    when(letter.getAmount()).thenReturn(1);
    when(letter.getMaxStackSize()).thenReturn(64);
    PluginManager manager = mock(PluginManager.class);
    RPCharacter character = mock(RPCharacter.class);
    try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
        MockedStatic<RPCharacters> characters = mockStatic(RPCharacters.class)) {
      bukkit.when(Bukkit::getPluginManager).thenReturn(manager);
      assertFalse(MailDelivery.isImprisoned(null));

      when(manager.isPluginEnabled("RPCharacters")).thenReturn(false);
      assertFalse(MailDelivery.isImprisoned(player));
      assertTrue(MailDelivery.canReceive(player, letter));

      when(manager.isPluginEnabled("RPCharacters")).thenReturn(true);
      characters.when(() -> RPCharacters.getActiveCharacter(player)).thenReturn(null);
      assertFalse(MailDelivery.isImprisoned(player));
      assertTrue(MailDelivery.canReceive(player, letter));

      characters.when(() -> RPCharacters.getActiveCharacter(player)).thenReturn(character);
      when(character.isPrisonSwitch()).thenReturn(false);
      assertFalse(MailDelivery.isImprisoned(player));
      assertTrue(MailDelivery.canReceive(player, letter));

      when(character.isPrisonSwitch()).thenReturn(true);
      assertTrue(MailDelivery.isImprisoned(player));
      assertFalse(MailDelivery.canReceive(player, letter));

      when(character.isPrisonSwitch()).thenReturn(false);
      when(inventory.getStorageContents()).thenReturn(new ItemStack[0]);
      assertFalse(MailDelivery.canReceive(player, letter));
    }
  }

  @Test
  void deliveryRequiresRoomForTheCompleteStackWithoutChangingTheInventory() {
    Player player = mock(Player.class);
    PlayerInventory inventory = mock(PlayerInventory.class);
    when(player.getInventory()).thenReturn(inventory);
    when(inventory.getMaxStackSize()).thenReturn(64);
    ItemStack letter = mock(ItemStack.class);
    when(letter.getAmount()).thenReturn(2);
    when(letter.getMaxStackSize()).thenReturn(1);
    when(inventory.getStorageContents()).thenReturn(new ItemStack[1]);
    assertFalse(MailDelivery.hasRoom(player, letter));
    when(inventory.getStorageContents()).thenReturn(new ItemStack[2]);
    assertTrue(MailDelivery.hasRoom(player, letter));

    ItemStack partial = mock(ItemStack.class);
    Material material = mock(Material.class);
    when(partial.getType()).thenReturn(material);
    when(partial.getAmount()).thenReturn(63);
    when(letter.isSimilar(partial)).thenReturn(true);
    when(letter.getMaxStackSize()).thenReturn(64);
    when(letter.getAmount()).thenReturn(65);
    when(inventory.getStorageContents()).thenReturn(new ItemStack[] {partial, null});
    assertTrue(MailDelivery.hasRoom(player, letter));
    when(letter.getAmount()).thenReturn(66);
    assertFalse(MailDelivery.hasRoom(player, letter));
    when(letter.getAmount()).thenReturn(65);
    when(letter.isSimilar(partial)).thenReturn(false);
    assertFalse(MailDelivery.hasRoom(player, letter));
    when(material.isAir()).thenReturn(true);
    assertTrue(MailDelivery.hasRoom(player, letter));

    when(inventory.getMaxStackSize()).thenReturn(16);
    when(letter.getAmount()).thenReturn(17);
    when(inventory.getStorageContents()).thenReturn(new ItemStack[1]);
    assertFalse(MailDelivery.hasRoom(player, letter));
    verify(inventory, never()).addItem(any(ItemStack.class));
    verify(player, never()).getWorld();
  }

  @Test
  void inventoryOverflowDropsOnlyReturnedLeftovers() {
    Player player = mock(Player.class);
    PlayerInventory inventory = mock(PlayerInventory.class);
    World world = mock(World.class);
    Location location = new Location(world, 1, 64, 2);
    when(player.getInventory()).thenReturn(inventory);
    when(player.getWorld()).thenReturn(world);
    when(player.getLocation()).thenReturn(location);
    ItemStack item = mock(ItemStack.class);
    ItemStack remainder = mock(ItemStack.class);
    when(inventory.addItem(item)).thenReturn(new HashMap<>());
    ItemGive.giveOrDrop(null, item);
    ItemGive.giveOrDrop(player, null);
    ItemGive.giveOrDrop(player, item);
    verifyNoInteractions(world);
    HashMap<Integer, ItemStack> leftovers = new HashMap<>();
    leftovers.put(0, remainder);
    when(inventory.addItem(item)).thenReturn(leftovers);
    ItemGive.giveOrDrop(player, item);
    verify(world).dropItemNaturally(location, remainder);
    verify(world, never()).dropItemNaturally(location, item);
  }

  @Test
  void previewsStripFormattingIgnoreEmptyLinesAndHonorCaps() {
    assertNull(LetterContents.preview(null, 5));
    ItemStack item = mock(ItemStack.class);
    Material material = mock(Material.class);
    when(material.isAir()).thenReturn(true);
    when(item.getType()).thenReturn(material);
    assertNull(LetterContents.preview(item, 5));
    when(material.isAir()).thenReturn(false);
    assertNull(LetterContents.preview(item, 5));
    ItemMeta meta = mock(ItemMeta.class);
    when(item.getItemMeta()).thenReturn(meta);
    assertNull(LetterContents.preview(item, 5));
    when(meta.hasDisplayName()).thenReturn(true);
    when(meta.getDisplayName()).thenReturn(null);
    assertNull(LetterContents.preview(item, 5));
    when(meta.getDisplayName()).thenReturn(" §aTreaty ");
    when(meta.hasLore()).thenReturn(true);
    when(meta.getLore()).thenReturn(Arrays.asList(null, " ", "§bSigned", "§r"));
    assertEquals("Treaty | Signed", LetterContents.preview(item, 0));
    assertEquals("Treat", LetterContents.preview(item, 5));
    when(meta.getDisplayName()).thenReturn("x".repeat(501));
    when(meta.hasLore()).thenReturn(false);
    assertEquals("x".repeat(500), LetterContents.preview(item, -1));
  }

  @Test
  void deliveryUsesACloneAndNotifiesOnlyAnOnlineSender() {
    MailDelivery delivery = new MailDelivery();
    Player owner = mock(Player.class);
    Player sender = mock(Player.class);
    when(owner.getName()).thenReturn("Owner");
    UUID senderId = UUID.randomUUID();
    ItemStack letter = mock(ItemStack.class);
    ItemStack copy = mock(ItemStack.class);
    when(letter.clone()).thenReturn(copy);
    try (var bukkit = mockStatic(Bukkit.class);
        var give = mockStatic(ItemGive.class)) {
      delivery.deliver(owner, (StoredMail) null);
      delivery.deliver(null, letter, senderId, "Recipient");
      delivery.deliver(owner, null, senderId, "Recipient");
      give.verifyNoInteractions();
      StoredMail mail =
          new StoredMail(
              UUID.randomUUID(),
              senderId,
              UUID.randomUUID(),
              "character",
              "§aRecipient",
              letter,
              123456L);
      assertNotNull(mail.getId());
      assertNotNull(mail.getOwnerUuid());
      assertEquals("character", mail.getCharacterId());
      assertEquals(123456L, mail.getDeliveryTime());
      bukkit.when(() -> Bukkit.getPlayer(senderId)).thenReturn(sender);
      delivery.deliver(owner, mail);
      assertEquals(
          List.of("A bird lands at your feet with a letter for Recipient."), said.only(owner));
      when(sender.isOnline()).thenReturn(true);
      delivery.deliver(owner, mail);
      assertEquals(List.of("Your letter was delivered!"), said.to(sender));
      assertEquals(
          List.of(
              "A bird lands at your feet with a letter for Recipient.",
              "A bird lands at your feet with a letter for Recipient."),
          said.to(owner));
      give.verify(() -> ItemGive.giveOrDrop(owner, copy), times(2));
      give.verify(() -> ItemGive.giveOrDrop(owner, letter), never());
      delivery.deliver(owner, letter, null, " ");
      assertEquals("A bird lands at your feet with a letter for Owner.", said.to(owner).getLast());
      assertEquals(3, said.to(owner).size());
      assertEquals(
          "",
          new StoredMail(UUID.randomUUID(), null, UUID.randomUUID(), "id", null, letter, 0)
              .getAddresseeDisplayTab());
    }
  }

  @Test
  void aFailedNoticeAfterTheHandOverDoesNotReachTheCaller() {
    MailDelivery delivery = new MailDelivery();
    Player owner = mock(Player.class);
    said.stopCatching();
    doThrow(new IllegalStateException("closed")).when(owner).sendMessage(any(Component.class));
    doThrow(new IllegalStateException("closed")).when(owner)
        .playSound(nullable(Location.class), any(Sound.class), anyFloat(), anyFloat());
    ItemStack letter = mock(ItemStack.class);
    ItemStack copy = mock(ItemStack.class);
    when(letter.clone()).thenReturn(copy);
    try (var give = mockStatic(ItemGive.class)) {
      assertDoesNotThrow(() -> delivery.returnUnsent(owner, letter));
      assertDoesNotThrow(() -> delivery.deliver(owner, letter, null, "Alice"));
      give.verify(() -> ItemGive.giveOrDrop(owner, copy), times(2));
    }
  }

  @Test
  void sentLettersComeBackSayingWhyWhenTheyCould() {
    MailDelivery delivery = new MailDelivery();
    Player owner = mock(Player.class);
    ItemStack letter = mock(ItemStack.class);
    ItemStack copy = mock(ItemStack.class);
    when(letter.clone()).thenReturn(copy);
    try (var give = mockStatic(ItemGive.class)) {
      delivery.returnToSender(null, letter, true);
      delivery.returnToSender(owner, null, true);
      give.verifyNoInteractions();
      delivery.returnToSender(owner, letter, true);
      delivery.returnToSender(owner, letter, false);
      give.verify(() -> ItemGive.giveOrDrop(owner, copy), times(2));
    }
    assertEquals(
        List.of(
            "A bird brings back a letter you sent. Returned: the recipient has died.",
            "A bird brings back a letter you sent. Returned."),
        said.only(owner));
    verify(owner, times(2)).playSound((Location) isNull(), eq(Sound.ENTITY_PARROT_FLY), eq(1f), eq(1f));
  }

  @Test
  void returnedLetterArrivesAsTheWritersOwnUnsentLetter() {
    MailDelivery delivery = new MailDelivery();
    Player owner = mock(Player.class);
    ItemStack letter = mock(ItemStack.class);
    ItemStack copy = mock(ItemStack.class);
    when(letter.clone()).thenReturn(copy);
    try (var give = mockStatic(ItemGive.class)) {
      delivery.returnUnsent(null, letter);
      delivery.returnUnsent(owner, null);
      give.verifyNoInteractions();
      delivery.returnUnsent(owner, letter);
      give.verify(() -> ItemGive.giveOrDrop(owner, copy));
    }
    assertEquals(
        List.of("A bird lands at your feet and returns your unsent letter."), said.only(owner));
    verify(owner).playSound((Location) isNull(), eq(Sound.ENTITY_PARROT_FLY), eq(1f), eq(1f));
  }

  @Test
  void characterMatchingRequiresReadyOwnerCanonicalIdAndCurrentConnection() {
    Player owner = mock(Player.class);
    UUID ownerId = UUID.randomUUID();
    UUID characterId = UUID.randomUUID();
    var token = new net.tfminecraft.tlibs.character.CharacterSession(
        new net.tfminecraft.tlibs.character.CharacterRef(ownerId, characterId), 1);
    when(owner.getUniqueId()).thenReturn(ownerId);
    when(owner.isOnline()).thenReturn(true);
    try (var bukkit = mockStatic(Bukkit.class);
         var characters = mockStatic(net.tfminecraft.tlibs.character.Characters.class)) {
      bukkit.when(() -> Bukkit.getPlayer(ownerId)).thenReturn(owner);
      characters.when(() -> net.tfminecraft.tlibs.character.Characters.currentSession(owner))
          .thenReturn(java.util.Optional.empty());
      assertFalse(MailDelivery.isActiveCharacter(null, "id"));
      assertFalse(MailDelivery.isActiveCharacter(owner, null));
      assertFalse(MailDelivery.isActiveCharacter(owner, " "));
      assertFalse(MailDelivery.isActiveCharacter(owner, characterId.toString()));
      characters.when(() -> net.tfminecraft.tlibs.character.Characters.currentSession(owner))
          .thenReturn(java.util.Optional.of(token));
      characters.when(() -> net.tfminecraft.tlibs.character.Characters.isCurrent(token)).thenReturn(true);
      assertTrue(MailDelivery.isActiveCharacter(owner, characterId.toString()));
      assertTrue(MailDelivery.isActiveCharacter(owner, characterId.toString().toUpperCase(java.util.Locale.ROOT)));
      assertFalse(MailDelivery.isActiveCharacter(owner, "1-1-1-1-1"));
      assertFalse(MailDelivery.isActiveCharacter(owner, UUID.randomUUID().toString()));
      characters.when(() -> net.tfminecraft.tlibs.character.Characters.isCurrent(token)).thenReturn(false);
      assertFalse(MailDelivery.isActiveCharacter(owner, characterId.toString()));
      characters.when(() -> net.tfminecraft.tlibs.character.Characters.isCurrent(token)).thenReturn(true);
      bukkit.when(() -> Bukkit.getPlayer(ownerId)).thenReturn(mock(Player.class));
      assertFalse(MailDelivery.isActiveCharacter(owner, characterId.toString()));
      bukkit.when(() -> Bukkit.getPlayer(ownerId)).thenReturn(owner);
      when(owner.isOnline()).thenReturn(false);
      assertFalse(MailDelivery.isActiveCharacter(owner, characterId.toString()));
      when(owner.isOnline()).thenReturn(true);
      when(owner.getUniqueId()).thenReturn(UUID.randomUUID());
      assertFalse(MailDelivery.isActiveCharacter(owner, characterId.toString()));
    }
  }
}

package net.tfminecraft.birdmessenger.testsupport;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import net.tfminecraft.tlibs.feedback.SentMessages;

/** Catches the messages of a test, so it can check exactly what each player was told, how often and in what order. */
public final class Said implements BeforeEachCallback, AfterEachCallback {
  private SentMessages sent;
  private int read;

  @Override
  public void beforeEach(ExtensionContext context) {
    sent = SentMessages.record();
    read = 0;
  }

  @Override
  public void afterEach(ExtensionContext context) {
    sent.close();
  }

  /** What was sent since the last call. Fails when any of it went to somebody else. */
  public List<String> only(CommandSender to) {
    var fresh = sent.all().subList(read, sent.all().size());
    read = sent.all().size();
    for (var one : fresh) {
      if (one.to() != to) throw new AssertionError("Sent to the wrong player: " + one);
      if (one.message().plain().contains("{")) throw new AssertionError("Placeholder left empty: " + one);
    }
    return fresh.stream().map(one -> one.message().plain()).toList();
  }

  /** What this player was sent in the whole test. */
  public List<String> to(CommandSender to) {
    return sent.all().stream().filter(one -> one.to() == to).map(one -> one.message().plain()).toList();
  }

  /** Lets messages reach the (mocked) players from here on. */
  public void stopCatching() {
    sent.close();
  }
}

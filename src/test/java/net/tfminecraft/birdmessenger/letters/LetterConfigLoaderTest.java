package net.tfminecraft.birdmessenger.letters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LetterConfigLoaderTest {

    @TempDir
    Path tempDir;

    @BeforeEach
    void resetConfig() throws IOException {
        // LetterConfig is static/global, so every test starts from the same baseline.
        LetterConfig.letterPath = "m.books.letter";
        LetterConfig.writtenLetterPath = "m.books.written_letter";
        LetterConfig.writtenLetterOpenPath = "m.books.written_letter_open";
        LetterConfig.hideAuthor = true;
        LetterConfig.useTitleAsName = true;
    }

    @Test
    void loadsFullConfiguration() throws IOException {
        Path configPath = tempDir.resolve("letters-config.yml");
        Files.writeString(configPath, """
                items:
                  letter: "ia.tfmc.letter"
                  written-letter: "ia.tfmc.written_letter"
                  written-letter-open: "ia.tfmc.written_letter_open"
                settings:
                  hide-author: false
                  use-title-as-name: false
                """);

        assertTrue(LetterConfigLoader.load(configPath.toFile(), java.util.logging.Logger.getAnonymousLogger()));

        assertEquals("ia.tfmc.letter", LetterConfig.letterPath);
        assertEquals("ia.tfmc.written_letter", LetterConfig.writtenLetterPath);
        assertEquals("ia.tfmc.written_letter_open", LetterConfig.writtenLetterOpenPath);
        assertFalse(LetterConfig.hideAuthor);
        assertFalse(LetterConfig.useTitleAsName);
    }

    @Test
    void missingKeysKeepDefaults() throws IOException {
        Path configPath = tempDir.resolve("letters-config.yml");
        Files.writeString(configPath, """
                items:
                  letter: "ia.tfmc.letter"
                """);

        assertTrue(LetterConfigLoader.load(configPath.toFile(), java.util.logging.Logger.getAnonymousLogger()));

        assertEquals("ia.tfmc.letter", LetterConfig.letterPath);
        assertEquals("m.books.written_letter", LetterConfig.writtenLetterPath);
        assertEquals("m.books.written_letter_open", LetterConfig.writtenLetterOpenPath);
        assertTrue(LetterConfig.hideAuthor);
        assertTrue(LetterConfig.useTitleAsName);
    }

    @Test
    void booleanSettingsCanBeDisabled() throws IOException {
        Path configPath = tempDir.resolve("letters-config.yml");
        Files.writeString(configPath, """
                settings:
                  hide-author: false
                  use-title-as-name: false
                """);

        assertTrue(LetterConfigLoader.load(configPath.toFile(), java.util.logging.Logger.getAnonymousLogger()));

        assertFalse(LetterConfig.hideAuthor);
        assertFalse(LetterConfig.useTitleAsName);
    }

    @Test
    void messagesOfAnOldFileAreOnlyReported() throws IOException {
        Path configPath = tempDir.resolve("letters-config.yml");
        Files.writeString(configPath, "items: {letter: ia.tfmc.letter}");
        Logger logger = mock(Logger.class);
        assertTrue(LetterConfigLoader.load(configPath.toFile(), logger));
        verifyNoInteractions(logger);

        Files.writeString(configPath, "items: {letter: ia.tfmc.old}\nmessages: {letter-signed: '&aSigned!'}");
        assertTrue(LetterConfigLoader.load(configPath.toFile(), logger));
        assertEquals("ia.tfmc.old", LetterConfig.letterPath);
        verify(logger).info("letters-config.yml: messages can be removed; these texts are now in messages.yml.");
        verifyNoMoreInteractions(logger);
    }
}

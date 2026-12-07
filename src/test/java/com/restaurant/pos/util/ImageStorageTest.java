package com.restaurant.pos.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImageStorageTest {

    @TempDir
    Path tempDir;

    private Path imagesRoot;

    @BeforeEach
    void setUp() {
        imagesRoot = tempDir.resolve("images");
        ImageStorage.initialize(imagesRoot);
    }

    @AfterEach
    void tearDown() {
        ImageStorage.resetDefaultDirectory();
    }

    @Test
    void saveRejectsMissingOrInvalidFilesCleanly() {
        assertThrows(IllegalArgumentException.class, () -> ImageStorage.saveItemImage(null));
        assertThrows(IllegalArgumentException.class, () -> ImageStorage.saveProfilePhoto(new File("nonexistent.png")));
    }

    @Test
    void saveRejectsExtensionlessAndUnsupportedOrFakeImages() throws IOException {
        File extensionless = tempDir.resolve("noextension").toFile();
        Files.writeString(extensionless.toPath(), "hello");

        File webp = tempDir.resolve("sample.webp").toFile();
        Files.writeString(webp.toPath(), "RIFF0000WEBP");

        File fakePng = tempDir.resolve("fake.png").toFile();
        Files.writeString(fakePng.toPath(), "this is plain text pretending to be a png");

        assertThrows(IllegalArgumentException.class, () -> ImageStorage.saveItemImage(extensionless));
        assertThrows(IllegalArgumentException.class, () -> ImageStorage.saveItemImage(webp));
        assertThrows(IllegalArgumentException.class, () -> ImageStorage.saveItemImage(fakePng));
        assertThrows(IllegalArgumentException.class, () -> ImageStorage.saveProfilePhoto(fakePng));
    }

    @Test
    void saveWritesValidGeneratedPngIntoItemsAndProfilesDirectories() throws IOException {
        File sourcePng = tempDir.resolve("valid.png").toFile();
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.BLUE);
        g.fillRect(0, 0, 16, 16);
        g.dispose();
        assertTrue(ImageIO.write(image, "png", sourcePng));

        Path savedItemPath = Path.of(ImageStorage.saveItemImage(sourcePng)).toAbsolutePath().normalize();
        Path savedProfilePath = Path.of(ImageStorage.saveProfilePhoto(sourcePng)).toAbsolutePath().normalize();

        assertTrue(savedItemPath.startsWith(imagesRoot.resolve("items").toAbsolutePath().normalize()));
        assertTrue(Files.isRegularFile(savedItemPath));
        assertNotNull(ImageIO.read(savedItemPath.toFile()));

        assertTrue(savedProfilePath.startsWith(imagesRoot.resolve("profiles").toAbsolutePath().normalize()));
        assertTrue(Files.isRegularFile(savedProfilePath));
        assertNotNull(ImageIO.read(savedProfilePath.toFile()));
    }
}

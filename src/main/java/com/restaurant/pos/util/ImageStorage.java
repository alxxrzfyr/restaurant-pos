package com.restaurant.pos.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public final class ImageStorage {

    private static final Logger log = LoggerFactory.getLogger(ImageStorage.class);

    private static final Path DEFAULT_BASE_DIR = Path.of(System.getProperty("user.home"), ".restaurant-pos", "data", "images");
    private static volatile Path baseDir = DEFAULT_BASE_DIR;

    private static final long MAX_FILE_SIZE_BYTES = 5 * 1024 * 1024;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".png", ".jpg", ".jpeg", ".gif");

    private ImageStorage() {}

    public static void initialize(Path imagesBaseDir) {
        if (imagesBaseDir == null) {
            throw new IllegalArgumentException("imagesBaseDir must not be null");
        }
        baseDir = imagesBaseDir.toAbsolutePath().normalize();
        try {
            Files.createDirectories(baseDir.resolve("items"));
            Files.createDirectories(baseDir.resolve("profiles"));
        } catch (IOException e) {
            log.warn("Failed to create image storage directories", e);
        }
    }

    public static void resetDefaultDirectory() {
        baseDir = DEFAULT_BASE_DIR;
    }

    public static String saveItemImage(File sourceFile) throws IOException {
        return saveImage(sourceFile, baseDir.resolve("items"), "item_");
    }

    public static String saveProfilePhoto(File sourceFile) throws IOException {
        return saveImage(sourceFile, baseDir.resolve("profiles"), "user_");
    }

    private static String saveImage(File sourceFile, Path targetDir, String prefix) throws IOException {
        validateImageFile(sourceFile);
        Files.createDirectories(targetDir);
        String extension = getExtension(sourceFile.getName()).toLowerCase(Locale.ROOT);
        String targetName = prefix + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 8) + extension;
        Path normalizedDir = targetDir.normalize();
        Path targetPath = normalizedDir.resolve(targetName).normalize();
        if (!targetPath.startsWith(normalizedDir)) {
            throw new SecurityException("Invalid target path: outside storage directory.");
        }
        Files.copy(sourceFile.toPath(), targetPath, StandardCopyOption.REPLACE_EXISTING);
        return targetPath.toAbsolutePath().toString();
    }

    public static java.awt.image.BufferedImage readValidatedImage(File sourceFile) {
        if (sourceFile == null || !sourceFile.isFile()) {
            throw new IllegalArgumentException("Please select an existing image file.");
        }
        if (sourceFile.length() > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("Image file exceeds maximum allowed size of 5 MB.");
        }
        String extension = getExtension(sourceFile.getName()).toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("Unsupported image format: " + extension + ". Allowed formats: " + ALLOWED_EXTENSIONS);
        }
        try {
            java.awt.image.BufferedImage image = ImageIO.read(sourceFile);
            if (image == null) {
                throw new IllegalArgumentException("The selected file is not a valid image.");
            }
            return image;
        } catch (IOException e) {
            throw new IllegalArgumentException("The selected file is not a valid image.", e);
        }
    }

    private static void validateImageFile(File sourceFile) {
        readValidatedImage(sourceFile);
    }

    private static String getExtension(String filename) {
        if (filename == null) {
            return "";
        }
        int dot = filename.lastIndexOf('.');
        return dot >= 0 ? filename.substring(dot) : "";
    }

    public static java.awt.image.BufferedImage scaleCenterCrop(java.awt.image.BufferedImage src, int targetWidth, int targetHeight) {
        if (src == null || targetWidth <= 0 || targetHeight <= 0) {
            return src;
        }
        double srcAspect = (double) src.getWidth() / src.getHeight();
        double targetAspect = (double) targetWidth / targetHeight;
        int cropW, cropH;
        if (srcAspect > targetAspect) {
            cropH = src.getHeight();
            cropW = (int) Math.round(cropH * targetAspect);
        } else {
            cropW = src.getWidth();
            cropH = (int) Math.round(cropW / targetAspect);
        }
        int cropX = Math.max(0, (src.getWidth() - cropW) / 2);
        int cropY = Math.max(0, (src.getHeight() - cropH) / 2);
        cropW = Math.min(cropW, src.getWidth() - cropX);
        cropH = Math.min(cropH, src.getHeight() - cropY);

        java.awt.image.BufferedImage cropped = src.getSubimage(cropX, cropY, cropW, cropH);

        java.awt.image.BufferedImage dest = new java.awt.image.BufferedImage(targetWidth, targetHeight, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g2d = dest.createGraphics();
        g2d.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2d.setRenderingHint(java.awt.RenderingHints.KEY_RENDERING, java.awt.RenderingHints.VALUE_RENDER_QUALITY);
        g2d.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.drawImage(cropped, 0, 0, targetWidth, targetHeight, null);
        g2d.dispose();
        return dest;
    }
}

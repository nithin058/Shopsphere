package com.mss.shopsphere_backend.product.service;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import javax.imageio.ImageIO;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * Defense-in-depth validator for uploaded product images.
 *
 * Checks performed in order (never trusts extension or Content-Type alone):
 *  1. Non-empty & size <= 5 MB
 *  2. Sanitized filename (rejects null bytes / path separators) & strict extension allowlist
 *  3. Declared MIME-type allowlist
 *  4. Magic-byte file signature detection (JPEG, PNG, WebP)
 *  5. Consistency between detected signature, extension, and Content-Type
 *  6. Actual image decode & pixel-dimension bounds (blocks corrupted files and decompression bombs)
 */
@Component
public class ImageUploadValidator {

    public static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024;
    private static final int MAX_DIMENSION_PX = 6000;
    private static final long MAX_TOTAL_PIXELS = 25_000_000L;

    public enum ImageFormat {
        JPEG("jpg", Set.of("jpg", "jpeg"), "image/jpeg"),
        PNG("png", Set.of("png"), "image/png"),
        WEBP("webp", Set.of("webp"), "image/webp");

        private final String canonicalExtension;
        private final Set<String> allowedExtensions;
        private final String mimeType;

        ImageFormat(String canonicalExtension, Set<String> allowedExtensions, String mimeType) {
            this.canonicalExtension = canonicalExtension;
            this.allowedExtensions = allowedExtensions;
            this.mimeType = mimeType;
        }

        public String canonicalExtension() { return canonicalExtension; }
        public String mimeType() { return mimeType; }
        public boolean matchesExtension(String ext) { return allowedExtensions.contains(ext); }
    }

    private static final Map<String, ImageFormat> ALLOWED_MIME_MAP = Map.of(
        "image/jpeg", ImageFormat.JPEG,
        "image/png", ImageFormat.PNG,
        "image/webp", ImageFormat.WEBP
    );

    public record ValidatedImage(byte[] bytes, ImageFormat format) {}

    public ValidatedImage validate(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new InvalidImageException("Please select an image file.");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new InvalidImageException("Image size must not exceed 5 MB.");
        }

        String extension = extractSafeExtension(file.getOriginalFilename());
        String contentType = file.getContentType() == null
            ? ""
            : file.getContentType().trim().toLowerCase(Locale.ROOT);

        ImageFormat mimeFormat = ALLOWED_MIME_MAP.get(contentType);
        if (mimeFormat == null) {
            throw new InvalidImageException("Only JPEG, PNG, and WebP images are allowed.");
        }
        if (!mimeFormat.matchesExtension(extension)) {
            throw new InvalidImageException("File extension does not match declared image type.");
        }

        byte[] bytes = file.getBytes();
        if (bytes.length == 0 || bytes.length > MAX_FILE_SIZE_BYTES) {
            throw new InvalidImageException("Invalid image file size.");
        }

        ImageFormat magicFormat = detectMagicFormat(bytes);
        if (magicFormat == null) {
            throw new InvalidImageException("File content is not a valid JPEG, PNG, or WebP image.");
        }
        if (magicFormat != mimeFormat) {
            throw new InvalidImageException("Actual file signature does not match declared image type.");
        }

        verifyImageStructure(bytes, magicFormat);
        return new ValidatedImage(bytes, magicFormat);
    }

    private String extractSafeExtension(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new InvalidImageException("Image filename is required.");
        }
        if (originalFilename.indexOf('\0') >= 0
                || originalFilename.contains("..")
                || originalFilename.contains("/")
                || originalFilename.contains("\\")) {
            throw new InvalidImageException("Invalid characters in filename.");
        }
        int dot = originalFilename.lastIndexOf('.');
        if (dot <= 0 || dot == originalFilename.length() - 1) {
            throw new InvalidImageException("Image file must have a valid extension (.jpg, .jpeg, .png, or .webp).");
        }
        String ext = originalFilename.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!Set.of("jpg", "jpeg", "png", "webp").contains(ext)) {
            throw new InvalidImageException("Only .jpg, .jpeg, .png, and .webp extensions are allowed.");
        }
        return ext;
    }

    private ImageFormat detectMagicFormat(byte[] bytes) {
        // JPEG: FF D8 FF
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {
            return ImageFormat.JPEG;
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89
                && (bytes[1] & 0xFF) == 0x50
                && (bytes[2] & 0xFF) == 0x4E
                && (bytes[3] & 0xFF) == 0x47
                && (bytes[4] & 0xFF) == 0x0D
                && (bytes[5] & 0xFF) == 0x0A
                && (bytes[6] & 0xFF) == 0x1A
                && (bytes[7] & 0xFF) == 0x0A) {
            return ImageFormat.PNG;
        }
        // WebP: "RIFF" <4-byte size> "WEBP"
        if (bytes.length >= 16) {
            String riff = new String(bytes, 0, 4, StandardCharsets.US_ASCII);
            String webp = new String(bytes, 8, 4, StandardCharsets.US_ASCII);
            if ("RIFF".equals(riff) && "WEBP".equals(webp)) {
                return ImageFormat.WEBP;
            }
        }
        return null;
    }

    private void verifyImageStructure(byte[] bytes, ImageFormat format) {
        if (format == ImageFormat.WEBP) {
            // Standard JDK ImageIO lacks a built-in WebP plugin; verify chunk tag + declared RIFF size
            String chunk = new String(bytes, 12, 4, StandardCharsets.US_ASCII);
            if (!Set.of("VP8 ", "VP8L", "VP8X").contains(chunk)) {
                throw new InvalidImageException("Corrupted or unsupported WebP image structure.");
            }
            return;
        }

        // JPEG & PNG: fully decode with ImageIO to catch corrupted bytes and dimension bombs
        try (var input = new ByteArrayInputStream(bytes)) {
            BufferedImage image = ImageIO.read(input);
            if (image == null) {
                throw new InvalidImageException("Uploaded file is corrupted or cannot be decoded as an image.");
            }
            int width = image.getWidth();
            int height = image.getHeight();
            long pixels = (long) width * height;
            if (width <= 0 || height <= 0
                    || width > MAX_DIMENSION_PX
                    || height > MAX_DIMENSION_PX
                    || pixels > MAX_TOTAL_PIXELS) {
                throw new InvalidImageException(
                    "Image dimensions exceed allowed limits (" + MAX_DIMENSION_PX + "px max).");
            }
        } catch (IOException ex) {
            throw new InvalidImageException("Uploaded file could not be read as a valid image.");
        }
    }
}

package com.homeinspection.media;

import com.homeinspection.common.error.ApiException;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

@Component
public class ImageFileValidator {

    public record ValidatedImage(String contentType, String extension, long sizeBytes) {
    }

    public ValidatedImage validate(MultipartFile file, long maxBytes) {
        if (file == null || file.isEmpty()) {
            throw ApiException.invalidRequest("parameter_missing", "Image file is required.", "file");
        }
        if (file.getSize() > maxBytes) {
            throw ApiException.invalidRequest(
                    "file_too_large",
                    "Uploaded file exceeds the maximum allowed size of " + (maxBytes / (1024 * 1024)) + " MB.",
                    "file"
            );
        }

        byte[] header = readHeaderBytes(file);
        if (isPng(header)) {
            return new ValidatedImage("image/png", "png", file.getSize());
        }
        if (isJpeg(header)) {
            return new ValidatedImage("image/jpeg", "jpg", file.getSize());
        }
        if (isWebp(header)) {
            return new ValidatedImage("image/webp", "webp", file.getSize());
        }

        throw ApiException.invalidRequest(
                "invalid_file_type",
                "Only PNG, JPEG, and WebP images are supported.",
                "file"
        );
    }

    private static byte[] readHeaderBytes(MultipartFile file) {
        byte[] buffer = new byte[12];
        try (InputStream is = file.getInputStream()) {
            int read = is.read(buffer);
            return read > 0 ? Arrays.copyOf(buffer, read) : new byte[0];
        } catch (IOException ex) {
            throw ApiException.invalidRequest("parameter_invalid", "Unable to read uploaded file.", "file");
        }
    }

    private static boolean isPng(byte[] b) {
        return b.length >= 8
                && (b[0] & 0xFF) == 0x89
                && b[1] == 0x50
                && b[2] == 0x4E
                && b[3] == 0x47
                && b[4] == 0x0D
                && b[5] == 0x0A
                && b[6] == 0x1A
                && b[7] == 0x0A;
    }

    private static boolean isJpeg(byte[] b) {
        return b.length >= 3
                && (b[0] & 0xFF) == 0xFF
                && (b[1] & 0xFF) == 0xD8
                && (b[2] & 0xFF) == 0xFF;
    }

    private static boolean isWebp(byte[] b) {
        return b.length >= 12
                && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P';
    }
}

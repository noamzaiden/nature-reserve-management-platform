package com.noam.reserve.events;

import com.noam.reserve.common.errors.NotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class TravelerMediaStorageService {

    private static final Map<String, String> EXTENSIONS_BY_CONTENT_TYPE = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp",
            "image/gif", ".gif",
            "image/heic", ".heic",
            "image/heif", ".heif",
            "video/mp4", ".mp4",
            "video/quicktime", ".mov",
            "video/webm", ".webm",
            "video/3gpp", ".3gp"
    );

    private final Path storageDirectory;

    public TravelerMediaStorageService(@Value("${app.traveler-media.storage-dir:uploads/traveler-media}") String storageDir) {
        this.storageDirectory = Paths.get(storageDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.storageDirectory);
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to create traveler media storage directory", exception);
        }
    }

    public List<EventMedia> store(List<MultipartFile> files) {
        List<EventMedia> media = new ArrayList<>();
        if (files == null) {
            return media;
        }

        // validate everything first so a rejected file leaves nothing on disk
        for (MultipartFile file : files) {
            if (file != null && !file.isEmpty() && !EXTENSIONS_BY_CONTENT_TYPE.containsKey(normalizeContentType(file))) {
                throw new IllegalArgumentException("Only image and video attachments are allowed");
            }
        }

        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                continue;
            }

            String contentType = normalizeContentType(file);
            String mediaType = contentType.startsWith("video/") ? "VIDEO" : "IMAGE";
            String originalFilename = StringUtils.cleanPath(file.getOriginalFilename() == null ? "attachment" : file.getOriginalFilename());
            String extension = EXTENSIONS_BY_CONTENT_TYPE.get(contentType);
            String storedName = UUID.randomUUID() + extension;
            Path target = storageDirectory.resolve(storedName);

            try {
                Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException exception) {
                throw new UncheckedIOException("Failed to store traveler media", exception);
            }

            media.add(new EventMedia("/api/public/media/" + storedName, mediaType, originalFilename));
        }

        return media;
    }

    public Resource loadAsResource(String fileName) {
        try {
            Path filePath = storageDirectory.resolve(fileName).normalize();

            // only direct children of the storage directory can be served
            if (!storageDirectory.equals(filePath.getParent()) || !hasServableExtension(filePath)) {
                throw new NotFoundException("Media file not found");
            }

            Resource resource = new UrlResource(filePath.toUri());
            if (!resource.exists()) {
                throw new NotFoundException("Media file not found");
            }
            return resource;
        } catch (MalformedURLException | InvalidPathException exception) {
            throw new NotFoundException("Media file not found");
        }
    }

    // Helper methods
    private String normalizeContentType(MultipartFile file) {
        if (file.getContentType() == null) {
            return "";
        }
        String contentType = file.getContentType().toLowerCase();
        int parametersStart = contentType.indexOf(';');
        if (parametersStart >= 0) {
            contentType = contentType.substring(0, parametersStart);
        }
        return contentType.trim();
    }

    // older uploads from the mobile app were stored without an extension
    private boolean hasServableExtension(Path filePath) {
        String name = filePath.getFileName().toString().toLowerCase();
        int dotIndex = name.lastIndexOf('.');
        if (dotIndex < 0) {
            return true;
        }
        String extension = name.substring(dotIndex);
        return extension.equals(".jpeg") || EXTENSIONS_BY_CONTENT_TYPE.containsValue(extension);
    }
}

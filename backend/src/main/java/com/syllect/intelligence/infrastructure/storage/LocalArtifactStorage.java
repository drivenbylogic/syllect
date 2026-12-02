package com.syllect.intelligence.infrastructure.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Local filesystem implementation of {@link ArtifactStorage} with path-traversal protection.
 */
@Component
public class LocalArtifactStorage implements ArtifactStorage {

    private final Path rootDir;

    public LocalArtifactStorage(@Value("${syllect.storage.local-root:./data/artifacts}") String localRoot) {
        this.rootDir = Paths.get(localRoot).toAbsolutePath().normalize();
    }

    @Override
    public String store(String key, byte[] content) {
        Path target = resolveSafe(key);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content);
            return key;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to store artifact: " + key, e);
        }
    }

    @Override
    public Optional<byte[]> read(String key) {
        Path target = resolveSafe(key);
        if (!Files.exists(target) || !Files.isRegularFile(target)) {
            return Optional.empty();
        }
        try {
            return Optional.of(Files.readAllBytes(target));
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read artifact: " + key, e);
        }
    }

    @Override
    public boolean delete(String key) {
        Path target = resolveSafe(key);
        try {
            return Files.deleteIfExists(target);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to delete artifact: " + key, e);
        }
    }

    private Path resolveSafe(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Artifact key must not be blank");
        }
        Path resolved = rootDir.resolve(key).normalize();
        if (!resolved.startsWith(rootDir)) {
            throw new IllegalArgumentException("Invalid artifact key outside storage root: " + key);
        }
        return resolved;
    }
}

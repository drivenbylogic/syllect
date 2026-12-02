package com.syllect.intelligence.infrastructure.storage;

import java.util.Optional;

public interface ArtifactStorage {

    String store(String key, byte[] content);

    Optional<byte[]> read(String key);

    boolean delete(String key);
}

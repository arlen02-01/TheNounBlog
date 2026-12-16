package com.arlen.api_user.media.strorage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Component
@ConditionalOnProperty(name = "media.storage.type", havingValue = "local")
public class LocalMediaStorage implements MediaStorage {
    private final Path root;

    public LocalMediaStorage(@Value("${media.storage.local-root}") String localRoot) {
        this.root = Path.of(localRoot).toAbsolutePath().normalize();
    }

    @Override
    public void put(String objectKey, InputStream content, long byteSize, String mimeType) throws IOException {
        Path target = resolveTarget(objectKey);
        Files.createDirectories(target.getParent());
        Files.copy(content, target);
    }

    @Override
    public void delete(String objectKey) throws IOException {
        Files.deleteIfExists(resolveTarget(objectKey));
    }

    @Override
    public InputStream open(String objectKey) throws IOException {
        return Files.newInputStream(resolveTarget(objectKey));
    }

    private Path resolveTarget(String objectKey) throws IOException {
        Path target = root.resolve(objectKey).normalize();
        if(!target.startsWith(root) || target.equals(root)){
            throw new IllegalArgumentException("Invalid object key: " + objectKey);
        }
        return target;
    }
}

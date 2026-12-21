package com.seanfulton.MythKeeper.common.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import com.seanfulton.MythKeeper.common.exception.NotFoundException;

import lombok.extern.slf4j.Slf4j;

/** Keeps uploads in a folder on the server ({@code app.storage.dir}, default "uploads"). */
@Slf4j
@Service
public class LocalDiskStorageService implements StorageService {

    /** Lower-case letters, digits, dots, dashes, underscores and slashes; no "..". */
    private static final Pattern SAFE_KEY = Pattern.compile("^(?!.*\\.\\.)[a-z0-9][a-z0-9._/-]*$");

    private final Path root;

    public LocalDiskStorageService(@Value("${app.storage.dir:uploads}") String directory) {
        this.root = Path.of(directory).toAbsolutePath().normalize();
    }

    @Override
    public void store(String key, byte[] data) {
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            // Write next to the target, then move, so a half-written file is never served.
            Path temp = Files.createTempFile(target.getParent(), ".upload-", ".tmp");
            try {
                Files.write(temp, data);
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not store " + key, ex);
        }
    }

    @Override
    public Resource load(String key) {
        Path path = resolve(key);
        if (!Files.isRegularFile(path)) {
            throw new NotFoundException("File not found");
        }
        return new FileSystemResource(path);
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException ex) {
            log.warn("Could not delete stored file {}: {}", key, ex.getMessage());
        }
    }

    @Override
    public void deleteAll(String prefix) {
        Path folder = resolve(prefix);
        if (!Files.isDirectory(folder)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(folder)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (NoSuchFileException ignored) {
                    // already gone
                } catch (IOException ex) {
                    log.warn("Could not delete {}: {}", path, ex.getMessage());
                }
            });
        } catch (IOException ex) {
            log.warn("Could not delete stored folder {}: {}", prefix, ex.getMessage());
        }
    }

    @Override
    public Optional<Space> space() {
        // The folder is only made with the first upload.
        Path existing = root;
        while (existing != null && !Files.exists(existing)) {
            existing = existing.getParent();
        }
        try {
            FileStore disk = Files.getFileStore(existing == null ? root : existing);
            return Optional.of(new Space(disk.getUsableSpace(), disk.getTotalSpace()));
        } catch (IOException ex) {
            log.warn("Could not read the free disk space: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    /** The file's path, refusing any key that could leave the storage folder. */
    Path resolve(String key) {
        if (key == null || !SAFE_KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("Unsafe storage key: " + key);
        }
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root) || path.equals(root)) {
            throw new IllegalArgumentException("Unsafe storage key: " + key);
        }
        return path;
    }
}

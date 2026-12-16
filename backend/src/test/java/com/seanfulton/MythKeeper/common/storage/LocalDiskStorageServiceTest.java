package com.seanfulton.MythKeeper.common.storage;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.seanfulton.MythKeeper.common.exception.NotFoundException;

class LocalDiskStorageServiceTest {

    @TempDir
    Path root;

    private LocalDiskStorageService storage;

    @BeforeEach
    void setUp() {
        storage = new LocalDiskStorageService(root.toString());
    }

    @Test
    void store_load_delete() throws IOException {
        storage.store("campaigns/3/maps/a.png", new byte[] {1, 2, 3});

        assertArrayEquals(new byte[] {1, 2, 3}, storage.load("campaigns/3/maps/a.png").getContentAsByteArray());
        // No temp files left behind.
        try (var files = Files.list(root.resolve("campaigns/3/maps"))) {
            assertTrue(files.allMatch(path -> path.getFileName().toString().equals("a.png")));
        }

        storage.delete("campaigns/3/maps/a.png");
        assertThrows(NotFoundException.class, () -> storage.load("campaigns/3/maps/a.png"));
        storage.delete("campaigns/3/maps/a.png"); // deleting twice is fine
    }

    @Test
    void deleteAll_removesAFolder_only() {
        storage.store("campaigns/3/maps/a.png", new byte[] {1});
        storage.store("campaigns/3/maps/b.png", new byte[] {2});
        storage.store("campaigns/4/maps/c.png", new byte[] {3});

        storage.deleteAll("campaigns/3/");

        assertFalse(Files.exists(root.resolve("campaigns/3")));
        assertTrue(Files.exists(root.resolve("campaigns/4/maps/c.png")));
        storage.deleteAll("campaigns/99/"); // a missing folder is fine
    }

    @Test
    void unsafeKeys_areRefused() {
        for (String key : new String[] {"../secret", "campaigns/../../etc/passwd", "/etc/passwd", "C:/x", "A.png",
                "campaigns\\3\\a.png", "", ".hidden"}) {
            assertThrows(IllegalArgumentException.class, () -> storage.store(key, new byte[] {1}), key);
        }
        assertThrows(IllegalArgumentException.class, () -> storage.load("../x"));
        assertThrows(IllegalArgumentException.class, () -> storage.deleteAll("../"));
    }
}

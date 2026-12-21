package com.seanfulton.MythKeeper.common.storage;

import java.util.Optional;

import org.springframework.core.io.Resource;

/**
 * Where uploaded files live. Keys are made by the server (never from user input) and look
 * like "campaigns/3/maps/1f0c….png". The local-disk version is used today; an
 * S3-compatible one can replace it without changing callers.
 */
public interface StorageService {

    void store(String key, byte[] data);

    /** The file, or {@link com.seanfulton.MythKeeper.common.exception.NotFoundException}. */
    Resource load(String key);

    /** Deletes one file; a missing file is fine. */
    void delete(String key);

    /** Deletes every file whose key starts with the prefix (e.g. a whole campaign's folder). */
    void deleteAll(String prefix);

    /** Room on the disk. */
    record Space(long freeBytes, long totalBytes) {}

    /** Empty when it isn't known, or has no end. */
    default Optional<Space> space() {
        return Optional.empty();
    }
}

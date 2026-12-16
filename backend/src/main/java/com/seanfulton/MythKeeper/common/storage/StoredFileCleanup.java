package com.seanfulton.MythKeeper.common.storage;

/**
 * Files to delete once the database agrees. Publish it inside the transaction:
 * {@code afterCommit} files go when the transaction commits (a deleted map, a deleted
 * campaign's folder); {@code onRollback} files go if it rolls back (an upload whose
 * database row was never saved).
 */
public record StoredFileCleanup(String key, String prefix, boolean onRollback) {

    public static StoredFileCleanup afterCommit(String key) {
        return new StoredFileCleanup(key, null, false);
    }

    public static StoredFileCleanup folderAfterCommit(String prefix) {
        return new StoredFileCleanup(null, prefix, false);
    }

    public static StoredFileCleanup onRollback(String key) {
        return new StoredFileCleanup(key, null, true);
    }
}

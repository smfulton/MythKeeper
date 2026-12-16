package com.seanfulton.MythKeeper.common.storage;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import lombok.RequiredArgsConstructor;

/** Deletes files only after the database change they belong to is final. */
@Component
@RequiredArgsConstructor
public class StoredFileCleanupListener {

    private final StorageService storage;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void afterCommit(StoredFileCleanup cleanup) {
        if (!cleanup.onRollback()) {
            run(cleanup);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_ROLLBACK)
    public void afterRollback(StoredFileCleanup cleanup) {
        if (cleanup.onRollback()) {
            run(cleanup);
        }
    }

    private void run(StoredFileCleanup cleanup) {
        if (cleanup.key() != null) {
            storage.delete(cleanup.key());
        }
        if (cleanup.prefix() != null) {
            storage.deleteAll(cleanup.prefix());
        }
    }
}

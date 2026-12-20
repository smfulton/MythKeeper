package com.seanfulton.MythKeeper.notification.service;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import jakarta.annotation.PreDestroy;

import lombok.extern.slf4j.Slf4j;

/**
 * Makes notifications after the change they are about has been committed, one at a time and in order, each in
 * its own transaction. So a notification never holds up or undoes what someone did.
 */
@Slf4j
@Component
public class NotificationQueue {

    private static final int ATTEMPTS = 3;

    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> new Thread(task, "notifications"));

    private final TransactionTemplate transaction;

    NotificationQueue(PlatformTransactionManager transactionManager) {
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public void add(Runnable task) {
        worker.execute(() -> run(task));
    }

    /** Waits until everything added so far is done. */
    public void await() {
        try {
            worker.submit(() -> {}).get(30, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (Exception ex) {
            throw new IllegalStateException("Notifications are stuck", ex);
        }
    }

    /** Again if it fails: a member who left at that moment, say, is then no longer among those to tell. */
    private void run(Runnable task) {
        for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
            try {
                transaction.executeWithoutResult(status -> task.run());
                return;
            } catch (RuntimeException ex) {
                if (attempt == ATTEMPTS) {
                    log.error("Could not make a notification", ex);
                }
            }
        }
    }

    @PreDestroy
    void stop() throws InterruptedException {
        worker.shutdown();
        worker.awaitTermination(10, TimeUnit.SECONDS);
    }
}

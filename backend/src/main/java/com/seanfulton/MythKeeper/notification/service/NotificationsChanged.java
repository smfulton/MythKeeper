package com.seanfulton.MythKeeper.notification.service;

import java.util.Map;
import java.util.Set;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import lombok.RequiredArgsConstructor;

/** These users' lists changed. Their open pages are told just that, and load the list again. */
record NotificationsChanged(Set<String> usernames) {

    @Component
    @RequiredArgsConstructor
    static class Sender {

        private final SimpMessagingTemplate messaging;

        @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
        void send(NotificationsChanged changed) {
            for (String username : changed.usernames()) {
                messaging.convertAndSendToUser(username, "/queue/notifications", Map.of("type", "NOTIFICATIONS_CHANGED"));
            }
        }
    }
}

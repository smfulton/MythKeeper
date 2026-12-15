package com.seanfulton.MythKeeper.campaign.live.websocket;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;

import lombok.RequiredArgsConstructor;

/** Pushes live events once the transaction that created them has committed. */
@Component
@RequiredArgsConstructor
public class LiveBroadcaster {

    private final SimpMessagingTemplate messaging;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void deliver(LiveDelivery delivery) {
        if (delivery.toTable()) {
            messaging.convertAndSend("/topic/campaigns/" + delivery.event().campaignId() + "/live", delivery.event());
        } else {
            for (String username : delivery.usernames()) {
                messaging.convertAndSendToUser(username, "/queue/live", delivery.event());
            }
        }
    }
}

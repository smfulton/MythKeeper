package com.seanfulton.MythKeeper.campaign.live.websocket;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.screen.entity.TableScreen;
import com.seanfulton.MythKeeper.campaign.screen.service.ScreenView;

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
            toScreen(TableScreen.READER + delivery.event().campaignId(), delivery.event());
        } else {
            for (String username : delivery.usernames()) {
                if (TableScreen.isReader(username)) {
                    toScreen(username, delivery.event());
                    continue;
                }
                messaging.convertAndSendToUser(username, "/queue/live", delivery.event());
            }
        }
    }

    /** Goes nowhere when no table screen is connected. */
    private void toScreen(String reader, LiveEvent event) {
        ScreenView.of(event).ifPresent(seen -> messaging.convertAndSendToUser(reader, "/queue/live", seen));
    }
}

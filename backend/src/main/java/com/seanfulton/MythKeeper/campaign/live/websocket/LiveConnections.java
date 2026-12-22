package com.seanfulton.MythKeeper.campaign.live.websocket;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.simp.user.SimpSession;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.WebSocketHandlerDecorator;
import org.springframework.web.socket.handler.WebSocketHandlerDecoratorFactory;

import com.seanfulton.MythKeeper.auth.service.SignedOutEvent;
import com.seanfulton.MythKeeper.campaign.event.MemberRemovedEvent;
import com.seanfulton.MythKeeper.campaign.screen.service.ScreenClosedEvent;

import lombok.extern.slf4j.Slf4j;

/**
 * Keeps the open WebSocket connections, so the server can close a user's when they lose access.
 * Membership is checked when someone subscribes; without this, a member removed from a campaign
 * would keep hearing its table until they reloaded. Their page reconnects at once, and the
 * campaign's topic is then refused.
 */
@Slf4j
@Component
public class LiveConnections implements WebSocketHandlerDecoratorFactory {

    /** Reason given to the client; anything but "normal" makes the STOMP client reconnect. */
    static final CloseStatus ACCESS_CHANGED = CloseStatus.POLICY_VIOLATION.withReason("Campaign access changed");

    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();

    // Looked up lazily: the registry is built by the same WebSocket configuration that uses this.
    private final ObjectProvider<SimpUserRegistry> users;

    public LiveConnections(ObjectProvider<SimpUserRegistry> users) {
        this.users = users;
    }

    @Override
    public WebSocketHandler decorate(WebSocketHandler handler) {
        return new WebSocketHandlerDecorator(handler) {
            @Override
            public void afterConnectionEstablished(WebSocketSession session) throws Exception {
                sessions.put(session.getId(), session);
                super.afterConnectionEstablished(session);
            }

            @Override
            public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
                sessions.remove(session.getId());
                super.afterConnectionClosed(session, status);
            }
        };
    }

    /** After the removal commits, drop the removed member's connections. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMemberRemoved(MemberRemovedEvent event) {
        closeFor(event.username());
    }

    /** A sign-in ended: drop all the user's connections. Devices still signed in reconnect at once; the rest are refused. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onSignedOut(SignedOutEvent event) {
        closeFor(event.username());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onScreenClosed(ScreenClosedEvent event) {
        closeFor(event.reader());
    }

    /** How many connections this reader has open. */
    public int count(String username) {
        SimpUserRegistry registry = users.getIfAvailable();
        SimpUser user = registry == null ? null : registry.getUser(username);
        return user == null ? 0 : user.getSessions().size();
    }

    /** Closes every open connection of the user; returns how many. */
    public int closeFor(String username) {
        SimpUserRegistry registry = users.getIfAvailable();
        SimpUser user = registry == null ? null : registry.getUser(username);
        if (user == null) {
            return 0;
        }
        int closed = 0;
        for (SimpSession simpSession : user.getSessions()) {
            // The STOMP session id is the WebSocket session's id.
            WebSocketSession session = sessions.get(simpSession.getId());
            if (session != null && session.isOpen()) {
                try {
                    session.close(ACCESS_CHANGED);
                    closed++;
                } catch (IOException ex) {
                    log.warn("Could not close live connection {} of {}", session.getId(), username, ex);
                }
            }
        }
        return closed;
    }
}

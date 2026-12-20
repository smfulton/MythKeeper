package com.seanfulton.MythKeeper.campaign.live.websocket;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

import lombok.RequiredArgsConstructor;

/**
 * STOMP over a plain WebSocket at /ws. Clients only listen: messages are posted over
 * REST (so the normal auth, validation and errors apply) and pushed out from here.
 *   /topic/campaigns/{id}/live → events for the whole table
 *   /user/queue/live           → GM-only and private events for one user
 *   /user/queue/notifications  → "your notifications changed", for the bell on every page
 */
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class LiveWebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final LiveStompInterceptor interceptor;

    private final LiveConnections connections;

    @Value("${app.cors.allowed-origins:http://localhost:5173}")
    private List<String> allowedOrigins;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOrigins(allowedOrigins.toArray(String[]::new));
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic", "/queue");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
        registration.addDecoratorFactory(connections);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(interceptor);
    }
}

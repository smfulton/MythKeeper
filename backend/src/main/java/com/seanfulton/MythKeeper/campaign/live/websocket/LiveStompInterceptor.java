package com.seanfulton.MythKeeper.campaign.live.websocket;

import java.security.Principal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.auth.service.RefreshTokenService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.screen.entity.TableScreen;
import com.seanfulton.MythKeeper.campaign.screen.repository.TableScreenRepository;
import com.seanfulton.MythKeeper.campaign.screen.service.ScreenCode;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.common.publicid.PublicIdResolver;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Guards the WebSocket:
 *   CONNECT   needs "Authorization: Bearer <jwt>" for an enabled user who is still signed in,
 *             or "Authorization: Screen <code>" for a table screen, which may only listen to its own queue
 *   SUBSCRIBE only to a campaign topic the user is a member of, or one of their own queues
 *   SEND      is refused (messages are posted over REST)
 */
@Component
@RequiredArgsConstructor
public class LiveStompInterceptor implements ChannelInterceptor {

    static final Pattern CAMPAIGN_TOPIC = Pattern.compile("^/topic/campaigns/([^/]+)/live$");

    static final Set<String> OWN_QUEUES = Set.of("/user/queue/live", "/user/queue/notifications");

    private final JwtService jwtService;

    private final RefreshTokenService refreshTokens;

    private final UserRepository userRepository;

    private final CampaignService campaignService;

    private final PublicIdResolver publicIds;

    private final TableScreenRepository screens;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        switch (accessor.getCommand()) {
            case CONNECT -> accessor.setUser(authenticate(accessor.getFirstNativeHeader("Authorization")));
            case SUBSCRIBE -> authorizeSubscription(accessor.getUser(), accessor.getDestination());
            case SEND -> throw new MessageDeliveryException("Post live messages over the REST API");
            default -> { }
        }
        return message;
    }

    private Principal authenticate(String header) {
        if (ScreenCode.isIn(header)) {
            TableScreen screen = screens.findByCode(ScreenCode.from(header))
                    .orElseThrow(() -> new MessageDeliveryException("Unknown screen"));
            return new UsernamePasswordAuthenticationToken(TableScreen.readerOf(screen.getCampaign()), null, List.of());
        }
        if (header == null || !header.startsWith("Bearer ")) {
            throw new MessageDeliveryException("Missing bearer token");
        }
        String token = header.substring("Bearer ".length());
        if (!jwtService.isTokenValid(token)) {
            throw new MessageDeliveryException("Invalid or expired token");
        }
        String username = jwtService.extractUsername(token);
        UUID signIn = jwtService.extractSignIn(token);
        if (signIn != null && !refreshTokens.isLive(signIn)) {
            throw new MessageDeliveryException("Signed out");
        }
        User user = userRepository.findByUsername(username)
                .filter(User::isEnabled)
                .orElseThrow(() -> new MessageDeliveryException("Unknown or disabled user"));

        return new UsernamePasswordAuthenticationToken(
                user.getUsername(), null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
    }

    private void authorizeSubscription(Principal principal, String destination) {
        if (principal == null) {
            throw new MessageDeliveryException("Not connected");
        }
        if (TableScreen.isReader(principal.getName())) {
            if (!"/user/queue/live".equals(destination)) {
                throw new MessageDeliveryException("Not for a table screen");
            }
            return;
        }
        if (destination != null && OWN_QUEUES.contains(destination)) {
            return;
        }

        Matcher matcher = destination == null ? null : CAMPAIGN_TOPIC.matcher(destination);
        if (matcher == null || !matcher.matches()) {
            throw new MessageDeliveryException("Unknown destination: " + destination);
        }

        User user = userRepository.findByUsername(principal.getName())
                .orElseThrow(() -> new MessageDeliveryException("Unknown user"));
        try {
            // Throws when the campaign doesn't exist or the user isn't a member.
            campaignService.getAccess(publicIds.resolve(Campaign.class, matcher.group(1)), user);
        } catch (RuntimeException ex) {
            throw new MessageDeliveryException("Campaign not found");
        }
    }
}

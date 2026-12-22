package com.seanfulton.MythKeeper.campaign.live;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.security.Principal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.live.websocket.LiveStompInterceptor;
import com.seanfulton.MythKeeper.campaign.screen.entity.TableScreen;
import com.seanfulton.MythKeeper.campaign.screen.repository.TableScreenRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.common.exception.CampaignNotFoundException;
import com.seanfulton.MythKeeper.common.publicid.PublicIdResolver;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class LiveStompInterceptorTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CampaignService campaignService;

    @Mock
    private PublicIdResolver publicIds;

    @Mock
    private TableScreenRepository screens;

    @InjectMocks
    private LiveStompInterceptor interceptor;

    private User pip;

    private final Principal pipPrincipal = new UsernamePasswordAuthenticationToken("pip", null);

    @BeforeEach
    void setUp() {
        pip = new User();
        pip.setUsername("pip");
        pip.setEnabled(true);
    }

    @Test
    void connect_withValidToken_setsTheUser() {
        when(jwtService.isTokenValid("good")).thenReturn(true);
        when(jwtService.extractUsername("good")).thenReturn("pip");
        when(userRepository.findByUsername("pip")).thenReturn(Optional.of(pip));

        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setNativeHeader("Authorization", "Bearer good");
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        interceptor.preSend(message, null);

        assertEquals("pip", accessor.getUser().getName());
    }

    @Test
    void connect_withoutOrWithBadToken_isRefused() {
        assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(frame(StompCommand.CONNECT, null, null), null));

        when(jwtService.isTokenValid("bad")).thenReturn(false);
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setNativeHeader("Authorization", "Bearer bad");
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
        assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(message, null));
    }

    @Test
    void connect_forDisabledUser_isRefused() {
        pip.setEnabled(false);
        when(jwtService.isTokenValid("good")).thenReturn(true);
        when(jwtService.extractUsername("good")).thenReturn("pip");
        when(userRepository.findByUsername("pip")).thenReturn(Optional.of(pip));

        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setNativeHeader("Authorization", "Bearer good");
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(message, null));
    }

    @Test
    void subscribe_toOwnQueue_isAllowed() {
        interceptor.preSend(frame(StompCommand.SUBSCRIBE, pipPrincipal, "/user/queue/live"), null);
    }

    @Test
    void subscribe_toCampaignTopic_needsMembership() {
        when(userRepository.findByUsername("pip")).thenReturn(Optional.of(pip));
        when(publicIds.resolve(Campaign.class, "mine")).thenReturn(3L);
        when(publicIds.resolve(Campaign.class, "theirs")).thenReturn(4L);
        interceptor.preSend(frame(StompCommand.SUBSCRIBE, pipPrincipal, "/topic/campaigns/mine/live"), null);

        when(campaignService.getAccess(eq(4L), any())).thenThrow(new CampaignNotFoundException());
        assertThrows(MessageDeliveryException.class,
                () -> interceptor.preSend(frame(StompCommand.SUBSCRIBE, pipPrincipal, "/topic/campaigns/theirs/live"), null));
    }

    @Test
    void subscribe_toAnythingElse_orWithoutConnecting_isRefused() {
        assertThrows(MessageDeliveryException.class,
                () -> interceptor.preSend(frame(StompCommand.SUBSCRIBE, pipPrincipal, "/topic/everything"), null));
        assertThrows(MessageDeliveryException.class,
                () -> interceptor.preSend(frame(StompCommand.SUBSCRIBE, pipPrincipal, "/user/gwen/queue/live"), null));
        assertThrows(MessageDeliveryException.class,
                () -> interceptor.preSend(frame(StompCommand.SUBSCRIBE, null, "/user/queue/live"), null));
    }

    @Test
    void aScreen_connectsWithItsCode_andHearsOnlyItsOwnQueue() {
        Campaign campaign = new Campaign();
        campaign.setPublicId("mine");
        TableScreen screen = new TableScreen();
        screen.setCampaign(campaign);
        when(screens.findByCode("right")).thenReturn(Optional.of(screen));
        when(screens.findByCode("wrong")).thenReturn(Optional.empty());

        StompHeaderAccessor accessor = connect("Screen right");
        interceptor.preSend(MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders()), null);
        Principal reader = accessor.getUser();
        assertEquals(TableScreen.readerOf(campaign), reader.getName());
        StompHeaderAccessor wrong = connect("Screen wrong");
        assertThrows(MessageDeliveryException.class,
                () -> interceptor.preSend(MessageBuilder.createMessage(new byte[0], wrong.getMessageHeaders()), null));

        interceptor.preSend(frame(StompCommand.SUBSCRIBE, reader, "/user/queue/live"), null);
        for (String other : java.util.List.of("/topic/campaigns/mine/live", "/user/queue/notifications")) {
            assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(frame(StompCommand.SUBSCRIBE, reader, other), null));
        }
    }

    private static StompHeaderAccessor connect(String authorization) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setNativeHeader("Authorization", authorization);
        accessor.setLeaveMutable(true);
        return accessor;
    }

    @Test
    void send_isRefused() {
        assertThrows(MessageDeliveryException.class,
                () -> interceptor.preSend(frame(StompCommand.SEND, pipPrincipal, "/app/anything"), null));
    }

    private static Message<byte[]> frame(StompCommand command, Principal user, String destination) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setUser(user);
        if (destination != null) {
            accessor.setDestination(destination);
        }
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}

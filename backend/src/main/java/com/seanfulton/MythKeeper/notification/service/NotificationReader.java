package com.seanfulton.MythKeeper.notification.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.handout.entity.Handout;
import com.seanfulton.MythKeeper.campaign.handout.repository.HandoutRepository;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveMessage;
import com.seanfulton.MythKeeper.campaign.live.repository.LiveMessageRepository;
import com.seanfulton.MythKeeper.campaign.map.token.service.CombatService;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.schedule.entity.SchedulePoll;
import com.seanfulton.MythKeeper.campaign.schedule.entity.ScheduledSession;
import com.seanfulton.MythKeeper.campaign.schedule.repository.SchedulePollRepository;
import com.seanfulton.MythKeeper.campaign.schedule.repository.ScheduledSessionRepository;
import com.seanfulton.MythKeeper.notification.dto.NotificationResponse;
import com.seanfulton.MythKeeper.notification.entity.Notification;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Turns notifications into what they say. Everything is read from the thing itself, at this moment, and only
 * if the reader may see it now: a handout that was taken back, a chat whose session was hidden or a turn that is over
 * makes no notification, in the app or by email. Every kind has to prove its right to be shown here.
 */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationReader {

    static final int MAX_TEXT = 200;

    private final CampaignMemberRepository members;

    private final ScheduledSessionRepository sessions;

    private final SchedulePollRepository polls;

    private final HandoutRepository handouts;

    private final LiveMessageRepository messages;

    private final UserRepository users;

    private final CombatService combat;

    private final Clock clock;

    /** The ones this user may see now, in the same order. */
    public Map<Notification, NotificationResponse> read(User reader, List<Notification> notifications) {
        Map<Notification, NotificationResponse> result = new LinkedHashMap<>();
        if (notifications.isEmpty()) {
            return result;
        }
        Map<Long, CampaignRole> roles = members.findMembershipsForUser(reader).stream()
                .collect(Collectors.toMap(member -> member.getId().getCampaignId(), CampaignMember::getRole));
        About about = new About(
                load(notifications, Notification::getScheduledSessionId, sessions::findAllById, ScheduledSession::getId),
                load(notifications, Notification::getSchedulePollId, polls::findAllById, SchedulePoll::getId),
                load(notifications, Notification::getHandoutId, handouts::findWithReadersByIdIn, Handout::getId),
                load(notifications, Notification::getLiveMessageId, messages::findWithLogByIdIn, LiveMessage::getId),
                load(notifications, Notification::getMemberId, users::findAllById, User::getId));
        for (Notification notification : notifications) {
            CampaignRole role = roles.get(notification.getCampaign().getId());
            if (role != null) {
                describe(notification, reader, role, about).ifPresent(response -> result.put(notification, response));
            }
        }
        return result;
    }

    private Optional<NotificationResponse> describe(Notification notification, User reader, CampaignRole role, About about) {
        return switch (notification.getKind()) {
            case SESSION_REMINDER, SESSION_PLANNED, SESSION_MOVED ->
                    Optional.ofNullable(about.sessions().get(notification.getScheduledSessionId()))
                            // The schedule doesn't know it any more once it is over.
                            .filter(session -> session.getEndsAt().isAfter(clock.instant()))
                            .map(session -> response(notification, session.getTitle(), session.getStartsAt(), null, null, null));
            case SESSION_CANCELLED -> Optional.of(response(
                    notification, notification.getCancelledTitle(), notification.getCancelledStartsAt(), null, null, null));
            case POLL_OPENED -> Optional.ofNullable(about.polls().get(notification.getSchedulePollId()))
                    .map(poll -> response(notification, poll.getTitle(), null, null, null, null));
            case HANDOUT_SHOWN -> Optional.ofNullable(about.handouts().get(notification.getHandoutId()))
                    .filter(handout -> Visibility.isGameMaster(role) || handout.shownTo(reader).isPresent())
                    .map(handout -> response(notification, handout.getTitle(), null, null, null, null));
            case MENTIONED, WHISPERED -> Optional.ofNullable(about.messages().get(notification.getLiveMessageId()))
                    .filter(message -> mayRead(message, reader, role))
                    .map(message -> response(notification, null, null, writer(message), excerpt(message.getText()),
                            message.getLiveSession().getEndedAt() == null ? null : message.getLiveSession().getGameSession().getPublicId()));
            case YOUR_TURN -> combat.playersTurn(notification.getMapId())
                    .filter(turn -> turn.tokenId().equals(notification.getTokenId()) && turn.player().getId().equals(reader.getId()))
                    .map(turn -> response(notification, turn.characterName(), null, null, null, null));
            case MEMBER_JOINED -> Optional.ofNullable(about.members().get(notification.getMemberId()))
                    .filter(member -> Visibility.isGameMaster(role))
                    .map(member -> response(notification, null, null, name(member), null, null));
        };
    }

    /** As in the chat itself, also once it is part of the session log: a GM-only entry is missing for players. */
    static boolean mayRead(LiveMessage message, User reader, CampaignRole role) {
        boolean inAudience = switch (message.getAudience()) {
            case TABLE -> true;
            case GM -> Visibility.isGameMaster(role);
            case WHISPER -> message.getRecipient() != null && message.getRecipient().getId().equals(reader.getId());
            case AUTHOR -> false;
        };
        return inAudience && (message.getLiveSession().getEndedAt() == null
                || message.getLiveSession().getGameSession().getVisibility().isVisibleTo(role));
    }

    private static String writer(LiveMessage message) {
        return message.getSpeakerName() != null ? message.getSpeakerName()
                : message.getAuthor() == null ? null : name(message.getAuthor());
    }

    static String name(User user) {
        return user.getDisplayName() != null ? user.getDisplayName() : user.getUsername();
    }

    private static String excerpt(String text) {
        if (text == null || text.codePointCount(0, text.length()) <= MAX_TEXT) {
            return text;
        }
        return text.substring(0, text.offsetByCodePoints(0, MAX_TEXT)).stripTrailing() + "\u2026";
    }

    private static NotificationResponse response(
            Notification notification, String title, Instant startsAt, String who, String text, String sessionId) {
        return new NotificationResponse(
                notification.getPublicId(), notification.getKind(),
                notification.getCampaign().getPublicId(), notification.getCampaign().getName(),
                notification.getCreatedAt(), notification.getReadAt() != null,
                title, startsAt, who, text, sessionId);
    }

    private static <T> Map<Long, T> load(List<Notification> notifications, Function<Notification, Long> reference,
            Function<Collection<Long>, List<T>> find, Function<T, Long> id) {
        List<Long> ids = notifications.stream().map(reference).filter(Objects::nonNull).distinct().toList();
        return ids.isEmpty() ? Map.of() : find.apply(ids).stream().collect(Collectors.toMap(id, Function.identity()));
    }

    private record About(
            Map<Long, ScheduledSession> sessions, Map<Long, SchedulePoll> polls, Map<Long, Handout> handouts,
            Map<Long, LiveMessage> messages, Map<Long, User> members) {}
}

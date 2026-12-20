package com.seanfulton.MythKeeper.notification.service;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.mail.Mailer;
import com.seanfulton.MythKeeper.notification.dto.NotificationListResponse;
import com.seanfulton.MythKeeper.notification.dto.NotificationResponse;
import com.seanfulton.MythKeeper.notification.dto.NotificationSettingsResponse;
import com.seanfulton.MythKeeper.notification.entity.NotificationCategory;
import com.seanfulton.MythKeeper.notification.entity.NotificationLevel;
import com.seanfulton.MythKeeper.notification.repository.NotificationPreferences;
import com.seanfulton.MythKeeper.notification.repository.NotificationRepository;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/** The signed-in user's own notifications and what they want to hear about. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationService {

    private final NotificationRepository repository;

    private final NotificationReader reader;

    private final NotificationPreferences preferences;

    private final Mailer mailer;

    private final ApplicationEventPublisher events;

    private final Clock clock;

    public NotificationListResponse list(User user) {
        List<NotificationResponse> visible = List.copyOf(reader.read(user, repository.findTop100ByUserOrderByIdDesc(user)).values());
        return new NotificationListResponse((int) visible.stream().filter(one -> !one.read()).count(), visible);
    }

    /** Ids that aren't the user's own are ignored, whoever's they are. */
    @Transactional
    public NotificationListResponse markRead(Set<String> ids, User user) {
        if (!ids.isEmpty() && repository.markRead(user, ids, clock.instant()) > 0) {
            events.publishEvent(new NotificationsChanged(Set.of(user.getUsername())));
        }
        return list(user);
    }

    public NotificationSettingsResponse settings(User user) {
        return new NotificationSettingsResponse(
                mailer.isEnabled(), user.getEmail(), user.getEmailConfirmedAt() != null, preferences.of(user.getId()));
    }

    @Transactional
    public NotificationSettingsResponse change(Map<NotificationCategory, NotificationLevel> levels, User user) {
        if (levels.containsValue(NotificationLevel.EMAIL) && user.getEmailConfirmedAt() == null) {
            throw new ConflictException("Confirm your email address first");
        }
        levels.forEach((category, level) -> preferences.set(user.getId(), category, level));
        return settings(user);
    }
}

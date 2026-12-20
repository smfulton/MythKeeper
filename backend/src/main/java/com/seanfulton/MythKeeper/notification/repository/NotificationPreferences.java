package com.seanfulton.MythKeeper.notification.repository;

import java.util.EnumMap;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.seanfulton.MythKeeper.notification.entity.NotificationCategory;
import com.seanfulton.MythKeeper.notification.entity.NotificationLevel;

import lombok.RequiredArgsConstructor;

/** What each person wants to hear about. Only what they changed is stored. */
@Repository
@RequiredArgsConstructor
public class NotificationPreferences {

    public static final NotificationLevel DEFAULT = NotificationLevel.APP;

    private final JdbcTemplate jdbc;

    /** Every category, with the default where nothing was chosen. */
    public Map<NotificationCategory, NotificationLevel> of(Long userId) {
        Map<NotificationCategory, NotificationLevel> levels = new EnumMap<>(NotificationCategory.class);
        for (NotificationCategory category : NotificationCategory.values()) {
            levels.put(category, DEFAULT);
        }
        jdbc.query("select category, level from notification_preference where user_id = ?",
                row -> {
                    levels.put(NotificationCategory.valueOf(row.getString(1)), NotificationLevel.valueOf(row.getString(2)));
                }, userId);
        return levels;
    }

    public void set(Long userId, NotificationCategory category, NotificationLevel level) {
        jdbc.update("""
                insert into notification_preference (user_id, category, level) values (?, ?, ?)
                on conflict (user_id, category) do update set level = excluded.level
                """, userId, category.name(), level.name());
    }
}

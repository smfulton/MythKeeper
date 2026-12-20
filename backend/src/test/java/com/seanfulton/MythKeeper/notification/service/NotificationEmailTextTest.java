package com.seanfulton.MythKeeper.notification.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.seanfulton.MythKeeper.notification.dto.NotificationResponse;
import com.seanfulton.MythKeeper.notification.entity.NotificationKind;

class NotificationEmailTextTest {

    private final NotificationEmailText texts = new NotificationEmailText("https://table.example/");

    @Test
    void times_areInTheReadersZone_alsoAfterTheClocksChange() {
        assertEquals("Thursday, December 24, 2026 at 7:00 PM (America/New York time)",
                NotificationEmailText.when(Instant.parse("2026-12-25T00:00:00Z"), "America/New_York"));
        assertEquals("Wednesday, July 1, 2026 at 8:00 PM (America/New York time)",
                NotificationEmailText.when(Instant.parse("2026-07-02T00:00:00Z"), "America/New_York"));
        assertEquals("Friday, December 25, 2026 at 12:00 AM UTC",
                NotificationEmailText.when(Instant.parse("2026-12-25T00:00:00Z"), null));
    }

    @Test
    void everyKind_hasASubjectAndALink_andNoneGivesAwayAHandoutOrChatLine() {
        for (NotificationKind kind : NotificationKind.values()) {
            NotificationEmailText.Content email = texts.of(List.of(new NotificationResponse(
                    "n", kind, "abc", "The Hollow King", Instant.EPOCH, false, "TITLE", Instant.EPOCH, "Ann", "SECRET", null)), null);
            assertTrue(email.subject().startsWith("The Hollow King: "), email.subject());
            assertTrue(email.text().contains("https://table.example/c/abc"), email.text());
            assertFalse(email.text().contains("SECRET"), email.text());
            assertFalse(kind == NotificationKind.HANDOUT_SHOWN && email.text().contains("TITLE"), email.text());
        }
    }
}

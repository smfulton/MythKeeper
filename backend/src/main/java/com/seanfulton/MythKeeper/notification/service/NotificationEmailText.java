package com.seanfulton.MythKeeper.notification.service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import com.seanfulton.MythKeeper.notification.dto.NotificationResponse;
import com.seanfulton.MythKeeper.notification.entity.NotificationKind;

/**
 * What an email says. An email can't be taken back, so it leaves out what a GM could still take back: not the
 * title of a handout and not a word of the chat, only that there is something to read in the app.
 */
final class NotificationEmailText {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy 'at' h:mm a", Locale.US);

    private final String frontendUrl;

    NotificationEmailText(String frontendUrl) {
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    record Content(String subject, String text) {}

    /** {@code timeZone}: the reader's, or null if it isn't known. */
    Content of(List<NotificationResponse> notifications, String timeZone) {
        StringBuilder text = new StringBuilder();
        for (NotificationResponse notification : notifications) {
            text.append(notification.campaignName()).append("\n")
                    .append(line(notification, timeZone)).append("\n")
                    .append(link(notification)).append("\n\n");
        }
        text.append("--\nYou get this because you asked MythKeeper for email. Choose what you get, or turn it off:\n")
                .append(frontendUrl).append("/settings\n");
        NotificationResponse first = notifications.getFirst();
        String subject = notifications.size() == 1
                ? first.campaignName() + ": " + subject(first.kind())
                : notifications.size() + " notifications from MythKeeper";
        return new Content(subject, text.toString());
    }

    private static String subject(NotificationKind kind) {
        return switch (kind) {
            case SESSION_REMINDER -> "your session is coming up";
            case SESSION_PLANNED -> "a session is planned";
            case SESSION_MOVED -> "a session has a new date";
            case SESSION_CANCELLED -> "a session is cancelled";
            case POLL_OPENED -> "which date suits you?";
            case HANDOUT_SHOWN -> "a new handout for you";
            case MENTIONED -> "you were mentioned";
            case WHISPERED -> "someone whispered to you";
            case YOUR_TURN -> "it's your turn";
            case MEMBER_JOINED -> "someone joined";
        };
    }

    private static String line(NotificationResponse about, String timeZone) {
        return switch (about.kind()) {
            case SESSION_REMINDER -> "Coming up: " + about.title() + ", " + when(about.startsAt(), timeZone) + ".";
            case SESSION_PLANNED -> "Planned: " + about.title() + ", " + when(about.startsAt(), timeZone) + ". Can you make it?";
            case SESSION_MOVED -> "New date for " + about.title() + ": " + when(about.startsAt(), timeZone) + ". Please answer again.";
            case SESSION_CANCELLED -> "Cancelled: " + about.title() + ", which was planned for " + when(about.startsAt(), timeZone) + ".";
            case POLL_OPENED -> "Your GM asks which dates suit you for " + about.title() + ".";
            case HANDOUT_SHOWN -> "Your GM gave you a handout.";
            case MENTIONED -> about.who() + " mentioned you in the chat.";
            case WHISPERED -> about.who() + " whispered to you.";
            case YOUR_TURN -> "It is " + about.title() + "'s turn.";
            case MEMBER_JOINED -> about.who() + " joined with an invite code.";
        };
    }

    private String link(NotificationResponse about) {
        String campaign = frontendUrl + "/c/" + about.campaignId();
        return switch (about.kind()) {
            // The page corrects the name in the link.
            case YOUR_TURN -> campaign + "/campaign/live";
            case MENTIONED, WHISPERED -> about.sessionId() == null
                    ? campaign + "/campaign/live"
                    : campaign + "/campaign/sessions/" + about.sessionId();
            default -> campaign;
        };
    }

    /** "Thursday, December 24, 2026 at 7:00 PM (America/New York time)". */
    static String when(Instant instant, String timeZone) {
        ZoneId zone = timeZone == null ? ZoneOffset.UTC : ZoneId.of(timeZone);
        return WHEN.withZone(zone).format(instant) + (timeZone == null ? " UTC" : " (" + timeZone.replace('_', ' ') + " time)");
    }
}

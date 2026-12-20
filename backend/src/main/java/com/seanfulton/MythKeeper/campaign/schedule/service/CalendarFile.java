package com.seanfulton.MythKeeper.campaign.schedule.service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

import com.seanfulton.MythKeeper.campaign.schedule.entity.ScheduledSession;

/**
 * A planned session as an iCalendar file (RFC 5545). Times are in UTC, which every calendar shows in its
 * owner's time zone. The UID stays the same, so adding the file again after a change updates the event.
 */
final class CalendarFile {

    private static final DateTimeFormatter UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    /** In bytes, without the line break. */
    private static final int MAX_LINE = 75;

    private CalendarFile() {}

    static String of(ScheduledSession session, String campaignName, Instant now) {
        StringBuilder file = new StringBuilder();
        line(file, "BEGIN:VCALENDAR");
        line(file, "VERSION:2.0");
        line(file, "PRODID:-//MythKeeper//Schedule//EN");
        line(file, "CALSCALE:GREGORIAN");
        line(file, "METHOD:PUBLISH");
        line(file, "BEGIN:VEVENT");
        line(file, "UID:" + session.getPublicId() + "@mythkeeper");
        line(file, "SEQUENCE:" + session.getRevision());
        line(file, "DTSTAMP:" + UTC.format(now));
        line(file, "DTSTART:" + UTC.format(session.getStartsAt()));
        line(file, "DTEND:" + UTC.format(session.getEndsAt()));
        line(file, "SUMMARY:" + text(campaignName + ": " + session.getTitle()));
        if (session.getPlace() != null) {
            line(file, "LOCATION:" + text(session.getPlace()));
        }
        if (session.getNotes() != null) {
            line(file, "DESCRIPTION:" + text(session.getNotes()));
        }
        line(file, "END:VEVENT");
        line(file, "END:VCALENDAR");
        return file.toString();
    }

    /** Escaped, so that nothing someone typed can end the line and add one of its own. */
    private static String text(String value) {
        return value.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,")
                .replaceAll("\\R", "\\\\n")
                .replaceAll("\\p{Cntrl}", " ");
    }

    /** Long lines go on in the next one after a space; never in the middle of a character. */
    private static void line(StringBuilder file, String line) {
        int bytes = 0;
        for (int i = 0; i < line.length(); ) {
            String character = Character.toString(line.codePointAt(i));
            int size = character.getBytes(StandardCharsets.UTF_8).length;
            if (bytes + size > MAX_LINE) {
                file.append("\r\n ");
                bytes = 1;
            }
            file.append(character);
            bytes += size;
            i += character.length();
        }
        file.append("\r\n");
    }
}

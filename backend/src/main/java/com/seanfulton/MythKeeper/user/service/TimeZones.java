package com.seanfulton.MythKeeper.user.service;

import java.time.ZoneId;

/** IANA names such as "America/New_York", as browsers give them. */
final class TimeZones {

    private TimeZones() {}

    static boolean isKnown(String zone) {
        return zone != null && ZoneId.getAvailableZoneIds().contains(zone);
    }
}

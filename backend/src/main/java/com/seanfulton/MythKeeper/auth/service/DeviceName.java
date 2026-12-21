package com.seanfulton.MythKeeper.auth.service;

/**
 * A short name for a device from its browser's User-Agent header, like "Firefox on Windows": enough to
 * recognise it in the list of signed-in devices. The header itself, which says a lot more, isn't kept.
 */
final class DeviceName {

    private DeviceName() {}

    /** {what to look for, what to call it}: the first match wins, as most browsers also claim to be others. */
    private static final String[][] BROWSERS = {
            {"Edg", "Edge"}, {"OPR/", "Opera"}, {"SamsungBrowser", "Samsung Internet"},
            {"Firefox/", "Firefox"}, {"FxiOS", "Firefox"}, {"CriOS", "Chrome"}, {"Chrome/", "Chrome"},
            {"Safari/", "Safari"}
    };

    private static final String[][] SYSTEMS = {
            {"iPhone", "iPhone"}, {"iPad", "iPad"}, {"Android", "Android"}, {"Windows", "Windows"},
            {"CrOS", "ChromeOS"}, {"Macintosh", "Mac"}, {"Linux", "Linux"}
    };

    /** Null when neither the browser nor the system is one we know. */
    static String from(String userAgent) {
        if (userAgent == null) {
            return null;
        }
        String browser = first(BROWSERS, userAgent);
        String system = first(SYSTEMS, userAgent);
        if (browser == null) {
            return system;
        }
        return system == null ? browser : browser + " on " + system;
    }

    private static String first(String[][] names, String userAgent) {
        for (String[] name : names) {
            if (userAgent.contains(name[0])) {
                return name[1];
            }
        }
        return null;
    }
}

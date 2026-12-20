package com.seanfulton.MythKeeper.notification.service;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Finds whom a chat line mentions: @username, @Display Name, @Character or just the first word of a name, in
 * any case, with or without quotes around it. "@gm" and "@dm" mean the GMs. Unlike a whisper, a name that fits
 * several people reaches all of them, and one that fits nobody is just text.
 */
final class Mentions {

    private static final int MIN_FIRST_WORD = 2;

    private Mentions() {}

    /** Someone who may read the line, and what they are called: username, display name, characters. */
    record Person(Long userId, boolean gm, Collection<String> names) {}

    static Set<Long> in(String text, List<Person> readers) {
        Set<Long> found = new LinkedHashSet<>();
        for (int at = text.indexOf('@'); at >= 0; at = text.indexOf('@', at + 1)) {
            // Not inside a word, such as an email address.
            if (at > 0 && isWordPart(text.codePointBefore(at))) {
                continue;
            }
            int start = at + 1 < text.length() && text.charAt(at + 1) == '"' ? at + 2 : at + 1;
            found.addAll(at(text, start, readers));
        }
        return found;
    }

    /** The longest name that stands here wins, and a whole name before a first word of the same length. */
    private static Set<Long> at(String text, int start, List<Person> readers) {
        if (stands("gm", text, start) || stands("dm", text, start)) {
            return collect(readers, Person::gm);
        }
        int best = 0;
        Set<Long> found = new LinkedHashSet<>();
        for (Person person : readers) {
            for (String name : person.names()) {
                String whole = name.strip();
                String first = whole.split("\\s+")[0];
                int score = stands(whole, text, start) ? whole.length() * 2 + 1
                        : first.length() >= MIN_FIRST_WORD && stands(first, text, start) ? first.length() * 2
                        : 0;
                if (score > best) {
                    best = score;
                    found.clear();
                }
                if (score > 0 && score == best) {
                    found.add(person.userId());
                }
            }
        }
        return found;
    }

    private static Set<Long> collect(List<Person> people, Predicate<Person> wanted) {
        Set<Long> ids = new LinkedHashSet<>();
        people.stream().filter(wanted).forEach(person -> ids.add(person.userId()));
        return ids;
    }

    private static boolean stands(String name, String text, int start) {
        int end = start + name.length();
        return !name.isEmpty()
                && text.regionMatches(true, start, name, 0, name.length())
                && (end >= text.length() || !isWordPart(text.codePointAt(end)));
    }

    private static boolean isWordPart(int codePoint) {
        return Character.isLetterOrDigit(codePoint) || codePoint == '_';
    }
}

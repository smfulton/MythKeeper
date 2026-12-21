package com.seanfulton.MythKeeper.monitoring;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One kind of error, as it is stored: without anything a person wrote. Exception messages can quote it (a
 * constraint names the value, a parser the text), so of the server's own only types and places in the code are kept;
 * the message is in the server's log.
 */
record ErrorReport(String source, String place, String title, String detail, String fingerprint) {

    static final String SERVER = "SERVER";
    static final String BROWSER = "BROWSER";

    private static final String OWN_CODE = "com.seanfulton.MythKeeper.";
    private static final int MAX_CAUSES = 5;
    private static final int MAX_DETAIL = 6000;

    private static final Pattern PAGE = Pattern.compile("[a-z/…-]{1,100}");
    private static final Pattern TYPE = Pattern.compile("[A-Za-z]{1,60}");
    private static final Pattern QUOTED = Pattern.compile("\"[^\"]*\"|'[^']*'|`[^`]*`|“[^”]*”");
    private static final Pattern CODE_NAME = Pattern.compile(".[\\w$.]{1,60}.");
    /** "at name (file:line:column)" in Chrome, "name@file:line:column" in Firefox and Safari. */
    private static final Pattern FRAME = Pattern.compile("\\s*(at [\\w$.<>\\[\\] ]{0,120}\\(?|[\\w$.<>/]{0,120}@)[^\\s()]{1,300}:\\d+:\\d+\\)?\\s*");
    private static final Pattern ORIGIN = Pattern.compile("https?://[^/\\s]+");
    private static final Pattern QUERY = Pattern.compile("\\?[^:\\s)]*");

    static ErrorReport ofServer(Throwable error, String place) {
        StringBuilder detail = new StringBuilder();
        Throwable root = error;
        String where = null;
        int causes = 0;
        for (Throwable cause = error; cause != null && causes < MAX_CAUSES; cause = cause.getCause(), causes++) {
            root = cause;
            detail.append(causes == 0 ? "" : "Caused by ").append(cause.getClass().getName()).append('\n');
            StackTraceElement[] frames = cause.getStackTrace();
            for (int i = 0; i < frames.length; i++) {
                boolean own = isOwn(frames[i]);
                if (i < 3 || own) {
                    detail.append("    ").append(frame(frames[i])).append(':').append(frames[i].getLineNumber()).append('\n');
                }
            }
            // The innermost cause knows best where it started.
            where = Arrays.stream(frames).filter(ErrorReport::isOwn).findFirst().map(ErrorReport::frame).orElse(where);
        }
        String title = root.getClass().getSimpleName() + (where == null ? "" : " in " + where);
        return of(SERVER, place, title, detail.toString(), root.getClass().getName() + "|" + where);
    }

    /** From a browser, so from anyone: only what looks like an error of the app's code is kept. */
    static ErrorReport ofBrowser(String type, String message, String stack, String page) {
        String name = type != null && TYPE.matcher(type).matches() ? type : "Error";
        // A parser's message quotes what it read.
        String text = message == null || name.equals("SyntaxError") ? "" : clean(message);
        List<String> frames = stack == null ? List.of() : stack.lines()
                .filter(line -> FRAME.matcher(line).matches())
                .map(line -> QUERY.matcher(ORIGIN.matcher(line.strip()).replaceAll("")).replaceAll(""))
                .limit(30)
                .toList();
        String title = text.isEmpty() ? name : name + ": " + text;
        String place = page != null && PAGE.matcher(page).matches() ? page : "unknown page";
        return of(BROWSER, place, title, String.join("\n", frames),
                title.replaceAll("\\d+", "#") + "|" + (frames.isEmpty() ? "" : frames.getFirst()));
    }

    /** Quoted text goes, unless it is a name in the code: "reading 'title'" says what was missing. */
    private static String clean(String message) {
        String line = message.lines().findFirst().orElse("");
        return QUOTED.matcher(ORIGIN.matcher(line).replaceAll(""))
                .replaceAll(match -> CODE_NAME.matcher(match.group()).matches()
                        ? Matcher.quoteReplacement(match.group()) : "\"…\"").strip();
    }

    private static ErrorReport of(String source, String place, String title, String detail, String same) {
        return new ErrorReport(source, cut(place, 200), cut(title, 300), cut(detail, MAX_DETAIL), hash(source + "|" + place + "|" + same));
    }

    private static boolean isOwn(StackTraceElement frame) {
        return frame.getClassName().startsWith(OWN_CODE) && !frame.getClassName().contains("$$") && frame.getLineNumber() > 0;
    }

    private static String frame(StackTraceElement frame) {
        String type = frame.getClassName();
        return type.substring(type.lastIndexOf('.') + 1) + "." + frame.getMethodName();
    }

    private static String cut(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }

    private static String hash(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}

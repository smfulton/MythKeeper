package com.seanfulton.MythKeeper.common.mail;

/**
 * Sends plain-text email. It is off until the server is given a mail server and a sender address (see
 * application.properties); whoever wants to send asks {@link #isEnabled()} first.
 */
public interface Mailer {

    boolean isEnabled();

    /** Throws {@link org.springframework.mail.MailException} when the mail server doesn't take it. */
    void send(String to, String subject, String text);

    /** Signs in to the mail server and sends nothing; throws when that fails. */
    void check() throws Exception;
}

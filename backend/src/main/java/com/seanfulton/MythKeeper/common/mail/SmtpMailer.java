package com.seanfulton.MythKeeper.common.mail;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;

import jakarta.mail.MessagingException;

/** Over SMTP, which every email provider offers. Spring makes the sender once spring.mail.host is set. */
@Component
class SmtpMailer implements Mailer {

    private final JavaMailSender sender;

    private final String from;

    SmtpMailer(ObjectProvider<JavaMailSender> sender, @Value("${app.mail.from:}") String from) {
        this.sender = sender.getIfAvailable();
        this.from = from.strip();
    }

    @Override
    public boolean isEnabled() {
        return sender != null && !from.isEmpty();
    }

    @Override
    public void send(String to, String subject, String text) {
        if (!isEnabled()) {
            throw new IllegalStateException("Email is not set up");
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        // Names of campaigns end up here: a line break would start another header.
        message.setSubject(subject.replaceAll("\\s+", " "));
        message.setText(text);
        sender.send(message);
    }

    @Override
    public void check() throws MessagingException {
        if (sender instanceof JavaMailSenderImpl smtp) {
            smtp.testConnection();
        }
    }
}

package com.seanfulton.MythKeeper.monitoring;

import org.slf4j.ILoggerFactory;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.seanfulton.MythKeeper.common.exception.GlobalExceptionHandler;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxy;
import ch.qos.logback.core.UnsynchronizedAppenderBase;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;

/**
 * Errors outside a request (scheduled jobs, notifications, the live connection) end in the server's log and nowhere
 * else, so they are picked up there: every logged ERROR that comes with an exception.
 */
@Component
@RequiredArgsConstructor
class BackgroundErrors extends UnsynchronizedAppenderBase<ILoggingEvent> {

    private final ErrorLog errors;

    private Logger root;

    @PostConstruct
    void listen() {
        ILoggerFactory factory = LoggerFactory.getILoggerFactory();
        if (factory instanceof LoggerContext logback) {
            setContext(logback);
            start();
            root = logback.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
            root.addAppender(this);
        }
    }

    @PreDestroy
    void stopListening() {
        if (root != null) {
            root.detachAppender(this);
        }
        stop();
    }

    @Override
    protected void append(ILoggingEvent event) {
        if (!event.getLevel().isGreaterOrEqual(Level.ERROR) || !(event.getThrowableProxy() instanceof ThrowableProxy proxy)) {
            return;
        }
        String logger = event.getLoggerName();
        // The handler of requests stores its own, with the code it answers. The web server's log can't tell which
        // request it was, and one about the X-card must not be stored.
        if (logger.equals(GlobalExceptionHandler.class.getName()) || logger.startsWith("org.apache.catalina")) {
            return;
        }
        errors.server(proxy.getThrowable(), "Background: " + logger.substring(logger.lastIndexOf('.') + 1), ErrorLog.newCode());
    }
}

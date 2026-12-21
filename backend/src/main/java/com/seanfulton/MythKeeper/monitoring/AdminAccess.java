package com.seanfulton.MythKeeper.monitoring;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.repository.UserRepository;

import lombok.extern.slf4j.Slf4j;

/**
 * Who runs this server: the usernames in {@code app.admin.usernames}. Only a setting, so nobody becomes an admin
 * from inside the app. They see the status page and nothing else more than others.
 */
@Slf4j
@Component
public class AdminAccess {

    private final Set<String> usernames;
    private final Set<String> reserved;
    private final UserRepository users;

    AdminAccess(@Value("${app.admin.usernames:}") String usernames, UserRepository users) {
        this.usernames = Arrays.stream(usernames.split(",")).map(String::strip).filter(name -> !name.isEmpty()).collect(Collectors.toUnmodifiableSet());
        this.reserved = this.usernames.stream().map(name -> name.toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());
        this.users = users;
    }

    public boolean isAdmin(String username) {
        return usernames.contains(username);
    }

    /** 404 for everyone else, as if the page didn't exist. */
    void require(String username) {
        if (!isAdmin(username)) {
            throw new NotFoundException("Resource not found");
        }
    }

    /** Nobody may sign up under an admin's name: a typo in the setting, or a deleted account, would make them one. */
    public boolean isReserved(String username) {
        return username != null && reserved.contains(username.strip().toLowerCase(Locale.ROOT));
    }

    @EventListener(ApplicationReadyEvent.class)
    void warnAboutMissing() {
        usernames.stream().filter(name -> !users.existsByUsername(name))
                .forEach(name -> log.warn("app.admin.usernames has \"{}\", but there is no such account. To create it, take it out, sign up, then put it back", name));
    }
}

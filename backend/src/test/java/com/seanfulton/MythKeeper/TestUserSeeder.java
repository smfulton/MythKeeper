package com.seanfulton.MythKeeper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.seanfulton.MythKeeper.auth.dto.RegisterRequest;
import com.seanfulton.MythKeeper.auth.service.AuthService;
import com.seanfulton.MythKeeper.user.repository.UserRepository;

/** Gives the test app a user to sign in with. The automated tests have no directory, so they start without one. */
@Component
@Profile("testdb")
@ConditionalOnProperty("app.test-db.dir")
class TestUserSeeder implements ApplicationRunner {

    private final UserRepository users;
    private final AuthService auth;
    private final String username;
    private final String password;

    TestUserSeeder(UserRepository users, AuthService auth,
            @Value("${app.test-db.user.username}") String username,
            @Value("${app.test-db.user.password}") String password) {
        this.users = users;
        this.auth = auth;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!users.existsByUsername(username)) {
            auth.register(new RegisterRequest(username, username + "@example.com", password, "Test User"));
        }
    }
}

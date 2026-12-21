package com.seanfulton.MythKeeper.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.seanfulton.MythKeeper.auth.dto.LoginRequest;
import com.seanfulton.MythKeeper.auth.service.LoginThrottle;
import com.seanfulton.MythKeeper.auth.service.AuthService;
import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.auth.service.RefreshTokenService;
import com.seanfulton.MythKeeper.common.exception.UnauthorizedException;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private RefreshTokenService refreshTokens;
    @Mock
    private LoginThrottle throttle;

    private AuthService service;

    @BeforeEach
    void setUp() {
        when(passwordEncoder.encode(any())).thenReturn("dummy-hash");
        lenient().when(passwordEncoder.matches(anyString(), anyString()))
                .thenAnswer(call -> "right".equals(call.getArgument(0)));
        service = new AuthService(userRepository, passwordEncoder, jwtService, refreshTokens, throttle, org.mockito.Mockito.mock(com.seanfulton.MythKeeper.monitoring.AdminAccess.class));
    }

    @Test
    void unknownUser_costsAPasswordCheckToo_andGetsTheSameAnswer() {
        when(userRepository.findByUsername("nobody")).thenReturn(Optional.empty());
        when(userRepository.findByUsername("pip")).thenReturn(Optional.of(user(true)));

        String unknown = message("nobody", "wrong");
        verify(passwordEncoder).matches("wrong", "dummy-hash");

        assertEquals(message("pip", "wrong"), unknown);
        assertEquals(unknown, message("nobody", "right"), "a match with the dummy hash signs nobody in");
    }

    @Test
    void disabledAccount_isOnlyMentionedAfterTheRightPassword() {
        when(userRepository.findByUsername("pip")).thenReturn(Optional.of(user(false)));

        assertEquals("Invalid username or password", message("pip", "wrong"));
        assertEquals("Account is disabled", message("pip", "right"));
    }

    private String message(String username, String password) {
        return assertThrows(UnauthorizedException.class,
                () -> service.login(new LoginRequest(username, password), "127.0.0.1", null)).getMessage();
    }

    private static User user(boolean enabled) {
        User user = new User();
        user.setUsername("pip");
        user.setPasswordHash("pips-hash");
        user.setEnabled(enabled);
        return user;
    }
}

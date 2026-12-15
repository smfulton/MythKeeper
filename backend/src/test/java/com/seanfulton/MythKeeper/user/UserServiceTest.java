package com.seanfulton.MythKeeper.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.user.dto.ChangePasswordRequest;
import com.seanfulton.MythKeeper.user.dto.UpdateProfileRequest;
import com.seanfulton.MythKeeper.user.dto.UserResponse;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.repository.UserRepository;
import com.seanfulton.MythKeeper.user.service.UserService;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    /** A real encoder (low cost for speed), so hashing and matching are actually exercised. */
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);

    @Mock
    private UserRepository repository;

    private UserService service;

    private User user;

    @BeforeEach
    void setUp() {
        service = new UserService(repository, encoder);

        user = new User();
        user.setId(1L);
        user.setUsername("pip");
        user.setDisplayName("Pip");
        user.setPasswordHash(encoder.encode("old-password"));
        when(repository.findByUsername("pip")).thenReturn(Optional.of(user));
    }

    @Test
    void updateProfile_stripsAndSavesDisplayName() {
        when(repository.save(user)).thenReturn(user);

        UserResponse response = service.updateProfile("pip", new UpdateProfileRequest("  Pip the Bold  "));

        assertEquals("Pip the Bold", response.displayName());
        assertEquals("pip", response.username());
    }

    @Test
    void changePassword_withCorrectCurrent_storesNewHash() {
        service.changePassword("pip", new ChangePasswordRequest("old-password", "new-password-123"));

        assertTrue(encoder.matches("new-password-123", user.getPasswordHash()));
        verify(repository).save(user);
    }

    @Test
    void changePassword_withWrongCurrent_isBadRequest_andKeepsHash() {
        String before = user.getPasswordHash();

        assertThrows(BadRequestException.class,
                () -> service.changePassword("pip", new ChangePasswordRequest("guess", "new-password-123")));

        assertEquals(before, user.getPasswordHash());
        verify(repository, never()).save(any());
    }

    @Test
    void changePassword_toSamePassword_isBadRequest() {
        assertThrows(BadRequestException.class,
                () -> service.changePassword("pip", new ChangePasswordRequest("old-password", "old-password")));
        verify(repository, never()).save(any());
    }

    @Test
    void changePassword_over72Bytes_isBadRequest() {
        String tooLong = "é".repeat(40); // 40 characters, 80 bytes in UTF-8

        assertThrows(BadRequestException.class,
                () -> service.changePassword("pip", new ChangePasswordRequest("old-password", tooLong)));
        verify(repository, never()).save(any());
    }
}

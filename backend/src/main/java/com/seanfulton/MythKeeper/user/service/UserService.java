package com.seanfulton.MythKeeper.user.service;

import java.util.Locale;

import com.seanfulton.MythKeeper.auth.service.RefreshTokenService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.auth.service.PasswordPolicy;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.dto.ChangePasswordRequest;
import com.seanfulton.MythKeeper.user.dto.DiceSkin;
import com.seanfulton.MythKeeper.user.dto.UpdateProfileRequest;
import com.seanfulton.MythKeeper.user.dto.UserResponse;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.repository.UserRepository;

@Service
public class UserService {

    private final UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    private final RefreshTokenService refreshTokens;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, RefreshTokenService refreshTokens) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokens = refreshTokens;
    }

    public UserResponse getUserByUsername(String username) {
        return toResponse(getUserEntityByUsername(username));
    }

    public User getUserEntityByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User not found"));
    }

    @Transactional
    public UserResponse updateProfile(String username, UpdateProfileRequest request) {
        User user = getUserEntityByUsername(username);
        user.setDisplayName(request.displayName().strip());
        if (request.timeZone() != null) {
            if (!request.timeZone().isEmpty() && !TimeZones.isKnown(request.timeZone())) {
                throw new BadRequestException("Unknown time zone");
            }
            user.setTimeZone(request.timeZone().isEmpty() ? null : request.timeZone());
        }
        return toResponse(userRepository.save(user));
    }

    @Transactional
    public UserResponse changeDice(String username, DiceSkin dice) {
        User user = getUserEntityByUsername(username);
        user.setDiceStyle(dice.style());
        user.setDiceColor(dice.color().toLowerCase(Locale.ROOT));
        user.setDiceNumbers(dice.numbers().toLowerCase(Locale.ROOT));
        return toResponse(userRepository.save(user));
    }

    /**
     * Requires the current password. A wrong one is a 400, not a 401: the caller is signed in,
     * and the frontend treats any 401 as an expired session and logs out.
     *
     * Every other sign-in is revoked, so a stolen session stops working; the one whose refresh
     * token comes with the request (this device) stays signed in.
     */
    @Transactional
    public void changePassword(String username, ChangePasswordRequest request, String currentRefreshToken) {
        User user = getUserEntityByUsername(username);

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect");
        }
        PasswordPolicy.requireWithinMaxLength(request.newPassword());
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BadRequestException("New password must be different from the current one");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        refreshTokens.revokeOthers(user, currentRefreshToken);
    }

    public static UserResponse toResponse(User user) {
        return new UserResponse(
                user.getUsername(),
                user.getDisplayName(),
                user.getTimeZone(),
                DiceSkin.of(user)
        );
    }
}

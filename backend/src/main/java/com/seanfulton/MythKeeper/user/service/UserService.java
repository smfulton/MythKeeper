package com.seanfulton.MythKeeper.user.service;

import org.springframework.stereotype.Service;

import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.dto.UserResponse;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.repository.UserRepository;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public UserResponse getUserByUsername(String username) {
        return toResponse(getUserEntityByUsername(username));
    }

    public User getUserEntityByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User not found"));
    }

    public static UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getDisplayName()
        );
    }
}

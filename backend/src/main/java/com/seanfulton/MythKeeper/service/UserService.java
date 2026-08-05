package com.seanfulton.MythKeeper.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.seanfulton.MythKeeper.dto.user.UserResponse;
import com.seanfulton.MythKeeper.repository.UserRepository;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public List<UserResponse> getAllUsers() {
        return userRepository.findAll()
                .stream()
                .map(user -> new UserResponse(
                        user.getId(),
                        user.getUsername(),
                        user.getDisplayName()
                ))
                .toList();
    }

    public UserResponse getUserByUsername(String username) {

        return userRepository.findByUsername(username)
                .map(user -> new UserResponse(
                        user.getId(),
                        user.getUsername(),
                        user.getDisplayName()
                ))
                .orElseThrow(() ->
                        new RuntimeException("User not found")
                );
    }
}
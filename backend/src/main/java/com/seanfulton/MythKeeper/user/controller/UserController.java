package com.seanfulton.MythKeeper.user.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.seanfulton.MythKeeper.user.dto.UserResponse;
import com.seanfulton.MythKeeper.user.service.UserService;

import java.util.List;


@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;


    public UserController(
            UserService userService
    ) {
        this.userService = userService;
    }


    @GetMapping
    public List<UserResponse> getUsers() {

        return userService.getAllUsers();

    }
    
@GetMapping("/me")
public ResponseEntity<UserResponse> getCurrentUser(
        Authentication authentication
) {

    System.out.println(authentication);
    System.out.println(authentication.getClass());

    String username = authentication.getName();

    return ResponseEntity.ok(
            userService.getUserByUsername(username)
    );
}

}
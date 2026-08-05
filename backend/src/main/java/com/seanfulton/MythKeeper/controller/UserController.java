package com.seanfulton.MythKeeper.controller;

import com.seanfulton.MythKeeper.dto.user.UserResponse;
import com.seanfulton.MythKeeper.service.UserService;

import org.springframework.web.bind.annotation.*;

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

}
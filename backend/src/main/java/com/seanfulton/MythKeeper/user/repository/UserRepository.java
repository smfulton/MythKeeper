package com.seanfulton.MythKeeper.user.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.seanfulton.MythKeeper.user.entity.User;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);
}
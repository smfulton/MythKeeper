package com.seanfulton.MythKeeper.user.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import com.seanfulton.MythKeeper.user.entity.User;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.username = :username")
    Optional<User> lockByUsername(@Param("username") String username);

    Optional<User> findByEmail(String email);

    /** Addresses are stored as typed, so two accounts may differ only in case. */
    List<User> findAllByEmailIgnoreCase(String email);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    /** Whether someone else has this address, in any case. */
    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);
}
package com.seanfulton.MythKeeper.user.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDateTime;

@Entity
@Table(name = "app_user")
@Getter
@Setter
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    /** An IANA name such as "America/New_York", for texts that leave the app; null if it isn't known. */
    @Column(name = "time_zone", length = 50)
    private String timeZone;

    /** When they showed that the address is theirs. Whatever changes the address has to clear or renew it. */
    @Column(name = "email_confirmed_at")
    private Instant emailConfirmedAt;

    /** How their dice look; all three null until they choose (see DiceSkin). */
    @Enumerated(EnumType.STRING)
    @Column(name = "dice_style", length = 20)
    private DiceStyle diceStyle;

    @Column(name = "dice_color", length = 7)
    private String diceColor;

    @Column(name = "dice_numbers", length = 7)
    private String diceNumbers;

    /** The dashboard's first steps are finished or skipped. */
    @Column(name = "first_steps_hidden", nullable = false)
    private boolean firstStepsHidden;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    public void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
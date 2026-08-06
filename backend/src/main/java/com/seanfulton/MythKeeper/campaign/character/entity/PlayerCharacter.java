package com.seanfulton.MythKeeper.campaign.character.entity;

import java.time.LocalDateTime;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Entity
@Table(name = "player_character")
@Getter
@Setter
@NoArgsConstructor
public class PlayerCharacter {


    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;



    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "campaign_id",
            nullable = false
    )
    private Campaign campaign;



    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "owner_id",
            nullable = false
    )
    private User owner;



    @Column(nullable = false)
    private String name;



    private String race;



    @Column(name = "class_name")
    private String className;



    @Column(nullable = false)
    private Integer level = 1;



    @Column(columnDefinition = "TEXT")
    private String description;



    @Column(nullable = false)
    private LocalDateTime createdAt;



    @Column(nullable = false)
    private LocalDateTime updatedAt;



    @PrePersist
    protected void onCreate() {

        createdAt = LocalDateTime.now();

        updatedAt = LocalDateTime.now();

    }



    @PreUpdate
    protected void onUpdate() {

        updatedAt = LocalDateTime.now();

    }

}
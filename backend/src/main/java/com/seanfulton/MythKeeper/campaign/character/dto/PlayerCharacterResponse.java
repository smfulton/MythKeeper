package com.seanfulton.MythKeeper.campaign.character.dto;

import java.time.LocalDateTime;

import lombok.Builder;
import lombok.Getter;


@Getter
@Builder
public class PlayerCharacterResponse {


    private Long id;

    private String name;

    private String race;

    private String className;

    private Integer level;

    private String description;

    private String ownerUsername;

    private LocalDateTime createdAt;

}
package com.seanfulton.MythKeeper.campaign.character.dto;

import lombok.Getter;
import lombok.Setter;


@Getter
@Setter
public class CreatePlayerCharacterRequest {


    private String name;

    private String race;

    private String className;

    private Integer level;

    private String description;

}
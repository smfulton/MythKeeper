package com.seanfulton.MythKeeper.campaign.character.dto;

import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdatePlayerCharacterRequest {

    @NotBlank(message = "Character name is required")
    @Size(max = 100, message = "Character name must be 100 characters or fewer")
    private String name;

    @Size(max = 100, message = "Race must be 100 characters or fewer")
    private String race;

    @Size(max = 100, message = "Class name must be 100 characters or fewer")
    private String className;

    @NotNull(message = "Level is required")
    @Min(value = 1, message = "Level must be at least 1")
    @Max(value = 30, message = "Level must be 30 or lower")
    private Integer level;

    /** Left out: stays as it is. */
    private CreatureSize creatureSize;

    private String description;
}

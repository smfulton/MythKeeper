package com.seanfulton.MythKeeper.campaign.character.dto;

import com.seanfulton.MythKeeper.campaign.character.sheet.entity.SheetTemplate;
import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreatePlayerCharacterRequest {

    @NotBlank(message = "Character name is required")
    @Size(max = 100, message = "Character name must be 100 characters or fewer")
    private String name;

    @Size(max = 100, message = "Race must be 100 characters or fewer")
    private String race;

    @Size(max = 100, message = "Class name must be 100 characters or fewer")
    private String className;

    @Min(value = 1, message = "Level must be at least 1")
    @Max(value = 30, message = "Level must be 30 or lower")
    private Integer level;

    /** Left out: Medium. */
    private CreatureSize creatureSize;

    private String description;

    /**
     * GM only: the member who will play it. Left out, a GM's character is unclaimed. Players always
     * create characters for themselves.
     */
    private String ownerUsername;

    /** Left out: Basic. */
    @PublicId(SheetTemplate.class)
    private Long sheetTemplateId;
}
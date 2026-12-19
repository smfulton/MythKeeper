package com.seanfulton.MythKeeper.campaign.character.sheet.dto;

import java.util.List;

import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetPlay.Recovery;

import jakarta.validation.constraints.NotNull;

/**
 * Takes a rest.
 *
 * @param shown the changes as the page shows them; if they would be others now, nothing happens
 * @param skip  places in that list of the ones to leave out
 */
public record SheetRestRequest(
        @NotNull(message = "The template is required") String templateId,
        @NotNull(message = "The template's version is required") Integer templateVersion,
        @NotNull(message = "The changes are required") List<Recovery> shown,
        List<Integer> skip
) {}

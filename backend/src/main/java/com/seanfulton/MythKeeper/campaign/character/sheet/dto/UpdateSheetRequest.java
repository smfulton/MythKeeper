package com.seanfulton.MythKeeper.campaign.character.sheet.dto;

import java.util.Map;

import jakarta.validation.constraints.NotNull;

/**
 * Changes to a sheet.
 *
 * @param templateId      the template the values were entered in, with its version: if it has changed, so may the fields
 * @param values          only the changed fields, by key; null empties one
 */
public record UpdateSheetRequest(
        @NotNull(message = "The template is required") String templateId,
        @NotNull(message = "The template's version is required") Integer templateVersion,
        @NotNull(message = "Values are required") Map<String, Object> values
) {}

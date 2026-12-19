package com.seanfulton.MythKeeper.campaign.character.sheet.dto;

import java.util.Map;

import jakarta.validation.constraints.NotNull;

/**
 * One change during play.
 *
 * @param column for a list: the number to change in the row
 * @param row    for a list: the new row, or the one to change as the page shows it
 * @param amount CHANGE: how much to add, below 0 to take
 * @param value  SET: what it becomes; null empties it
 * @param shown  SET: what the page shows; if it isn't that any more, nothing happens
 */
public record SheetPlayRequest(
        @NotNull(message = "The template is required") String templateId,
        @NotNull(message = "The template's version is required") Integer templateVersion,
        @NotNull(message = "Choose what to change") String field,
        @NotNull(message = "Choose how to change it") Action action,
        String column,
        Map<String, Object> row,
        Double amount,
        Object value,
        Object shown
) {
    public enum Action { CHANGE, SET, ADD_ROW, REMOVE_ROW }
}

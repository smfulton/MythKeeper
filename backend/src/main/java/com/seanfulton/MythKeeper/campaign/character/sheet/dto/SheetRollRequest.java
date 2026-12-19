package com.seanfulton.MythKeeper.campaign.character.sheet.dto;

import java.util.Map;

import com.seanfulton.MythKeeper.campaign.live.entity.LiveAudience;

import jakarta.validation.constraints.NotNull;

/**
 * What to roll from a sheet. It names the value; the dice and numbers come from the saved sheet.
 *
 * @param templateId the template on the page, with its version
 * @param column     for a list: the column to roll
 * @param row        for a list: the row as the page shows it, to find the same one in the saved list
 * @param die        for a roll with a choice of dice: which, e.g. "d8"; not needed when there is one
 * @param mode       who sees it; everyone without it
 * @param edge       advantage or disadvantage; neither without it
 * @param critical   damage only: of a critical hit
 */
public record SheetRollRequest(
        @NotNull(message = "The template is required") String templateId,
        @NotNull(message = "The template's version is required") Integer templateVersion,
        @NotNull(message = "Choose what to roll") String field,
        String column,
        Map<String, Object> row,
        String die,
        Mode mode,
        Edge edge,
        Boolean critical
) {

    /** The same three as /roll, /gmroll and /selfroll. */
    public enum Mode {
        EVERYONE(LiveAudience.TABLE),
        GM(LiveAudience.GM),
        SELF(LiveAudience.AUTHOR);

        private final LiveAudience audience;

        Mode(LiveAudience audience) {
            this.audience = audience;
        }

        public LiveAudience audience() {
            return audience;
        }
    }

    public enum Edge { NONE, ADVANTAGE, DISADVANTAGE }
}

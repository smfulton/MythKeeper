package com.seanfulton.MythKeeper.campaign.session.dto;

import java.time.LocalDate;

import com.seanfulton.MythKeeper.campaign.entity.Visibility;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

/**
 * Body for creating (POST) or updating (PUT) a session.
 * sessionNumber and visibility are optional: on create they default to the next
 * number and PUBLIC; on update, null keeps the current value.
 */
@Getter
@Setter
public class GameSessionRequest {

    /** Longest summary or GM notes; notes added while playing live keep to it too. */
    public static final int MAX_TEXT = 50_000;

    @Min(value = 1, message = "Session number must be at least 1")
    @Max(value = 9999, message = "Session number must be 9999 or lower")
    private Integer sessionNumber;

    @NotBlank(message = "Session title is required")
    @Size(max = 150, message = "Session title must be 150 characters or fewer")
    private String title;

    private LocalDate playedOn;

    @Size(max = MAX_TEXT, message = "Summary must be 50,000 characters or fewer")
    private String summary;

    @Size(max = MAX_TEXT, message = "GM notes must be 50,000 characters or fewer")
    private String gmNotes;

    private Visibility visibility;

    /**
     * On update: the texts the editor started from. Lines added since then (/pubnote and /dmnote
     * during a live session) are kept after the edited text. Null replaces the text as it is.
     */
    @Size(max = MAX_TEXT, message = "Summary must be 50,000 characters or fewer")
    private String baseSummary;

    @Size(max = MAX_TEXT, message = "GM notes must be 50,000 characters or fewer")
    private String baseGmNotes;
}

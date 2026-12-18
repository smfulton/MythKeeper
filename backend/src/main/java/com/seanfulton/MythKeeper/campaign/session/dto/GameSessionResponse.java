package com.seanfulton.MythKeeper.campaign.session.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.seanfulton.MythKeeper.campaign.entity.Visibility;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class GameSessionResponse {

    private String id;

    private String campaignId;

    private Integer sessionNumber;

    private String title;

    private LocalDate playedOn;

    private String summary;

    /** Always null for players. */
    private String gmNotes;

    private Visibility visibility;

    /** Null if the author's account was deleted. */
    private String createdByUsername;

    private String createdByDisplayName;

    /** True when the requesting user may edit or delete this session (OWNER/DM). */
    private boolean editable;

    /** It was played live, so it has a chat log. */
    private boolean playedLive;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}

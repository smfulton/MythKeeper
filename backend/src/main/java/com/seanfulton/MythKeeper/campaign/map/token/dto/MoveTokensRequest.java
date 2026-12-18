package com.seanfulton.MythKeeper.campaign.map.token.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** One or more tokens dropped at new places (a multi-select moves together). */
public record MoveTokensRequest(
        @NotEmpty(message = "Nothing to move")
        @Size(max = 100, message = "Move at most 100 tokens at once")
        List<@Valid Move> moves
) {
    /** {@code version} is the token's version when the drag started; a stale one is logged, and the later drop wins. */
    public record Move(@NotNull String id, double x, double y, Long version) {}
}

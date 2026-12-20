package com.seanfulton.MythKeeper.campaign.handout.dto;

import java.util.Set;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Who has a handout from now on: everyone, or exactly these players (none takes it back from all). */
public record ShowHandoutRequest(

        @NotNull(message = "Say whether everyone gets it")
        Boolean everyone,

        @Size(max = 200, message = "Too many players")
        Set<String> usernames

) {}

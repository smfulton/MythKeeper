package com.seanfulton.MythKeeper.campaign.map.drawing;

import jakarta.validation.constraints.NotNull;

public record PlayersDrawRequest(@NotNull Boolean allowed) {}

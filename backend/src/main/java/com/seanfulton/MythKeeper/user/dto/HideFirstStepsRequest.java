package com.seanfulton.MythKeeper.user.dto;

import jakarta.validation.constraints.NotNull;

public record HideFirstStepsRequest(@NotNull Boolean hidden) {}

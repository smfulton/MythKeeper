package com.seanfulton.MythKeeper.campaign.map.fog;

import jakarta.validation.constraints.NotNull;

/** Reveals or hides the whole map. */
public record FillFogRequest(@NotNull Boolean reveal) {}

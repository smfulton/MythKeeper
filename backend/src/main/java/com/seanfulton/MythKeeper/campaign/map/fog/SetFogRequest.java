package com.seanfulton.MythKeeper.campaign.map.fog;

import jakarta.validation.constraints.NotNull;

/** Turns a map's fog on or off. What was revealed is kept for the next time. */
public record SetFogRequest(@NotNull Boolean enabled) {}

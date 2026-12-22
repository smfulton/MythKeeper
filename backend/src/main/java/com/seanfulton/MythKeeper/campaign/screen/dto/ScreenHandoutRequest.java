package com.seanfulton.MythKeeper.campaign.screen.dto;

import com.seanfulton.MythKeeper.campaign.handout.entity.Handout;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

/** Null puts the handout away. */
public record ScreenHandoutRequest(@PublicId(Handout.class) Long handoutId) {}

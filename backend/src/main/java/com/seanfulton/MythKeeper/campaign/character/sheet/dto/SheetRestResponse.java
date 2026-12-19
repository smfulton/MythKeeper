package com.seanfulton.MythKeeper.campaign.character.sheet.dto;

import java.util.List;

import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetPlay.Recovery;

/** What a rest would give back now. */
public record SheetRestResponse(String key, String label, List<Recovery> changes) {}

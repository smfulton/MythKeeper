package com.seanfulton.MythKeeper.campaign.live.dto;

import java.util.List;

import com.seanfulton.MythKeeper.dice.DiceRoll;

/** The rolls in a message: a /roll command's rolls, or a chat line's inline rolls in order. */
public record RollDetail(List<DiceRoll> rolls) {}

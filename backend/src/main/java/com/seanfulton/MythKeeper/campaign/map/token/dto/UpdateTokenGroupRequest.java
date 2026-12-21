package com.seanfulton.MythKeeper.campaign.map.token.dto;

/**
 * A null field is left as it is; hidden, locked and playerName apply to every token in the group.
 *
 * @param color      one of the group colours; "" for none
 * @param playerName what players see: "Shadow" makes Darkling 3 "Shadow 3"; "" shows them the GM's names again
 */
public record UpdateTokenGroupRequest(String name, Boolean hidden, Boolean locked, String color, String playerName) {}

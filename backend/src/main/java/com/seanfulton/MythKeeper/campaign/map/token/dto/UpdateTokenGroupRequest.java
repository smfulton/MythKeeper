package com.seanfulton.MythKeeper.campaign.map.token.dto;

/** A null field is left as it is; hidden and locked apply to every token in the group. */
public record UpdateTokenGroupRequest(String name, Boolean hidden, Boolean locked) {}

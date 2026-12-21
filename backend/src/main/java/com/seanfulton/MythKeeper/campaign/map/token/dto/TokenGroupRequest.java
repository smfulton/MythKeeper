package com.seanfulton.MythKeeper.campaign.map.token.dto;

import java.util.List;

/** Makes a group of these enemy tokens; without a name, it is the first one's without its number. */
public record TokenGroupRequest(List<String> tokenIds, String name) {}

package com.seanfulton.MythKeeper.campaign.search.dto;

import com.seanfulton.MythKeeper.campaign.entity.Visibility;

/**
 * One search hit.
 *
 * @param detail  kind-specific extra: session date (ISO), NPC title, location type,
 *                quest status, or character "race class" plus level; may be null
 * @param snippet up to about 160 characters of the matching text, or null when only the title matched
 */
public record SearchResult(
        SearchResultKind kind,
        String id,
        String title,
        String detail,
        String snippet,
        Visibility visibility
) {}

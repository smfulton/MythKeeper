package com.seanfulton.MythKeeper.campaign.character.sheet.engine;

/** What a field of a sheet holds. docs/FEATURE_MAP.md (5.1) lists the value of each. */
public enum FieldType {
    NUMBER,
    TEXT,
    LONG_TEXT,
    CHECKBOX,
    /** A score with its modifier. */
    ABILITY,
    /** A bonus that depends on how well the character knows it. */
    SKILL,
    /** Current and maximum, such as hit points. */
    RESOURCE,
    /** A row of boxes to tick. */
    TRACK,
    LIST,
    CALCULATED
}

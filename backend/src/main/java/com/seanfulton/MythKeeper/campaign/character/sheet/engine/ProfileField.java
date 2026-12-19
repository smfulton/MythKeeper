package com.seanfulton.MythKeeper.campaign.character.sheet.engine;

/**
 * What every character has, whatever its template. A field tied to one of these shows and changes the
 * character's own column instead of a value in the sheet, so there is only one copy.
 */
public enum ProfileField {
    RACE,
    CLASS,
    LEVEL,
    DESCRIPTION
}

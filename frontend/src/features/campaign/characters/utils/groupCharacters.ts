import type { PlayerCharacterResponse } from "../types/character";

export interface CharacterGroups {
    /** Characters I play, or asked for. */
    mine: PlayerCharacterResponse[];
    /** Nobody plays them yet. */
    available: PlayerCharacterResponse[];
    /** Played by others. */
    party: PlayerCharacterResponse[];
}

/** Splits a campaign's characters the way the Characters panel shows them, keeping their order. */
export function groupCharacters(characters: PlayerCharacterResponse[], myUsername: string): CharacterGroups {
    const groups: CharacterGroups = { mine: [], available: [], party: [] };
    for (const character of characters) {
        if (character.ownerUsername === myUsername || character.requestedByUsername === myUsername) {
            groups.mine.push(character);
        } else if (character.ownerUsername === null) {
            groups.available.push(character);
        } else {
            groups.party.push(character);
        }
    }
    return groups;
}

import { describe, expect, it } from "vitest";

import { findSection, groupedSections, sectionsFor } from "./campaignSections";

describe("the campaign's pages", () => {
    it("are fewer for players", () => {
        const forPlayers = sectionsFor(false).map(section => section.path);
        expect(sectionsFor(true).map(section => section.path).filter(path => !forPlayers.includes(path))).toEqual(["maps", "settings"]);
    });

    it("are found by the link's section, the overview without one", () => {
        expect(findSection(undefined, false)?.label).toBe("Overview");
        expect(findSection("npcs", false)?.label).toBe("NPCs");
        expect(findSection("maps", false)).toBeNull();
        expect(findSection("maps", true)?.label).toBe("Maps");
        expect(findSection("dragons", true)).toBeNull();
    });

    it("are grouped without a group coming up twice", () => {
        const labels = groupedSections(true).map(group => group.label);
        expect(labels).toEqual(["", "Play", "Party", "World", "Table"]);
        expect(groupedSections(true).flatMap(group => group.sections)).toEqual(sectionsFor(true));
    });
});

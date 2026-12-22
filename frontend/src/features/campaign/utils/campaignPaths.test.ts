import { describe, expect, it } from "vitest";

import { campaignPath, itemPath, kindOfSection, livePath, sectionPath, slugify, withSlug, sheetPath } from "./campaignPaths";

const campaign = { id: "k3x9QvT2mbZp", name: "Curse of the Hollow King" };

describe("slugify", () => {
    it("makes a readable, plain-letter name", () => {
        expect(slugify("Curse of the Hollow King!")).toBe("curse-of-the-hollow-king");
        expect(slugify("  Dragon's Café & Grill ")).toBe("dragons-cafe-grill");
    });

    it("always gives something, never too long or ending in a dash", () => {
        expect(slugify("龍の国")).toBe("campaign");
        expect(slugify("!!!")).toBe("campaign");
        expect(slugify("a".repeat(59) + " bcd")).toBe("a".repeat(59));
    });
});

describe("campaign links", () => {
    it("carry the id and the name", () => {
        expect(campaignPath(campaign)).toBe("/c/k3x9QvT2mbZp/curse-of-the-hollow-king");
        expect(livePath(campaign)).toBe("/c/k3x9QvT2mbZp/curse-of-the-hollow-king/live");
        expect(sectionPath(campaign, "")).toBe(campaignPath(campaign));
        expect(sectionPath(campaign, "session-zero")).toBe("/c/k3x9QvT2mbZp/curse-of-the-hollow-king/session-zero");
        expect(itemPath(campaign, "NPC", "abc")).toBe("/c/k3x9QvT2mbZp/curse-of-the-hollow-king/npcs/abc");
    });

    it("know which kind of item a link opens", () => {
        expect(kindOfSection("locations")).toBe("LOCATION");
        expect(kindOfSection("maps")).toBeNull();
        expect(kindOfSection(undefined)).toBeNull();
    });
});

describe("withSlug", () => {
    it("puts in a missing or old name and keeps the rest of the link", () => {
        expect(withSlug("/c/abc", "New Name")).toBe("/c/abc/new-name");
        expect(withSlug("/c/abc/", "New Name")).toBe("/c/abc/new-name");
        expect(withSlug("/c/abc/old/live", "New Name")).toBe("/c/abc/new-name/live");
        expect(withSlug("/c/abc/old/npcs/xyz", "New Name")).toBe("/c/abc/new-name/npcs/xyz");
    });

    it("keeps the rest of a sheet link when the name changes", () => {
        const path = sheetPath({ id: "abc", name: "Old Name" }, "xyz");
        expect(path).toBe("/c/abc/old-name/characters/xyz/sheet");
        expect(withSlug(path, "New Name")).toBe("/c/abc/new-name/characters/xyz/sheet");
    });
});

import { describe, expect, it } from "vitest";

import type { MapTokenResponse } from "../../maps/tokens/token";
import type { NpcResponse } from "../../npcs/types/npc";
import type { LiveMessageResponse } from "../types/live";
import { PING_COLORS, aliveCount, enemiesLike, enemyEntries, groupHp, matchesNpc, matchesSearch, initials, mergeMessages, sortEnemies, nextTokenId, nudge, pingColor, placeTokens, plateText, toggleSelection, tokensInBox, upsertTokens } from "./tabletop";

function token(id: string, overrides: Partial<MapTokenResponse> = {}): MapTokenResponse {
    return {
        id, mapId: "m", kind: "ENEMY", number: Number(id), code: `E${id}`, name: `Goblin ${id}`,
        characterId: null, npcId: null, ownerUsername: null, imageId: null, x: 0.5, y: 0.5, creatureSize: "MEDIUM", size: 1, normalSize: "MEDIUM", rotation: 0,
        hidden: false, locked: false, hp: null, maxHp: null, health: null, conditions: [], initiative: null, groupId: null, groupName: null, groupColor: null, playerName: null, version: 0,
        ...overrides
    };
}

const message = (id: string, text = `m${id}`) => ({ id, text, createdAt: `2026-12-18T20:00:0${id}` }) as LiveMessageResponse;

describe("mergeMessages", () => {
    it("adds new messages oldest first and skips ones already shown", () => {
        const merged = mergeMessages([message("1"), message("3")], [message("2"), message("3", "again")]);
        expect(merged.map(m => m.id)).toEqual(["1", "2", "3"]);
        expect(merged[2].text).toBe("again");
    });
});

describe("matchesNpc", () => {
    const npc = { name: "Mira Thorn", title: "Innkeeper", locationName: "Salt Harbor", status: "DEAD" } as NpcResponse;

    it("finds an NPC by name, title, location or status, needing every word", () => {
        for (const query of ["mira", "INN", "harbor", "dead", "innkeeper salt", "  "]) {
            expect(matchesNpc(npc, undefined, query)).toBe(true);
        }
        expect(matchesNpc(npc, undefined, "mira castle")).toBe(false);
        expect(matchesNpc({ ...npc, title: null, locationName: null }, undefined, "salt")).toBe(false);
    });

    it("also looks at its token", () => {
        const onMap = token("2", { kind: "NPC", code: "N2", conditions: ["Prone"] });
        expect(matchesNpc(npc, onMap, "n2")).toBe(true);
        expect(matchesNpc(npc, onMap, "mira prone")).toBe(true);
        expect(matchesNpc(npc, undefined, "n2")).toBe(false);
    });
});

describe("enemiesLike", () => {
    it("finds the others added together with an enemy, by name without its number", () => {
        const list = [
            token("1"), token("2"), token("3", { name: "Goblin" }), token("4", { name: "Goblin Boss 1" }),
            token("5", { kind: "NPC", name: "Goblin 5" })
        ];
        expect(enemiesLike(list[0], list).map(t => t.id)).toEqual(["2", "3"]);
        expect(enemiesLike(list[3], list)).toEqual([]);
        expect(enemiesLike(list[4], list)).toEqual([]);
    });
});

describe("enemy groups", () => {
    it("lists each group once, where its first token comes, with the ungrouped between", () => {
        const list = [
            token("1", { groupId: "g", groupName: "Darklings" }), token("2"), token("3", { groupId: "g", groupName: "Darklings" }),
            token("4", { groupId: "h", groupName: null, name: "Rat 4" })
        ];
        const entries = enemyEntries(list);
        expect(entries.map(e => e.kind === "group" ? `${e.name}:${e.tokens.map(t => t.id).join("")}` : e.token.id))
            .toEqual(["Darklings:13", "2", "Rat:4"]);
    });

    it("counts who is still up, and adds up HP none below 0", () => {
        const list = [
            token("1", { health: "DOWN", hp: -3, maxHp: 10 }), token("2", { hp: 4, maxHp: 10 }), token("3")
        ];
        expect(aliveCount(list)).toBe(2);
        expect(groupHp(list)).toEqual({ hp: 4, maxHp: 20 });
        expect(groupHp([token("4")])).toBeNull();
    });

    it("names a token on its plate by code and name without the number", () => {
        expect(plateText(token("1", { name: "Darkling 1" }))).toBe("E1 · Darkling");
        expect(plateText(token("2", { kind: "PC", code: "P2", name: "Nyx 2" }))).toBe("Nyx 2");
        expect(plateText(token("3", { kind: "NPC", code: "N3", name: "Mara" }))).toBe("N3 · Mara");
        expect(initials(" nyx  vale the bold")).toBe("NV");
    });
});

describe("finding and sorting enemies", () => {
    const list = [
        token("1", { name: "Goblin 1", hp: 5, initiative: 3 }), token("2", { name: "Bandit 2", hp: 1, health: "BLOODIED" }),
        token("3", { name: "Goblin 3", conditions: ["Prone"], playerName: "Shadow 3", hidden: true, initiative: 15 })
    ];

    it("sorts by number, name, lowest HP with none last, or initiative", () => {
        const ids = (sorted: MapTokenResponse[]) => sorted.map(t => t.id).join("");
        expect(ids(sortEnemies(list, "number"))).toBe("123");
        expect(ids(sortEnemies(list, "name"))).toBe("213");
        expect(ids(sortEnemies(list, "hp"))).toBe("213");
        expect(ids(sortEnemies(list, "initiative"))).toBe("312");
    });

    it("finds by code, name, players' name, condition or state", () => {
        const found = (query: string) => list.filter(t => matchesSearch(t, query)).map(t => t.id).join("");
        expect(found("e2")).toBe("2");
        expect(found("gob")).toBe("13");
        expect(found("shadow")).toBe("3");
        expect(found("prone")).toBe("3");
        expect(found("bloodied")).toBe("2");
        expect(found("hidden")).toBe("3");
        expect(found(" ")).toBe("123");
    });
});

describe("upsertTokens", () => {
    it("adds and replaces, sorted players, then NPCs, then enemies by number", () => {
        const list = upsertTokens(
            [token("1", { kind: "ENEMY", number: 2 }), token("2", { kind: "PC", number: 1 })],
            [token("3", { kind: "NPC", number: 1 }), token("4", { kind: "ENEMY", number: 1 })]
        );
        expect(list.map(t => t.id)).toEqual(["2", "3", "4", "1"]);
    });

    it("never lets an older copy overwrite a newer one", () => {
        const current = [token("1", { x: 0.9, version: 5 })];
        expect(upsertTokens(current, [token("1", { x: 0.1, version: 4 })])[0].x).toBe(0.9);
        expect(upsertTokens(current, [token("1", { x: 0.1, version: 5 })])[0].x).toBe(0.1);
        expect(upsertTokens(current, [token("1", { x: 0.2, version: 6 })])[0].x).toBe(0.2);
    });
});

describe("placeTokens", () => {
    it("takes only the place of a token it knows, and the rest from what is on screen", () => {
        const current = [token("1", { hp: 4, conditions: ["Prone"], version: 5 })];
        const moved = placeTokens(current, [token("1", { x: 0.9, hp: 9, version: 5 }), token("2", { hp: 7 })]);
        expect(moved[0]).toMatchObject({ x: 0.9, hp: 4, conditions: ["Prone"], version: 5 });
        expect(moved[1].hp).toBe(7);
        expect(placeTokens(current, [token("1", { x: 0.9, version: 4 })])[0].x).toBe(0.5);
    });
});

describe("tokensInBox", () => {
    it("picks tokens whose centre is inside, edges included", () => {
        const tokens = [token("1", { x: 0.2, y: 0.2 }), token("2", { x: 0.5, y: 0.5 }), token("3", { x: 0.8, y: 0.3 })];
        expect(tokensInBox(tokens, { x1: 0.1, y1: 0.1, x2: 0.5, y2: 0.5 })).toEqual(["1", "2"]);
        expect(tokensInBox(tokens, { x1: 0.6, y1: 0.6, x2: 0.9, y2: 0.9 })).toEqual([]);
    });
});

describe("toggleSelection", () => {
    it("selects just one on a plain click", () => {
        expect([...toggleSelection(new Set(["1", "2"]), "3", false)]).toEqual(["3"]);
    });

    it("adds and removes with Shift", () => {
        expect([...toggleSelection(new Set(["1"]), "2", true)].sort()).toEqual(["1", "2"]);
        expect([...toggleSelection(new Set(["1", "2"]), "2", true)]).toEqual(["1"]);
    });
});

describe("nudge", () => {
    it("moves by a small step, or a big one with Shift", () => {
        const [move] = nudge([token("1", { x: 0.5, y: 0.5, version: 3 })], "arrowright", false);
        expect(move).toEqual({ id: "1", x: 0.505, y: 0.5, version: 3 });
        expect(nudge([token("1")], "arrowup", true)[0].y).toBeCloseTo(0.475);
    });

    it("keeps tokens on the map", () => {
        expect(nudge([token("1", { x: 0.001 })], "arrowleft", true)[0].x).toBe(0);
        expect(nudge([token("1", { y: 0.999 })], "arrowdown", true)[0].y).toBe(1);
    });
});

describe("nextTokenId", () => {
    const tokens = [token("10"), token("20"), token("30")];

    it("starts at the first (or last, going back) when nothing is selected", () => {
        expect(nextTokenId(tokens, null, false)).toBe("10");
        expect(nextTokenId(tokens, null, true)).toBe("30");
    });

    it("steps and wraps round", () => {
        expect(nextTokenId(tokens, "10", false)).toBe("20");
        expect(nextTokenId(tokens, "30", false)).toBe("10");
        expect(nextTokenId(tokens, "10", true)).toBe("30");
    });

    it("has nothing to pick on an empty map", () => {
        expect(nextTokenId([], null, false)).toBeNull();
    });
});

describe("pingColor", () => {
    it("gives each person the same colour every time", () => {
        expect(pingColor("pip")).toBe(pingColor("pip"));
        expect(PING_COLORS).toContain(pingColor("gwen"));
    });
});

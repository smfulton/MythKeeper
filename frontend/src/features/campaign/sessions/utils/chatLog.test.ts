import { describe, expect, it } from "vitest";

import type { LiveMessageResponse } from "../../live/types/live";
import { groupByLiveSession } from "./chatLog";

const message = (id: string, liveSessionId: string) => ({ id, liveSessionId }) as LiveMessageResponse;
const part = (id: string) => ({ id, startedByName: "Gwen", startedAt: "2026-12-18T19:00:00", endedAt: null });

describe("groupByLiveSession", () => {
    it("keeps the order and gives every live session its own part", () => {
        const groups = groupByLiveSession(
            [message("1", "a"), message("2", "a"), message("3", "b")],
            [part("a"), part("b")]
        );
        expect(groups.map(group => [group.id, group.messages.map(m => m.id)])).toEqual([["a", ["1", "2"]], ["b", ["3"]]]);
        expect(groups[1].part?.startedByName).toBe("Gwen");
    });

    it("leaves out live sessions without loaded messages and copes with one it doesn't know yet", () => {
        const groups = groupByLiveSession([message("1", "new")], [part("a")]);
        expect(groups).toHaveLength(1);
        expect(groups[0].part).toBeUndefined();
    });

    it("is empty without messages", () => {
        expect(groupByLiveSession([], [part("a")])).toEqual([]);
    });
});

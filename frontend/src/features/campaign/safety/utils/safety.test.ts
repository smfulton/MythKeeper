import { beforeEach, describe, expect, it, vi } from "vitest";

import { api } from "../../../../api/client";
import { addSafetyTopic, tapXCard } from "../services/safetyApi";
import { groupTopics } from "./safety";

describe("groupTopics", () => {
    it("shows lines, then veils, and keeps the order", () => {
        const groups = groupTopics([
            { id: "1", kind: "VEIL", text: "Torture" },
            { id: "2", kind: "LINE", text: "Harm to children" },
            { id: "3", kind: "LINE", text: "Spiders" }
        ]);
        expect(groups.map(group => [group.title, group.topics.map(topic => topic.text)])).toEqual([
            ["Lines", ["Harm to children", "Spiders"]],
            ["Veils", ["Torture"]]
        ]);
    });

    it("keeps a kind that has none, so the page can say so", () => {
        expect(groupTopics([]).map(group => group.topics)).toEqual([[], []]);
    });
});

describe("what is sent", () => {
    const post = vi.spyOn(api, "post").mockResolvedValue({ data: null });
    beforeEach(() => post.mockClear());

    it("a tap says nothing but which campaign", async () => {
        await tapXCard("c1");
        expect(post.mock.calls).toEqual([["/v1/campaigns/c1/live/x-card"]]);
    });

    it("a line says nothing about who adds it", async () => {
        await addSafetyTopic("c1", "LINE", "Spiders");
        expect(post.mock.calls).toEqual([["/v1/campaigns/c1/safety", { kind: "LINE", text: "Spiders" }]]);
    });
});
